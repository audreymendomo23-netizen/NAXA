import java.net.URI
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}
val parallelBuild = providers.gradleProperty("NAXA_PARALLEL_ALPHA").orNull == "true"
val servicesFile = file("google-services.json")
val hasParallelClient = servicesFile.isFile && Regex(""""package_name"\s*:\s*"cm\.naxa\.app\.alpha4""" + "\"").containsMatchIn(servicesFile.readText())
if (!parallelBuild || hasParallelClient) apply(plugin = "com.google.gms.google-services")
fun quoted(value: String) = "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
val naxaBaseUrl = providers.gradleProperty("NAXA_BASE_URL").orElse(providers.environmentVariable("NAXA_BASE_URL")).getOrElse("https://naxa-plus.naxa-home.workers.dev")
val supabaseUrl = providers.gradleProperty("SUPABASE_URL").orElse(providers.environmentVariable("SUPABASE_URL")).getOrElse("")
val supabaseAnonKey = providers.gradleProperty("SUPABASE_ANON_KEY").orElse(providers.environmentVariable("SUPABASE_ANON_KEY")).getOrElse("")
val firebaseApiKey = providers.gradleProperty("FIREBASE_API_KEY").orElse(providers.environmentVariable("FIREBASE_API_KEY")).getOrElse("")
val firebaseAppId = providers.gradleProperty("FIREBASE_APP_ID").orElse(providers.environmentVariable("FIREBASE_APP_ID")).getOrElse("")
val firebaseProjectId = providers.gradleProperty("FIREBASE_PROJECT_ID").orElse(providers.environmentVariable("FIREBASE_PROJECT_ID")).getOrElse("")
val firebaseSenderId = providers.gradleProperty("FIREBASE_SENDER_ID").orElse(providers.environmentVariable("FIREBASE_SENDER_ID")).getOrElse("")
android {
    namespace = "cm.naxa.app"
    compileSdk = 36
    defaultConfig {
        applicationId = "cm.naxa.app"
        manifestPlaceholders["marketHost"] = URI(naxaBaseUrl).host ?: error("Hôte de catalogue manquant")
        minSdk = 26
        targetSdk = 35
        versionCode = providers.environmentVariable("NAXA_ANDROID_VERSION_CODE").orNull?.toInt()?.also { require(it in 1..2100000000) } ?: 7
        versionName = providers.environmentVariable("NAXA_ANDROID_VERSION_NAME").orNull?.also { require(it.matches(Regex("""[0-9]+\.[0-9]+\.[0-9]+(?:[-.][A-Za-z0-9.]+)?""")) && it.length <= 40) } ?: "0.5.0-alpha"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        testInstrumentationRunnerArguments["naxaSupportE2EAccessToken"] =
            providers.environmentVariable("NAXA_SUPPORT_E2E_ACCESS_TOKEN").orElse("").get()
        testInstrumentationRunnerArguments["naxaSupportE2ERefreshToken"] =
            providers.environmentVariable("NAXA_SUPPORT_E2E_REFRESH_TOKEN").orElse("").get()
        testInstrumentationRunnerArguments["naxaSupportE2ESubject"] =
            providers.environmentVariable("NAXA_SUPPORT_E2E_SUBJECT").orElse("").get()
        testInstrumentationRunnerArguments["naxaSupportE2ERequesterId"] =
            providers.environmentVariable("NAXA_SUPPORT_E2E_REQUESTER_ID").orElse("").get()
        buildConfigField("String", "NAXA_BASE_URL", quoted(naxaBaseUrl))
        buildConfigField("String", "SUPABASE_URL", quoted(supabaseUrl))
        buildConfigField("String", "SUPABASE_ANON_KEY", quoted(supabaseAnonKey))
        manifestPlaceholders["naxaAllowHttp"] = (URI(naxaBaseUrl).host == "10.0.2.2" || naxaBaseUrl == "http://127.0.0.1:3000").toString()
        buildConfigField("String", "FIREBASE_API_KEY", quoted(firebaseApiKey))
        buildConfigField("String", "FIREBASE_APP_ID", quoted(firebaseAppId))
        buildConfigField("String", "FIREBASE_PROJECT_ID", quoted(firebaseProjectId))
        buildConfigField("String", "FIREBASE_SENDER_ID", quoted(firebaseSenderId))
    }
    val parallelAlpha = providers.gradleProperty("NAXA_PARALLEL_ALPHA").orNull == "true"
    buildTypes.named("debug") {
        if (parallelAlpha) applicationIdSuffix = ".alpha4"
        manifestPlaceholders["naxaAppLabel"] = if (parallelAlpha) "NAXA+ Alpha 4" else "NAXA+"
    }
    defaultConfig.manifestPlaceholders["naxaAppLabel"] = "NAXA+"
    buildFeatures { compose = true; buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.12.0")
    implementation("androidx.navigation3:navigation3-runtime:1.1.0-alpha05")
    implementation("androidx.navigation3:navigation3-ui:1.1.0-alpha05")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("com.google.mlkit:text-recognition:16.0.1")
    implementation("com.google.android.gms:play-services-mlkit-document-scanner:16.0.0")
    implementation("com.google.android.gms:play-services-code-scanner:16.1.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.work:work-runtime-ktx:2.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("com.google.zxing:core:3.5.3")
    implementation("androidx.camera:camera-camera2:1.4.2")
    implementation("androidx.camera:camera-lifecycle:1.4.2")
    implementation("androidx.camera:camera-view:1.4.2")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("io.github.webrtc-sdk:android:150.7871.08")
    implementation("com.google.android.gms:play-services-location:21.3.0")
    implementation("com.google.android.gms:play-services-auth:22.0.0")
    implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
    implementation("com.google.firebase:firebase-messaging")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:core:1.7.0")
    androidTestImplementation("androidx.test.uiautomator:uiautomator:2.3.0")
}

// Opt-in only. Keep the visual runner independent of the ordinary JVM tests.
if (providers.gradleProperty("NAXA_VISUAL_TESTS").orNull == "true") {
    val output = layout.buildDirectory.dir("reports/naxa").get().asFile
    val jars = providers.gradleProperty("NAXA_ROBOLECTRIC_JARS").orNull
    android {
        sourceSets.getByName("test").java.srcDir("src/visualTest/java")
        testOptions {
            unitTests.isIncludeAndroidResources = true
            unitTests.all {
                it.systemProperty("proofDir", output.absolutePath)
                it.systemProperty("robolectric.dependency.repo.url", "https://repo.maven.apache.org/maven2")
                if (jars != null) it.systemProperty("robolectric.dependency.dir", jars)
                it.maxHeapSize = "1800m"
                it.outputs.dir(output)
            }
        }
    }
    dependencies {
        testImplementation("org.robolectric:robolectric:4.15.1")
        testImplementation("androidx.compose.ui:ui-test-junit4")
        debugImplementation("androidx.compose.ui:ui-test-manifest")
    }
}
