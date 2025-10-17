package dev.meloda.shelt.node.plugin

import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.defaultheaders.DefaultHeaders

fun Application.configureDefaultHeaders() {
    install(DefaultHeaders) {
        header("X-Powered-By", "node-agent-ktor")
    }
}
