import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.ktor)
    alias(libs.plugins.kotlin.plugin.serialization)
    alias(libs.plugins.ksp)
}

group = "dev.meloda"
version = "1.0-SNAPSHOT"

application {
    mainClass.set("dev.meloda.shelt.node.ApplicationKt")

    val isDevelopment: Boolean = project.ext.has("development")
    applicationDefaultJvmArgs = listOf("-Dio.ktor.development=$isDevelopment")
}

repositories {
    mavenCentral()
}

dependencies {
//    val ktorVersion = "3.2.3"
//    implementation("io.ktor:ktor-server-core-jvm:$ktorVersion")
//    implementation("io.ktor:ktor-server-netty-jvm:$ktorVersion")
//    implementation("io.ktor:ktor-server-content-negotiation-jvm:$ktorVersion")
//    implementation("io.ktor:ktor-serialization-kotlinx-json-jvm:$ktorVersion")
//    implementation("io.ktor:ktor-server-call-id:$ktorVersion")
//    implementation("io.ktor:ktor-server-default-headers:$ktorVersion")
//    implementation("io.ktor:ktor-server-cors:$ktorVersion")
//    implementation("ch.qos.logback:logback-classic:1.5.18")
//    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")

    implementation(libs.ktor.server.core)
    implementation(libs.ktor.server.netty)
    implementation(libs.ktor.server.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json)
    implementation(libs.ktor.server.call.id)
    implementation(libs.ktor.server.default.headers)
    implementation(libs.ktor.server.cors)
    implementation(libs.ktor.server.request.validation)
    implementation(libs.ktor.server.status.pages)
    implementation(libs.ktor.server.rate.limit)
    implementation(libs.ktor.server.call.logging)
    implementation(libs.ktor.server.auth)

    implementation(libs.logback.classic)
    implementation(libs.org.jetbrains.kotlinx.serialization.json)
}

tasks.test {
    useJUnitPlatform()
}

tasks.withType<KotlinCompile> {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_21
    }
}

kotlin {
    jvmToolchain(21)
}
