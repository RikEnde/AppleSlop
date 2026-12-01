// SPDX-License-Identifier: BSD-3-Clause
plugins {
    kotlin("multiplatform")
}

// Host tools: 6502 assembly, Applesoft tokenisation and DOS 3.3 disks.
kotlin {
    jvm {
        // Java 17 bytecode and API, whichever JDK runs the build, so the jar runs on 17+.
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
            freeCompilerArgs.add("-Xjdk-release=17")
        }
    }

    sourceSets {
        commonMain.dependencies { implementation(project(":cpu")) }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}

tasks.withType<Test>().configureEach {
    systemProperty("appleiislop.romDirectory", rootProject.file("roms").absolutePath)

    inputs.file(rootProject.file("roms/apple2plus.rom")).withPropertyName("basicRom")
    testLogging { events("passed", "skipped", "failed") }
}

val mainCompilation = kotlin.jvm().compilations.getByName("main")

fun JavaExec.devkitCommand() {
    mainClass.set("appleiislop.devkit.DevkitKt")
    classpath(mainCompilation.output.allOutputs)
    mainCompilation.runtimeDependencyFiles?.let { classpath(it) }
    workingDir = rootProject.projectDir
}

tasks.register<JavaExec>("run") {
    group = "application"
    description = "Run the devkit command line from the project directory. Pass options with --args=\"...\"."
    devkitCommand()
}

// programs/NAME.bas or NAME.asm becomes programs/build/NAME.dsk.
tasks.register<JavaExec>("buildPrograms") {
    group = "build"
    description = "Build every program in programs/ into a disk in programs/build."
    devkitCommand()
    val programs = rootProject.file("programs")
    val output = rootProject.file("programs/build")
    inputs.files(fileTree(programs) { include("*.bas", "*.asm") }).withPropertyName("sources")
    outputs.dir(output)
    args("--all", programs.path, "-o", output.path)
}

val bootResources = tasks.register<Sync>("bootResources") {
    from(rootProject.file("disks/dos33-master.dsk")) { into("appleiislop/devkit") }
    into(layout.buildDirectory.dir("generated/bootResources"))
}
kotlin.sourceSets.getByName("jvmMain").resources.srcDir(bootResources)
