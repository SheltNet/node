package dev.meloda.shelt.node.util

import java.security.MessageDigest

object Hash {
    fun sha256(text: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        val bytes = md.digest(text.toByteArray())
        return bytes.joinToString("") { byte -> "%02x".format(byte) }
    }
}
