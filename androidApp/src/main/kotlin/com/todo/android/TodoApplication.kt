package com.todo.android

import android.app.Application
import com.todo.android.di.phoneWearModule
import com.todo.di.androidModule
import com.todo.di.sharedModule
import com.todo.reminders.AndroidReminderScheduler
import com.todo.android.widget.AndroidTaskWidgetUpdater
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class TodoApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@TodoApplication)
            // phoneWearModule overrides the NoOp WearDataPusher from sharedModule
            modules(
                sharedModule(
                    baseUrl = "http://10.0.2.2:8080",
                    reminderScheduler = AndroidReminderScheduler(this@TodoApplication),
                    taskWidgetUpdater = AndroidTaskWidgetUpdater(this@TodoApplication),
                ),
                androidModule(),
                phoneWearModule(),
            )
        }
    }
}
