plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.playtomind.tsswitcher"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.playtomind.tsswitcher"
        minSdk = 26 // Android 8.0 (согласно ТЗ)
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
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
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }

    kotlinOptions {
        jvmTarget = "1.8"
    }

    buildFeatures {
        compose = true
    }

    composeOptions {
        // Версия компилятора подбирается под версию Kotlin. 1.5.1 подходит для Kotlin 1.9.x
        kotlinCompilerExtensionVersion = "1.5.10"
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    // Ядро и AppCompat
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")

    // Jetpack Compose - BOM (Справочник версий)
    implementation(platform("androidx.compose:compose-bom:2024.02.00"))

    // САМИ БИБЛИОТЕКИ COMPOSE (Добавьте эти строки!)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3") // Это решит ошибку material3
    implementation("androidx.compose.foundation:foundation") // Это решит ошибку foundation

    // Интеграция с Activity
    implementation("androidx.activity:activity-compose:1.9.0")

    // Корутины
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")

    // Тестирование
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.1.5")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.5.1")

    // Jetpack Glance (Библиотека для виджетов)
    implementation("androidx.glance:glance-appwidget:1.1.0")

    // DataStore (Хранилище состояний, которое требует Glance)
    implementation("androidx.datastore:datastore-preferences:1.1.1")
}

