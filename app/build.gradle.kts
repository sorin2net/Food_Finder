import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.google.gms.google.services)
    id("kotlin-parcelize")
    id("com.google.firebase.crashlytics")
    id("kotlin-kapt")
}

// Semnarea release se citește din local.properties (fișier ignorat de git):
//   RELEASE_STORE_FILE=../keystores/key_shaorma_finder.jks
//   RELEASE_STORE_PASSWORD=...
//   RELEASE_KEY_ALIAS=...
//   RELEASE_KEY_PASSWORD=...
val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

android {
    namespace = "com.denis.shaormafinder"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.denis.shaormafinder"
        minSdk = 24
        targetSdk = 36
        versionCode = 7
        versionName = "1.4.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        val apiKey = localProps.getProperty("MAPS_API_KEY")
        if (apiKey.isNullOrBlank()) {
            throw org.gradle.api.GradleException("EROARE: MAPS_API_KEY nu a fost găsit în local.properties!")
        }

        manifestPlaceholders["MAPS_API_KEY"] = apiKey

        // AdMob: ID-urile reale vin din local.properties (ADMOB_APP_ID, ADMOB_REWARDED_ID, ADMOB_INTERSTITIAL_ID).
        // Fără ele se folosesc ID-urile de test ale Google (reclame de test, fără bani).
        manifestPlaceholders["ADMOB_APP_ID"] =
            localProps.getProperty("ADMOB_APP_ID")?.takeIf { it.isNotBlank() } ?: "ca-app-pub-3940256099942544~3347511713"
    }

    bundle {
        language { enableSplit = true }
        density { enableSplit = true }
        abi { enableSplit = true }
    }

    signingConfigs {
        create("release") {
            val storePath = localProps.getProperty("RELEASE_STORE_FILE")
            if (!storePath.isNullOrBlank()) {
                storeFile = rootProject.file(storePath)
                storePassword = localProps.getProperty("RELEASE_STORE_PASSWORD")
                keyAlias = localProps.getProperty("RELEASE_KEY_ALIAS")
                keyPassword = localProps.getProperty("RELEASE_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            if (!localProps.getProperty("RELEASE_STORE_FILE").isNullOrBlank()) {
                signingConfig = signingConfigs.getByName("release")
            }
            // R8: micșorează aplicația (era 54 MB la descărcare) și o face mai rapidă.
            isMinifyEnabled = true
            isShrinkResources = true
            // Fără ID real, butonul de reclamă nu apare în versiunea publicată.
            buildConfigField("String", "ADMOB_REWARDED_ID", "\"" + (localProps.getProperty("ADMOB_REWARDED_ID") ?: "") + "\"")
            buildConfigField("String", "ADMOB_INTERSTITIAL_ID", "\"" + (localProps.getProperty("ADMOB_INTERSTITIAL_ID") ?: "") + "\"")
            // Recenziile merg mereu pe baza reală în versiunea publicată.
            buildConfigField("boolean", "REVIEWS_EMULATOR", "false")

            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )

            ndk {
                debugSymbolLevel = "FULL"
            }
        }

        debug {
            isMinifyEnabled = false
            isShrinkResources = false
            // Mereu reclame de test în debug (Google interzice click-uri pe reclamele reale proprii).
            buildConfigField("String", "ADMOB_REWARDED_ID", "\"ca-app-pub-3940256099942544/5224354917\"")
            buildConfigField("String", "ADMOB_INTERSTITIAL_ID", "\"ca-app-pub-3940256099942544/1033173712\"")
            manifestPlaceholders["ADMOB_APP_ID"] = "ca-app-pub-3940256099942544~3347511713"
            // Doar pentru teste: ./gradlew assembleDebug -PreviewsEmulator=true citește recenziile din
            // emulatorul local Firebase (docs/firebase-rules/test), nu din baza reală.
            buildConfigField("boolean", "REVIEWS_EMULATOR", (project.findProperty("reviewsEmulator") == "true").toString())
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11)
            freeCompilerArgs.addAll(
                "-Xjvm-default=all",
                "-opt-in=kotlin.RequiresOptIn",
                "-opt-in=kotlinx.coroutines.ExperimentalCoroutinesApi"
            )
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += setOf(
                "META-INF/DEPENDENCIES",
                "META-INF/LICENSE",
                "META-INF/LICENSE.txt",
                "META-INF/license.txt",
                "META-INF/NOTICE",
                "META-INF/NOTICE.txt",
                "META-INF/notice.txt",
                "META-INF/ASL2.0",
                "META-INF/*.kotlin_module"
            )
        }
    }
    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }

}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)

    implementation(platform("com.google.firebase:firebase-bom:34.4.0"))
    implementation(libs.firebase.database)
    implementation("com.google.firebase:firebase-crashlytics")
    implementation("com.google.firebase:firebase-analytics")
    // Conturi: autentificare cu Google prin Credential Manager + Firebase Auth (gratuit pe Spark)
    implementation("com.google.firebase:firebase-auth")
    implementation("androidx.credentials:credentials:1.5.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.5.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)

    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("androidx.constraintlayout:constraintlayout-compose:1.1.1")
    implementation("com.google.maps.android:maps-compose:6.12.2")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.4")
    implementation("androidx.compose.runtime:runtime-livedata")
    implementation("androidx.compose.material:material")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("com.google.android.gms:play-services-location:21.3.0")
    // Play Console: fragment 1.1.0 (adus de bibliotecile Google) e raportat ca depășit
    implementation("androidx.fragment:fragment-ktx:1.8.9")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.10.2")
    implementation("com.google.android.play:app-update-ktx:2.1.0")
    implementation("com.google.android.play:review-ktx:2.0.2")
    // Reclame cu recompensă, doar la cererea utilizatorului (butonul "Ajută-mă gratuit" din Suport).
    implementation("com.google.android.gms:play-services-ads:24.4.0")
    // Fereastra de consimțământ GDPR cerută de Google pentru reclame în UE.
    implementation("com.google.android.ump:user-messaging-platform:3.2.0")

    val room_version = "2.7.2"
    implementation("androidx.room:room-runtime:$room_version")
    implementation("androidx.room:room-ktx:$room_version")
    kapt("androidx.room:room-compiler:$room_version")
    implementation("com.google.code.gson:gson:2.10.1")


}

tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile>().configureEach {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11)
    }
}