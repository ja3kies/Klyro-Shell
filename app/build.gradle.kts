plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Preview APKs use the debug variant too. Instrument only opted-in local builds.
if (providers.gradleProperty("klyroHotSwan").orNull == "true" && System.getenv("GITHUB_ACTIONS") != "true") {
    apply(plugin = "com.github.skydoves.compose.hotswan.compiler")
}

// A semantic base changes only when the release scope changes. CI builds get
// globally increasing numbers from this one workflow, including reruns.
val baseKlyroVersionCode = 31
val baseKlyroVersionName = "0.4.24-dev"
val ciBuild = if (System.getenv("GITHUB_ACTIONS") == "true") {
    val run = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull()
        ?: error("GitHub build missing a numeric GITHUB_RUN_NUMBER")
    val attempt = System.getenv("GITHUB_RUN_ATTEMPT")?.toIntOrNull()
        ?: error("GitHub build missing a numeric GITHUB_RUN_ATTEMPT")
    require(run in 1..20_000_000 && attempt in 1..99) {
        "GitHub build number out of Android versionCode range"
    }
    run to attempt
} else null

val finalVersionCode = baseKlyroVersionCode +
    (ciBuild?.let { (run, attempt) -> run * 100 + attempt } ?: 0)
val releaseVersionName = System.getenv("KLYRO_RELEASE_VERSION_NAME")?.takeIf { it.matches(Regex("[0-9]+\\.[0-9]+\\.[0-9]+")) }
val finalVersionName = releaseVersionName ?: (baseKlyroVersionName +
    (ciBuild?.let { (run, attempt) -> ".$run.$attempt" } ?: ""))
val updateBranch = (System.getenv("GITHUB_HEAD_REF")?.takeIf { it.isNotBlank() }
    ?: System.getenv("GITHUB_REF_NAME")?.takeIf { it.isNotBlank() && System.getenv("GITHUB_REF_TYPE") != "tag" }
    ?: "main").replace("\\", "").replace("\"", "")

android {
    namespace = "com.oryn.terminal"
    compileSdk = 36
    ndkVersion = "27.0.12077973"

    defaultConfig {
        applicationId = "com.klyro.shell"
        minSdk = 26
        targetSdk = 36
        versionCode = finalVersionCode
        versionName = finalVersionName
        buildConfigField("String", "UPDATE_BRANCH", "\"$updateBranch\"")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        ndk {
            abiFilters += setOf("arm64-v8a")
        }

        externalNativeBuild {
            cmake {
                cppFlags += "-std=c++17"
            }
        }
    }

    buildTypes {
        debug {
            // Same information architecture and design system as release builds.
        }
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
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

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    packaging {
        jniLibs {
            // Extract APK-native runtime files into the executable nativeLibraryDir.
            useLegacyPackaging = true
            // Preserve the ELF bytes verified by the generated runtime manifest.
            keepDebugSymbols += "**/*.so"
        }
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}


// Read exactly the same values that Android Gradle Plugin packs into APKs.
tasks.register("printKlyroVersion") {
    doLast { println("$finalVersionCode|$finalVersionName") }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    implementation(composeBom)
    androidTestImplementation(composeBom)
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")

    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-process:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.7")
    implementation("com.termux.termux-app:terminal-view:0.118.0") {
        // JitPack publishes this transitive artifact under the repository group.
        exclude(group = "com.termux.termux-app", module = "terminal-emulator")
        exclude(group = "com.termux", module = "terminal-emulator")
    }
    implementation(project(":terminal-emulator"))

    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20231013")
}


tasks.withType<org.gradle.api.tasks.testing.Test>().configureEach {
    testLogging {
        events("failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        showCauses = true
        showExceptions = true
        showStackTraces = true
    }
}

// Resolve the release runtime graph, not the debug/Android-test configurations.
tasks.register("writeReleaseDependencyInventory") {
    val runtime = configurations.named("releaseRuntimeClasspath")
    val output = layout.buildDirectory.file("reports/release-runtime-modules.tsv")
    outputs.file(output)
    outputs.upToDateWhen { false }
    doLast {
        val modules = runtime.get().incoming.resolutionResult.allComponents
            .mapNotNull { it.id as? org.gradle.api.artifacts.component.ModuleComponentIdentifier }
            .map { "${it.group}\t${it.module}\t${it.version}" }.distinct().sorted()
        require(modules.isNotEmpty()) { "Empty release runtime graph" }
        output.get().asFile.apply {
            parentFile.mkdirs()
            writeText(modules.joinToString("\n", postfix = "\n"))
        }
    }
}
