package dev.meloda.shelt.node.di

import org.koin.dsl.module

val appModule = module {
    includes(
        commonModule,
        serviceModule,
        controllerModule
    )
}
