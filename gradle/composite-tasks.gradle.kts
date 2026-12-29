// Shared composite task registration for the root build and every included build.
// The root of a composite gets aggregate tasks that delegate to its included builds.
// Included builds (including when built standalone) get recursive tasks that aggregate
// the matching tasks of the project and all of its subprojects.

val taskGroup = "composite"

fun Project.registerAggregateTask(name: String, targetPath: String, descriptionText: String) {
    tasks.register(name) {
        group = taskGroup
        description = descriptionText
        dependsOn(gradle.includedBuilds.map { build -> build.task(targetPath) })
    }
}

fun Project.registerRecursiveTask(name: String, targetName: String, descriptionText: String) {
    tasks.register(name) {
        group = taskGroup
        description = descriptionText
        dependsOn(getTasksByName(targetName, true))
    }
}

fun Project.registerCompositeRootTasks() {
    registerAggregateTask(
        "assembleIncludedBuilds",
        ":assembleRecursively",
        "Assembles the projects in the included builds."
    )
    registerAggregateTask(
        "buildIncludedBuilds",
        ":buildRecursively",
        "Assembles and tests the projects in the included builds."
    )
    registerAggregateTask(
        "cleanIncludedBuilds",
        ":cleanRecursively",
        "Cleans the projects in the included builds."
    )
    registerAggregateTask(
        "testIncludedBuilds",
        ":testRecursively",
        "Runs the tests for the projects in the included builds."
    )
    registerAggregateTask(
        "publishIncludedBuildsToMavenCentral",
        ":publishRecursivelyToMavenCentral",
        "Publishes the projects in the included builds to the Maven Central repository."
    )
    registerAggregateTask(
        "publishIncludedBuildsToMavenLocal",
        ":publishRecursivelyToMavenLocal",
        "Publishes the projects in the included builds to the Maven local repository."
    )
}

fun Project.registerRecursiveTasks() {
    registerRecursiveTask(
        "assembleRecursively",
        "assemble",
        "Assembles this project and all subprojects."
    )
    registerRecursiveTask(
        "buildRecursively",
        "build",
        "Assembles and tests this project and all subprojects."
    )
    registerRecursiveTask(
        "cleanRecursively",
        "clean",
        "Cleans this project and all subprojects."
    )
    registerRecursiveTask(
        "testRecursively",
        "test",
        "Runs the tests for this project and all subprojects."
    )
    registerRecursiveTask(
        "publishRecursivelyToMavenCentral",
        "publishAllPublicationsToMavenCentralRepository",
        "Publishes this project and all subprojects to the Maven Central repository."
    )
    registerRecursiveTask(
        "publishRecursivelyToMavenLocal",
        "publishToMavenLocal",
        "Publishes this project and all subprojects to the Maven local repository."
    )
}

val isCompositeRoot = gradle.parent == null && gradle.includedBuilds.isNotEmpty()
if (isCompositeRoot) {
    registerCompositeRootTasks()
} else {
    registerRecursiveTasks()
}
