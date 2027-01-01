plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.nvgps.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.nvgps.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 18
        versionName = "0.9.2"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.06.01"))
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.activity:activity-compose:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.10.0")
    implementation("androidx.webkit:webkit:1.18.0")
    implementation("com.github.abrensch.brouter:brouter-core:v1.7.11")
    implementation("com.github.abrensch.brouter:brouter-mapaccess:v1.7.11")
    implementation("com.github.abrensch.brouter:brouter-expressions:v1.7.11")
    implementation("com.github.abrensch.brouter:brouter-util:v1.7.11")
    implementation("com.github.abrensch.brouter:brouter-codec:v1.7.11")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
