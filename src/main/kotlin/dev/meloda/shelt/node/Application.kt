package dev.meloda.shelt.node

import dev.meloda.shelt.node.api.configureRouting
import dev.meloda.shelt.node.base.Controller
import dev.meloda.shelt.node.config.Environment
import dev.meloda.shelt.node.controller.MainController
import dev.meloda.shelt.node.plugin.*
import dev.meloda.shelt.node.service.ConfigService
import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.util.logging.KtorSimpleLogger
import org.koin.ktor.ext.get

val logger = KtorSimpleLogger("LOGGER")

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

    val configService = get<ConfigService>()
    configService.startXray()

    monitor.subscribe(ApplicationStopped) {
        configService.stopXray()
    }

    configureDefaultHeaders()
    configureCORS()
    configureCallId()
    configureContentNegotiation()
    configureAuthentication()

    val controllers: List<Controller> = listOf(
        get<MainController>()
    )
    configureRouting(controllers = controllers)
}
