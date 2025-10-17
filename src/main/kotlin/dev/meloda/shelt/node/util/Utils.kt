package dev.meloda.shelt.node.util

import java.io.File

object Utils {
    fun isRunningInDocker(): Boolean {
        if (System.getenv("IS_DOCKER") == "true") return true
        if (File("/.dockerenv").exists()) return true
        return try {
            val cgroup = File("/proc/1/cgroup").readText()
            cgroup.contains("docker") ||
                    cgroup.contains("kubepods") ||
                    cgroup.contains("containerd")
        } catch (_: Exception) {
            false
        }
    }
}
