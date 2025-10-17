package dev.meloda.shelt.node.di

import dev.meloda.shelt.node.controller.MainController
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module

val controllerModule = module {
    singleOf(::MainController)
}
