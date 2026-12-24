// Build the Zee-original Brave runtime extension from retained Java sources.
// Profile/ProfileManager are compile-only Chromium stubs; they must never
// be included in the packaged extension dex.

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
    sourceSets.getByName("main").java.srcDir(runtimeSourceDir)
}

configurations.configureEach {
    exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib")
}

dependencies {
    // Use a normal compileOnly JAR dependency with an explicit build task.
    // Android javac sees Profile/ProfileManager, while the app extension
    // packaging never dexes these compile-only stub classes.
    add("compileOnly", files(chromiumStubsJarFile).builtBy(chromiumStubsJar))
}
