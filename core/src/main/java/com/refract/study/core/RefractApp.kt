package com.refract.study.core

import android.app.Application
import android.content.Context
import com.refract.study.core.ai.AiOperationApplier
import com.refract.study.core.ai.OrganizePlanner
import com.refract.study.core.ai.PolishPlanner
import com.refract.study.core.database.RefractDatabase
import com.refract.study.core.datastore.SecretStore
import com.refract.study.core.datastore.SettingsRepository
import com.refract.study.core.media.AsrProvider
import com.refract.study.core.media.AssetStore
import com.refract.study.core.media.MlKitOcrEngine
import com.refract.study.core.media.OcrEngine
import com.refract.study.core.media.OpenAiCompatibleAsrProvider
import com.refract.study.core.network.AsrClient
import com.refract.study.core.network.DeepSeekClient
import com.refract.study.core.repository.AiRepository
import com.refract.study.core.repository.MediaRepository
import com.refract.study.core.repository.NoteRepository
import com.refract.study.core.repository.PomodoroRepository
import com.refract.study.core.repository.SearchRepository
import com.refract.study.core.repository.TaxonomyRepository
import com.refract.study.core.timer.PrefsTimerStore
import com.refract.study.core.timer.TimerEngine
import com.refract.study.core.work.WorkScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class RefractApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

/**
 * Lightweight manual dependency graph. Everything is process-scoped and built lazily from the
 * application context; feature modules only need a reference to [RefractApp.container].
 */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: RefractDatabase = RefractDatabase.build(appContext)
    val assetStore: AssetStore = AssetStore(appContext)
    val secretStore: SecretStore = SecretStore(appContext)
    val settings: SettingsRepository = SettingsRepository(appContext, secretStore)
    val messages = AppMessages()
    val workScheduler = WorkScheduler(appContext)

    val noteRepository = NoteRepository(database, assetStore)
    val taxonomyRepository = TaxonomyRepository(database)
    val searchRepository = SearchRepository(database)
    val mediaRepository = MediaRepository(appContext, database, assetStore, workScheduler, noteRepository)
    val pomodoroRepository = PomodoroRepository(database, appContext)

    val ocrEngine: OcrEngine = MlKitOcrEngine()
    val asrProvider: AsrProvider = OpenAiCompatibleAsrProvider(AsrClient())
    val deepSeekClient = DeepSeekClient()
    val aiRepository: AiRepository = AiRepository(
        db = database,
        settings = settings,
        client = deepSeekClient,
        planner = OrganizePlanner(deepSeekClient),
        polisher = PolishPlanner(deepSeekClient),
        applier = AiOperationApplier(database),
        messages = messages,
    )

    val timerEngine = TimerEngine(PrefsTimerStore(appContext))

    init {
        appScope.launch {
            runCatching { assetStore.cleanTmp() }
            runCatching { pomodoroRepository.ensureSeeded() }
            runCatching { seedWelcomeIfNeeded() }
        }
    }

    private suspend fun seedWelcomeIfNeeded() {
        val prefs = settings.currentPreferences()
        if (prefs.seedDemoDone) return
        if (database.noteDao().count() > 0) {
            settings.setDemoDone(true)
            return
        }
        val folderId = runCatching { taxonomyRepository.createFolder("开始") }.getOrNull()
        runCatching { noteRepository.seedWelcome(folderId, listOf("指南", "折光")) }
        settings.setDemoDone(true)
    }
}
