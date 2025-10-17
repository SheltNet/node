package dev.meloda.shelt.node.model

import kotlinx.serialization.Serializable

@Serializable
data class StatIn(val name: String, val value: Long? = null)
