package com.personal.notes.sync

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

private class InMemorySyncStore : SyncStore {
    var bootstrapDone = false
    var lastChangeSeq = 0L
    val notebooks = linkedMapOf<String, SyncNotebookRecord>()
    val notes = linkedMapOf<String, SyncNoteRecord>()
    val noteNotebooks = linkedMapOf<String, MutableList<String>>()
    val tags = linkedMapOf<String, SyncTagRecord>()
    val noteTags = linkedMapOf<String, MutableSet<String>>() // noteId -> tagIds
    val reminders = linkedMapOf<String, SyncReminderRecord>()

    override suspend fun getBootstrapDone() = bootstrapDone
    override suspend fun setBootstrapDone(done: Boolean) { bootstrapDone = done }
    override suspend fun getLastChangeSeq() = lastChangeSeq
    override suspend fun setLastChangeSeq(seq: Long) { lastChangeSeq = seq }

    override suspend fun markAllLocalDataPendingForBootstrap(userId: String) {
        notebooks.replaceAll { _, v -> v.copy(userId = userId, isPending = true, baseVersion = 0) }
        notes.replaceAll { _, v -> v.copy(userId = userId, isPending = true, baseVersion = 0) }
        tags.replaceAll { _, v -> v.copy(userId = userId, isPending = true, baseVersion = 0) }
        reminders.replaceAll { _, v -> v.copy(userId = userId, isPending = true, baseVersion = 0) }
    }

    override suspend fun getPendingNotebooks() = notebooks.values.filter { it.isPending }
    override suspend fun getPendingNotes() = notes.values.filter { it.isPending }
    override suspend fun getPendingTags() = tags.values.filter { it.isPending }
    override suspend fun getPendingReminders() = reminders.values.filter { it.isPending }
    override suspend fun getAllNotebooks() = notebooks.values.toList()
    override suspend fun getNotebookIdsForNote(noteId: String) = noteNotebooks[noteId]?.toList().orEmpty()

    override suspend fun getLocalNotebook(id: String) = notebooks[id]
    override suspend fun getLocalNote(id: String) = notes[id]
    override suspend fun getLocalTag(id: String) = tags[id]
    override suspend fun getLocalReminder(id: String) = reminders[id]

    override suspend fun saveNotebookMutationId(id: String, mutationId: String) {
        notebooks[id]?.let { notebooks[id] = it.copy(clientMutationId = mutationId) }
    }
    override suspend fun saveNoteMutationId(id: String, mutationId: String) {
        notes[id]?.let { notes[id] = it.copy(clientMutationId = mutationId) }
    }
    override suspend fun saveTagMutationId(id: String, mutationId: String) {
        tags[id]?.let { tags[id] = it.copy(clientMutationId = mutationId) }
    }
    override suspend fun saveReminderMutationId(id: String, mutationId: String) {
        reminders[id]?.let { reminders[id] = it.copy(clientMutationId = mutationId) }
    }

    override suspend fun upsertNotebookFromSync(record: SyncNotebookRecord, markPending: Boolean) {
        notebooks[record.id] = record.copy(isPending = markPending)
    }
    override suspend fun upsertNoteFromSync(
        record: SyncNoteRecord,
        notebookIds: List<String>?,
        markPending: Boolean,
    ) {
        notes[record.id] = record.copy(isPending = markPending)
        if (notebookIds != null) {
            noteNotebooks[record.id] = notebookIds.toMutableList()
        }
    }
    override suspend fun upsertTagFromSync(record: SyncTagRecord, markPending: Boolean) {
        tags[record.id] = record.copy(isPending = markPending)
    }
    override suspend fun upsertReminderFromSync(record: SyncReminderRecord, markPending: Boolean) {
        reminders[record.id] = record.copy(isPending = markPending)
    }
    override suspend fun remapTagToCanonical(oldTagId: String, canonicalTag: SyncTagRecord) {
        tags.remove(oldTagId)
        tags[canonicalTag.id] = canonicalTag.copy(isPending = false)
        noteTags.values.forEach { set ->
            if (set.remove(oldTagId)) set.add(canonicalTag.id)
        }
    }
    override suspend fun <T> runInTransaction(block: suspend () -> T): T = block()
}

