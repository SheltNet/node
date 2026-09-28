package dev.meloda.shelt.node.service

import dev.meloda.shelt.node.logger
import dev.meloda.shelt.node.model.OSType
import java.lang.management.ManagementFactory
import java.nio.file.Files
import java.nio.file.Path
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class UptimeService(private val osType: OSType) {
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
        xrayPid?.let { pid -> return xrayUptimeByPid(pid) }
        logger.debug("xrayPid is null. Searching by process")
        error("xray pid is null")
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

    private fun osLinuxUptime(): Duration {
        val first = Files.readString(Path.of("/proc/uptime")).trim().split(" ")[0]
        return first.toDouble().seconds
    }
}
