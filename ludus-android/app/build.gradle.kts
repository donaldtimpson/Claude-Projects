import groovy.json.JsonSlurper
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import java.util.Properties
import javax.imageio.ImageIO

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// The iOS tree (`../ludus-ios/Resources`) is the single source of every image, font and content
// file the app ships. Nothing is duplicated into this project: the tasks below copy them into
// build/generated at build time (the same approach as edu-reading/android).
//
//   assets/images/<SetName>.png   every Assets.xcassets imageset (the largest scale), name kept
//                                 exactly as iOS spells it, so `LudusImage("CoinSilver")` reads
//                                 like `Image("CoinSilver")`
//   assets/Album/cards.json, assets/menagerie.json, assets/world-countries.json
//   res/font/*                    Cinzel, EB Garamond (ludus-ios) + Source Serif 4 (edu-ios; the
//                                 heavy serif standing in for SF "New York", see LudusTheme.kt)
//   res/mipmap-*/ic_launcher.png  the app icon, resized from AppIcon.png
//   res/drawable-xxhdpi/top_plaque.png   the launch screen's plaque (@3x = xxhdpi)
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

        File(res, "world-countries.json").copyTo(File(out, "world-countries.json"), overwrite = true)
        File(res, "menagerie.json").copyTo(File(out, "menagerie.json"), overwrite = true)
        File(out, "Album").mkdirs()
        File(res, "Album/cards.json").copyTo(File(out, "Album/cards.json"), overwrite = true)

        val images = File(out, "images").apply { mkdirs() }
        val sets = File(res, "Assets.xcassets").listFiles { f -> f.name.endsWith(".imageset") } ?: emptyArray()
        for (set in sets) {
            val name = set.name.removeSuffix(".imageset")
            @Suppress("UNCHECKED_CAST")
            val json = JsonSlurper().parse(File(set, "Contents.json")) as Map<String, Any?>
            @Suppress("UNCHECKED_CAST")
            val list = json["images"] as List<Map<String, Any?>>
            // The largest scale that has a file (3x, else 2x, else 1x, else any).
            val file = listOf("3x", "2x", "1x").firstNotNullOfOrNull { s ->
                list.firstOrNull { it["scale"] == s && it["filename"] != null }?.get("filename") as String?
            } ?: list.firstNotNullOfOrNull { it["filename"] as String? } ?: continue
            File(set, file).copyTo(File(images, "$name.png"), overwrite = true)
        }
    }
}

abstract class IosResTask : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val iosResources: DirectoryProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val serifFont: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    private fun scaled(src: BufferedImage, size: Int): BufferedImage {
        // Halve in steps, then the last step bicubic: crisp small icons from a 1024 master.
        var img = src
        var w = img.width
        while (w / 2 >= size) {
            w /= 2
            img = draw(img, w)
        }
        return if (img.width == size) img else draw(img, size)
    }

    private fun draw(src: BufferedImage, size: Int): BufferedImage {
        val dst = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
        val g = dst.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.drawImage(src, 0, 0, size, size, null)
        g.dispose()
        return dst
    }

    @TaskAction
    fun run() {
        val res = iosResources.get().asFile
        val out = outputDir.get().asFile
        out.deleteRecursively()
        val font = File(out, "font").apply { mkdirs() }
        for ((src, dst) in listOf(
            "Cinzel-Black.ttf" to "cinzel_black.ttf",
            "Cinzel-Bold.ttf" to "cinzel_bold.ttf",
            "EBGaramond-Medium.ttf" to "ebgaramond_medium.ttf",
            "EBGaramond-SemiBold.ttf" to "ebgaramond_semibold.ttf",
        )) File(res, "Fonts/$src").copyTo(File(font, dst), overwrite = true)
        serifFont.get().asFile.copyTo(File(font, "source_serif4.ttf"), overwrite = true)

        // App icon: legacy mipmaps + the adaptive icon's full-bleed picture.
        val icon = ImageIO.read(File(res, "Assets.xcassets/AppIcon.appiconset/AppIcon.png"))
        for ((dir, px) in listOf("mdpi" to 48, "hdpi" to 72, "xhdpi" to 96, "xxhdpi" to 144, "xxxhdpi" to 192)) {
            val d = File(out, "mipmap-$dir").apply { mkdirs() }
            ImageIO.write(scaled(icon, px), "png", File(d, "ic_launcher.png"))
        }
        File(out, "drawable-nodpi").mkdirs()
        ImageIO.write(scaled(icon, 432), "png", File(out, "drawable-nodpi/ic_launcher_art.png"))

        // Launch screen plaque (@3x art = xxhdpi, so it shows at the iOS point size).
        File(out, "drawable-xxhdpi").mkdirs()
        File(res, "Assets.xcassets/TopPlaque.imageset/TopPlaque.png")
            .copyTo(File(out, "drawable-xxhdpi/top_plaque.png"), overwrite = true)
    }
}

val iosAssets = tasks.register<IosAssetsTask>("iosAssets") {
    iosResources.set(project.file("../../ludus-ios/Resources"))
    outputDir.set(layout.buildDirectory.dir("generated/ios/assets"))
}
val iosRes = tasks.register<IosResTask>("iosRes") {
    iosResources.set(project.file("../../ludus-ios/Resources"))
    serifFont.set(project.file("../../edu-ios/Resources/Fonts/SourceSerif4.ttf"))
    outputDir.set(layout.buildDirectory.dir("generated/ios/res"))
}

android {
    namespace = "com.timpsonlyceum.ludus"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.timpsonlyceum.ludus"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"   // matches iOS MARKETING_VERSION (ludus-ios/project.yml)
    }

    // Play upload key. It lives OUTSIDE the repo (the repo is public):
    // ~/.android-keys/ludus-upload.properties points at the .jks and holds its password
    // (see PLAY_STORE.md). With Play App Signing this key only signs uploads; Google holds the
    // real app-signing key, and a lost upload key can be reset from the Play Console.
    // Without the file, release builds come out unsigned (and Play would refuse them).
    val uploadProps = File(System.getProperty("user.home"), ".android-keys/ludus-upload.properties")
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
            // R8: shrinks and optimizes, and strips the DEBUG-only hook code (every `LudusDebug`
            // check is `if (BuildConfig.DEBUG)`). Checked on API 36 emulators, plus monkey runs.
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
        noCompress += listOf("png")
    }
}

androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(iosAssets, IosAssetsTask::outputDir)
        variant.sources.res?.addGeneratedSourceDirectory(iosRes, IosResTask::outputDir)
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")

    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    testImplementation("junit:junit:4.13.2")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")

    debugImplementation("androidx.compose.ui:ui-tooling")
}