class SyncEngineTest {

    private val userId = "00000000-0000-0000-0000-000000000001"

    @Test
    fun firstRealSync_uploadsPreExistingDataMarkedSyncedByStub() = runTest {
        val server = InMemorySyncServer()
        val phoneStore = InMemorySyncStore()
        // Simulate pre-existing data that LocalStubSyncGateway wrongly marked SYNCED (isPending = false)
        val nbId = UUID.randomUUID().toString()
        val noteId = UUID.randomUUID().toString()
        val tagId = UUID.randomUUID().toString()
        phoneStore.notebooks[nbId] = SyncNotebookRecord(id = nbId, name = "Work", isPending = false, version = 2, baseVersion = 0)
        phoneStore.notes[noteId] = SyncNoteRecord(id = noteId, title = "Existing Note", contentMarkdown = "Important #work", isPending = false, version = 3, baseVersion = 0)
        phoneStore.noteNotebooks[noteId] = mutableListOf(nbId)
        phoneStore.tags[tagId] = SyncTagRecord(id = tagId, name = "work", isPending = false)

        val engine = SyncEngine(phoneStore, server, deviceLabel = "Android")
        val summary = engine.sync(userId)

        assertNull(summary.error)
        assertTrue(summary.bootstrapPerformed)
        assertTrue(phoneStore.bootstrapDone)
        assertTrue("Notebook must be uploaded on first real sync", nbId in server.notebooks)
        assertTrue("Note must be uploaded on first real sync", noteId in server.notes)
        assertTrue("Tag must be uploaded on first real sync", tagId in server.tags)
        assertEquals(setOf(nbId), server.noteNotebooks[noteId])
    }

    @Test
    fun idempotentPush_retryAfterLostResponseDoesNotCreateFalseConflict() = runTest {
        val server = InMemorySyncServer()
        val phoneStore = InMemorySyncStore().apply { bootstrapDone = true }
        val noteId = UUID.randomUUID().toString()
        phoneStore.notes[noteId] = SyncNoteRecord(id = noteId, title = "Initial", contentMarkdown = "v1", isPending = true, baseVersion = 0)

        val engine = SyncEngine(phoneStore, server, deviceLabel = "Android")
        assertNull(engine.sync(userId).error)
        assertEquals(1, server.notes[noteId]!!.version)

        // Edit locally, then drop the HTTP response AFTER server commits version 2
        phoneStore.notes[noteId] = phoneStore.notes[noteId]!!.copy(
            title = "Edited",
            contentMarkdown = "v2",
            isPending = true,
            clientMutationId = UUID.randomUUID().toString(),
        )
        server.dropNextResponseAfterCommit = true
        val failedAttempt = engine.sync(userId)
        assertTrue(failedAttempt.error != null)
        assertEquals(2, server.notes[noteId]!!.version) // Server committed v2!

        // Retry sync with same clientMutationId -> must return ALREADY_APPLIED with ZERO conflict copies
        val retry = engine.sync(userId)
        assertNull(retry.error)
        assertEquals(0, retry.conflictCount)
        assertEquals(1, server.notes.size)
        assertEquals(1, phoneStore.notes.size)
        assertEquals(2, phoneStore.notes[noteId]!!.baseVersion)
        assertFalse(phoneStore.notes[noteId]!!.isPending)
    }

