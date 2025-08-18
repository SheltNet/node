package dev.meloda.shelt.node.service

import dev.meloda.shelt.node.util.Hash
import kotlinx.serialization.Serializable
import java.nio.file.Files
import java.nio.file.Path
import java.time.Instant
import java.time.format.DateTimeFormatter

@Serializable
data class ApplyResult(val currentSha: String, val prevSha: String?)

@Serializable
data class RollbackResult(val ok: Boolean, val restoredSha: String?)

class ConfigService(private val configPath: Path, private val keepVersions: Int, private val xrayBin: String) {

    private val runtimeDir = configPath.parent
    private val prevPath = runtimeDir.resolve("config.prev.json")
    private val candPath = runtimeDir.resolve("config.candidate.json")
    private val historyDir = runtimeDir.resolve(".history")
    private val accessLog = Path.of("/var/log/xray/access.log")
    private val errorLog = Path.of("/var/log/xray/error.log")

    init {
        Files.createDirectories(historyDir)
    }

    data class Status(
        val xrayUp: Boolean,
        val currentSha: String?,
        val prevSha: String?,
        val appliedAt: String?,
        val historyTail: List<String>,
    )

    fun status(): Status {
        val cur = readSafe(configPath)
        val prev = readSafe(prevPath)
        val curSha = cur?.let { Hash.sha256(it) }
        val prevSha = prev?.let { Hash.sha256(it) }
        val appliedAt = Files.getLastModifiedTime(configPath).toInstant().toString()
        val xrayUp = testConfig(configPath)
        val tail = Files.list(historyDir)
            .filter { Files.isRegularFile(it) }
            .sorted(Comparator.reverseOrder())
            .limit(5).map { it.fileName.toString() }.toList()
        return Status(xrayUp, curSha, prevSha, appliedAt, tail)
    }

    fun getCurrentConfig(): String {
        return Files.readString(configPath)
    }

    fun applyCandidate(rawJson: String): ApplyResult {
        // 1) write candidate
        Files.writeString(candPath, rawJson)
        // 2) validate with xray -test
        check(testConfig(candPath)) { "xray -test failed" }
        // 3) compute shas
        val candSha = Hash.sha256(rawJson)
        val prevSha = readSafe(configPath)?.let { Hash.sha256(it) }
        // 4) rotate current -> prev
        if (Files.exists(configPath)) Files.copy(
            configPath,
            prevPath,
            java.nio.file.StandardCopyOption.REPLACE_EXISTING
        )
        // 5) archive history
        val stamp = DateTimeFormatter.ISO_INSTANT.format(Instant.now())
        Files.copy(candPath, historyDir.resolve("$stamp-$candSha.json"))
        pruneHistory()
        // 6) promote candidate -> current
        Files.move(
            candPath,
            configPath,
            java.nio.file.StandardCopyOption.REPLACE_EXISTING,
            java.nio.file.StandardCopyOption.ATOMIC_MOVE
        )
        // 7) restart xray (simple MVP)
        restartXray()
        return ApplyResult(candSha, prevSha)
    }

    fun rollback(): RollbackResult {
        if (!Files.exists(prevPath)) return RollbackResult(false, null)
        val prevJson = Files.readString(prevPath)
        check(testConfig(prevPath)) { "prev config invalid" }
        Files.move(prevPath, configPath, java.nio.file.StandardCopyOption.REPLACE_EXISTING)
        restartXray()
        return RollbackResult(true, Hash.sha256(prevJson))
    }

    fun restartXray() {
//        runQuiet("/usr/bin/env", "sh", "-lc", "docker restart xray >/dev/null 2>&1 || true")
        restartXrayChild()
    }

    private fun restartXrayChild(): Boolean {
        try { Runtime.getRuntime().exec(arrayOf("pkill","-f","/usr/local/bin/xray")).waitFor() } catch (_: Exception) {}
        val bin = System.getenv("XRAY_BIN") ?: "/usr/local/bin/xray"
        val cfg = System.getenv("XRAY_CONFIG_PATH") ?: "/data/xray/current.json"
        val pb = ProcessBuilder(bin, "-config", cfg).redirectErrorStream(true)
        pb.start()
        return true
    }

    fun tailLogs(lines: Int): String {
//        val acc = if (Files.exists(accessLog)) run("/usr/bin/env", "sh", "-lc", "tail -n $lines ${accessLog}") else ""
//        val err = if (Files.exists(errorLog)) run("/usr/bin/env", "sh", "-lc", "tail -n $lines ${errorLog}") else ""
//        return "==== access.log ====\n$acc\n\n==== error.log ====\n$err"
        return ""
    }

    private fun pruneHistory() {
        val files = Files.list(historyDir).filter { Files.isRegularFile(it) }.sorted(Comparator.reverseOrder()).toList()
        files.drop(keepVersions).forEach { Files.deleteIfExists(it) }
    }

    private fun testConfig(path: Path): Boolean {
        return try {
            println("xray bin: $xrayBin; configPath: $path")
            run(xrayBin, "-test", "-config", "$path"); true
//            run("xray -test -config /etc$path"); true
//            run("/usr/bin/env", "sh", "-lc", "/etc/xray -test -config $path"); true
//            run("/usr/bin/env", "sh", "-lc", "$xrayBin -test -config $path"); true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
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

    private fun runQuiet(vararg cmd: String) {
        try {
            run(*cmd)
        } catch (_: Exception) {
        }
    }
}
