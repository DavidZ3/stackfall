import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.pitest)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

dependencies {
    testImplementation(libs.kotlin.test)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.test {
    useJUnitPlatform()
}

pitest {
    pitestVersion.set(libs.versions.pitest)
    junit5PluginVersion.set(libs.versions.pitestJunit5)
    targetClasses.set(setOf("dev.stackfall.engine.*"))
    threads.set(8)
    outputFormats.set(setOf("HTML", "XML"))
    timestampedReports.set(false)
    mutators.set(setOf("DEFAULTS"))
}
