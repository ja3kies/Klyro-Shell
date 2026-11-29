buildscript {
    if (providers.gradleProperty("klyroHotSwan").orNull == "true" && System.getenv("GITHUB_ACTIONS") != "true") {
        repositories {
            google()
            mavenCentral()
            gradlePluginPortal()
        }
        dependencies {
            val pluginId = "com.github.skydoves.compose.hotswan.compiler"
            classpath("$pluginId:$pluginId.gradle.plugin:2.3.0")
        }
    }
}

plugins {
    id("com.android.application") version "9.2.1" apply false
    id("com.android.library") version "9.2.1" apply false
    id("org.jetbrains.kotlin.android") version "2.4.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21" apply false
}
