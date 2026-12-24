// Build the Zee-original Brave runtime extension from retained Java sources.
// Profile/ProfileManager are compile-only Chromium stubs; they must never
// be included in the packaged extension dex.

import org.gradle.api.tasks.compile.JavaCompile

val runtimeSourceDir = rootProject.file("extension-sources/brave-runtime/e171/src")
val chromiumStubsDir = rootProject.file("extension-sources/brave-runtime/e171/stubs/org/chromium")
val chromiumStubsClassesDir = layout.buildDirectory.dir("intermediates/chromium-stubs/classes")

val compileChromiumStubs = tasks.register<JavaCompile>("compileChromiumStubs") {
    source(fileTree(chromiumStubsDir) { include("**/*.java") })
    destinationDirectory.set(chromiumStubsClassesDir)
    // These stubs reference only one another. An explicitly empty classpath
    // avoids Gradle's unset-classpath validation error.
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
    // Compile against Brave's injected Profile APIs, but never package the
    // local stub classes into the runtime extension dex. builtBy orders
    // compilation without resolving a task-output Provider at configuration time.
    compileOnly(files(chromiumStubsClassesDir).builtBy(compileChromiumStubs))
}
