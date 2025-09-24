package dev.meloda.shelt.node.api

import dev.meloda.shelt.node.RoutesMountConfig
import dev.meloda.shelt.node.service.ConfigService
import dev.meloda.shelt.node.service.OSType
import dev.meloda.shelt.node.service.UptimeService
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.serialization.Serializable
import java.nio.file.Path

val httpPort: Int = System.getenv("HTTP_PORT")?.toIntOrNull() ?: 8081
val listenHost: String = System.getenv("LISTEN_HOST") ?: "0.0.0.0"
val token: String = System.getenv("NODE_AGENT_TOKEN") ?: "dev-token"
private val nodeId: String = System.getenv("NODE_ID") ?: "node-unknown"
private val xrayConfigPath: Path = Path.of(System.getenv("CONF_DIR")?.plus("/config.json") ?: "/data/xray/config.json")
private val keepVersions: Int = (System.getenv("KEEP_VERSIONS") ?: "10").toInt()
private val xrayBin: String = System.getenv("XRAY_BIN") ?: "/usr/local/bin/xray"
private val xrayServer: String = System.getenv("XRAY_SYSTEM_SERVER") ?: "127.0.0.1:10085"
private val xrayTimeout: Long = (System.getenv("XRAY_TIMEOUT") ?: "4000").toLong()
private val xrayDefaultInboundTag: String = System.getenv("XRAY_DEFAULT_INBOUND_TAG") ?: "vless-reality"

@Serializable
data class ApplyResp(
    val applied: Boolean,
    val sha: String,
    val prevSha: String? = null,
)

@Serializable
data class RollbackResp(
    val ok: Boolean,
    val restoredSha: String?,
)

@Serializable
data class HealthResponse(
    val ok: Boolean,
    val nodeId: String,
)

@Serializable
data class StatusResp(
    val nodeId: String,
    val xrayUp: Boolean,
    val xrayVersion: String?,
    val currentSha: String?,
    val appliedAt: String?,
    val prevSha: String?,
    val historyTail: List<String>,
)

fun Application.configureRouting(
    config: RoutesMountConfig = RoutesMountConfig(),
) {
    val uptimeService = UptimeService(
        osType = OSType.LINUX,
        logger = log
    )

    val configService = ConfigService(
        nodeId = nodeId,
        configPath = xrayConfigPath,
        keepVersions = keepVersions,
        xrayBin = xrayBin,
        xrayServer = xrayServer,
        xrayTimeout = xrayTimeout,
        uptimeService = uptimeService
    )

    routing {
        route(config.apiPrefix) {
            config.versions.forEach { v ->
                route("/$v") {
                    get("health") { call.respond(HealthResponse(ok = true, nodeId = nodeId)) }

                    authenticate {
                        get("status") {
                            val status = configService.status()
                            call.respond(
                                StatusResp(
                                    nodeId = nodeId,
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
                                ApplyResp(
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
                            call.respond(RollbackResp(ok = rb.ok, restoredSha = rb.restoredSha))
                        }

                        get("logs") {
                            val lines = call.request.queryParameters["lines"]?.toIntOrNull() ?: 200
                            call.respondText(configService.tailLogs(lines))
                        }

                        get("stats") {
                            val inboundTag = call.request.queryParameters["inbound"] ?: xrayDefaultInboundTag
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
