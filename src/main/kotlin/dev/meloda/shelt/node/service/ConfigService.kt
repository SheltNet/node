package dev.meloda.shelt.node.service

import dev.meloda.shelt.node.extensions.sha256
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.BufferedReader
import java.net.Socket
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.concurrent.TimeUnit
import kotlin.time.DurationUnit

data class ApplyResult(
    val applied: Boolean,
    val currentSha: String,
    val prevSha: String?,
)

@Serializable
data class RollbackResult(val ok: Boolean, val restoredSha: String?)

@Serializable
private data class StatIn(val name: String, val value: Long? = null)

@Serializable
private data class StatsQueryResponse(val stat: List<StatIn> = emptyList())

@Serializable
data class UserUsage(
    val id: String,
    val uplink: Long,
    val downlink: Long,
)

@Serializable
data class InboundUsage(
    val tag: String,
    val uplink: Long,
    val downlink: Long,
)

@Serializable
data class StatsOut(
    val nodeId: String,
    val ts: String,
    val inbound: InboundUsage,
    val users: List<UserUsage>,
)

@Serializable
data class UptimeResponse(
    val system: Long,
    val node: Long,
    val xray: Long,
)

class ConfigService(
    private val nodeId: String,
    private val configPath: Path,
    private val keepVersions: Int,
    private val xrayBin: String,
    private val xrayServer: String,
    private val xrayTimeout: Long,

    private val uptimeService: UptimeService,
) {
    private val json: Json = Json { ignoreUnknownKeys = true }

    private val runtimeDir = configPath.parent
    private val prevPath = runtimeDir.resolve("config.prev.json")
    private val candidatePath = runtimeDir.resolve("config.candidate.json")
    private val historyDir = runtimeDir.resolve(".history")
    private val accessLog = Path.of("/var/log/xray/access.log")
    private val errorLog = Path.of("/var/log/xray/error.log")

    init {
        Files.createDirectories(historyDir)
    }

    data class Status(
        val xrayUp: Boolean,
        val xrayVersion: String?,
        val currentSha: String?,
        val prevSha: String?,
        val appliedAt: String?,
        val historyTail: List<String>,
    )

    fun status(): Status {
        val cur = readSafe(configPath)
        val prev = readSafe(prevPath)
        val curSha = cur?.sha256()
        val prevSha = prev?.sha256()
        val appliedAt = Files.getLastModifiedTime(configPath).toInstant().toString()
        val xrayUp = isXrayAlive()
        val xrayVersion = runQuiet(xrayBin, "-version")
            ?.let { Regex("""Xray\s+([\d.]+)""").find(it)?.groupValues?.get(1) }

        val tail = Files.list(historyDir)
            .filter { Files.isRegularFile(it) }
            .sorted(Comparator.reverseOrder())
            .limit(5)
            .map { it.fileName.toString() }
            .toList()

        return Status(
            xrayUp = xrayUp,
            xrayVersion = xrayVersion,
            currentSha = curSha,
            prevSha = prevSha,
            appliedAt = appliedAt,
            historyTail = tail
        )
    }

    fun getCurrentConfig(): String {
        return Files.readString(configPath)
    }

    fun applyCandidate(rawJson: String): ApplyResult {
        // 1) write candidate
        Files.writeString(candidatePath, rawJson)
        // 2) validate with xray -test
        check(testConfig(candidatePath)) { "xray -test failed" }
        // 3) compute shas
        val candSha = rawJson.sha256()
        val prevSha = readSafe(configPath)?.sha256()

        if (candSha == prevSha) {
            return ApplyResult(
                applied = false,
                currentSha = candSha,
                prevSha = prevSha
            )
        }

        // 4) rotate current -> prev
        if (Files.exists(configPath)) {
            Files.copy(
                configPath,
                prevPath,
                StandardCopyOption.REPLACE_EXISTING
            )
        }
        // 5) archive history
//        val stamp = DateTimeFormatter.ISO_INSTANT.format(Instant.now())
        val stamp = Clock.System.now().toString()
        Files.copy(candidatePath, historyDir.resolve("$stamp-$candSha.json"))
        pruneHistory()
        // 6) promote candidate -> current
        Files.move(
            candidatePath,
            configPath,
            StandardCopyOption.REPLACE_EXISTING,
            StandardCopyOption.ATOMIC_MOVE
        )
        // 7) restart xray (simple MVP)
        restartXray()
        return ApplyResult(
            applied = true,
            currentSha = candSha,
            prevSha = prevSha
        )
    }

    fun rollback(): RollbackResult {
        if (!Files.exists(prevPath)) return RollbackResult(false, null)
        val prevJson = Files.readString(prevPath)
        check(testConfig(prevPath)) { "prev config invalid" }
        Files.move(prevPath, configPath, StandardCopyOption.REPLACE_EXISTING)
        restartXray()
        return RollbackResult(true, prevJson.sha256())
    }

    fun restartXray() {
        restartXrayChild()
    }

    private fun restartXrayChild(): Boolean {
        try {
            Runtime.getRuntime().exec(arrayOf("pkill", "-f", "/usr/local/bin/xray")).waitFor()
        } catch (_: Exception) {
        }
        val bin = System.getenv("XRAY_BIN") ?: "/usr/local/bin/xray"
        val cfg = System.getenv("XRAY_CONFIG_PATH") ?: "/data/xray/current.json"
        val pb = ProcessBuilder(bin, "-config", cfg).redirectErrorStream(true)
        val xrayPid = pb.start().pid().toInt()
        uptimeService.xrayPid = xrayPid
        return true
    }

    fun tailLogs(lines: Int): String {
        val acc = if (Files.exists(accessLog)) run("/usr/bin/env", "sh", "-lc", "tail -n $lines $accessLog") else ""
        val err = if (Files.exists(errorLog)) run("/usr/bin/env", "sh", "-lc", "tail -n $lines $errorLog") else ""
        return "==== access.log ====\n$acc\n\n==== error.log ====\n$err"
    }

    fun stats(inboundTag: String, withReset: Boolean): StatsOut {
        check(inboundTag.isNotEmpty()) { "inbound must not be empty" }
        val rawStats = checkNotNull(runStatsQuery(withReset)) { "xray query failed" }
        return reduceAllQueryStats(rawStats, inboundTag, nodeId)
    }

    fun uptime(): UptimeResponse {
        val osUptime = uptimeService.osUptime()
        val nodeUptime = uptimeService.ktorUptime()
        val xrayUptime = uptimeService.xrayUptime()

        return UptimeResponse(
            system = osUptime.toLong(DurationUnit.MILLISECONDS),
            node = nodeUptime.toLong(DurationUnit.MILLISECONDS),
            xray = xrayUptime.toLong(DurationUnit.MILLISECONDS)
        )
    }

    private fun runStatsQuery(withReset: Boolean): String? {
        val cmd = listOf(
            xrayBin,
            "api",
            "statsquery",
            "--server=${xrayServer}",
            if (withReset) "-reset" else ""
        ).filter { it.trim().isNotBlank() }

        val p = ProcessBuilder(cmd).redirectErrorStream(true).start()
        p.waitFor(xrayTimeout, TimeUnit.MILLISECONDS)
        if (p.isAlive) {
            p.destroyForcibly()
            return null
        }
        if (p.exitValue() != 0) return null
        return p.inputStream.bufferedReader().use(BufferedReader::readText)
    }

    private fun reduceAllQueryStats(jsonStr: String, inboundTag: String, nodeId: String): StatsOut {
        val parsed = json.decodeFromString<StatsQueryResponse>(jsonStr)

        var inUp = 0L
        var inDown = 0L
        val usersMap = linkedMapOf<String, Pair<Long, Long>>() // id -> (up,down)

        for (s in parsed.stat) {
            val value = s.value ?: 0L
            val parts = s.name.split(">>>")
            if (parts.size < 4) continue
            when (parts[0]) {
                "user" -> {
                    if (parts[2] == "traffic") {
                        val id = parts[1]
                        val dir = parts[3]
                        val prev = usersMap[id] ?: (0L to 0L)
                        usersMap[id] = if (dir == "uplink") (value to prev.second) else (prev.first to value)
                    }
                }

                "inbound" -> {
                    if (parts[1] == inboundTag && parts[2] == "traffic") {
                        if (parts[3] == "uplink") inUp = value
                        if (parts[3] == "downlink") inDown = value
                    }
                }
            }
        }

        val users = usersMap.map { (id, p) -> UserUsage(id, p.first, p.second) }

        return StatsOut(
            nodeId = nodeId,
            ts = Instant.fromEpochMilliseconds(Clock.System.now().toEpochMilliseconds()).toString(),
            inbound = InboundUsage(
                tag = inboundTag,
                uplink = inUp,
                downlink = inDown
            ),
            users = users
        )
    }

    private fun pruneHistory() {
        val files = Files.list(historyDir).filter { Files.isRegularFile(it) }.sorted(Comparator.reverseOrder()).toList()
        files.drop(keepVersions).forEach { Files.deleteIfExists(it) }
    }

    private fun testConfig(path: Path): Boolean {
        return try {
            run(xrayBin, "-test", "-config", "$path"); true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    private fun isXrayAlive(): Boolean =
        try {
            Socket("127.0.0.1", 443).use { true }
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }

    private fun readSafe(p: Path): String? = try {
        Files.readString(p)
    } catch (_: Exception) {
        null
    }

    private fun run(vararg cmd: String): String {
        val pb = ProcessBuilder(*cmd)
        val proc = pb.redirectErrorStream(true).start()
        val text = proc.inputStream.bufferedReader().readText()
        val code = proc.waitFor()
        if (code != 0) error("Command failed: ${cmd.joinToString(" ")} => $code\n$text")
        return text
    }

    private fun runQuiet(vararg cmd: String): String? {
        return try {
            run(*cmd)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}
