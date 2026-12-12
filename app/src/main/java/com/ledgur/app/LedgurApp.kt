package com.ledgur.app

import android.app.Application
import com.ledgur.app.capture.Ingest
import com.ledgur.app.data.Prefs
import com.ledgur.app.data.Repository
import com.ledgur.app.fx.FxRates
import com.ledgur.app.ui.I18n
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Holds the app-wide singletons. Small app, no DI framework needed. */
class LedgurApp : Application() {

    lateinit var repo: Repository
        private set
    lateinit var prefs: Prefs
        private set
    lateinit var fx: FxRates
        private set
    lateinit var ingest: Ingest
        private set

    /** Background work that should outlive a screen (DB writes, rate downloads). */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        instance = this
        repo = Repository(this)
        prefs = Prefs(this)
        I18n.apply(prefs.language.value)
        fx = FxRates(prefs)
        ingest = Ingest(this, repo, fx, prefs)
        appScope.launch {
            repo.seedIfEmpty()
            repo.refreshAll()
            fx.refreshIfStale()
        }
    }

    companion object {
        lateinit var instance: LedgurApp
            private set
    }
}
