# S'hail mobile: platform map

The S'hail app for Android and iOS (charter "Transport Dubai", product SHAIL). It is a **Kotlin Multiplatform**
app with a **Compose Multiplatform** UI. Every mobile change request extends this one app: add screens to
`composeApp`, state to the view models in `shared`, calls to `BffClient`, and update this file.

## App identity

| | Value |
|---|---|
| Android application id | `ae.gov.rta.shail` (module `androidApp`, launcher activity `ae.gov.rta.shail.android.MainActivity`) |
| iOS bundle id | `ae.gov.rta.shail` (`iosApp/Configuration/Config.xcconfig`, `BUNDLE_ID`) |
| Xcode project / scheme | `iosApp/iosApp.xcodeproj`, shared scheme `iosApp` (target `iosApp`, product `iosApp.app`) |
| iOS framework | `ComposeApp` (static), built by the Xcode Run Script phase with `./gradlew :composeApp:embedAndSignAppleFrameworkForXcode` |
| App version | `0.1.0` (`shail.app.version` in `gradle.properties`; Xcode `APP_VERSION`) |
| OIDC redirect URI | `ae.gov.rta.shail:/oauth2redirect` (already registered on `app-mobile` in `backend/keycloak/realm.json`) |
| iOS icon | Loose PNGs in `iosApp/iosApp/AppIcon` (`CFBundleIcons`), placeholder mark. No asset catalog on purpose: this machine has the iOS 26.5 SDK but only the iOS 18.3 simulator runtime, and `actool` refuses to compile catalogs without a matching runtime. |
| Minimum OS | Android 8.0 (API 26), target/compile API 36; iOS 15 |

## Modules

| Module | Kind | Content |
|---|---|---|
| `shared` | KMP library (Android, iosX64, iosArm64, iosSimulatorArm64). No UI. | `config` (AppConfig, generated `ShailBuildConfig`), `model` (Health, Problem), `network` (BffClient, Ktor HttpClient factory, MockBff fixtures), `auth` (OIDC + PKCE, session), `settings` (language/theme persistence), `platform` (secure random, network monitor, preferences), `presentation` (AppViewModel, HomeViewModel), `di` (AppContainer). Unit tests in `commonTest`. |
| `composeApp` | KMP library with Compose Multiplatform | `ui/theme` (design tokens), `ui/i18n` (en/ar strings), `ui/components` (design-system components), `ui/screens` (one file per screen group), `ui/App.kt` (`ShailApp` shell). iosMain: `MainViewController`, `IosAuthBrowser`. Fonts in `composeResources/font`. |
| `androidApp` | Android application | `ShailApplication` (holds the AppContainer), `MainActivity` (launcher + OIDC redirect), `AndroidAuthBrowser` (Custom Tabs), debug-only network security config. |
| `iosApp/` | Xcode project (not Gradle) | SwiftUI `iOSApp` hosting `MainViewControllerKt.MainViewController()`. |

Libraries: Kotlin 2.3.21, Compose Multiplatform 1.9.3 (Material 3), Ktor 3.3.3 (OkHttp on Android, Darwin on iOS,
MockEngine for the mock BFF), kotlinx.coroutines 1.10.2, kotlinx.serialization 1.9.0, Okio 3.17 (SHA-256/base64url for PKCE),
AndroidX Activity Compose and Browser (Custom Tabs). Gradle 8.14.8 wrapper, AGP 8.13.2, JDK 17+ (21 used).

Architecture: plain view models in `shared` expose `StateFlow` UI state and take a `CoroutineScope`, so they
are unit-tested on virtual time. One `AppContainer` per process (Android `Application`, iOS top-level lazy)
wires config, HTTP clients, auth and view models, so state survives configuration changes. Compose screens
are stateless functions of that state plus action callbacks.

## Build, test and launch

```sh
./gradlew :shared:allTests :androidApp:assembleDebug           # unit tests (Android + iOS simulator) and the debug APK
xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -sdk iphonesimulator \
  -configuration Debug -derivedDataPath build/ios build         # iOS simulator app
```

Android emulator (debug build):

```sh
adb reverse tcp:8080 tcp:8080      # BFF (backend docker-compose BFF_PORT, default 8080)
adb reverse tcp:8180 tcp:8180      # Keycloak (APP_OIDC_ISSUER host)
./gradlew :androidApp:installDebug
adb shell am start -n ae.gov.rta.shail/ae.gov.rta.shail.android.MainActivity
```

