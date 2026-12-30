package com.bselzer.gradle.internal.properties

object GradleProperty {
    const val MAVEN_CENTRAL_USERNAME = "mavenCentralUsername"
    const val MAVEN_CENTRAL_PASSWORD = "mavenCentralPassword"
    const val SIGNING_KEY_ID = "signingInMemoryKeyId"
    const val SIGNING_KEY = "signingInMemoryKey"
    const val SIGNING_PASSWORD = "signingInMemoryKeyPassword"
    const val SIGNING_ENABLED = "RELEASE_SIGNING_ENABLED"

    const val JAVADOC_ENABLED = "RELEASE_JAVADOC_ENABLED"
    const val SOURCES_ENABLED = "RELEASE_SOURCES_ENABLED"

    const val STORE_FILE = "storeFile"
    const val STORE_PASSWORD = "storePassword"
    const val KEY_PASSWORD = "keyPassword"
    const val KEY_ALIAS = "keyAlias"

    const val GRADLE_KEY = "gradle.publish.key"
    const val GRADLE_SECRET = "gradle.publish.secret"
}
