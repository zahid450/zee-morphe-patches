// Root build configuration for zee-morphe-patches

// Lock resolved dependency versions in every Gradle project, including the
// Android extension projects. Plugin resolution in settings.gradle.kts is
// separate and is not covered by project dependency lockfiles.
allprojects {
    dependencyLocking {
        lockAllConfigurations()
    }

    // Kotlin Gradle Plugin manages this implementation-only classpath
    // internally. Its resolved graph can vary between Gradle invocations,
    // causing strict lock-state failures for dependencies it no longer
    // requests. Keep the rest of the project's configurations locked.
    configurations.configureEach {
        if (name == "kotlinBuildToolsApiClasspath") {
            resolutionStrategy.deactivateDependencyLocking()
        }
    }
}
