package dev.meloda.shelt.node.plugin

import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.callid.CallId

fun Application.configureCallId() {
    install(CallId) {
        header("X-Request-Id")
        generate { java.util.UUID.randomUUID().toString() }
        verify { it.length in 8..64 }
    }
}