    @Test
    fun offlineEditOnBothDevices_keepsBothCopiesWithoutSilentOverwrite() = runTest {
        val server = InMemorySyncServer()
        val phoneStore = InMemorySyncStore().apply { bootstrapDone = true }
        val desktopStore = InMemorySyncStore().apply { bootstrapDone = true }
        val phone = SyncEngine(phoneStore, server, deviceLabel = "Android")
        val desktop = SyncEngine(desktopStore, server, deviceLabel = "Linux")

        // Create note on phone and sync both devices
        val noteId = UUID.randomUUID().toString()
        phoneStore.notes[noteId] = SyncNoteRecord(id = noteId, title = "Shopping", contentMarkdown = "Milk", isPending = true)
        assertNull(phone.sync(userId).error)
        assertNull(desktop.sync(userId).error)

        // Both devices edit offline
        phoneStore.notes[noteId] = phoneStore.notes[noteId]!!.copy(
            contentMarkdown = "Milk + Eggs (Phone)",
            isPending = true,
            clientMutationId = UUID.randomUUID().toString(),
        )
        desktopStore.notes[noteId] = desktopStore.notes[noteId]!!.copy(
            contentMarkdown = "Milk + Bread (Desktop)",
            isPending = true,
            clientMutationId = UUID.randomUUID().toString(),
        )

        // Phone syncs first, then Desktop syncs, then Phone pulls conflict copy
        assertNull(phone.sync(userId).error)
        val desktopRes = desktop.sync(userId)
        assertNull(desktopRes.error)
        assertEquals(1, desktopRes.conflictCount)
        assertNull(phone.sync(userId).error)

        // Both devices and server now have BOTH copies
        assertEquals(2, server.notes.size)
        assertEquals(2, phoneStore.notes.size)
        assertEquals(2, desktopStore.notes.size)
        assertTrue(server.notes.values.any { it.contentMarkdown == "Milk + Eggs (Phone)" })
        assertTrue(server.notes.values.any { it.contentMarkdown == "Milk + Bread (Desktop)" && it.title.contains("Conflict Copy") })
    }

    @Test
    fun deleteOnOneDeviceWhileEditingOnOther_preservesEditAndKeepsDeletionRecoverable() = runTest {
        val server = InMemorySyncServer()
        val phoneStore = InMemorySyncStore().apply { bootstrapDone = true }
        val desktopStore = InMemorySyncStore().apply { bootstrapDone = true }
        val phone = SyncEngine(phoneStore, server, deviceLabel = "Android")
        val desktop = SyncEngine(desktopStore, server, deviceLabel = "Linux")

        val noteId = UUID.randomUUID().toString()
        phoneStore.notes[noteId] = SyncNoteRecord(id = noteId, title = "Draft", contentMarkdown = "Base", isPending = true)
        phone.sync(userId)
        desktop.sync(userId)

        // Phone moves note to Trash (and syncs); Desktop edits it offline
        phoneStore.notes[noteId] = phoneStore.notes[noteId]!!.copy(
            isTrashed = true,
            trashedAtEpochMs = 1_700_000_000_000L,
            isPending = true,
            clientMutationId = UUID.randomUUID().toString(),
        )
        assertNull(phone.sync(userId).error)

        desktopStore.notes[noteId] = desktopStore.notes[noteId]!!.copy(
            contentMarkdown = "Important offline addition",
            isPending = true,
            clientMutationId = UUID.randomUUID().toString(),
        )
        val desktopRes = desktop.sync(userId)
        assertNull(desktopRes.error)
        assertEquals(1, desktopRes.conflictCount)

        // Original is trashed (recoverable), and Desktop's offline edit is preserved as an active conflict copy
        assertTrue(server.notes[noteId]!!.isTrashed)
        val activeCopies = server.notes.values.filter { !it.isTrashed && !it.isDeleted }
        assertEquals(1, activeCopies.size)
        assertEquals("Important offline addition", activeCopies.first().contentMarkdown)
    }

