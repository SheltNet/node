package dev.meloda.shelt.node

import dev.meloda.shelt.node.api.routes
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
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
//                    host = ""
                    port = 8081
                }
            )
        },
        module = Application::module
    ).start(wait = true)
}

fun Application.module() {
    install(DefaultHeaders) {
//        HtmlStyle.header("X-Powered-By", "node-agent-ktor")
        header("X-Powered-By", "node-agent-ktor")
    }
    install(CORS) { anyHost() } // adjust in prod if needed
    install(CallId) {
        header("X-Request-Id")
//        HtmlStyle.header("X-Request-Id")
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

    routes()
}
