package dev.meloda.shelt.node.model

import kotlinx.serialization.Serializable

@Serializable
data class UptimeResponse(
    val system: Long,
    val node: Long,
    val xray: Long,
)
