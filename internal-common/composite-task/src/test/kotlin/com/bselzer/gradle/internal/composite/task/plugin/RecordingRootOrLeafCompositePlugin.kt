package com.bselzer.gradle.internal.composite.task.plugin

import org.gradle.api.Project
import org.gradle.api.Task
import org.gradle.api.tasks.TaskProvider

class RecordingRootOrLeafCompositePlugin : CompositeTaskPlugin() {
    override fun Project.registerRootTasks(): Collection<TaskProvider<Task>> = listOf(
        tasks.register("rootOnlyTask") { task ->
            task.description = "Root task from plugin."
        },
        tasks.register("rootDependOnIncluded") { task ->
            task.dependOnIncludedBuilds(":leafTarget")
        }
    )

    override fun Project.registerLeafTasks(): Collection<TaskProvider<Task>> = listOf(
        tasks.register("leafOnlyTask") { task ->
            task.description = "Leaf task from plugin."
        },
        tasks.register("leafAggregate") { task ->
            task.dependOnRecursively("subTarget")
        }
    )
}
