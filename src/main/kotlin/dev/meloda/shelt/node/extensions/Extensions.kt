package dev.meloda.shelt.node.extensions

import java.security.MessageDigest

fun String.sha256(): String {
    val md = MessageDigest.getInstance("SHA-256")
    val bytes = md.digest(this.toByteArray())
    return bytes.joinToString("") { byte -> "%02x".format(byte) }
}
