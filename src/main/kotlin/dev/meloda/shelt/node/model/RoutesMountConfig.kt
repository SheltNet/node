package dev.meloda.shelt.node.model

data class RoutesMountConfig(
    val apiPrefix: String = "/api",
    val versions: List<String> = listOf("v1"),
)
