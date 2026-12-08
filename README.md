# dsdit-mobile

Part of the platform delivered through DSD-IT. Each change request is merged here after QC.

The S'hail app for Android and iOS: Kotlin Multiplatform with a Compose Multiplatform UI.
See [PLATFORM.md](PLATFORM.md) for modules, configuration, screens, theme tokens, BFF endpoints and the change log.

```sh
./gradlew :shared:allTests :androidApp:assembleDebug
xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -sdk iphonesimulator -configuration Debug -derivedDataPath build/ios build
```

Run without the backend: `SHAIL_MOCK_BFF=true ./gradlew :androidApp:installDebug` (or set `shail.bff.mock=true` in `gradle.properties`).
Mock account for the language sync (SHAIL-0010): `SHAIL_MOCK_PROFILE=saved-en` (or `none`, `token`, `saved-ar`, `fallback`, `save-error`).
