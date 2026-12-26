plugins {
    kotlin("jvm") version "2.4.20"
    kotlin("plugin.serialization") version "2.4.20"
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.20"
    id("org.jetbrains.compose") version "1.13.0"
}

group = "dev.spwlyrics"
version = "1.0.0"

kotlin {
    jvmToolchain(25)
    compilerOptions {
        freeCompilerArgs.add("-Xjvm-default=all")
    }
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation("io.github.moriafly:salt-ui:3.1.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.10.2")
    implementation("org.eclipse.jetty:jetty-server:12.1.16")
    implementation("org.slf4j:slf4j-nop:2.0.20")
    implementation("com.github.houbb:opencc4j:1.14.0")
    implementation("net.jthink:jaudiotagger:3.0.1")
    implementation("net.java.dev.jna:jna:5.18.1")
}

tasks.register<JavaExec>("verifyStandalone") {
    group = "verification"
    description = "Run standalone tag/lyrics/batch verification against temporary audio files"
    dependsOn(tasks.named("testClasses"))
    mainClass.set("dev.spwlyrics.verify.StandaloneVerificationKt")
    classpath = sourceSets.test.get().runtimeClasspath
    jvmArgs("-Djava.awt.headless=true")
}

tasks.register<JavaExec>("verifyOnline") {
    group = "verification"
    description = "Verify online QQ lyric search, metadata and cover import against the live API"
    dependsOn(tasks.named("testClasses"))
    mainClass.set("dev.spwlyrics.verify.OnlineVerificationKt")
    classpath = sourceSets.test.get().runtimeClasspath
    jvmArgs("-Djava.awt.headless=true")
}

compose.desktop {
    application {
        mainClass = "dev.spwlyrics.desktop.MainKt"
        nativeDistributions {
            targetFormats(org.jetbrains.compose.desktop.application.dsl.TargetFormat.Exe)
            packageName = "SPW Lyrics"
            packageVersion = "1.0.0"
            description = "SPW Lyrics - standalone music tag editor"
            windows {
                iconFile.set(project.file("packaging/windows/app.ico"))
                menu = true
                shortcut = true
                upgradeUuid = "9f3a1c1e-5d33-4b6e-9c45-6a1d2fb7e8a1"
            }
        }
    }
}
