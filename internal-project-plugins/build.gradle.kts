import com.bselzer.gradle.internal.maven.publish.plugin.Licensing
import com.bselzer.gradle.internal.plugin.publish.plugin.pluginPublishExtension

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
        classpath(libs.kotlin.plugin)
        classpath(libs.publish.plugin)
        classpath(libs.kotlin.dsl.plugin)
        classpath(libs.woody230.gradle.function)
        classpath(libs.woody230.gradle.internal.maven.publish.plugin)
        classpath(libs.woody230.gradle.multiplatform)
        classpath(libs.woody230.gradle.internal.plugin.publish.plugin)
    }
}

// NOTE must use root project: extension libs does not exist https://github.com/gradle/gradle/issues/18237
subprojects {
    apply(plugin = rootProject.libs.plugins.kotlin.dsl.get().pluginId)

    dependencies {
        add("testImplementation", rootProject.libs.kotlin.test.junit.get())
        add("testImplementation", gradleTestKit())
    }

    // TODO Extension of type 'VersionCatalogsExtension' does not exist https://github.com/gradle/gradle/issues/31289
    afterEvaluate {
        apply(plugin = rootProject.libs.plugins.woody230.gradle.internal.plugin.publish.get().pluginId)
    }

    pluginPublishExtension {
        coordinates.category.set("gradle.internal")
        version.set(rootProject.libs.versions.woody230.gradle)
        repository.set("https://github.com/Woody230/GradleExtensions")
        licensing.set(Licensing.APACHE_2_0)

        tags.add("internal")
    }
}

apply(from = "../gradle/composite-tasks.gradle.kts")
apply(from = "../gradle/test-tasks.gradle.kts")