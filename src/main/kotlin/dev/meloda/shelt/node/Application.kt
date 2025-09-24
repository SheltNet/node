package dev.meloda.shelt.node

import dev.meloda.shelt.node.api.configureRouting
import dev.meloda.shelt.node.api.httpPort
import dev.meloda.shelt.node.api.listenHost
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.server.plugins.callid.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.plugins.cors.routing.*
import io.ktor.server.plugins.defaultheaders.*
import kotlinx.serialization.json.Json

fun main() {
    embeddedServer(
        factory = Netty,
        configure = {
            connectors.add(
                EngineConnectorBuilder().apply {
                    host = listenHost
                    port = httpPort
                }
            )
        },
        module = Application::module
    ).start(wait = true)
}

fun Application.module() {
    install(DefaultHeaders) {
        header("X-Powered-By", "node-agent-ktor")
    }
    install(CORS) { anyHost() } // adjust in prod if needed
    install(CallId) {
        header("X-Request-Id")
        generate { java.util.UUID.randomUUID().toString() }
        verify { it.length in 8..64 }
    }
    install(ContentNegotiation) {
        json(
            Json {
                ignoreUnknownKeys = true
                prettyPrint = true
            }
        )
    }
    install(Authentication) {
        bearerHeader()
    }

    configureRouting()
}
