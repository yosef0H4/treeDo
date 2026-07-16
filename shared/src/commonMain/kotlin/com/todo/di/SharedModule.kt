package com.todo.di

import com.todo.repository.TodoRepository
import com.todo.repository.TodoStore
import com.todo.reminders.NoOpReminderScheduler
import com.todo.reminders.ReminderScheduler
import com.todo.sound.NoOpSoundPlayer
import com.todo.sound.SoundEffects
import com.todo.sync.PhoneSyncCoordinator
import com.todo.sync.SyncEngine
import com.todo.sync.WatchActionHandler
import com.todo.sync.WatchDataReceiver
import com.todo.viewmodel.TodoListViewModel
import com.todo.widget.NoOpTaskWidgetUpdater
import com.todo.widget.TaskWidgetUpdater
import com.todo.wear.NoOpWatchCommandSender
import com.todo.wear.NoOpWearDataPusher
import com.todo.wear.WatchCommandSender
import com.todo.wear.WearDataPusher
import io.ktor.client.HttpClient
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import org.koin.dsl.module

fun sharedModule(
    baseUrl: String,
    reminderScheduler: ReminderScheduler = NoOpReminderScheduler,
    taskWidgetUpdater: TaskWidgetUpdater = NoOpTaskWidgetUpdater,
    soundEffects: SoundEffects = SoundEffects(NoOpSoundPlayer),
) = module {
    single {
        HttpClient {
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true })
            }
        }
    }
    single<TodoStore> { TodoRepository(get()) }
    single { SyncEngine(get(), get(), baseUrl) }
    // Phone/desktop: no-op wear pusher by default; override in androidModule
    single<WearDataPusher> { NoOpWearDataPusher }
    single<WatchCommandSender> { NoOpWatchCommandSender }
    single<ReminderScheduler> { reminderScheduler }
    single<TaskWidgetUpdater> { taskWidgetUpdater }
    single { soundEffects }
    single { PhoneSyncCoordinator(get<SyncEngine>(), get(), get()) }
    single { WatchDataReceiver(get()) }
    single { WatchActionHandler(get(), get()) }
    factory { TodoListViewModel(get(), get<PhoneSyncCoordinator>(), get(), get(), get()) }
}
