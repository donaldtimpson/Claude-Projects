import groovy.json.JsonSlurper
import java.io.File
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// The iOS tree is the single source of every binary the app ships: content JSON,
// photos, fonts, and the phoneme clips. Nothing is duplicated into this project —
// the tasks below copy them into build/generated at build time.
//
// The phoneme clips (ph_*.m4a) are licensed recordings that must NEVER be committed
// (the repo is public; on iOS they are gitignored too). They only ever land in
// build/ output. When they are absent the app builds anyway and simply behaves as
// the iOS app does without them (Voice.hasAnyLetterAudio == false).
abstract class IosAssetsTask : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val iosResources: DirectoryProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun run() {
        val res = iosResources.get().asFile
        val out = outputDir.get().asFile
        out.deleteRecursively()
        out.mkdirs()

        // Content
        for (name in listOf("reading.json", "photo-credits.json")) {
            File(res, "Content/$name").copyTo(File(out, name), overwrite = true)
        }

        // Photos: every imageset except the app icon, as photos/<setname>.<ext>.
        val photos = File(out, "photos").apply { mkdirs() }
        val sets = File(res, "Assets.xcassets").listFiles { f -> f.name.endsWith(".imageset") } ?: emptyArray()
        for (set in sets) {
            val setName = set.name.removeSuffix(".imageset")
            @Suppress("UNCHECKED_CAST")
            val json = JsonSlurper().parse(File(set, "Contents.json")) as Map<String, Any?>
            @Suppress("UNCHECKED_CAST")
            val images = json["images"] as List<Map<String, Any?>>
            val file = images.firstNotNullOfOrNull { it["filename"] as String? } ?: continue
            val ext = file.substringAfterLast('.', "jpg").lowercase()
            File(set, file).copyTo(File(photos, "$setName.$ext"), overwrite = true)
        }

        // Phoneme clips (and any word recordings): sounds/<name>.m4a. Build output only.
        val sounds = File(out, "sounds").apply { mkdirs() }
        File(res, "Sounds").listFiles { f -> f.name.endsWith(".m4a") }?.forEach {
            it.copyTo(File(sounds, it.name), overwrite = true)
        }
    }
}

abstract class IosFontsTask : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val fontsDir: DirectoryProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun run() {
        val out = File(outputDir.get().asFile, "font")
        outputDir.get().asFile.deleteRecursively()
        out.mkdirs()
        // Android resource names must be lowercase: Andika-Bold.ttf -> andika_bold.ttf
        for (name in listOf("Andika-Regular.ttf", "Andika-Bold.ttf")) {
            File(fontsDir.get().asFile, name)
                .copyTo(File(out, name.lowercase().replace('-', '_')), overwrite = true)
        }
    }
}

val iosAssets = tasks.register<IosAssetsTask>("iosAssets") {
    iosResources.set(project.file("../../ios/Resources"))
    outputDir.set(layout.buildDirectory.dir("generated/ios/assets"))
}
val iosFonts = tasks.register<IosFontsTask>("iosFonts") {
    fontsDir.set(project.file("../../ios/Resources/Fonts"))
    outputDir.set(layout.buildDirectory.dir("generated/ios/res"))
}

android {
    namespace = "com.timpson.sounditout"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.timpson.sounditout"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "2.0.0"   // matches iOS MARKETING_VERSION
    }

    // Play upload key. It lives OUTSIDE the repo (the repo is public):
    // ~/.android-keys/sounditout-upload.properties points at the .jks and holds its
    // password. With Play App Signing this key only signs uploads; Google holds the
    // real app-signing key, and a lost upload key can be reset from the Play Console.
    // Without the file, release builds come out unsigned (and Play would refuse them).
    val uploadProps = File(System.getProperty("user.home"), ".android-keys/sounditout-upload.properties")
    signingConfigs {
        if (uploadProps.exists()) create("upload") {
            val p = Properties().apply { uploadProps.inputStream().use { load(it) } }
            storeFile = File(p.getProperty("storeFile"))
            storePassword = p.getProperty("storePassword")
            keyAlias = p.getProperty("keyAlias")
            keyPassword = p.getProperty("keyPassword")
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
        }
        release {
            if (uploadProps.exists()) signingConfig = signingConfigs.getByName("upload")
            // R8 shrinks the code (Compose, material-icons-extended) and strips
            // unused resources. Checked on API 36 emulators: every main flow by hand
            // plus `adb shell monkey` (see PLAY_STORE.md). Play gets the mapping file
            // for readable crash reports (it is inside the .aab).
            isMinifyEnabled = true
            isShrinkResources = true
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
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
    androidResources {
        // m4a and jpg are already compressed; storing them is faster to read.
        noCompress += listOf("m4a", "jpg")
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(iosAssets, IosAssetsTask::outputDir)
        variant.sources.res?.addGeneratedSourceDirectory(iosFonts, IosFontsTask::outputDir)
    }
}

tasks.withType<Test>().configureEach {
    // JVM tests parse the real content file straight from the iOS tree.
    systemProperty("sio.iosResources", project.file("../../ios/Resources").absolutePath)
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")

    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.navigation:navigation-compose:2.8.5")

    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")

    debugImplementation("androidx.compose.ui:ui-tooling")

    testImplementation("junit:junit:4.13.2")

    androidTestImplementation(composeBom)
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
