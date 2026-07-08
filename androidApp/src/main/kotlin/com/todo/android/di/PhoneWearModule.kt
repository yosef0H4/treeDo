package com.todo.android.di

import com.todo.android.wear.AndroidWearDataPusher
import com.todo.wear.WearDataPusher
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

fun phoneWearModule() = module {
    single<WearDataPusher> { AndroidWearDataPusher(androidContext()) }
}
