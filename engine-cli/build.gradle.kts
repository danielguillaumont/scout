import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    application
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

application {
    mainClass.set("io.github.danielguillaumont.scout.cli.MainKt")
    applicationName = "scout-engine"
}

dependencies {
    implementation(project(":engine"))
    implementation(libs.tink) // rule pack signing
    implementation(libs.kotlinx.serialization.json)
}
