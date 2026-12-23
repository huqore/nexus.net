import java.security.MessageDigest
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    // Renders @Preview to PNG for the compose-preview skill (Robolectric, debug variant only).
    id("ee.schimke.composeai.preview") version "2.89.0"
}

composePreview {
    variant.set("debug")
    sdkVersion.set(35)
}

// The plugin forces Robolectric's hardware PixelCopy, which crashes the JVM on Windows
// (EXCEPTION_ACCESS_VIOLATION in libandroid_runtime HardwareRenderer.nSetSurface).
// Force the software screenshot path there.
if (System.getProperty("os.name").startsWith("Windows")) {
    tasks.withType<Test>().matching { it.name == "composePreviewRender" }.configureEach {
        doFirst { (this as Test).systemProperty("robolectric.pixelCopyRenderMode", "software") }
    }
}

// Optional real-APK check for PatchApplierTest: NX_REAL_PATCH=<path to a 4.2.0->4.3.0 .nxpatch>
tasks.withType<Test>().configureEach {
    System.getenv("NX_REAL_PATCH")?.let { systemProperty("nx.realPatch", it) }
}

// Xray core (gomobile AAR, built by 2dust/AndroidLibXrayLite). Pinned on purpose:
// the Kotlin wrapper in core/XrayCore.kt was written against this exact API.
val xrayCoreVersion = "v26.12.2"
val xrayAar = layout.projectDirectory.file("libs/libv2ray.aar").asFile

// Downloaded once at configuration time so that IDE sync and CLI builds both find it.
if (!xrayAar.exists()) {
    xrayAar.parentFile.mkdirs()
    val url = uri("https://github.com/2dust/AndroidLibXrayLite/releases/download/$xrayCoreVersion/libv2ray.aar").toURL()
    logger.lifecycle("Downloading Xray core $xrayCoreVersion (~65 MB) ...")
    val tmp = File(xrayAar.parentFile, "libv2ray.aar.part")
    url.openStream().use { input -> tmp.outputStream().use { out -> input.copyTo(out) } }
    tmp.renameTo(xrayAar)
}
// The core goes into the signed APK: refuse a file that isn't the exact release we pinned
// (a swapped upstream asset or a stray local file would otherwise ship unnoticed).
val xrayAarSha256 = "dbee918663f4f84d647de39858a0432af0d0f06de8df52145fe4c60e5fd2d9c2"
run {
    val md = MessageDigest.getInstance("SHA-256")
    xrayAar.inputStream().use { ins ->
        val buf = ByteArray(1 shl 16)
        while (true) { val n = ins.read(buf); if (n < 0) break; md.update(buf, 0, n) }
    }
    val got = md.digest().joinToString("") { "%02x".format(it) }
    check(got == xrayAarSha256) {
        "libs/libv2ray.aar SHA-256 is $got, expected $xrayAarSha256 for $xrayCoreVersion. Delete it to re-download, or update the pin."
    }
}

android {
    namespace = "net.nexus.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "net.nexus.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 72
        versionName = "5.3.0"
    }

    splits {
        abi {
            isEnable = false
        }
    }

    signingConfigs {
        create("release") {
            val keystorePath = System.getenv("KEYSTORE_PATH")
            val keystoreFile = keystorePath?.let { file(it) }
            if (keystoreFile != null && keystoreFile.exists()) {
                storeFile = keystoreFile
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            } else {
                // Fallback to debug configuration only when release keystore is not supplied in environment
                initWith(getByName("debug"))
            }
        }
    }

    buildTypes {
        release {
            // The gomobile core uses JNI/reflection heavily; keep shrinking off unless tested with proguard-rules.pro.
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        jniLibs {
            useLegacyPackaging = true
            // 32-bit x86: no such phones or tablets any more, 14 MB in every download
            excludes += "lib/x86/**"
        }
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}")
    }
}

dependencies {
    implementation(fileTree(mapOf("dir" to "libs", "include" to listOf("*.aar", "*.jar"))))

    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okhttp3:okhttp-dnsoverhttps:4.12.0")

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")

    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui-tooling-preview")
    // Real backdrop blur for the Liquid Glass style (Android 12+, tinted fallback below).
    implementation("dev.chrisbanes.haze:haze:1.5.4")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
