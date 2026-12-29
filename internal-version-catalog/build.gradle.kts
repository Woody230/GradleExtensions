import com.bselzer.gradle.internal.maven.publish.plugin.Licensing
import com.bselzer.gradle.internal.version.catalog.publish.plugin.versionCatalogPublishExtension

allprojects {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

buildscript {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }

    dependencies {
        classpath(libs.woody230.gradle.internal.version.catalog.publish.plugin)
    }
}

// NOTE must use root project: extension libs does not exist https://github.com/gradle/gradle/issues/18237
subprojects {
    apply(plugin = "java")

    dependencies {
        add("testImplementation", rootProject.libs.kotlin.test.junit.get())
        add("testImplementation", gradleTestKit())
    }

    // TODO Extension of type 'VersionCatalogsExtension' does not exist https://github.com/gradle/gradle/issues/31289
    afterEvaluate {
        apply(plugin = rootProject.libs.plugins.woody230.gradle.internal.version.catalog.publish.get().pluginId)
    }

    versionCatalogPublishExtension {
        coordinates.category.set("gradle.internal")
        version.set(rootProject.libs.versions.woody230.gradle)
        repository.set("https://github.com/Woody230/GradleExtensions")
        licensing.set(Licensing.APACHE_2_0)
    }
}

apply(from = "../gradle/composite-tasks.gradle.kts")
apply(from = "../gradle/test-tasks.gradle.kts")