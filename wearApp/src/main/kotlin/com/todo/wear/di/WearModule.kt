package com.todo.wear.di

import com.todo.wear.WatchCommandSender
import com.todo.wear.impl.WearMessageSender
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

fun wearModule() = module {
    single<WatchCommandSender> { WearMessageSender(androidContext()) }
}
