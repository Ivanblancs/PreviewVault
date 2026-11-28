package com.example.previewvault

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.preferencesDataStoreFile
import com.example.previewvault.capture.CandidateExtractor
import com.example.previewvault.capture.CaptureHealthSink
import com.example.previewvault.capture.CaptureProcessor
import com.example.previewvault.capture.MessengerNotificationListener
import com.example.previewvault.core.crypto.AesGcmPayloadCipher
import com.example.previewvault.core.crypto.HmacSignatureHasher
import com.example.previewvault.core.crypto.KeystoreKeys
import com.example.previewvault.core.permissions.NotificationAccessMonitor
import com.example.previewvault.core.time.SystemClock
import com.example.previewvault.data.diagnostics.DiagnosticsStore
import com.example.previewvault.data.diagnostics.PrefsDiagnosticsPersistence
import com.example.previewvault.data.local.PreviewVaultDatabase
import com.example.previewvault.data.local.RoomCapturedMessageStore
import com.example.previewvault.data.preferences.DataStoreSettingsStore
import com.example.previewvault.data.preferences.SettingsStore
import com.example.previewvault.data.repo.MessageRepository
import com.example.previewvault.data.repo.StorageFailure
import com.example.previewvault.domain.model.CaptureState
import com.example.previewvault.domain.usecase.CaptureStatusResolver
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine

/**
 * Small hand-wired dependency container. The notification listener runs independently of any
 * Activity, so everything it needs lives here, owned by the Application.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    /** Process-lifetime scope for listener work. Exceptions are swallowed without logging content. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, _ -> })

    private val keys = KeystoreKeys()
    private val cipher = AesGcmPayloadCipher { keys.aesKey() }
    private val hasher = HmacSignatureHasher { keys.hmacKey() }

    private val database: PreviewVaultDatabase by lazy { PreviewVaultDatabase.create(appContext) }

    val repository: MessageRepository by lazy {
        MessageRepository(
            store = RoomCapturedMessageStore(database.capturedMessageDao()),
            cipher = cipher,
            hasher = hasher,
            clock = SystemClock,
            resetKeys = keys::reset,
        )
    }

    val settingsStore: SettingsStore = DataStoreSettingsStore(
        PreferenceDataStoreFactory.create(
            scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
            produceFile = { appContext.preferencesDataStoreFile("previewvault_settings") },
        ),
    )

    val accessMonitor = NotificationAccessMonitor(appContext, MessengerNotificationListener::class.java)

    private val _storageFailure = MutableStateFlow<StorageFailure?>(null)
    val storageFailure: StateFlow<StorageFailure?> = _storageFailure

    /** Counts and yes/no facts about what the listener saw. Never any message content. */
    val diagnostics = DiagnosticsStore(PrefsDiagnosticsPersistence(appContext), SystemClock)

    val captureProcessor = CaptureProcessor(
        extractor = CandidateExtractor(),
        repository = repository,
        settings = settingsStore,
        access = accessMonitor,
        clock = SystemClock,
        health = CaptureHealthSink { _storageFailure.value = it },
        diagnostics = diagnostics,
    )

    /** Single user-visible capture state, derived from consent + OS grant + in-app switch + health. */
    val captureState: Flow<CaptureState> = combine(
        settingsStore.settings,
        accessMonitor.granted,
        _storageFailure,
    ) { settings, granted, failure ->
        CaptureStatusResolver.resolve(settings, granted, storageError = failure != null)
    }
}
