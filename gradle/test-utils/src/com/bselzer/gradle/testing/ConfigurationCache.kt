package com.bselzer.gradle.testing

import org.gradle.testkit.runner.BuildResult
import org.gradle.testkit.runner.GradleRunner

object ConfigurationCache {
    /**
     * Runs the build twice with the configuration cache enabled, asserting that the first run stores
     * an entry and the second run reuses it. Returns the second run's result.
     */
    fun assertReuses(runnerFactory: () -> GradleRunner, vararg arguments: String): BuildResult {
        val args = ArrayList<String>(arguments.size + 1).apply {
            addAll(arguments)
            add("--configuration-cache")
        }.toTypedArray()
        val first = runnerFactory().withArguments(*args).build()
        check(first.output.contains("Configuration cache entry stored.")) {
            "Expected the configuration cache entry to be stored.\n${first.output}"
        }

        val second = runnerFactory().withArguments(*args).build()
        check(second.output.contains("Reusing configuration cache.")) {
            "Expected the configuration cache to be reused.\n${second.output}"
        }

        return first
    }
}
