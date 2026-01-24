plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.ktor)
    alias(libs.plugins.kotlin.plugin.serialization)
}

group = "dev.meloda.shelt"
version = "1.0.0"

application {
    mainClass.set("dev.meloda.shelt.node.ApplicationKt")

    val isDevelopment: Boolean = project.ext.has("development")
    applicationDefaultJvmArgs = listOf("-Dio.ktor.development=$isDevelopment")
}

repositories {
    val nexusMavenUrl = providers.gradleProperty("NEXUS_MAVEN_URL")
        .orElse(providers.environmentVariable("NEXUS_MAVEN_URL"))
        .orNull

    if (!nexusMavenUrl.isNullOrBlank()) {
        maven(url = uri(nexusMavenUrl))
    }

    mavenCentral()
}

dependencies {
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

    implementation(libs.koin.core)
    implementation(libs.koin.logger.slf4j)
    implementation(libs.koin.ktor)

    implementation(libs.logback.classic)
    implementation(libs.org.jetbrains.kotlinx.serialization.json)
}
