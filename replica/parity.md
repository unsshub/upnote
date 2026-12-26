## Parity: 89.0 / 100

features 89.0  (37 counted, must-haves 20 of 22 done)

Not shippable yet: 2 must-have features are not done.

## By area, weakest first
- platform                       0.0  (2 features)
- sync                          50.0  (3 features)
- search                        83.3  (3 features)
- organization                  90.9  (4 features)
- editor                        93.9  (14 features)
- notebooks                    100.0  (4 features)
- tags                         100.0  (2 features)
- navigation                   100.0  (2 features)
- appearance                   100.0  (3 features)

## Missing, in build order
- [must] sync: Account sign-in and offline-first cloud sync, partial  (AuthScreen (S01) + WorkManager SyncWorker + LocalStubSyncGateway ready; wire live Supabase client in /replica-backend)
- [must] sync: Sync status indicator and conflict copy handling, partial  (SyncStatusBadge + Unsynced filter live; server conflict-copy merge wired in /replica-backend)
- [should] organization: Multi-select note actions (pin move tag trash merge), partial  (Pin merge and trash batch actions live in S03 contextual bar; batch move/tag next)
- [should] sync: Local JSON/Markdown backup export and import, partial  (Markdown bundle export to clipboard live in S14; SAF file export/import next)
- [could] editor: Collapsible sections under headings, no  (Deferred to could-have polish)
- [could] editor: Tables in rich-text editor, no  (Deferred to could-have polish)
- [could] platform: Android home screen widget (quick note / recent notes), no  (Deferred to could-have polish)
- [could] platform: Share-to-app Android intent receiver, no  (Deferred to could-have polish)
- [could] search: Saved searches in sidebar, no  (Deferred to could-have polish)

## Left out on purpose (not scored)
- Google Play Billing and 50-note free tier paywall: Personal-use clone does not need IAP or note caps
- UpNote proprietary cloud servers and user accounts: Must use own backend; never touch original API
- Desktop (macOS Windows Linux) and iOS apps: Out of scope for Android-native build
- Browser Web Clipper extensions: Separate browser extension project
- Spaces (multi-workspace separation): Deferred outside core-loop slice
- Biometric / passcode app and notebook lock: Deferred outside core-loop slice
- File/image attachments PDF/HTML export templates and version history: Deferred outside core-loop slice
