plugins { id("com.android.library"); id("org.jetbrains.kotlin.android") }

android { namespace = "com.gallerybridge.common"; compileSdk = 36
    defaultConfig { minSdk = 26 }
}

dependencies { implementation("com.squareup.okhttp3:okhttp:4.12.0") }
