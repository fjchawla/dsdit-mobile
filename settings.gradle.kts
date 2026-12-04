rootProject.name = "shail-mobile"

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}

// shared     : KMP networking (Ktor), models, auth (OIDC + PKCE), preferences and view models. No UI.
// composeApp : Compose Multiplatform UI (theme, components, screens). Produces the iOS framework "ComposeApp".
// androidApp : Android application (launcher activity, OIDC redirect, network security config).
// iosApp/    : Xcode project (not a Gradle module) that embeds the ComposeApp framework.
include(":shared")
include(":composeApp")
include(":androidApp")
