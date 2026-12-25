// Build the retained Zee-original Brave e171 runtime from source.
// Chromium Profile/ProfileManager stubs are compile-only and must never
// enter the packaged runtime extension dex.

import org.gradle.api.tasks.compile.JavaCompile
import org.gradle.api.tasks.bundling.Jar

val runtimeSourceDir = rootProject.file("extension-sources/brave-runtime/e171/src")
val chromiumStubsDir = rootProject.file("extension-sources/brave-runtime/e171/stubs/org/chromium")
val chromiumStubsClassesDir = layout.buildDirectory.dir("intermediates/chromium-stubs/classes")
val chromiumStubsJarFile = layout.buildDirectory.dir("intermediates/chromium-stubs").get().file("e171-chromium-stubs.jar").asFile

val compileChromiumStubs = tasks.register<JavaCompile>("compileChromiumStubs") {
    source(fileTree(chromiumStubsDir) { include("**/*.java") })
    destinationDirectory.set(chromiumStubsClassesDir)
    classpath = files()
    options.release.set(8)
}

val chromiumStubsJar = tasks.register<Jar>("chromiumStubsJar") {
    dependsOn(compileChromiumStubs)
    archiveFileName.set("e171-chromium-stubs.jar")
    destinationDirectory.set(layout.buildDirectory.dir("intermediates/chromium-stubs"))
    from(compileChromiumStubs.map { it.destinationDirectory })
}

extension {
    name = "extensions/e171.mpe"
}

android {
    namespace = "zee.brave.e171"
    sourceSets.getByName("main").java.setSrcDirs(
        listOf(fileTree(runtimeSourceDir) {
            // Explicit allowlist: do not package the abandoned wall helper.
            include("exp2/runtime/DelayedPrefTask2.java")
            include("exp2/runtime/ParallelDownload.java")
            include("exp2/runtime/SiteAccess.java")
        })
    )
}

configurations.configureEach {
    exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib")
}

dependencies {
    // javac can resolve Chromium profile APIs, but the stub JAR is compileOnly.
    add("compileOnly", files(chromiumStubsJarFile).builtBy(chromiumStubsJar))
}
