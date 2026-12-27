package dev.meloda.shelt.node.plugin

import dev.meloda.shelt.node.config.Environment
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.auth.Authentication
import io.ktor.server.auth.UserIdPrincipal
import io.ktor.server.auth.bearer
import java.security.MessageDigest

fun Application.configureAuthentication() {
    install(Authentication) {
        bearer {
            authenticate { credential ->
                val valid = MessageDigest.isEqual(
                    Environment.nodeAccessToken.toByteArray(),
                    credential.token.toByteArray(),
                )

                if (valid) UserIdPrincipal("node") else null
            }
        }
    }
}
