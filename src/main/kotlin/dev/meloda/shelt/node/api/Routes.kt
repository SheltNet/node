package dev.meloda.shelt.node.api

import dev.meloda.shelt.node.base.Controller
import dev.meloda.shelt.node.model.RoutesMountConfig
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.routing.*

fun Application.configureRouting(
    controllers: List<Controller>,
    config: RoutesMountConfig = RoutesMountConfig(),
) {
    routing {
        route(config.apiPrefix) {
            config.versions.forEach { v ->
                route("/$v") {
                    controllers.forEach { newController ->
                        val register: Route.() -> Unit = lambdaRoute@{
                            this@lambdaRoute.route(newController.basePath) {
                                newController.registerRoutes(this)
                            }
                        }

                        if (newController.requiresAuth) {
                            authenticate {
                                register()
                            }
                        } else {
                            register()
                        }
                    }
                }
            }
        }
    }
}
