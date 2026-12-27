package dev.meloda.shelt.node.config

import dev.meloda.shelt.node.extensions.getEnvOrNull
import dev.meloda.shelt.node.util.Utils
import java.io.File
import java.nio.file.Path
import java.util.Properties

object Environment {

    val isInDocker = Utils.isRunningInDocker()
    val projectFolder: String = if (isInDocker) "" else System.getProperty("user.dir")
    val configFolder: String = "$projectFolder/config"

    private val properties: Properties? by lazy {
        val configPropertiesFile = File("${configFolder}/config.properties")
        if (configPropertiesFile.exists()) {
            Properties().apply { load(configPropertiesFile.inputStream()) }
        } else {
            null
        }
    }

    val apiHost: String by lazy {
        get("HOST", "0.0.0.0")
    }

    val apiPort: Int by lazy {
        get("PORT", 8081)
    }

    val nodeAccessToken: String by lazy {
        require<String>("NODE_AGENT_TOKEN").also {
            require(it.isNotBlank()) {
                "NODE_AGENT_TOKEN must not be blank"
            }
        }
    }

    val nodeId: String by lazy {
        get("NODE_ID", "node-unknown")
    }

    val keepVersions: Int by lazy {
        get("KEEP_VERSIONS", 10)
    }

    val xrayBin: String by lazy {
        get("XRAY_BIN", "/usr/local/bin/xray")
    }

    val xrayLogDir: Path by lazy {
        Path.of(get("XRAY_LOG_DIR", "/var/log/xray"))
    }

    val xrayConfigPath: Path by lazy {
        Path.of("${get("CONF_DIR", "/data/xray")}/config.json")
    }

    val xraySystemServer: String by lazy {
        get("XRAY_SYSTEM_SERVER", "127.0.0.1:10085")
    }

    val xrayTimeout: Long by lazy {
        get("XRAY_TIMEOUT", 4000)
    }

    val xrayDefaultInboundTag: String by lazy {
        get("XRAY_DEFAULT_INBOUND_TAG", "vless-reality")
    }

    private inline fun <reified T> require(key: String): T {
        return requireNotNull(get(key)) {
            "No $key was defined in environment"
        }
    }

    private inline fun <reified T> get(key: String, defaultValue: T): T {
        return get(key) ?: defaultValue
    }

    private inline fun <reified T> get(key: String): T? {
        return when (val clazz = T::class) {
            String::class -> {
                properties?.getProperty(key) ?: getEnvOrNull(key)
            }

            Boolean::class -> {
                properties?.getProperty(key)?.toBooleanStrictOrNull() ?: getEnvOrNull(key)?.toBooleanStrictOrNull()
            }

            Int::class -> {
                properties?.getProperty(key)?.toIntOrNull() ?: getEnvOrNull(key)?.toIntOrNull()
            }

            Long::class -> {
                properties?.getProperty(key)?.toLongOrNull() ?: getEnvOrNull(key)?.toLongOrNull()
            }

            else -> throw IllegalArgumentException("Unsupported class $clazz")
        } as? T?
    }
}
