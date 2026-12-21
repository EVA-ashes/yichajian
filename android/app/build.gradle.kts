plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.yichajian.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.yichajian.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 7
        versionName = "0.5.0"

        // 只带手机用的两种架构，去掉 x86/x86_64 模拟器库（少 22MB）
        ndk {
            abiFilters.add("arm64-v8a")
            abiFilters.add("armeabi-v7a")
        }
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

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            // kuromoji-core 和 kuromoji-ipadic 各带一份
            excludes += "META-INF/CONTRIBUTORS.md"
            excludes += "META-INF/LICENSE.md"
        }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.foundation:foundation")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    // 离线日文 / 中文 OCR（bundled 模型随包，不联网）
    implementation("com.google.mlkit:text-recognition-japanese:16.0.1")
    implementation("com.google.mlkit:text-recognition-chinese:16.0.1")
    // 中文→日语 离线 ONNX 模型推理
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.29.0")
    // 日文分词（纯 Java，apache-2.0）
    implementation("com.atilika.kuromoji:kuromoji-core:0.9.0")
    implementation("com.atilika.kuromoji:kuromoji-ipadic:0.9.0")

    debugImplementation("androidx.compose.ui:ui-tooling")
}
