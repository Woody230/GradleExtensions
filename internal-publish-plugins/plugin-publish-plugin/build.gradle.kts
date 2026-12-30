plugins {
    id(libs.plugins.woody230.gradle.convention.plugin.get().pluginId)
}

dependencies {
    api(projects.mavenPublishPlugin)
    implementation(libs.woody230.gradle.internal.build.configuration)
    implementation(libs.woody230.gradle.internal.properties)
    testImplementation(libs.publish.plugin)
}

val pluginDescription = "Internal publishing for gradle plugins."
gradlePlugin {
    plugins {
        val id = libs.plugins.woody230.gradle.internal.plugin.publish.get().pluginId
        create(id) {
            this.id = id
            displayName = "Internal Gradle Plugin Publishing Plugin"
            description = pluginDescription
            implementationClass = "com.bselzer.gradle.internal.plugin.publish.plugin.PluginPublishPlugin"
            tags.add("internal")
        }
    }
}

mavenPublishing {
    pom {
        description.set(pluginDescription)
    }
}
