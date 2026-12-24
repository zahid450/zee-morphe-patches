// Build the Zee-original Brave runtime extension from retained Java sources.
// Profile/ProfileManager are compile-only Chromium stubs; they must never
// be included in the packaged extension dex.

import org.gradle.api.tasks.compile.JavaCompile

val runtimeSourceDir = rootProject.file("extension-sources/brave-runtime/e171/src")
val chromiumStubsDir = rootProject.file("extension-sources/brave-runtime/e171/stubs/org/chromium")
val chromiumStubsClassesDir = layout.buildDirectory.dir("intermediates/chromium-stubs/classes").get().asFile

val compileChromiumStubs = tasks.register<JavaCompile>("compileChromiumStubs") {
    source(fileTree(chromiumStubsDir) { include("**/*.java") })
    destinationDirectory.set(chromiumStubsClassesDir)
    classpath = files()
    options.release.set(8)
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
    // This directory is added to javac's compile classpath only. The task
    // dependency guarantees it exists before javac starts. compileOnly
    // prevents these local API stubs from entering the packaged dex.
    compileOnly(files(chromiumStubsClassesDir).builtBy(compileChromiumStubs))
}

tasks.withType<JavaCompile>().configureEach {
    if (name.endsWith("JavaWithJavac")) {
        dependsOn(compileChromiumStubs)
        classpath = files(classpath, chromiumStubsClassesDir)
    }
}
