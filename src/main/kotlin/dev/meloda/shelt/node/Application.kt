package dev.meloda.shelt.node

import dev.meloda.shelt.node.api.configureRouting
import dev.meloda.shelt.node.base.Controller
import dev.meloda.shelt.node.config.Environment
import dev.meloda.shelt.node.controller.MainController
import dev.meloda.shelt.node.model.OSType
import dev.meloda.shelt.node.plugin.*
import dev.meloda.shelt.node.service.ConfigService
import dev.meloda.shelt.node.service.UptimeService
import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.util.logging.*
import kotlinx.serialization.json.Json

val logger = KtorSimpleLogger("NODE_LOGGER")

fun main() {
    Environment.nodeAccessToken

    embeddedServer(
        factory = Netty,
        configure = {
            connectors.add(
                EngineConnectorBuilder().apply {
                    host = Environment.apiHost
                    port = Environment.apiPort
                }
            )
        },
        module = Application::module
    ).start(wait = true)
}

fun Application.module() {
    val uptimeService = UptimeService(OSType.LINUX)
    val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = true
        prettyPrint = false
    }

    val configService = ConfigService(uptimeService, json)
    configService.startXray()

    monitor.subscribe(ApplicationStopped) {
        configService.stopXray()
    }

    configureDefaultHeaders()
    configureCORS()
    configureCallId()
    configureContentNegotiation(json)
    configureAuthentication()

    val controllers: List<Controller> = listOf(
        MainController(configService)
    )
    configureRouting(controllers = controllers)
}
