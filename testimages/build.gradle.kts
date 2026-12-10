// Test-only helpers: generated code images, camera-like frames from them, and a ZXing reader for
// the JVM. Used by the unit and instrumented tests of :app and :barcodescanner; never shipped.
plugins {
    id("com.android.library")
}

android {
    namespace = "com.vn.qrscanner.testimages"
    compileSdk = 37

    defaultConfig {
        minSdk = 28
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
}

dependencies {
    api(libs.zxing.core)
    api(project(":barcodescanner"))
    testImplementation(libs.junit)
}
