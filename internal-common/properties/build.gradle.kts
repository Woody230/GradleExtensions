plugins {
    id(libs.plugins.woody230.gradle.convention.jvm.get().pluginId)
}

mavenPublishing {
    pom {
        description.set("Property keys shared by internal modules.")
    }
}
