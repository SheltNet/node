package dev.meloda.shelt.node.base

import io.ktor.server.plugins.requestvalidation.*

typealias RouteValidation = RequestValidationConfig.() -> Unit