    @Test
    fun entityConflicts_notebooksTagsAndRemindersAreHandledSafely() = runTest {
        val server = InMemorySyncServer()
        val phoneStore = InMemorySyncStore().apply { bootstrapDone = true }
        val desktopStore = InMemorySyncStore().apply { bootstrapDone = true }
        val phone = SyncEngine(phoneStore, server, deviceLabel = "Android")
        val desktop = SyncEngine(desktopStore, server, deviceLabel = "Linux")

        // 1. Notebook rename conflict -> preserves both names
        val nbId = UUID.randomUUID().toString()
        phoneStore.notebooks[nbId] = SyncNotebookRecord(id = nbId, name = "Inbox", isPending = true)
        phone.sync(userId)
        desktop.sync(userId)

        phoneStore.notebooks[nbId] = phoneStore.notebooks[nbId]!!.copy(name = "Work", isPending = true, clientMutationId = UUID.randomUUID().toString())
        desktopStore.notebooks[nbId] = desktopStore.notebooks[nbId]!!.copy(name = "Personal", isPending = true, clientMutationId = UUID.randomUUID().toString())
        phone.sync(userId)
        desktop.sync(userId)
        phone.sync(userId)
        assertTrue(server.notebooks[nbId]!!.name.contains("Work"))
        assertTrue(server.notebooks[nbId]!!.name.contains("Personal"))

        // 2. Tag created offline with same name on both devices -> canonical merge, no duplicate
        val tagPhoneId = UUID.randomUUID().toString()
        val tagDesktopId = UUID.randomUUID().toString()
        phoneStore.tags[tagPhoneId] = SyncTagRecord(id = tagPhoneId, name = "Urgent", isPending = true)
        desktopStore.tags[tagDesktopId] = SyncTagRecord(id = tagDesktopId, name = "urgent", isPending = true)
        phone.sync(userId)
        desktop.sync(userId)
        assertEquals(1, server.tags.size)
        assertTrue(tagPhoneId in desktopStore.tags)
        assertFalse(tagDesktopId in desktopStore.tags)

        // 3. Reminder: complete on phone vs reschedule on desktop -> reschedule wins
        val remId = UUID.randomUUID().toString()
        phoneStore.reminders[remId] = SyncReminderRecord(id = remId, title = "Pay rent", triggerAtEpochMs = 1_000_000L, isPending = true)
        phone.sync(userId)
        desktop.sync(userId)

        phoneStore.reminders[remId] = phoneStore.reminders[remId]!!.copy(isCompleted = true, isPending = true, clientMutationId = UUID.randomUUID().toString())
        desktopStore.reminders[remId] = desktopStore.reminders[remId]!!.copy(triggerAtEpochMs = 2_000_000L, isPending = true, clientMutationId = UUID.randomUUID().toString())
        phone.sync(userId)
        desktop.sync(userId)
        phone.sync(userId)
        assertFalse(server.reminders[remId]!!.isCompleted)
        assertEquals(2_000_000L, server.reminders[remId]!!.triggerAtEpochMs)
    }

    @Test
    fun reconnectAfterLongOfflinePeriod_paginatedCursorCatchesUpAllChanges() = runTest {
        val server = InMemorySyncServer()
        val phoneStore = InMemorySyncStore().apply { bootstrapDone = true }
        val desktopStore = InMemorySyncStore().apply { bootstrapDone = true }
        val phone = SyncEngine(phoneStore, server, deviceLabel = "Android", pageLimit = 5)
        val desktop = SyncEngine(desktopStore, server, deviceLabel = "Linux", pageLimit = 5)

        // Phone creates 23 notes + 4 reminders while Desktop is offline for weeks
        repeat(23) { idx ->
            val id = UUID.randomUUID().toString()
            phoneStore.notes[id] = SyncNoteRecord(id = id, title = "Note #$idx", contentMarkdown = "Body $idx", isPending = true)
        }
        repeat(4) { idx ->
            val id = UUID.randomUUID().toString()
            phoneStore.reminders[id] = SyncReminderRecord(id = id, title = "Reminder #$idx", triggerAtEpochMs = 1_000_000L + idx * 60_000L, isPending = true)
        }
        assertNull(phone.sync(userId).error)

        // Desktop reconnects and pages through with pageLimit = 5
        val res = desktop.sync(userId)
        assertNull(res.error)
        assertEquals(23, desktopStore.notes.size)
        assertEquals(4, desktopStore.reminders.size)
        assertEquals(27L, desktopStore.lastChangeSeq)
    }

    @Test
    fun realtimeListener_buildsValidWsUrlJoinPayloadAndParsesChangeSignals() {
        val ws = SupabaseRealtimeListener.buildRealtimeWsUrl("https://demo.supabase.co/", "anon-key")
        assertEquals("wss://demo.supabase.co/realtime/v1/websocket?apikey=anon-key&vsn=1.0.0", ws)

        val join = SupabaseRealtimeListener.buildJoinPayload("jwt-token-123", "1")
        assertTrue(join.contains("realtime:public:sync_change_log"))
        assertTrue(join.contains("sync_change_log"))
        assertTrue(join.contains("jwt-token-123"))

        val changeMsg = """{"topic":"realtime:public:sync_change_log","event":"postgres_changes","payload":{"data":{"table":"sync_change_log","type":"INSERT"}},"ref":null}"""
        val heartbeatReply = """{"topic":"phoenix","event":"phx_reply","payload":{"status":"ok"},"ref":"2"}"""
        assertTrue(SupabaseRealtimeListener.isChangeNotification(changeMsg))
        assertFalse(SupabaseRealtimeListener.isChangeNotification(heartbeatReply))
    }

