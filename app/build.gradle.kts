plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val iopoTurnUrl = providers.gradleProperty("IOPO_TURN_URL").orElse("").get()
val iopoTurnUsername = providers.gradleProperty("IOPO_TURN_USERNAME").orElse("").get()
val iopoTurnCredential = providers.gradleProperty("IOPO_TURN_CREDENTIAL").orElse("").get()
fun quoteBuildConfig(value: String): String =
    "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

android {
    namespace = "com.iopo.chat"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.iopo.chat"
        minSdk = 24
        targetSdk = 35
        versionCode = 2
        versionName = "1.1"

        // Supabase publishable key is designed for client apps; RLS protects the database.
        buildConfigField("String", "SUPABASE_URL", "\"https://dcbktdqopxxmsiwnnagx.supabase.co\"")
        buildConfigField("String", "SUPABASE_PUBLISHABLE_KEY", "\"sb_publishable__-dZ-kdJPhyEzTD-zbRpew_9X6Tx7JD\"")
        buildConfigField("String", "TURN_URL", quoteBuildConfig(iopoTurnUrl))
        buildConfigField("String", "TURN_USERNAME", quoteBuildConfig(iopoTurnUsername))
        buildConfigField("String", "TURN_CREDENTIAL", quoteBuildConfig(iopoTurnCredential))
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        buildConfig = true
    }
}

dependencies {
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("androidx.coordinatorlayout:coordinatorlayout:1.2.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("io.github.webrtc-sdk:android:150.7871.09")
    implementation("com.google.mlkit:language-id:17.0.6")
    implementation("com.google.mlkit:translate:17.0.3")
}
