package dev.meloda.shelt.node.api

import dev.meloda.shelt.node.config.Environment
import dev.meloda.shelt.node.model.*
import dev.meloda.shelt.node.service.ConfigService
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import org.koin.ktor.ext.get

fun Application.configureRouting(
    config: RoutesMountConfig = RoutesMountConfig(),
    configService: ConfigService = get(),
) {
    routing {
        route(config.apiPrefix) {
            config.versions.forEach { v ->
                route("/$v") {
                    get("health") {
                        call.respond(HealthResponse(ok = true, nodeId = Environment.nodeId))
                    }

                    authenticate {
                        get("status") {
                            val status = configService.status()
                            call.respond(
                                StatusResponse(
                                    nodeId = Environment.nodeId,
                                    xrayUp = status.xrayUp,
                                    xrayVersion = status.xrayVersion,
                                    currentSha = status.currentSha,
                                    appliedAt = status.appliedAt,
                                    prevSha = status.prevSha,
                                    historyTail = status.historyTail
                                )
                            )
                        }

                        post("config") {
                            val body = call.receiveText()
                            val applyResult = configService.applyCandidate(body)
                            call.respond(
                                ConfigApplyResponse(
                                    applied = applyResult.applied,
                                    sha = applyResult.currentSha,
                                    prevSha = applyResult.prevSha
                                )
                            )
                        }

                        get("config") {
                            call.respondText(contentType = ContentType.Application.Json) {
                                configService.getCurrentConfig()
                            }
                        }

                        post("rollback") {
                            val rb = configService.rollback()
                            call.respond(ConfigRollbackResponse(ok = rb.ok, restoredSha = rb.restoredSha))
                        }

                        get("logs") {
                            val lines = call.request.queryParameters["lines"]?.toIntOrNull() ?: 200
                            call.respondText(configService.tailLogs(lines))
                        }

                        get("stats") {
                            val inboundTag =
                                call.request.queryParameters["inbound"] ?: Environment.xrayDefaultInboundTag
                            val withReset: Boolean = call.request.queryParameters["withReset"]?.toBoolean() ?: false
                            val stats = configService.stats(inboundTag, withReset)
                            call.respond(stats)
                        }

                        get("uptime") {
                            val uptime = configService.uptime()
                            call.respond(uptime)
                        }

                        post("control") {
                            when (call.request.queryParameters["op"]) {
                                "restart" -> {
                                    configService.restartXray()
                                    call.respond(mapOf("ok" to true))
                                }

                                else -> call.respond(HttpStatusCode.BadRequest, "Unknown op")
                            }
                        }
                    }
                }
            }
        }
    }
}
