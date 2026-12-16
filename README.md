# PS1 AI Engineer — Native Android

Kotlin / Jetpack Compose app on `native-android`. The React/Capacitor implementation on `main` is unchanged.

## v0.31.0

- Valve register with 144 baseline records, merge by ID, and explicit local/historical state labels.
- Searchable diagram with page navigation, highlights and higher-resolution detail after zoom.
- Bundled public eight-page web guide, local PDF replacement, separate last pages, bilingual search and user-initiated save/share.
- Native tables with display aliases and capacity shortcuts. Existing calculations and stored reading IDs are unchanged; see the [web comparison](qa/tables/README.ar.md).
- Size-optimized ARM builds, signature and asset validation, and an Android UI smoke test.

Reference materials and calculations are not field verification or operational certification. The app does not control equipment. Do not commit private station documents or signing material.

## Build

JDK 17, Gradle 8.9 and SDK 35.

- Unit tests and Debug: `gradle :app:testDebugUnitTest :app:assembleDebug`.
- Optimized test artifacts: `gradle -PphoneSplits=true :app:assembleQa`.
- Production: configure the existing authorized signing identity in GitHub Actions secrets (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`). A local build uses `KEYSTORE_PATH` instead of base64, then `gradle -PphoneSplits=true :app:assembleRelease`. A QA build is not production signing.
- Production uses ARM64 and ARMv7. CI also builds x86_64 QA to exercise the same optimized code on the emulator.

See the [Arabic verification guide](qa/release/README.ar.md). Never uninstall an existing copy to get around a mismatched certificate.
