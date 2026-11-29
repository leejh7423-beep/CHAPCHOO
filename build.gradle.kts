// Top-level build file
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.ksp) apply false

    // Firebase Google Services 플러그인
    id("com.google.gms.google-services") version "4.4.4" apply false
}