// Build the Zee-original Brave runtime extension from retained Java sources.
// Profile/ProfileManager are compile-only Chromium stubs; they must never
// be included in the packaged extension dex.

import org.gradle.api.tasks.compile.JavaCompile
import org.gradle.api.tasks.bundling.Jar

val runtimeSourceDir = rootProject.file("extension-sources/brave-runtime/e171/src")
val chromiumStubsDir = rootProject.file("extension-sources/brave-runtime/e171/stubs/org/chromium")

val compileChromiumStubs by tasks.registering(JavaCompile::class) {
    source(fileTree(chromiumStubsDir) { include("**/*.java") })
    destinationDirectory.set(layout.buildDirectory.dir("intermediates/chromium-stubs/classes"))
    // These stubs reference only one another. An explicitly empty classpath
    // avoids Gradle's unset-classpath validation error.
    classpath = files()
    options.release.set(8)
}

val chromiumStubsJar by tasks.registering(Jar::class) {
    dependsOn(compileChromiumStubs)
    archiveFileName.set("e171-chromium-compile-only-stubs.jar")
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
    // Compile against Brave's injected Profile APIs, but never package the
    // local method stubs into the runtime extension dex.
    compileOnly(chromiumStubsJar.flatMap { it.archiveFile })
}
