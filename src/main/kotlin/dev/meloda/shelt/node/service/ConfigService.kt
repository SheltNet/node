package dev.meloda.shelt.node.service

import dev.meloda.shelt.node.config.Environment
import dev.meloda.shelt.node.extensions.sha256
import dev.meloda.shelt.node.logger
import dev.meloda.shelt.node.model.*
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.concurrent.TimeUnit
import kotlin.time.DurationUnit

class ConfigService(
    private val uptimeService: UptimeService,
    private val json: Json,
) {
    private val nodeId: String = Environment.nodeId
    private val xrayConfigPath: Path = Environment.xrayConfigPath
    private val keepVersions: Int = Environment.keepVersions
    private val xrayBin: String = Environment.xrayBin
    private val xrayServer: String = Environment.xraySystemServer
    private val xrayTimeout: Long = Environment.xrayTimeout
    private val runtimeDir = xrayConfigPath.parent
    private val previousPath = runtimeDir.resolve("config.prev.json")
    private val candidatePath = runtimeDir.resolve("config.candidate.json")
    private val dryRunPath = runtimeDir.resolve("config.dryrun.json")
    private val historyDir = runtimeDir.resolve(".history")
    private val accessLog = Environment.xrayLogDir.resolve("access.log")
    private val errorLog = Environment.xrayLogDir.resolve("error.log")

    @Volatile
    private var xrayProcess: Process? = null

    @Volatile
    private var xrayVersion: String? = null

    init {
        Files.createDirectories(historyDir)
    }

    fun status(): StatusResponse {
        val currentConfig = readSafe(xrayConfigPath)
        val previousConfig = readSafe(previousPath)
        val currentSha = currentConfig?.sha256()
        val previousSha = previousConfig?.sha256()

        val appliedAt = runCatching {
            Files.getLastModifiedTime(xrayConfigPath)
                .toInstant()
                .toString()
        }.getOrNull()

        val xrayUp = isXrayAlive()

        val tail = Files.list(historyDir).use { stream ->
            stream
                .filter(Files::isRegularFile)
                .sorted(Comparator.reverseOrder())
                .limit(5)
                .map { it.fileName.toString() }
                .toList()
        }

        return StatusResponse(
            nodeId = nodeId,
            xrayUp = xrayUp,
            xrayVersion = xrayVersion,
            currentSha = currentSha,
            prevSha = previousSha,
            appliedAt = appliedAt,
            historyTail = tail
        )
    }

    fun getCurrentConfig(): String {
        return Files.readString(xrayConfigPath)
    }

    fun dryRun(rawJson: String): Boolean {
        Files.writeString(dryRunPath, rawJson)
        return testConfig(dryRunPath)
    }

    @Synchronized
    fun applyCandidate(rawJson: String, configSha256: String?): ApplyResult {
        val prevSha = readSafe(xrayConfigPath)?.sha256()
        if (configSha256 != null && prevSha == configSha256) {
            return ApplyResult(
                applied = false,
                currentSha = configSha256,
                prevSha = prevSha
            )
        }

        val candidateSha = rawJson.sha256()
        if (candidateSha == prevSha) {
            return ApplyResult(
                applied = false,
                currentSha = candidateSha,
                prevSha = prevSha
            )
        }

        Files.writeString(candidatePath, rawJson)
        check(testConfig(candidatePath)) { "xray -test failed" }

        if (Files.exists(xrayConfigPath)) {
            Files.copy(
                xrayConfigPath,
                previousPath,
                StandardCopyOption.REPLACE_EXISTING
            )
        }

        val stamp = Clock.System.now().toString()
        Files.copy(candidatePath, historyDir.resolve("$stamp-$candidateSha.json"))
        pruneHistory()
        Files.move(
            candidatePath,
            xrayConfigPath,
            StandardCopyOption.REPLACE_EXISTING,
            StandardCopyOption.ATOMIC_MOVE
        )
        restartXray()
        return ApplyResult(
            applied = true,
            currentSha = candidateSha,
            prevSha = prevSha
        )
    }

    @Synchronized
    fun rollback(): RollbackResult {
        if (!Files.exists(previousPath)) return RollbackResult(false, null)

        val previousJson = Files.readString(previousPath)

        check(testConfig(previousPath)) { "prev config invalid" }

        Files.move(previousPath, xrayConfigPath, StandardCopyOption.REPLACE_EXISTING)

        restartXray()
        return RollbackResult(true, previousJson.sha256())
    }

    @Synchronized
    fun startXray() {
        logger.info("Starting xray")

        xrayVersion = runQuiet(xrayBin, "-version")
            ?.let { Regex("""Xray\s+([\d.]+)""").find(it)?.groupValues?.get(1) }

        if (!Files.exists(xrayConfigPath)) {
            logger.info("Xray config does not exist, skipping startup")
            return
        }

        if (isXrayAlive()) {
            logger.info("Xray is already running")
            return
        }

        val process = ProcessBuilder(
            xrayBin,
            "-config",
            xrayConfigPath.toString()
        )
            .redirectOutput(ProcessBuilder.Redirect.INHERIT)
            .redirectError(ProcessBuilder.Redirect.INHERIT)
            .start()

        xrayProcess = process
        uptimeService.xrayPid = process.pid().toInt()

        logger.info("Xray started with pid=${process.pid()}")
    }

    @Synchronized
    fun stopXray() {
        logger.info("Stopping xray")

        val process = xrayProcess ?: return

        if (isXrayAlive()) {
            process.destroy()

            if (!process.waitFor(5, TimeUnit.SECONDS)) {
                process.destroyForcibly()
                process.waitFor()
            }
        }

        xrayProcess = null
        uptimeService.xrayPid = null

        logger.info("Xray stopped")
    }

    @Synchronized
    fun restartXray() {
        stopXray()
        startXray()
    }

    fun tailLogs(lines: Int): String {
        val access = if (Files.exists(accessLog)) run("/usr/bin/env", "sh", "-lc", "tail -n $lines $accessLog") else ""
        val error = if (Files.exists(errorLog)) run("/usr/bin/env", "sh", "-lc", "tail -n $lines $errorLog") else ""
        return "==== access.log ====\n$access\n\n==== error.log ====\n$error"
    }

    fun stats(inboundTag: String, withReset: Boolean): StatsResponse {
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
        if (!isXrayAlive()) return null

        val cmd = buildList {
            add(xrayBin)
            add("api")
            add("statsquery")
            add("--server=$xrayServer")

            if (withReset) {
                add("-reset")
            }
        }

        val process = ProcessBuilder(cmd)
            .redirectErrorStream(true)
            .start()

        val finished = process.waitFor(xrayTimeout, TimeUnit.MILLISECONDS)

        if (!finished) {
            process.destroyForcibly()
            process.waitFor()
            return null
        }

        val output = process.inputStream
            .bufferedReader()
            .readText()

        if (process.exitValue() != 0) {
            return null
        }

        return output
    }

    private fun reduceAllQueryStats(jsonStr: String, inboundTag: String, nodeId: String): StatsResponse {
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

        return StatsResponse(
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
        val files = Files.list(historyDir).use { stream ->
            stream
                .filter(Files::isRegularFile)
                .sorted(Comparator.reverseOrder())
                .toList()
        }

        files.drop(keepVersions).forEach(Files::deleteIfExists)
    }

    private fun testConfig(path: Path): Boolean {
        return try {
            run(xrayBin, "-test", "-config", "$path"); true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    private fun isXrayAlive(): Boolean {
        return xrayProcess?.isAlive == true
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
