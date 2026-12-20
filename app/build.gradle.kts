plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.easywatch.tv"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.easywatch.tv"
        minSdk = 21
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }

    // 签名:仓库里有 keystore 就用它签名 release;没有则用自动生成的 debug 密钥,
    // 这样无论本地还是 GitHub Actions 都能直接出可安装的 APK
    signingConfigs {
        create("release") {
            storeFile = file("../keystore/easywatch.keystore")
            storePassword = "easywatch123"
            keyAlias = "easywatch"
            keyPassword = "easywatch123"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = if (file("../keystore/easywatch.keystore").exists())
                signingConfigs.getByName("release")
            else
                signingConfigs.getByName("debug")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    // ExoPlayer(Media3):负责视频播放,支持 m3u8 / flv 等直播流
    implementation("androidx.media3:media3-exoplayer:1.3.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.3.1")
    implementation("androidx.media3:media3-ui:1.3.1")
}
