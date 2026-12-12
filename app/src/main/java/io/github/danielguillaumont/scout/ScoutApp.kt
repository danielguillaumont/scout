package io.github.danielguillaumont.scout

import android.app.Application
import io.github.danielguillaumont.scout.data.CheckRepository
import io.github.danielguillaumont.scout.data.ScoutDatabase
import io.github.danielguillaumont.scout.data.SettingsStore
import io.github.danielguillaumont.scout.engine.ScoutEngine
import io.github.danielguillaumont.scout.family.FirebaseSetup
import io.github.danielguillaumont.scout.family.PackManager
import io.github.danielguillaumont.scout.net.KennelClient
import io.github.danielguillaumont.scout.watch.Watcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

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
    val pack: PackManager by lazy { PackManager(this, kennel) }

    /** For work that should finish even if the screen that started it goes away (Pack alerts). */
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        // Only sets Firebase up locally; nothing is sent until Your Pack is used.
        FirebaseSetup.init(this)
    }
}
