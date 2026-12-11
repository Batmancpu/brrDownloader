# brrDownloader

Android 10+ technical preview. One-time publication preferences and a user-granted directory tree restricted to Internal storage / Download / Newspaper. Files in 0.7.0 onward are named DD_MM_YYYY_PUBLICATION_SOURCE.pdf. The app uses a generic source adapter and optional encrypted private profile; no plaintext private source template or activation key is present in the current source tree. The private profile decrypts locally, then is sealed using Android Keystore. The passphrase is not persisted or sent over the network.

The private profile permits discovery only. No API credentials, ad-gate bypass, CAPTCHA solving, paywall circumvention or automated traffic to restricted file-hosting pages. Only use authorized PDF sources. The Pioneer is not enabled for unattended retrieval; full-paper live retrieval has not been established. No substitute news articles or generated papers are treated as a newspaper.

Manual clipboard fallback, scheduled WorkManager checks, background user-initiated transfers, bounded retry, exact date/publication/source filenames, PDF signature and page-count validation, and local redacted diagnostics. Scheduled execution is approximate and subject to Android restrictions. No automatic byte-range resume, live physical-device acceptance test, alternate source qualification or guarantee of full-edition contents yet. The default schedule is 7 AM–noon India time, disabled until enabled in settings.

Temporary signing; uninstall the older preview if the certificate differs. Existing files in Downloads are not deleted by the app. Folder access must be regranted after reinstall.

Build JDK 17, Gradle 8.9, SDK 35: gradle :app:testDebugUnitTest :app:lintDebug :app:assembleDebug.

0.4.0 improves local activation with independent cipher instances, authenticated readback, clipboard entry and synthetic crypto tests. Activation enables discovery only. Device-level acceptance remains pending.

0.5.0: For a blocked provider, use Continue in browser and complete the normal download yourself. Save or move the resulting authorized PDF to Download/Newspaper, then optionally use Import PDF from Newspaper folder to verify and create a standardized named copy. No further storage permission is requested; the original remains unchanged. Browser and source-link metadata are sealed locally, not included in diagnostics. Automatic download is for supported public PDFs only.

0.6.0 adds automatic publisher downloads for **Journey Line (JL)** and **Early Times (EAT)**. Enable them in Preferred newspapers, grant Download/Newspaper, and press Download today's newspapers or enable scheduled checks. They do not require private activation. Dated public edition links and actual complete archived PDFs were inspected; Journey Line December 8, 2026 and December 7, 2026 both have 12 pages. Early Times December 7 and November 30 have 12 pages; today's edition was not verified. Android transfer testing remains pending. The Hindu is not silently replaced by another newspaper.


The 0.7.0 home screen opens existing PDFs, can fetch a past dated edition from supported sources, and reports readable per-paper status. New filenames use DD_MM_YYYY_PUBLICATION_SOURCE.pdf; existing compact-date filenames still count as saved. Notification opt-in is in Settings. No automatic Hindu or Indian Express source is claimed.


The 0.8.0 dashboard adds a large daily action, a clearer source state and Android Share for an already-authorized PDF. The publisher’s Hindu ePaper reader is not automated. CI runs a real Android emulator before releasing.