    @Test
    fun reminderScheduleParser_formatsParsesAndValidatesFutureAcrossZones() {
        val zone = java.time.ZoneId.of("Asia/Kolkata")
        val now = java.time.LocalDateTime.of(2027, 3, 15, 10, 0).atZone(zone).toInstant().toEpochMilli()

        assertEquals("2027-03-15 11:00", ReminderScheduleParser.defaultInputText(now, zone))
        assertEquals("2027-03-15 10:00", ReminderScheduleParser.formatForInput(now, zone))

        val badFmt = ReminderScheduleParser.parseAndValidateFuture("15/03/2027", now, zone)
        assertTrue(badFmt is ReminderScheduleParseResult.Invalid)

        val past = ReminderScheduleParser.parseAndValidateFuture("2027-03-15 09:59", now, zone)
        assertTrue(past is ReminderScheduleParseResult.Invalid)

        val future = ReminderScheduleParser.parseAndValidateFuture("2027-03-15 14:30", now, zone)
        assertTrue(future is ReminderScheduleParseResult.Valid)
        val expected = java.time.LocalDateTime.of(2027, 3, 15, 14, 30).atZone(zone).toInstant().toEpochMilli()
        assertEquals(expected, (future as ReminderScheduleParseResult.Valid).epochMs)
    }

    @Test
    fun serverClockSync_alignsOutdatedTzdataPhoneWithUpToDatePcWithoutHardcoding() {
        // Simulate PC (tzdata 2026f: UTC+0, real UTC clock = 12:30Z -> wall clock 12:30)
        // vs Phone (outdated tzdata 2026b: UTC+1, manual clock = 11:30Z -> wall clock 12:30)
        val pcZone = java.time.ZoneOffset.UTC
        val phoneZone = java.time.ZoneOffset.ofHours(1)
        val serverNowUtcMs = java.time.Instant.parse("2026-12-28T12:30:00Z").toEpochMilli()
        val pcDeviceNowMs = serverNowUtcMs
        val phoneDeviceNowMs = serverNowUtcMs - 3_600_000L // 11:30Z internal RTC

        // Dynamically measure skew from Supabase HTTP Date header (zero hardcoded offsets)
        val httpDate = "Mon, 28 Dec 2026 12:30:00 GMT"
        val pcSkew = ServerClockSync.updateFromHttpDateHeader(httpDate, pcDeviceNowMs)
        assertEquals(0L, pcSkew)
        val phoneSkew = ServerClockSync.updateFromHttpDateHeader(httpDate, phoneDeviceNowMs)
        assertEquals(3_600_000L, phoneSkew)

        // 1. PC creates reminder for 13:00 local -> stored UTC = 2026-12-28T13:00:00Z
        val pcParsed = ReminderScheduleParser.parseAndValidateFuture(
            raw = "2026-12-28 13:00",
            nowDeviceEpochMs = pcDeviceNowMs,
            zoneId = pcZone,
            clockSkewMs = pcSkew,
        ) as ReminderScheduleParseResult.Valid
        assertEquals(java.time.Instant.parse("2026-12-28T13:00:00Z").toEpochMilli(), pcParsed.epochMs)

        // 2. Phone receives stored UTC -> displays "2026-12-28 13:00" (NOT 14:00!)
        assertEquals(
            "2026-12-28 13:00",
            ReminderScheduleParser.formatForInput(pcParsed.epochMs, phoneZone, phoneSkew),
        )

        // 3. Both fire at the EXACT same real-world moment (30 minutes from now)
        val pcWaitMs = ServerClockSync.trueUtcToDeviceRtcMs(pcParsed.epochMs, pcSkew) - pcDeviceNowMs
        val phoneWaitMs = ServerClockSync.trueUtcToDeviceRtcMs(pcParsed.epochMs, phoneSkew) - phoneDeviceNowMs
        assertEquals(30 * 60_000L, pcWaitMs)
        assertEquals(30 * 60_000L, phoneWaitMs)

        // 4. Phone creates reminder for 15:45 local -> stored UTC = 15:45:00Z -> PC displays "2026-12-28 15:45"
        val phoneParsed = ReminderScheduleParser.parseAndValidateFuture(
            raw = "2026-12-28 15:45",
            nowDeviceEpochMs = phoneDeviceNowMs,
            zoneId = phoneZone,
            clockSkewMs = phoneSkew,
        ) as ReminderScheduleParseResult.Valid
        assertEquals(java.time.Instant.parse("2026-12-28T15:45:00Z").toEpochMilli(), phoneParsed.epochMs)
        assertEquals(
            "2026-12-28 15:45",
            ReminderScheduleParser.formatForInput(phoneParsed.epochMs, pcZone, pcSkew),
        )

        // Reset global singleton back to 0 so other tests are unaffected
        ServerClockSync.setPersistedSkewMs(0L)
    }

