plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    // KSP генерирует код Room во время сборки.
    alias(libs.plugins.ksp)
    // Safe Args генерирует типобезопасные классы аргументов для навигации.
    alias(libs.plugins.navigation.safeargs)
}

android {
    namespace = "com.bossgym.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.bossgym.app"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Room выгружает схему базы в JSON — так изменения структуры таблиц
    // видно в истории git.
    ksp {
        arg("room.schemaLocation", "$projectDir/schemas")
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
            applicationIdSuffix = ".debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        // Позволяет пользоваться java.time (LocalDate) начиная с Android 7.0.
        isCoreLibraryDesugaringEnabled = true
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        // ViewBinding вместо findViewById: опечатка в идентификаторе
        // не доживает до запуска приложения.
        viewBinding = true
        buildConfig = true
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    // --- Базовые библиотеки Android ---
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.google.material)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.recyclerview)
    implementation(libs.androidx.fragment.ktx)

    // --- Архитектура MVVM ---
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)

    // --- Навигация между экранами ---
    implementation(libs.androidx.navigation.fragment.ktx)
    implementation(libs.androidx.navigation.ui.ktx)

    // --- База данных ---
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // --- Настройки пользователя (неделя 10) ---
    implementation(libs.androidx.datastore.preferences)

    // --- Графики экрана «Прогресс» (неделя 8) ---
    implementation(libs.mpandroidchart)

    // --- Асинхронность ---
    implementation(libs.kotlinx.coroutines.android)

    // --- Поддержка java.time на старых версиях Android ---
    coreLibraryDesugaring(libs.android.desugar.jdk.libs)

    // --- Тесты ---
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.androidx.arch.core.testing)
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.room.testing)
    androidTestImplementation(libs.kotlinx.coroutines.test)
}
