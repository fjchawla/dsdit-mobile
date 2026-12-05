import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.compose.compiler)
}

// The OIDC redirect scheme comes from the same build configuration as the shared module (shail.oidc.redirectUri).
val redirectUri: String = providers.environmentVariable("SHAIL_OIDC_REDIRECT_URI").orNull?.takeIf { it.isNotBlank() }
    ?: providers.gradleProperty("shail.oidc.redirectUri").get()

android {
    namespace = "ae.gov.rta.shail.android"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "ae.gov.rta.shail"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 1
        versionName = providers.gradleProperty("shail.app.version").orNull ?: "0.1.0"
        manifestPlaceholders["oidcRedirectScheme"] = redirectUri.substringBefore(':')
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }
    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

dependencies {
    implementation(projects.composeApp)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.browser)
}
