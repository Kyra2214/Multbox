plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.kyra2214.multbox"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.kyra2214.multbox"
        minSdk = 28
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

// Optional engine experiment (docs/ENGINE_TEST.md): -Pmultbox.geckoview=true adds GeckoView.
val geckoViewEnabled = providers.gradleProperty("multbox.geckoview").orNull == "true"
val geckoViewArtifact = providers.gradleProperty("multbox.geckoview.artifact").orElse("geckoview-arm64-v8a").get()
val geckoViewVersion = providers.gradleProperty("multbox.geckoview.version").orElse("152.+").get()

dependencies {
    if (geckoViewEnabled) {
        implementation("org.mozilla.geckoview:$geckoViewArtifact:$geckoViewVersion")
    }
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.webkit)
    implementation(libs.androidx.room.runtime)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.lifecycle.runtime.compose)
    ksp(libs.androidx.room.compiler)

    debugImplementation(libs.androidx.compose.ui.tooling)
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}
