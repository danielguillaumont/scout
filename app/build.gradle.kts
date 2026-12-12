import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

/**
 * Release signing comes from environment variables (CI) or a git-ignored keystore.properties
 * (a developer's machine). With neither, release builds are unsigned: fine for checking that R8
 * works, not for installing. See docs/RELEASING.md.
 */
val signing: Map<String, String>? = run {
    val file = rootProject.file("keystore.properties")
    val props = Properties().apply { if (file.exists()) file.inputStream().use(::load) }
    fun pick(env: String, prop: String) = System.getenv(env)?.takeIf { it.isNotBlank() } ?: props.getProperty(prop)
    val values = mapOf(
        "storeFile" to pick("SCOUT_KEYSTORE", "storeFile"),
        "storePassword" to pick("SCOUT_KEYSTORE_PASSWORD", "storePassword"),
        "keyAlias" to pick("SCOUT_KEY_ALIAS", "keyAlias"),
        "keyPassword" to pick("SCOUT_KEY_PASSWORD", "keyPassword"),
    )
    if (values.values.all { it != null }) values.mapValues { it.value!! } else null
}

/**
 * Preview builds ("Scout Preview") are for testing on a real phone. GitHub builds one on every
 * change to main and posts it at releases/preview. The preview key only makes each new preview
 * install over the last one; it is not the release key. See docs/TESTING.md.
 */
val previewSigning: Map<String, String>? = run {
    val file = System.getenv("SCOUT_PREVIEW_KEYSTORE")?.takeIf { it.isNotBlank() }
    val password = System.getenv("SCOUT_PREVIEW_KEYSTORE_PASSWORD")?.takeIf { it.isNotBlank() }
    if (file != null && password != null) mapOf("storeFile" to file, "password" to password) else null
}

android {
    namespace = "io.github.danielguillaumont.scout"
    compileSdk = 36

    defaultConfig {
        applicationId = "io.github.danielguillaumont.scout"
        minSdk = 26
        targetSdk = 36
        versionCode = 9
        versionName = "0.9.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // Device tests each start from a fresh install (see AppFlowsTest).
        testInstrumentationRunnerArguments["clearPackageData"] = "true"
        // Firebase, only for Pack alerts (docs/HOSTING.md). Empty means "no family alerts in this build".
        firebase(System.getenv("FIREBASE_APP_ID"))
        // Public key for signed rule packs (rules/README.md). Empty means "built-in rules only".
        buildConfigField("String", "RULES_PUBLIC_KEY", "\"${System.getenv("RULES_PUBLIC_KEY").orEmpty()}\"")
    }

    signingConfigs {
        if (signing != null) {
            create("release") {
                storeFile = rootProject.file(signing.getValue("storeFile"))
                storePassword = signing.getValue("storePassword")
                keyAlias = signing.getValue("keyAlias")
                keyPassword = signing.getValue("keyPassword")
            }
        }
        if (previewSigning != null) {
            create("preview") {
                storeFile = file(previewSigning.getValue("storeFile"))
                storePassword = previewSigning.getValue("password")
                keyAlias = "preview"
                keyPassword = previewSigning.getValue("password")
            }
        }
    }

    buildTypes {
        debug {
            // A kennel running on this computer, as the emulator sees it.
            buildConfigField("String", "KENNEL_URL", "\"http://10.0.2.2:8080\"")
            // Pack alerts need the real server and Firebase, so they're off in debug builds.
            firebase(null)
        }
        release {
            // kennel on Cloud Run (docs/HOSTING.md). Users can still turn link following off.
            buildConfigField("String", "KENNEL_URL", "\"https://kennel-je57fp7eea-uc.a.run.app\"")
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.findByName("release")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        // The release build, as "Scout Preview", installable next to the real app. Without the
        // preview key (a developer's machine) it falls back to the debug key.
        create("preview") {
            initWith(getByName("release"))
            applicationIdSuffix = ".preview"
            versionNameSuffix = "-preview." + (System.getenv("GITHUB_RUN_NUMBER") ?: "local")
            signingConfig = signingConfigs.findByName("preview") ?: signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
            // Registered in Firebase as its own app.
            firebase(System.getenv("FIREBASE_APP_ID_PREVIEW"))
            // Real phones are ARM. Leaving out the x86 copies of ML Kit's native code (for emulators
            // and Intel PCs) roughly halves the download. Play builds are split per chip anyway.
            ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        execution = "ANDROIDX_TEST_ORCHESTRATOR"
    }

    // Daily Walk content lives in /content as versioned JSON (PLAN.md F9) and ships as assets.
    sourceSets["main"].assets.srcDirs("src/main/assets", "../content")

    lint {
        abortOnError = true
        warningsAsErrors = false
        checkDependencies = false
        disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion", "OldTargetApi")
    }

    packaging {
        resources.excludes += setOf("META-INF/{AL2.0,LGPL2.1}", "META-INF/LICENSE*")
    }
}

/**
 * Firebase settings come from GitHub repository variables (FIREBASE_*), not from a committed
 * google-services.json. With no app ID the app simply has no family alerts.
 */
fun com.android.build.api.dsl.VariantDimension.firebase(appId: String?) {
    val on = !appId.isNullOrBlank() && !System.getenv("FIREBASE_API_KEY").isNullOrBlank()
    fun field(name: String, value: String?) = buildConfigField("String", name, "\"${if (on) value.orEmpty() else ""}\"")
    field("FIREBASE_APP_ID", appId)
    field("FIREBASE_API_KEY", System.getenv("FIREBASE_API_KEY"))
    field("FIREBASE_PROJECT", System.getenv("FIREBASE_PROJECT"))
    field("FIREBASE_SENDER_ID", System.getenv("FIREBASE_SENDER_ID"))
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(project(":engine"))
    implementation(project(":pack"))
    implementation(libs.tink.android)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)
    implementation(libs.zxing.core)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.mlkit.text.recognition)
    implementation(libs.mlkit.barcode.scanning)
    implementation(libs.play.services.code.scanner)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit4)
    testImplementation(libs.kotlinx.coroutines.test)

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4.accessibility)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestUtil(libs.androidx.test.orchestrator)
}
