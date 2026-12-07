# brrDownloader

Experimental Android PDF downloader. Accept a daily ePaperWala page or an authorized direct HTTPS PDF URL. Uses a user-started foreground transfer service with notification progress and cancellation, validates PDFs and saves to Download/Newspapers.

DevUploads' documented direct-link API requires an authorized account API key. Enter it for the current session; it is not saved. Third-party file access and live ePaperWala parsing are unverified. If the provider requires interaction, use its normal access page. No ad bypass, CAPTCHA solving or automated ad traffic.

This first build is a technical preview, not a complete production implementation. No persistent queue/restart recovery, deduplication across sessions or live device acceptance testing yet. The initial release uses a temporary debug certificate; future signing changes require uninstalling the preview. Only download files you are authorized to access.

Build: JDK 17, Gradle 8.9, Android SDK 35. Run gradle :app:testDebugUnitTest :app:lintDebug :app:assembleDebug.
