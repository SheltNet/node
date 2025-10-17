package dev.meloda.shelt.node.service

import org.koin.logger.SLF4JLogger
import java.lang.management.ManagementFactory
import java.nio.file.Files
import java.nio.file.Path
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

enum class OSType {
    LINUX
}

class UptimeService(
    private val osType: OSType,
    private val logger: SLF4JLogger,
) {

    var xrayPid: Int? = null

    fun ktorUptime(): Duration {
        return ManagementFactory.getRuntimeMXBean().uptime.milliseconds
    }

    fun osUptime(): Duration {
        return when (osType) {
            OSType.LINUX -> osLinuxUptime()
        }
    }

    fun xrayUptime(): Duration {
        if (xrayPid == null) logger.debug("xrayPid is null. Searching by process")
        val processPid = if (xrayPid == null) {
            val pid = getPidByName("xray")
            if (pid == null) logger.error("processPid is null. Make sure that xray is working properly")
            pid
        } else null

        if (processPid == null) error("xray pid is null")

        return xrayUptimeByPid(xrayPid ?: processPid)
    }

    private fun xrayUptimeByPid(pid: Int): Duration {
        val stat = Files.readString(Path.of("/proc/$pid/stat")).trim().split("\\s+".toRegex())
        val startTicks = stat[21].toLong() // поле #22 (индекс 21): starttime в тиках с момента boot
        val hz = clockTicks()
        val startSinceBootSec = startTicks / hz
        val startEpochSec = bootTimeSeconds() + startSinceBootSec
        val nowSec = System.currentTimeMillis() / 1000
        return (nowSec - startEpochSec).seconds
    }

    private fun clockTicks(): Long = ProcessHandle.current().info().let {
        val p = ProcessBuilder("getconf", "CLK_TCK").start()
        p.inputStream.bufferedReader().readText().trim().toLong()
    }

    private fun bootTimeSeconds(): Long {
        val line = Files.readAllLines(Path.of("/proc/stat")).first { it.startsWith("btime") }
        return line.split("\\s+".toRegex())[1].toLong()
    }

    private fun getPidByName(processName: String = "xray"): Int? {
        val proc = ProcessBuilder("pidof", processName).start()
        val pid = proc.inputStream.bufferedReader().readText().trim()
        return pid.takeIf { it.isNotEmpty() }?.split(" ")?.first()?.toInt()
    }

    private fun osLinuxUptime(): Duration {
        val first = Files.readString(Path.of("/proc/uptime")).trim().split(" ")[0]
        return first.toDouble().seconds
    }
}
