# brrDownloader

Android 10+ technical preview. Paste or share an ePaperWala daily page, select publications, confirm edition date and start an authorized download. Direct HTTPS PDF URLs are also supported. Background foreground-service transfers, persistent private queue/history, bounded retries, duplicate IDs, PDF verification, and scoped storage in Download/Newspapers. Resume/retry saved tasks in the app. Android may restart the service after process death; API keys are never persisted, so provider tasks need a new key after process death. Force stop and device restrictions cannot be overridden.

The DevUploads documented direct-link API requires an authorized API key. No key or authorized live fixture has been supplied; third-party file access and actual source-page parsing remain unverified. Browser fallback is available for ordinary interaction. No ad bypass, CAPTCHA solving or automated ad traffic. Only download authorized files.

The temporary debug signing certificate may change across hosted runners. Uninstall 0.1.0 if Android rejects the update; PDFs in public Downloads remain. This is not yet a verified production application. Resume restarts a transfer from byte zero, not HTTP Range; no automatic reboot scheduling or device-level acceptance tests yet.

Build: JDK 17, Gradle 8.9, SDK 35. gradle :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
