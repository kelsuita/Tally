import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

val releaseSigningFile = rootProject.file("keystore.properties")
val releaseSigning = Properties().apply {
    if (releaseSigningFile.exists()) {
        releaseSigningFile.inputStream().use { load(it) }
    }
}

val aaSyncLocalProps = Properties().apply {
    val f = rootProject.file("aa_sync.local.properties")
    if (f.exists()) {
        f.inputStream().use { load(it) }
    }
}
val defaultAaSyncHost = (aaSyncLocalProps.getProperty("AA_SYNC_HOST") ?: "")
    .trim()
    .replace("\\", "\\\\")
    .replace("\"", "\\\"")

android {
    namespace = "com.example.budgetapp"
    compileSdk = 37
    compileSdkMinor = 2

    defaultConfig {
        applicationId = "com.kelsuita.tally"
        minSdk = 26
        targetSdk = 37
        versionCode = 119
        versionName = "3.9.8"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // ONNX Runtime 只保留真机常用 ABI，去掉 x86 可省约 15MB
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }

        buildConfigField("String", "DEFAULT_AA_SYNC_HOST", "\"$defaultAaSyncHost\"")

        // 导出 Room schema，用于核对迁移 SQL 是否与实体定义一致
        javaCompileOptions {
            annotationProcessorOptions {
                arguments += mapOf("room.schemaLocation" to "$projectDir/schemas")
            }
        }
    }

    // .onnx 不能被 aapt 压缩，否则 ORT 需要先解压，启动更慢且占双份空间
    androidResources {
        noCompress += listOf("onnx")
    }

    signingConfigs {
        if (releaseSigningFile.exists()) {
            create("release") {
                storeFile = rootProject.file(releaseSigning.getProperty("storeFile"))
                storePassword = releaseSigning.getProperty("storePassword")
                keyAlias = releaseSigning.getProperty("keyAlias")
                keyPassword = releaseSigning.getProperty("keyPassword")
                enableV1Signing = false
                enableV2Signing = true
                enableV3Signing = true
                enableV4Signing = true
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (releaseSigningFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    buildFeatures {
        viewBinding = false
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    // Shizuku 核心依赖
    val shizukuVersion = "13.1.5"
    implementation("dev.rikka.shizuku:api:$shizukuVersion")
    implementation("dev.rikka.shizuku:provider:$shizukuVersion")

    // WorkManager (用于定期静默保活自愈检测与周期记账)
    implementation("androidx.work:work-runtime:2.10.0")

    // 系统悬浮窗 / PhotoActionActivity / BiometricPrompt (FragmentActivity) 仍需要的 AndroidX 基础库
    implementation(libs.appcompat)
    implementation(libs.material)
    implementation(libs.constraintlayout)
    implementation("androidx.cardview:cardview:1.0.0")
    implementation("androidx.recyclerview:recyclerview:1.4.0")
    implementation("com.google.android.flexbox:flexbox:3.0.0")

    testImplementation(libs.junit)
    androidTestImplementation(libs.ext.junit)
    androidTestImplementation(libs.espresso.core)

    // Room Database (数据库)
    val roomVersion = "2.6.1"
    implementation("androidx.room:room-runtime:$roomVersion")
    annotationProcessor("androidx.room:room-compiler:$roomVersion")

    // ViewModel & LiveData
    implementation("androidx.lifecycle:lifecycle-viewmodel:2.9.0")
    implementation("androidx.lifecycle:lifecycle-livedata:2.9.0")

    // 工具与业务依赖
    implementation("com.google.code.gson:gson:2.10.1")
    implementation("androidx.documentfile:documentfile:1.0.1")
    implementation("org.apache.poi:poi-ooxml:5.2.3")
    implementation("net.lingala.zip4j:zip4j:2.11.5")
    implementation("androidx.biometric:biometric:1.1.0")
    implementation("cn.6tail:lunar:1.3.15")
    implementation("com.google.mlkit:text-recognition-chinese:16.0.0")
    implementation("com.caverock:androidsvg-aar:1.4")

    // 本地文本向量推理（无障碍智能分类）
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.19.2")

    // LSPosed / Xposed Hook API（仅编译期依赖，零体积开销）
    compileOnly("de.robv.android.xposed:api:82")
    implementation("org.lsposed.hiddenapibypass:hiddenapibypass:6.2")

    // AA 多人同步（HTTP / WebSocket 与二维码生成/相册解码）
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.google.zxing:core:3.5.3")

    // Kotlin Serialization
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")

    // Jetpack Compose & Miuix 0.9.5-rc06 (对齐星愿外观体系)
    implementation(libs.activity.compose)
    implementation("androidx.navigationevent:navigationevent:1.2.0")
    implementation("androidx.compose.foundation:foundation:1.13.1")
    implementation("androidx.compose.ui:ui:1.13.1")
    implementation("androidx.compose.ui:ui-tooling-preview:1.13.1")
    implementation("top.yukonga.miuix.kmp:miuix-ui:0.9.5-rc06")
    implementation("top.yukonga.miuix.kmp:miuix-preference:0.9.5-rc06")
    implementation("top.yukonga.miuix.kmp:miuix-nav:0.9.5-rc06")
    implementation("top.yukonga.miuix.kmp:miuix-blur:0.9.5-rc06")
    implementation("top.yukonga.miuix.kmp:miuix-icons-symbol:0.9.5-rc06")
    implementation("top.yukonga.miuix.kmp:miuix-glass:0.9.5-rc06")
    implementation("io.github.kyant0:backdrop:2.0.2")
    implementation("io.github.kyant0:shapes:1.2.1")
}
