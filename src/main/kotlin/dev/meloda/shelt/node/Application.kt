package dev.meloda.shelt.node

import dev.meloda.shelt.node.api.configureRouting
import dev.meloda.shelt.node.config.Environment
import dev.meloda.shelt.node.plugin.*
import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*

fun main() {
    embeddedServer(
        factory = Netty,
        configure = {
            connectors.add(
                EngineConnectorBuilder().apply {
                    host = Environment.host
                    port = Environment.port
                }
            )
        },
        module = Application::module
    ).start(wait = true)
}

fun Application.module() {
    configureDI()
    configureDefaultHeaders()
    configureCORS()
    configureCallId()
    configureContentNegotiation()
    configureAuthentication()
    configureRouting()
}