iOS simulator (the simulator shares the Mac's `localhost`):

```sh
xcrun simctl boot "iPhone 16 Pro" || true
xcrun simctl install booted build/ios/Build/Products/Debug-iphonesimulator/iosApp.app
xcrun simctl launch booted ae.gov.rta.shail
```

Cleartext HTTP: Android allows it to `localhost`/`127.0.0.1` **in debug builds only**
(`androidApp/src/debug/res/xml/network_security_config.xml`); iOS allows local networking only
(`NSAllowsLocalNetworking` in `Info.plist`). `10.0.2.2` is never hard-coded: use `adb reverse`.

## Configuration (build configuration, not code)

The values below live in `gradle.properties`. Each can be overridden with `-P<name>=<value>` or with the
environment variable in the second column (the environment wins). `:shared:generateShailConfig` bakes them into
`ShailBuildConfig`, which `AppConfig.fromBuild()` reads. The iOS build reads the same values because its Run Script
phase runs Gradle, so export the variables before `xcodebuild`.

| Property | Environment | Default | Meaning |
|---|---|---|---|
| `shail.bff.baseUrl` | `SHAIL_BFF_BASE_URL` | `http://localhost:8080` | BFF base URL (the local platform's gateway) |
| `shail.bff.mock` | `SHAIL_MOCK_BFF` | `false` | `true` uses the in-app mock BFF and mock sign-in (no backend, no Keycloak) |
| `shail.bff.mockScenario` | `SHAIL_MOCK_SCENARIO` | `up` | Mock health: `up`, `degraded`, `down`, `rate-limited`, `error`, `offline` |
| `shail.oidc.issuer` | `APP_OIDC_ISSUER` | `http://localhost:8180/realms/app` | Keycloak issuer of the application realm |
| `shail.oidc.realm` | `APP_KC_REALM` | `app` | Realm name (informational; the issuer carries it) |
| `shail.oidc.clientId` | `SHAIL_OIDC_CLIENT_ID` | `app-mobile` | Public client (no secret, ever) |
| `shail.oidc.redirectUri` | `SHAIL_OIDC_REDIRECT_URI` | `ae.gov.rta.shail:/oauth2redirect` | Redirect URI; its scheme also feeds the Android intent filter |

Examples:

```sh
./gradlew :androidApp:assembleDebug -Pshail.bff.baseUrl=http://localhost:18080 -Pshail.oidc.issuer=http://localhost:8180/realms/shail-sit
SHAIL_MOCK_BFF=true SHAIL_MOCK_SCENARIO=degraded ./gradlew :androidApp:installDebug
SHAIL_BFF_BASE_URL=http://localhost:18080 xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -sdk iphonesimulator -configuration Debug -derivedDataPath build/ios build
```

## BFF endpoints used

Contract: `backend/contracts/openapi-bff.yaml` 1.0.0 (copy in the demand context). Client: `shared/.../network/BffClient.kt`.

| Method and path | Auth | Used by | Handling |
|---|---|---|---|
| `GET /api/v1/health` | anonymous (bearer sent when signed in) | `HomeViewModel` at launch, on Retry, and on reconnect from the offline card (never polled) | 200 UP → Home; 200 DEGRADED → Home + "Some services are slow" notice; 503 DOWN (Health body), 429, other 4xx/5xx (Problem) → Service unavailable with `Problem.code` (fallback `SHAIL-SYS-<status>`), reference `Problem.correlationId` (fallback `X-Correlation-ID` header), Retry disabled until `Retry-After` passes; network error or 10 s timeout → offline card |

Every request sends `X-Correlation-ID` (new UUID), `Accept-Language` (`en`/`ar`, the app language),
`X-App-Version`, `X-App-Platform` (`android`/`ios`) and, when signed in, `Authorization: Bearer <access token>`.
The mock BFF (`MockBff`) serves the contract's examples (`up`, `degraded`, `maintenance`, `rateLimited`) and the 404 problem.

## Sign-in

OpenID Connect authorization code flow with PKCE (S256) against the platform Keycloak, application realm
(`$APP_KC_REALM`), public client `app-mobile` (`OidcAuthService`): discovery from
`<issuer>/.well-known/openid-configuration`, browser step on Android with a Custom Tab (redirect delivered to
`MainActivity`, `singleTask`) and on iOS with `ASWebAuthenticationSession`, `state` check, code exchange with the
`code_verifier`, names and initials read from the ID token for display. Tokens stay in memory for the session
(never on disk); "Sign out" drops them and ends the Keycloak session. UAE PASS will be brokered by the realm in its
own change request, so the "Sign in with UAE PASS" buttons already go through Keycloak. With `shail.bff.mock=true`,
`MockAuthService` returns the UX stub customer ("Ahmed", "AM") without a browser.

## Screens and navigation

Bottom navigation (`ShailBottomNav`, state `AppViewModel.tab`): **Home · Journeys · Services · Account**. The top bar
(`ShailTopBar`) is on every screen: logo placeholder, "S'hail", language switch (العربية / English), theme switch
(moon/sun), profile/avatar (→ Account).

| UX screen | Composable | State |
|---|---|---|
| 05 Home – loading | `LoadingContent` | `HomeUiState.Loading` (skeleton after 300 ms) |
| 01 / 02 / 04 Home – signed out (light / dark / Arabic RTL) | `SignedOutHome` in `HomeScreen.kt` | `Ready`, no session |
| 03 Home – signed in (+ degraded notice) | `SignedInHome` | `Ready`, session; notice when DEGRADED until dismissed (session) |
| 06 Service unavailable (error card) | `UnavailableContent` | `HomeUiState.Unavailable` |
| 06 Service unavailable (offline card) | `OfflineContent` | `HomeUiState.Offline` |
| 07 Account – signed out (empty state) + settings | `AccountScreen` | session null; signed-in variant shows name and Sign out |
| Journeys tab | `JourneysScreen` | "Coming soon" placeholder (UX open question 5) |
| Services tab | `ServicesScreen` | service catalogue, all "Coming soon" |
| 08 Component library | `ui/components/*` | reference sheet, not a runtime screen |

"Explore services" opens the Services tab; after sign-in the app returns to Home.

## Theme tokens (`composeApp/.../ui/theme`)

From `charter.content.design` and the UX design tokens (DESIGN.md §2). `ShailTheme(dark, arabic)` provides
`ShailTheme.colors` and `ShailTheme.type` and maps them onto Material 3.

| Role | Light | Dark |
|---|---|---|
| primary (RTA red fill, active indicator) / pressed | `#E4002B` / `#B60020` | `#E4002B` / `#B60020` |
| primaryText (red text, active tab) | `#C8102E` | `#FF6B7A` |
| topBar (Secondary) | `#1D1D1B` | `#0B0C0E` |
| accent (links, selection, focus ring; AA substitution of `#00A3E0`) | `#0072AD` | `#4CC3F0` |
| accentDecorative | `#00A3E0` | `#00A3E0` |
| background / surface / surfaceTonal | `#F5F6F8` / `#FFFFFF` / `#ECEEF1` | `#121417` / `#1D2024` / `#2C3036` |
| text / textMuted | `#1D1D1B` / `#5F6368` | `#ECEDEF` / `#A9AEB6` |
| divider (decorative) / controlBorder (3:1) | `#D9DCE1` / `#7D838C` | `#2C3036` / `#6B717A` |
| success text / fill | `#007A38` / `#00843D` | `#4CC27A` |
| warning text / fill | `#A35400` / `#B35C00` | `#F0A04B` |
| error / errorHalo | `#C8102E` / `#FCE8EA` | `#FF7A85` / `#3A2226` |
| info | `#0060A9` | `#6CB4F0` |
| skeleton | `#E7E8EA` | `#2C3036` |

- Type: brand family = **Dubai Font** per charter; until its licence and files are supplied, **IBM Plex Sans Arabic**
  (OFL, Latin + Arabic, the mock-ups' stand-in) is bundled. Swap in `brandFontFamily()` only. Scale (base 16):
  headline 24/32, title 18/26, title-md 16/24, body 16/24, label 14/20, caption 12/16; Arabic line height ×1.6;
  tabular figures (`tnum`) for versions, codes and countdowns (`TextStyle.tabular()`).
- Shape: 12 dp cards, sheets and buttons; 8 dp inputs; full pills (`ShailShapes`).
- Density (comfortable): 16 dp margins, 56 dp rows, 48 dp buttons, 48 dp minimum touch targets (`ShailDimens`).
- Colour mode: Light, Dark, System (Account ▸ Appearance; top-bar toggle pins Light/Dark). Persisted as `theme`.

Components: `PrimaryButton`, `TonalButton`, `LinkButton`, `ShailIconButton`, `ShailTopBar`, `ShailBottomNav`,
`ShailCard`, `ShailBanner` (info/warning/error/success, optional dismiss), `Pill`, `SkeletonBlock`,
`ServiceTile`/`ServiceGrid`/`ServiceGridSkeleton`, `SettingsRow`, `SegmentedControl`, `SectionHeading`.

## Language, RTL and accessibility

- English and Arabic copy in `ui/i18n/Strings.kt`; switching sets `LocalLayoutDirection`, so the whole UI mirrors in
  place without a restart. Directional icons use `Icons.AutoMirrored`. Persisted as `locale`; first run follows an
  Arabic device language, otherwise English. Numerals stay Western (UX open question 6).
- Every control has an EN/AR accessibility label; tabs expose selected state; "Coming soon" tiles read
  "Metro, coming soon" and are disabled; headings are marked; loading, degraded and error states use polite live
  regions; touch targets are at least 48 dp; selection never relies on colour alone (pill, check icon, labels);
  the grid falls back to one column at large font scales; skeletons are static (no motion).

## Tests

`shared/src/commonTest` (run on Android unit tests and the iOS simulator by `:shared:allTests`):
`HomeViewModelTest`, `AppViewModelTest`, `BffClientTest` (MockEngine against the contract examples and headers),
`OidcAuthServiceTest` (authorization URL, PKCE code exchange, state check), `PkceTest` (RFC 7636 vectors),
`SettingsRepositoryTest`.

## Change log

| Change request | Date | Summary |
|---|---|---|
| SHAIL-0007 | 2026-12-04 | First mobile change request: KMP scaffold (`shared`, `composeApp`, `androidApp`, `iosApp`); design tokens and components from the charter and UX; app shell with bottom navigation, top bar, language (RTL) and theme switches; Home loading / signed out / signed in / degraded / service unavailable / offline, Account (signed out, settings), Journeys and Services placeholders; `GET /api/v1/health` via Ktor with a MockEngine mock BFF; OIDC authorization code + PKCE sign-in with Keycloak client `app-mobile`; view-model unit tests. |
