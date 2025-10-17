package dev.meloda.shelt.node.plugin

import dev.meloda.shelt.node.bearerHeader
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.auth.Authentication

fun Application.configureAuthentication() {
    install(Authentication) {
        bearerHeader()
    }
}
