package com.bselzer.gradle.testing

import java.io.File

object AndroidSdk {
    fun directory(): File = listOfNotNull(
        System.getenv("ANDROID_HOME"),
        System.getenv("ANDROID_SDK_ROOT"),
        File(System.getProperty("user.home"), "AppData/Local/Android/Sdk").absolutePath
    ).map(::File).firstOrNull { it.isDirectory }
        ?: error("Android SDK not found. Set ANDROID_HOME or ANDROID_SDK_ROOT.")

    fun escapedPath(): String = directory().absolutePath.replace("\\", "\\\\").replace(":", "\\:")
}
