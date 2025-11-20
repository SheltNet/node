package dev.meloda.shelt.node.controller

import dev.meloda.shelt.node.base.Controller
import dev.meloda.shelt.node.config.Environment
import dev.meloda.shelt.node.model.*
import dev.meloda.shelt.node.service.ConfigService
import io.ktor.http.*
import io.ktor.server.auth.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

class MainController(private val configService: ConfigService) : Controller {
    override val basePath: String = "/"
    override val requiresAuth: Boolean = false

    override fun Route.applyRoutes() {
        installValidation()

        get("health") {
            call.respond(
                HealthResponse(
                    ok = true,
                    nodeId = Environment.nodeId
                )
            )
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

            route("config") {
                post {
                    val body = call.receiveText()
                    val configSha256 = call.request.headers["X-Config-SHA256"]

                    val applyResult = configService.applyCandidate(
                        rawJson = body,
                        configSha256 = configSha256
                    )

                    call.respond(
                        ConfigApplyResponse(
                            applied = applyResult.applied,
                            sha = applyResult.currentSha,
                            prevSha = applyResult.prevSha
                        )
                    )
                }

                post("dry") {
                    val body = call.receiveText()
                    val dryRunResult = configService.dryRun(body)
                    call.respond(mapOf("ok" to dryRunResult))
                }

                get {
                    call.respondText(contentType = ContentType.Application.Json) {
                        configService.getCurrentConfig()
                    }
                }
            }

            post("rollback") {
                val rollbackResult = configService.rollback()
                call.respond(
                    ConfigRollbackResponse(
                        ok = rollbackResult.ok,
                        restoredSha = rollbackResult.restoredSha
                    )
                )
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
                val op = call.request.queryParameters["op"]
                when (
                    try {
                        op?.let(ControlOperation::valueOf)
                    } catch (_: Exception) {
                        null
                    }
                ) {
                    ControlOperation.START -> configService.startXray()
                    ControlOperation.STOP -> configService.stopXray()
                    ControlOperation.RESTART -> configService.restartXray()
                    else -> call.respond(HttpStatusCode.BadRequest, "Unknown operation: $op")
                }
                call.respond(mapOf("ok" to true))
            }
        }
    }
}
