package io.github.danielguillaumont.scout

import android.app.Application
import io.github.danielguillaumont.scout.data.CheckRepository
import io.github.danielguillaumont.scout.data.ScoutDatabase
import io.github.danielguillaumont.scout.data.SettingsStore
import io.github.danielguillaumont.scout.engine.ScoutEngine
import io.github.danielguillaumont.scout.net.KennelClient
import io.github.danielguillaumont.scout.watch.Watcher

/**
 * Manual dependency container. Scout is small enough that a DI framework would add more
 * moving parts than it removes.
 */
class ScoutApp : Application() {
    val engine: ScoutEngine by lazy { ScoutEngine() }
    val database: ScoutDatabase by lazy { ScoutDatabase.create(this) }
    val checks: CheckRepository by lazy { CheckRepository(database.checks()) }
    val settings: SettingsStore by lazy { SettingsStore(this) }
    val kennel: KennelClient by lazy { KennelClient(BuildConfig.KENNEL_URL) }
    val watcher: Watcher by lazy { Watcher(engine, packageName) }
}