    @Test
    fun taskAttachmentParser_andLinkPreview_extractImagesLinksAndPreserveExistingText() {
        val original = "- [ ] Check [Docs](https://example.com/docs) and https://example.org/page."
        val withImg = TaskAttachmentParser.appendImageToTaskLine(original, 0, "att-12345678", "photo")
        val parsed = TaskAttachmentParser.parseTaskLine(withImg.removePrefix("- [ ] "))

        assertEquals(listOf("att-12345678"), parsed.attachmentIds)
        assertEquals(2, parsed.links.size)
        assertEquals("https://example.com/docs", parsed.links[0].url)
        assertEquals("Docs", parsed.links[0].label)
        assertEquals("https://example.org/page", parsed.links[1].url)
        assertFalse(parsed.displayText.contains("folio-att://"))

        val removed = TaskAttachmentParser.removeImageFromTaskLine(withImg, 0, "att-12345678")
        assertEquals(original, removed)

        val html = """<html><head><meta property="og:title" content="Folio &amp; Docs"/><meta property="og:image" content="https://example.com/og.png"/></head></html>"""
        val meta = LinkPreviewFetcher.parseHtmlMetadata("https://example.com/docs", html)
        assertEquals("Folio & Docs", meta?.title)
        assertEquals("https://example.com/og.png", meta?.imageUrl)

        // Trailing punctuation stripped, non-http/https schemes rejected, long URLs preserved
        val tricky = "See (https://example.com/a/b/c?x=1&y=2), [bad](javascript:alert(1)), [file](file:///etc/passwd), ftp://files.example.com/x, and https://very-long-domain.example.com/${"segment/".repeat(12)}end?!"
        val safeLinks = TaskAttachmentParser.extractSafeWebUrls(tricky)
        assertEquals(2, safeLinks.size)
        assertEquals("https://example.com/a/b/c?x=1&y=2", safeLinks[0].url)
        assertTrue(safeLinks[1].url.endsWith("end"))
        assertFalse(TaskAttachmentParser.isSafeWebUrl("javascript:alert(1)"))
        assertFalse(TaskAttachmentParser.isSafeWebUrl("file:///etc/passwd"))
        assertTrue(TaskAttachmentParser.isSafeWebUrl("http://example.com"))
    }

    @Test
    fun checklistEditorLogic_togglesSingleAndMultiLine_preservesAttachmentsAndLinks() {
        // Single plain line with link & attachment token -> toggle on -> toggle off
        val plain = "Review https://example.com/spec ![shot](folio-att://att-1)"
        val on = ChecklistEditorLogic.toggleChecklistOnSelection(plain, 6, 6)
        assertEquals("- [ ] $plain", on.text)
        assertEquals(12, on.selectionStart)
        assertEquals(12, on.selectionEnd)

        val off = ChecklistEditorLogic.toggleChecklistOnSelection(on.text, on.selectionStart, on.selectionEnd)
        assertEquals(plain, off.text)
        assertEquals(6, off.selectionStart)

        // Multi-line selection (mixed plain + existing task) -> turns all into tasks, press again removes all
        val multi = "First\n- [ ] Second\n  Third"
        val multiOn = ChecklistEditorLogic.toggleChecklistOnSelection(multi, 0, multi.length)
        assertEquals("- [ ] First\n- [ ] Second\n  - [ ] Third", multiOn.text)

        val multiOff = ChecklistEditorLogic.toggleChecklistOnSelection(multiOn.text, multiOn.selectionStart, multiOn.selectionEnd)
        assertEquals("First\nSecond\n  Third", multiOff.text)
    }

