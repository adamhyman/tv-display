plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "tv.zman.display"
    compileSdk = 35

    defaultConfig {
        applicationId = "tv.zman.display"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"

        val sheetId = providers.gradleProperty("displaytv.sheetId").getOrElse("")
        buildConfigField("String", "SHEET_ID", "\"$sheetId\"")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    sourceSets {
        // The sample sheet tabs double as the app's demo data.
        getByName("main").assets.srcDir("../sheet-template")
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("com.kosherjava:zmanim:2.5.0")

    testImplementation("junit:junit:4.13.2")
}
