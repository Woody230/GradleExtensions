package com.bselzer.gradle.internal.properties

object LocalProperty {
    const val SONATYPE_USERNAME = "sonatype.username"
    const val SONATYPE_PASSWORD = "sonatype.password"
    const val SIGNING_KEY_ID = "signing.keyId"
    const val SIGNING_KEY = "signing.key"
    const val SIGNING_PASSWORD = "signing.password"
    const val SIGNING_ENABLED = "signing.enabled"

    const val JAVADOC_ENABLED = "publish.javadoc"
    const val SOURCES_ENABLED = "publish.sources"

    const val STORE_FILE = "storeFile"
    const val STORE_PASSWORD = "storePassword"
    const val KEY_PASSWORD = "keyPassword"
    const val KEY_ALIAS = "keyAlias"

    const val GRADLE_KEY = "gradle.key"
    const val GRADLE_SECRET = "gradle.secret"
}
