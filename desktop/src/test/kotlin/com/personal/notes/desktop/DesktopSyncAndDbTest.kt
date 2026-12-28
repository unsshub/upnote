package com.personal.notes.desktop

import com.personal.notes.desktop.data.DesktopMarkdownUtils
import com.personal.notes.desktop.data.DesktopSqliteStore
import com.personal.notes.sync.InMemorySyncServer
import com.personal.notes.sync.SupabaseHttpSyncBackend
import com.personal.notes.sync.SyncEngine
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.Properties
import java.util.UUID

class DesktopSyncAndDbTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun localSqliteCrud_ftsSearch_tags_backlinks_and_reminders() = runTest {
        val db = DesktopSqliteStore(File(tempFolder.root, "local.db"))
        db.use { store ->
            val parentNb = store.createNotebook("Work", coverColor = "#3654D1")
            val childNb = store.createNotebook("Projects", parentId = parentNb.id, coverColor = "#1B7A46")

            val note1 = store.createNote(
                title = "Architecture Plan",
                contentMarkdown = "# Overview\n\n- [ ] Ship desktop app\n#work #linux",
                notebookIds = listOf(childNb.id),
            )
            val note2 = store.createNote(
                title = "Daily Log",
                contentMarkdown = "Reviewed [[Architecture Plan]] today #daily",
            )

            // FTS5 search
            val hits = store.searchNotes("desktop")
            assertEquals(1, hits.size)
            assertEquals(note1.id, hits.first().id)

            // Tag filtering
            val workNotes = store.listNotesWithTag("work")
            assertEquals(1, workNotes.size)
            assertEquals(note1.id, workNotes.first().id)

            // Backlinks
            val backlinks = store.findBacklinks("Architecture Plan", note1.id)
            assertEquals(1, backlinks.size)
            assertEquals(note2.id, backlinks.first().id)

            // Notebook tree & counts
            val counts = store.getNotebookNoteCounts()
            val tree = DesktopMarkdownUtils.buildNotebookTree(store.listActiveNotebooks(), counts)
            assertEquals(2, tree.size)
            assertEquals(0, tree[0].depth)
            assertEquals(1, tree[1].depth)
            assertEquals(1, tree[1].noteCount)

            // Reminders
            val rem = store.createReminder(note1.id, "Check CI", System.currentTimeMillis() + 60_000L)
            assertEquals(1, store.listRemindersForNote(note1.id).size)
            store.setReminderCompleted(rem.id, true)
            assertTrue(store.listRemindersForNote(note1.id).first().isCompleted)

            // Trash & restore
            store.trashNote(note2.id)
            assertEquals(1, store.listActiveNotes().size)
            assertEquals(1, store.listTrashedNotes().size)
            store.restoreNote(note2.id)
            assertEquals(2, store.listActiveNotes().size)
        }
    }

    @Test
    fun twoDesktopStores_syncFullCycleAndConflictCopy_viaSharedSyncEngine() = runTest {
        val server = InMemorySyncServer()
        val userId = "00000000-0000-0000-0000-000000000042"
        val storeA = DesktopSqliteStore(File(tempFolder.root, "device_a.db"))
        val storeB = DesktopSqliteStore(File(tempFolder.root, "device_b.db"))

        storeA.use { a ->
            storeB.use { b ->
                val engineA = SyncEngine(a, server, deviceLabel = "Linux-A")
                val engineB = SyncEngine(b, server, deviceLabel = "Linux-B")

                // Device A creates notebook, note, reminder and syncs
                val nb = a.createNotebook("Personal")
                val note = a.createNote(
                    title = "Groceries",
                    contentMarkdown = "- [ ] Milk\n#home",
                    notebookIds = listOf(nb.id),
                )
                val rem = a.createReminder(note.id, "Buy milk", 1_800_000_000_000L)

                val resA1 = engineA.sync(userId)
                assertNull(resA1.error)
                assertTrue(resA1.bootstrapPerformed)

                // Device B syncs and receives everything
                val resB1 = engineB.sync(userId)
                assertNull(resB1.error)
                assertEquals(1, b.listActiveNotebooks().size)
                assertEquals(1, b.listActiveNotes().size)
                assertEquals(listOf(nb.id), b.getNotebookIdsForNote(note.id))
                assertEquals(1, b.listActiveReminders().size)
                assertEquals(rem.id, b.listActiveReminders().first().id)

                // Offline conflict: both edit the same note
                a.saveNote(note.id, "Groceries", "- [ ] Milk\n- [ ] Eggs (A)")
                b.saveNote(note.id, "Groceries", "- [ ] Milk\n- [ ] Bread (B)")

                assertNull(engineA.sync(userId).error)
                val resB2 = engineB.sync(userId)
                assertNull(resB2.error)
                assertEquals(1, resB2.conflictCount)
                assertNull(engineA.sync(userId).error)

                // Both devices have both copies
                assertEquals(2, a.listActiveNotes().size)
                assertEquals(2, b.listActiveNotes().size)
                assertTrue(b.listActiveNotes().any { it.title.contains("Conflict Copy") })

                // Tombstone delete on A propagates to B
                a.deleteNotePermanently(note.id)
                assertNull(engineA.sync(userId).error)
                assertNull(engineB.sync(userId).error)
                assertTrue(b.getLocalNote(note.id)!!.isDeleted)
                assertFalse(b.listActiveNotes().any { it.id == note.id })
            }
        }
    }

    @Test
    fun coverSync_phoneToPc_pcToPhone_offlineChanges_removeWithoutDeleting_andUserBIsolation() = runTest {
        val server = InMemorySyncServer()
        val userA = "00000000-0000-0000-0000-00000000000a"
        val userB = "00000000-0000-0000-0000-00000000000b"

        val phoneCoversDir = File(tempFolder.root, "phone_covers").apply { mkdirs() }
        val pcCoversDir = File(tempFolder.root, "pc_covers").apply { mkdirs() }
        val phoneStore = DesktopSqliteStore(File(tempFolder.root, "phone.db"), coversDir = phoneCoversDir)
        val pcStore = DesktopSqliteStore(File(tempFolder.root, "pc.db"), coversDir = pcCoversDir)

        // Minimal valid PNG bytes (different payloads for v1 vs v2)
        val phoneCoverBytes = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3, 4)
        val pcCoverBytes = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 9, 8, 7, 6)

        phoneStore.use { phone ->
            pcStore.use { pc ->
                server.currentStorageUserId = userA
                val phoneEngine = SyncEngine(phone, server, deviceLabel = "Android")
                val pcEngine = SyncEngine(pc, server, deviceLabel = "Linux")

                // 1. Pre-existing cover already on Phone (even if notebook was previously synced without remotePath)
                val existingPhoneFile = File(phoneCoversDir, "existing_phone_cover.png").apply {
                    writeBytes(phoneCoverBytes)
                }
                val nb = phone.createNotebook(
                    name = "Travel",
                    coverColor = "#1B7A46",
                    coverImagePath = existingPhoneFile.absolutePath,
                    userId = userA,
                )

                // Sync Phone -> PC
                assertNull(phoneEngine.sync(userA).error)
                val uploadedRemotePath = phone.getLocalNotebook(nb.id)?.coverImageRemotePath
                assertTrue("Phone cover must upload to userA folder", uploadedRemotePath?.startsWith("$userA/covers/") == true)
                assertTrue("Original phone cover file must never be deleted", existingPhoneFile.exists())

                assertNull(pcEngine.sync(userA).error)
                val pcCachedPath = pc.getLocalNotebookCoverPath(nb.id)
                assertTrue("PC must cache downloaded cover locally for offline use", pcCachedPath != null && File(pcCachedPath).exists())
                assertTrue(File(pcCachedPath!!).readBytes().contentEquals(phoneCoverBytes))

                // 2. User B CANNOT read or overwrite User A's cover in Storage
                server.currentStorageUserId = userB
                var userBBlockedRead = false
                try {
                    server.downloadCover(uploadedRemotePath!!)
                } catch (_: Exception) {
                    userBBlockedRead = true
                }
                assertTrue("User B must be denied reading User A cover", userBBlockedRead)

                var userBBlockedWrite = false
                try {
                    server.uploadCover(uploadedRemotePath!!, byteArrayOf(1, 2, 3), "image/png")
                } catch (_: Exception) {
                    userBBlockedWrite = true
                }
                assertTrue("User B must be denied overwriting User A cover", userBBlockedWrite)

                // 3. PC changes cover OFFLINE, then reconnects -> Phone downloads new cover
                server.currentStorageUserId = userA
                val newPcFile = File(tempFolder.root, "picked_on_pc.png").apply { writeBytes(pcCoverBytes) }
                val cachedOnPc = pc.copyCoverImageToCache(newPcFile)!!
                pc.updateNotebook(nb.id, "Travel", null, "#C2255C", cachedOnPc, userId = userA)

                // Simulate offline: no sync yet, PC still shows new cover locally
                assertEquals(cachedOnPc, pc.getLocalNotebookCoverPath(nb.id))

                // Reconnect & sync PC -> Phone
                assertNull(pcEngine.sync(userA).error)
                val newRemotePath = pc.getLocalNotebook(nb.id)?.coverImageRemotePath
                assertTrue(newRemotePath != null && newRemotePath != uploadedRemotePath)

                assertNull(phoneEngine.sync(userA).error)
                val phoneUpdatedCoverPath = phone.getLocalNotebookCoverPath(nb.id)
                assertTrue(phoneUpdatedCoverPath != null && File(phoneUpdatedCoverPath).exists())
                assertTrue(File(phoneUpdatedCoverPath!!).readBytes().contentEquals(pcCoverBytes))
                assertTrue("Existing phone cover file must STILL not be deleted", existingPhoneFile.exists())

                // 4. PC removes cover -> Phone clears cover link WITHOUT deleting any files on disk
                pc.updateNotebook(nb.id, "Travel", null, "#C2255C", null, userId = userA)
                assertNull(pcEngine.sync(userA).error)
                assertNull(pc.getLocalNotebook(nb.id)?.coverImageRemotePath)

                assertNull(phoneEngine.sync(userA).error)
                assertNull("Phone should clear cover display after PC removes it", phone.getLocalNotebookCoverPath(nb.id))
                assertTrue("Existing phone cover file must never be deleted on removal", existingPhoneFile.exists())
                assertTrue("Previously downloaded phone cache file must not be deleted", File(phoneUpdatedCoverPath).exists())
                assertTrue("PC cached file must not be deleted", File(cachedOnPc).exists())
            }
        }
    }

    @Test
    fun taskImages_resizePhotosKeepScreenshots_phoneToPc_pcToPhone_offlineRetry_andRecoverableDelete() = runTest {
        val server = InMemorySyncServer()
        val userA = "00000000-0000-0000-0000-00000000000a"
        val userB = "00000000-0000-0000-0000-00000000000b"

        val phoneAttDir = File(tempFolder.root, "phone_atts").apply { mkdirs() }
        val pcAttDir = File(tempFolder.root, "pc_atts").apply { mkdirs() }
        val phoneStore = DesktopSqliteStore(File(tempFolder.root, "phone_task.db"), attachmentsDir = phoneAttDir)
        val pcStore = DesktopSqliteStore(File(tempFolder.root, "pc_task.db"), attachmentsDir = pcAttDir)

        // 1. Large photo (3000x2000) must be resized <= 2048px JPEG; screenshot (1200x700) stays crisp PNG
        val largePhoto = java.awt.image.BufferedImage(3000, 2000, java.awt.image.BufferedImage.TYPE_INT_RGB)
        val processedPhoto = com.personal.notes.desktop.data.DesktopImageProcessor.encodeBufferedImage(phoneAttDir, largePhoto, preferPng = false)
        val decodedPhoto = javax.imageio.ImageIO.read(processedPhoto.file)
        assertEquals("image/jpeg", processedPhoto.mimeType)
        assertTrue("Large photo must be resized <= 2048px", maxOf(decodedPhoto.width, decodedPhoto.height) <= 2048)

        val screenshot = java.awt.image.BufferedImage(1200, 700, java.awt.image.BufferedImage.TYPE_INT_ARGB)
        val processedShot = com.personal.notes.desktop.data.DesktopImageProcessor.encodeBufferedImage(pcAttDir, screenshot, preferPng = true)
        assertEquals("image/png", processedShot.mimeType)
        val decodedShot = javax.imageio.ImageIO.read(processedShot.file)
        assertEquals(1200, decodedShot.width)
        assertEquals(700, decodedShot.height)

        phoneStore.use { phone ->
            pcStore.use { pc ->
                val phoneEngine = SyncEngine(phone, server, deviceLabel = "Android")
                val pcEngine = SyncEngine(pc, server, deviceLabel = "Linux")

                // 2. Add task image on Phone while OFFLINE (simulate failure by setting wrong storage user) -> FAILED, then retry succeeds!
                val note = phone.createNote(title = "Sprint Tasks", contentMarkdown = "- [ ] Check layout https://example.com", userId = userA)
                val phoneAtt = phone.createAttachment(note.id, processedPhoto, userId = userA)
                val bodyWithPhoneImg = com.personal.notes.sync.TaskAttachmentParser.appendImageToTaskLine(note.contentMarkdown, 0, phoneAtt.id, "photo")
                phone.saveNote(note.id, note.title, bodyWithPhoneImg)

                server.currentStorageUserId = userB // simulates offline/upload failure
                phoneEngine.sync(userA)
                assertEquals("FAILED", phone.getLocalAttachment(phoneAtt.id)?.uploadState)
                assertTrue("Must remain pending for retry after reconnect", phone.getLocalAttachment(phoneAtt.id)?.isPending == true)

                // Reconnect as User A -> retry succeeds and syncs Phone -> PC!
                server.currentStorageUserId = userA
                assertNull(phoneEngine.sync(userA).error)
                assertEquals("SYNCED", phone.getLocalAttachment(phoneAtt.id)?.uploadState)
                val phoneRemotePath = phone.getLocalAttachment(phoneAtt.id)?.storagePath!!
                assertTrue(phoneRemotePath.startsWith("$userA/attachments/"))

                assertNull(pcEngine.sync(userA).error)
                val pcPulledAtt = pc.getLocalAttachment(phoneAtt.id)
                assertTrue("PC must download & cache task image locally", pcPulledAtt?.localPath != null && File(pcPulledAtt.localPath!!).exists())

                // 3. PC attaches screenshot -> syncs PC -> Phone!
                val pcAtt = pc.createAttachment(note.id, processedShot, userId = userA)
                val bodyWithBoth = com.personal.notes.sync.TaskAttachmentParser.appendImageToTaskLine(pc.getLocalNote(note.id)!!.contentMarkdown, 0, pcAtt.id, "screenshot")
                pc.saveNote(note.id, note.title, bodyWithBoth)
                assertNull(pcEngine.sync(userA).error)
                assertNull(phoneEngine.sync(userA).error)
                val phonePulledShot = phone.getLocalAttachment(pcAtt.id)
                assertTrue("Phone must download & cache PC screenshot", phonePulledShot?.localPath != null && File(phonePulledShot.localPath!!).exists())

                // 4. Recoverable delete on PC syncs to Phone WITHOUT deleting local files
                pc.softDeleteAttachment(pcAtt.id)
                assertNull(pcEngine.sync(userA).error)
                assertNull(phoneEngine.sync(userA).error)
                assertTrue(phone.getLocalAttachment(pcAtt.id)?.isDeleted == true)
                assertTrue("Local file must never be deleted on soft-delete", processedShot.file.exists())

                // Restore on PC syncs back to Phone
                pc.restoreAttachment(pcAtt.id)
                assertNull(pcEngine.sync(userA).error)
                assertNull(phoneEngine.sync(userA).error)
                assertFalse(phone.getLocalAttachment(pcAtt.id)?.isDeleted == true)
            }
        }
    }

    @Test
    fun liveSupabaseSyncEngineRoundTrip_whenEnabled() = runTest {
        assumeTrue(System.getenv("RUN_LIVE_SUPABASE_GATE") == "true")

        val propsFile = listOf(File("local.properties"), File("../local.properties")).first { it.exists() }
        val props = Properties().apply { propsFile.inputStream().use { load(it) } }
        val url = props.getProperty("SUPABASE_URL").trim()
        val anon = props.getProperty("SUPABASE_ANON_KEY").trim()
        val emailA = (props.getProperty("SUPABASE_TEST_EMAIL_A") ?: props.getProperty("SUPABASE_TEST_EMAIL")).trim()
        val passA = (props.getProperty("SUPABASE_TEST_PASSWORD_A") ?: props.getProperty("SUPABASE_TEST_PASSWORD")).trim()

        var activeSession: com.personal.notes.sync.SupabaseSession? = null
        val backend = SupabaseHttpSyncBackend(url, anon) { activeSession }
        val session = backend.signInWithPassword(emailA, passA)
        activeSession = session

        val store1 = DesktopSqliteStore(File(tempFolder.root, "live_1.db"))
        val store2 = DesktopSqliteStore(File(tempFolder.root, "live_2.db"))
        store1.use { s1 ->
            store2.use { s2 ->
                val eng1 = SyncEngine(s1, backend, deviceLabel = "Linux-1")
                val eng2 = SyncEngine(s2, backend, deviceLabel = "Linux-2")

                // Sync device 1 & 2 up to current cursor first
                assertNull(eng1.sync(session.userId).error)
                assertNull(eng2.sync(session.userId).error)

                val uniqueTag = "kotlin_gate_${UUID.randomUUID().toString().take(8)}"
                val nb = s1.createNotebook("Kotlin Gate NB", userId = session.userId)
                val note = s1.createNote(
                    title = "Kotlin Gate Note",
                    contentMarkdown = "Synced via DesktopSqliteStore #$uniqueTag",
                    notebookIds = listOf(nb.id),
                    userId = session.userId,
                )
                val rem = s1.createReminder(note.id, "Kotlin Gate Rem", System.currentTimeMillis() + 300_000L, userId = session.userId)

                val pushRes = eng1.sync(session.userId)
                assertNull("Push failed: ${pushRes.error}", pushRes.error)

                val pullRes = eng2.sync(session.userId)
                assertNull("Pull failed: ${pullRes.error}", pullRes.error)
                assertEquals("Kotlin Gate Note", s2.getLocalNote(note.id)?.title)
                assertEquals(listOf(nb.id), s2.getNotebookIdsForNote(note.id))
                assertEquals("Kotlin Gate Rem", s2.getLocalReminder(rem.id)?.title)

                // Clean up test entities as tombstones
                s1.deleteReminder(rem.id)
                s1.deleteNotePermanently(note.id)
                s1.deleteNotebook(nb.id)
                assertNull(eng1.sync(session.userId).error)
                assertNull(eng2.sync(session.userId).error)
                assertTrue(s2.getLocalNote(note.id)?.isDeleted == true)
            }
        }
    }

    @Test
    fun oneTapChecklist_markdownAndAttachments_syncBetweenDevicesIntact() = runTest {
        val fakeBackend = InMemorySyncServer()
        val storePhone = DesktopSqliteStore(File(tempFolder.root, "checklist_phone.db"))
        val storeDesktop = DesktopSqliteStore(File(tempFolder.root, "checklist_desktop.db"))
        storePhone.use { phone ->
            storeDesktop.use { desktop ->
                val phoneEngine = SyncEngine(phone, fakeBackend, deviceLabel = "Phone")
                val desktopEngine = SyncEngine(desktop, fakeBackend, deviceLabel = "Desktop")

                // Simulate typing "[]" -> task 1 -> Enter -> task 2 with link & attachment -> Enter -> Enter (end list)
                var text = ""
                val step1 = com.personal.notes.sync.ChecklistEditorLogic.handleTextChange("[", "[]", 2)!!
                text = step1.text + "Buy groceries"
                val step2 = com.personal.notes.sync.ChecklistEditorLogic.handleTextChange(text, "$text\n", text.length + 1)!!
                text = step2.text + "Read https://example.com/guide ![shot](folio-att://att-99)"
                val step3 = com.personal.notes.sync.ChecklistEditorLogic.handleTextChange(text, "$text\n", text.length + 1)!!
                val step4 = com.personal.notes.sync.ChecklistEditorLogic.handleTextChange(step3.text, "${step3.text}\n", step3.text.length + 1)!!
                val finalMarkdown = step4.text + "Regular note paragraph"

                val note = phone.createNote("Checklist Sync", finalMarkdown, userId = "u1")
                assertTrue(note.hasTodos)

                assertNull(phoneEngine.sync("u1").error)
                assertNull(desktopEngine.sync("u1").error)

                val pulled = desktop.getLocalNote(note.id)!!
                assertEquals(finalMarkdown, pulled.contentMarkdown)
                assertTrue(pulled.hasTodos)

                // Toggle task 0 on desktop via shared ChecklistEditorLogic and sync back to phone
                val toggledOnDesktop = com.personal.notes.sync.ChecklistEditorLogic.toggleTaskChecked(pulled.contentMarkdown, 0)
                desktop.saveNote(note.id, pulled.title, toggledOnDesktop)
                assertNull(desktopEngine.sync("u1").error)
                assertNull(phoneEngine.sync("u1").error)

                val backOnPhone = phone.getLocalNote(note.id)!!
                assertTrue(backOnPhone.contentMarkdown.startsWith("- [x] Buy groceries"))
                assertTrue(backOnPhone.contentMarkdown.contains("![shot](folio-att://att-99)"))
                assertTrue(backOnPhone.contentMarkdown.contains("https://example.com/guide"))
            }
        }
    }

    @Test
    fun desktopSessionStore_persistsLargeImagesPreferenceLocally() {
        val cfgFile = File(tempFolder.root, "desktop_prefs.json")
        val store = com.personal.notes.desktop.data.DesktopSessionStore(cfgFile)
        assertFalse(store.load().largeImages)
        store.setLargeImages(true)
        assertTrue(store.load().largeImages)
        store.setLargeImages(false)
        assertFalse(store.load().largeImages)
    }

    @Test
    fun wholeNoteDoneAndTrashUndo_preservesTextStopsRemindersAndSyncsOffline() = runTest {
        val server = InMemorySyncServer()
        val storeA = DesktopSqliteStore(File(tempFolder.root, "note_done_a.db"))
        val storeB = DesktopSqliteStore(File(tempFolder.root, "note_done_b.db"))
        storeA.use { a ->
            storeB.use { b ->
                val engA = SyncEngine(a, server, deviceLabel = "Desktop-A")
                val engB = SyncEngine(b, server, deviceLabel = "Desktop-B")

                val originalMd = "- [ ] Buy milk\n- [ ] Call dentist\nRegular paragraph"
                val note = a.createNote("Errands", originalMd, userId = "u1")
                val now = System.currentTimeMillis()
                val rem = a.createReminder(note.id, "Errands reminder", now - 1_000L, userId = "u1")
                assertTrue(a.listDueUnfiredReminders(now).any { it.id == rem.id })

                // 1. Mark whole note Done offline: MUST NOT change text or checklist items, MUST suppress reminder
                val doneNote = a.toggleNoteDone(note.id)!!
                assertTrue(doneNote.isDone)
                assertEquals(originalMd, doneNote.contentMarkdown)
                assertFalse(a.listDueUnfiredReminders(now).any { it.id == rem.id })

                // Sync Done state to second device
                assertNull(engA.sync("u1").error)
                assertNull(engB.sync("u1").error)
                val pulledDone = b.getLocalNote(note.id)!!
                assertTrue(pulledDone.isDone)
                assertEquals(originalMd, pulledDone.contentMarkdown)
                assertFalse(b.listDueUnfiredReminders(now).any { it.id == rem.id })

                // 2. Unmark Done -> reminder eligible again
                val undone = a.toggleNoteDone(note.id)!!
                assertFalse(undone.isDone)
                assertTrue(a.listDueUnfiredReminders(now).any { it.id == rem.id })

                // 3. Move note to Trash (never permanent delete) -> reminder suppressed
                a.trashNote(note.id)
                val trashed = a.getLocalNote(note.id)!!
                assertTrue(trashed.isTrashed)
                assertFalse(trashed.isDeleted)
                assertFalse(a.listDueUnfiredReminders(now).any { it.id == rem.id })

                // Sync Trash state to second device
                assertNull(engA.sync("u1").error)
                assertNull(engB.sync("u1").error)
                assertTrue(b.getLocalNote(note.id)!!.isTrashed)
                assertFalse(b.getLocalNote(note.id)!!.isDeleted)

                // 4. Undo Trash -> restores note and future reminder eligibility, and syncs
                a.restoreNote(note.id)
                val restored = a.getLocalNote(note.id)!!
                assertFalse(restored.isTrashed)
                assertEquals(originalMd, restored.contentMarkdown)
                assertTrue(a.listDueUnfiredReminders(now).any { it.id == rem.id })

                assertNull(engA.sync("u1").error)
                assertNull(engB.sync("u1").error)
                assertFalse(b.getLocalNote(note.id)!!.isTrashed)
            }
        }
    }
}