    @Test
    fun checklistEditorLogic_enterContinuesAndEndsList_andBracketsAutoConvert() {
        // Enter on non-empty task starts a new task preserving indentation
        val old1 = "  - [ ] Buy milk"
        val new1 = "$old1\n"
        val cont = ChecklistEditorLogic.handleTextChange(old1, new1, new1.length)
        assertEquals("  - [ ] Buy milk\n  - [ ] ", cont?.text)
        assertEquals("  - [ ] Buy milk\n  - [ ] ".length, cont?.selectionStart)

        // Enter on empty task ends the checklist cleanly
        val old2 = "  - [ ] Buy milk\n  - [ ] "
        val new2 = "$old2\n"
        val ended = ChecklistEditorLogic.handleTextChange(old2, new2, new2.length)
        assertEquals("  - [ ] Buy milk\n", ended?.text)
        assertEquals("  - [ ] Buy milk\n".length, ended?.selectionStart)

        // Typing "[]" at the start of a line creates a task
        val auto1 = ChecklistEditorLogic.handleTextChange("[", "[]", 2)
        assertEquals("- [ ] ", auto1?.text)
        assertEquals(6, auto1?.selectionStart)

        // Typing "[]" mid-sentence must NOT trigger
        val mid = ChecklistEditorLogic.handleTextChange("arr[", "arr[]", 5)
        assertNull(mid)

        // findChecklistPrefixes ignores fenced code blocks and toggleTaskChecked preserves attachments
        val doc = "- [ ] First ![p](folio-att://id1)\n```\n- [ ] Code\n```\n- [x] Second"
        val prefixes = ChecklistEditorLogic.findChecklistPrefixes(doc)
        assertEquals(2, prefixes.size)
        assertFalse(prefixes[0].checked)
        assertTrue(prefixes[1].checked)

        val toggled = ChecklistEditorLogic.toggleTaskChecked(doc, 0)
        assertTrue(toggled.startsWith("- [x] First ![p](folio-att://id1)"))
    }

    @Test
    fun imageDisplaySizing_shrinksWideImagesPreservesAspectAndNeverUpscalesSmallImages() {
        // Desktop 1x: wide 1920x1080 in 600dp container -> shrinks to 600 x 337.5
        val wide = ImageDisplaySizing.computeLargeImageSizeDp(1920, 1080, availableWidthDp = 600f, density = 1f)
        assertEquals(600f, wide.widthDp, 0.01f)
        assertEquals(337.5f, wide.heightDp, 0.01f)

        // Desktop 1x: small 120x80 in 600dp container -> stays 120 x 80 (never upscaled)
        val small = ImageDisplaySizing.computeLargeImageSizeDp(120, 80, availableWidthDp = 600f, density = 1f)
        assertEquals(120f, small.widthDp, 0.01f)
        assertEquals(80f, small.heightDp, 0.01f)

        // Android 3x: 1200x800 (400dp natural) in 360dp container -> shrinks to 360 x 240
        val phoneWide = ImageDisplaySizing.computeLargeImageSizeDp(1200, 800, availableWidthDp = 360f, density = 3f)
        assertEquals(360f, phoneWide.widthDp, 0.01f)
        assertEquals(240f, phoneWide.heightDp, 0.01f)

        // Android 3x: tiny 96x96 (32dp natural) in 360dp container -> stays 32 x 32 (never upscaled)
        val phoneSmall = ImageDisplaySizing.computeLargeImageSizeDp(96, 96, availableWidthDp = 360f, density = 3f)
        assertEquals(32f, phoneSmall.widthDp, 0.01f)
        assertEquals(32f, phoneSmall.heightDp, 0.01f)
    }
}
