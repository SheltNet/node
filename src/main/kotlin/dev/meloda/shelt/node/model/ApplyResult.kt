package dev.meloda.shelt.node.model

data class ApplyResult(
    val applied: Boolean,
    val currentSha: String,
    val prevSha: String?,
)
