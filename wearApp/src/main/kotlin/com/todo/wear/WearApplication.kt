package com.todo.wear

import android.app.Application
import com.todo.di.androidModule
import com.todo.di.sharedModule
import com.todo.reminders.AndroidReminderScheduler
import com.todo.wear.di.wearModule
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class WearApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@WearApplication)
            // wearModule overrides NoOpWatchCommandSender from sharedModule
            modules(
                sharedModule(
                    baseUrl = "http://10.0.2.2:8080",
                    reminderScheduler = AndroidReminderScheduler(this@WearApplication),
                ),
                androidModule(),
                wearModule(),
            )
        }
    }
}
