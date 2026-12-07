Initial preview 0.1.0. Java Android UI, jsoup source parser, foreground dataSync service, API key session only, HTTPS file streaming with PDF validation and MediaStore Downloads publication. Temporary signing requested by owner. Synthetic parser tests only. Live source currently inaccessible to inspection; authorized API key not provided and API third-party access unverified. Outstanding: actual device and provider tests, persistent queue, edition date handling, deduplication, retry policy, diagnostic UI, permanent signing. No claim of complete implementation.

CI run 47751118189 failed in SDK setup because the retired tools package was requested; replaced setup action with explicit SDK manager installation. Also adjusted pre-API-33 Java compatibility and notification permission checks.

CI run 47751224246 compiled, assembled debug APK and passed unit tests, then failed lint on numeric layout orientation constants. Replaced with named constants and added lint report output on failure.
