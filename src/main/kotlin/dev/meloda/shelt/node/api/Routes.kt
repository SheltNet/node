package dev.meloda.shelt.node.api

import dev.meloda.shelt.node.service.ConfigService
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import kotlinx.serialization.Serializable
import java.nio.file.Path

val token: String = System.getenv("NODE_AGENT_TOKEN") ?: "dev-token"
private val nodeId: String = System.getenv("NODE_ID") ?: "node-unknown"
private val xrayConfigPath: Path = Path.of(System.getenv("CONF_DIR")?.plus("/config.json") ?: "/data/xray/config.json")
private val keepVersions: Int = (System.getenv("KEEP_VERSIONS") ?: "10").toInt()
private val xrayBin: String = System.getenv("XRAY_BIN") ?: "/usr/local/bin/xray"

@Serializable
data class ApplyResp(val applied: Boolean, val sha: String, val prevSha: String? = null)

@Serializable
data class RollbackResp(val ok: Boolean, val restoredSha: String?)

@Serializable
data class HealthResp(val ok: Boolean, val node_id: String)

@Serializable
data class StatusResp(
    val node_id: String,
    val xray_up: Boolean,
    val current_sha: String?,
    val applied_at: String?,
    val prev_sha: String?,
    val history_tail: List<String>,
)

fun Application.routes() {
    val svc = ConfigService(xrayConfigPath, keepVersions, xrayBin)

    routing {
        get("/v1/health") { call.respond(HealthResp(ok = true, node_id = nodeId)) }

        authenticate {
            get("/v1/status") {
                val st = svc.status()
                call.respond(
                    StatusResp(
                        node_id = nodeId,
                        xray_up = st.xrayUp,
                        current_sha = st.currentSha,
                        applied_at = st.appliedAt,
                        prev_sha = st.prevSha,
                        history_tail = st.historyTail
                    )
                )
            }

//            intercept(ApplicationCallPipeline.Plugins) {
//                val auth = call.request.headers[HttpHeaders.Authorization]
//                if (token.isNotBlank()) {
//                    if (auth != "Bearer $token") {
//                        call.respond(HttpStatusCode.Unauthorized, "Unauthorized")
//                        finish()
//                    }
//                }
//            }

            post("/v1/config") {
                val body = call.receiveText()
                val res = svc.applyCandidate(body)
                call.respond(ApplyResp(applied = true, sha = res.currentSha, prevSha = res.prevSha))
            }

            get("/v1/config") {
                call.respondText(contentType = ContentType.Application.Json) {
                    svc.getCurrentConfig()
                }
            }

            post("/v1/rollback") {
                val rb = svc.rollback()
                call.respond(RollbackResp(ok = rb.ok, restoredSha = rb.restoredSha))
            }

            get("/v1/logs") {
                val lines = call.request.queryParameters["lines"]?.toIntOrNull() ?: 200
                call.respondText(svc.tailLogs(lines))
            }

            post("/v1/control") {
                when (call.request.queryParameters["op"]) {
                    "restart" -> {
                        svc.restartXray()
                        call.respond(mapOf("ok" to true))
                    }

                    else -> call.respond(HttpStatusCode.BadRequest, "Unknown op")
                }
            }
        }
    }
}
