// Root build configuration for zee-morphe-patches

// Lock resolved dependency versions in every Gradle project, including the
// Android extension projects. Plugin resolution in settings.gradle.kts is
// separate and is not covered by project dependency lockfiles.
allprojects {
    dependencyLocking {
        lockAllConfigurations()
    }
}
