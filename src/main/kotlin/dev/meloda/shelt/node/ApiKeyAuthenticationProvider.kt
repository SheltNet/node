package dev.meloda.shelt.node

import dev.meloda.shelt.node.config.Environment
import io.ktor.server.auth.*

class ApiKeyAuthenticationProvider internal constructor(config: Config = Config()) : AuthenticationProvider(config) {

    override suspend fun onAuthenticate(context: AuthenticationContext) {
        val headers = context.call.request.headers
        if (!headers.contains(HEADER_TAG) || headers[HEADER_TAG] != "Bearer ${Environment.nodeAccessToken}") {
            throw IllegalArgumentException("Wrong token. F off")
        }
    }

    class Config internal constructor(name: String? = null) : AuthenticationProvider.Config(name)

    companion object {
        private const val HEADER_TAG = "Authorization"
    }
}

fun AuthenticationConfig.bearerHeader(
    name: String? = null,
    configure: ApiKeyAuthenticationProvider.Config.() -> Unit = {},
) {
    val provider = ApiKeyAuthenticationProvider(ApiKeyAuthenticationProvider.Config(name).apply(configure))
    register(provider)
}
