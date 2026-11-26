plugins {
    id("com.android.application")
    id("com.google.gms.google-services")
    id("com.google.firebase.crashlytics")
}

android {
    namespace = "com.photo.gps.timenow"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.photo.gps.timenow"
        minSdk = 26
        targetSdk = 36
        versionCode = 10
        versionName = "3.0.7"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }

        ndk {
            abiFilters += listOf("arm64-v8a")
        }

        externalNativeBuild {
            cmake {
                cppFlags += listOf("-std=c++17", "-fvisibility=hidden", "-ffunction-sections", "-fdata-sections")
                arguments += listOf(
                    "-DANDROID_STL=c++_shared",
                    "-DANDROID_SUPPORT_FLEXIBLE_PAGE_SIZES=ON",
                    "-DCMAKE_SHARED_LINKER_FLAGS=-Wl,-z,max-page-size=16384"
                )
            }
        }

        buildConfigField("String", "ADMOB_APP_ID", "\"ca-app-pub-4108090245719282~4971723590\"")
        buildConfigField("String", "ADMOB_BANNER_ID", "\"ca-app-pub-4108090245719282/7130983073\"")
        buildConfigField("String", "ADMOB_INTERSTITIAL_ID", "\"ca-app-pub-4108090245719282/3467070230\"")
        buildConfigField("String", "ADMOB_APP_OPEN_ID", "\"ca-app-pub-4108090245719282/8527825223\"")
        buildConfigField("String", "ADMOB_REWARDED_ID", "\"ca-app-pub-4108090245719282/3972456366\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            isMinifyEnabled = false
            applicationIdSuffix = ""
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }

    buildFeatures {
        buildConfig = true
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
        jniLibs {
            useLegacyPackaging = false
        }
    }
}

dependencies {
    implementation("androidx.core:core:1.13.1")

    // Google Play Billing Library (Latest Stable 9.1.0)
    implementation("com.android.billingclient:billing:9.1.0")

    // Google Mobile Ads SDK, Location, Firebase Analytics & Crashlytics
    implementation("com.google.android.gms:play-services-ads:23.6.0")
    implementation("com.google.android.gms:play-services-location:21.3.0")
    implementation("com.google.firebase:firebase-analytics:22.0.2")
    implementation("com.google.firebase:firebase-crashlytics:19.0.3")
    implementation("com.google.firebase:firebase-common:21.0.0")

    // Meta / Facebook Core SDK 18.0.3
    implementation("com.facebook.android:facebook-core:18.0.3")
    implementation("com.android.installreferrer:installreferrer:2.2")
}
