package dev.meloda.shelt.node.extensions

import java.security.MessageDigest

fun String.sha256(): String {
    val md = MessageDigest.getInstance("SHA-256")
    val bytes = md.digest(this.toByteArray())
    return bytes.joinToString("") { byte -> "%02x".format(byte) }
}

fun getEnvOrThrow(name: String): String = System.getenv(name)

fun getEnvOrNull(name: String): String? = runCatching {
    getEnvOrThrow(name)
}.fold(
    onSuccess = { env -> env },
    onFailure = { null }
)

fun getEnvOrElse(name: String, defaultValue: () -> String): String = getEnvOrNull(name) ?: defaultValue()

fun <T> MutableList<T>.addIf(element: T, condition: () -> Boolean) {
    if (condition.invoke()) add(element)
}
