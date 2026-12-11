package io.github.danielguillaumont.scout

import android.app.Application
import io.github.danielguillaumont.scout.engine.ScoutEngine

/**
 * Manual dependency container. Scout is small enough that a DI framework would add more
 * moving parts than it removes.
 */
class ScoutApp : Application() {
    val engine: ScoutEngine by lazy { ScoutEngine() }
}
