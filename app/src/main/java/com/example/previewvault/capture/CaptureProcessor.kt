package com.example.previewvault.capture

import com.example.previewvault.core.permissions.AccessChecker
import com.example.previewvault.core.time.Clock
import com.example.previewvault.data.preferences.SettingsStore
import com.example.previewvault.data.repo.MessageRepository
import com.example.previewvault.data.repo.SaveResult
import com.example.previewvault.data.repo.StorageFailure
import com.example.previewvault.domain.diagnostics.DiagnosticEvent
import com.example.previewvault.domain.diagnostics.DiagnosticsSink
import com.example.previewvault.domain.diagnostics.NoDiagnostics
import com.example.previewvault.domain.diagnostics.NotificationShape
import com.example.previewvault.domain.diagnostics.SkipReason
import com.example.previewvault.domain.model.NotificationSnapshot
import com.example.previewvault.domain.usecase.CaptureStatusResolver

/** What happened to one notification. Counts only; never any content. */
data class ProcessOutcome(
    val saved: Int = 0,
    val duplicates: Int = 0,
    val failures: Int = 0,
    val blocked: Boolean = false,
    val ignored: Boolean = false,
    val lastFailure: StorageFailure? = null,
)

/** Receives storage health so the UI can show an honest status (counts/codes only). */
fun interface CaptureHealthSink {
    fun onResult(failure: StorageFailure?)
}

/**
 * Orchestrates one notification: gate -> extract -> dedupe/encrypt/persist -> retention.
 * The gate (consent + capture switch + OS grant) is checked up front and again inside the
 * repository's write lock right before every insert.
 */
class CaptureProcessor(
    private val extractor: CandidateExtractor,
    private val repository: MessageRepository,
    private val settings: SettingsStore,
    private val access: AccessChecker,
    private val clock: Clock,
    private val health: CaptureHealthSink = CaptureHealthSink { },
    private val diagnostics: DiagnosticsSink = NoDiagnostics,
) {
    suspend fun isCaptureAllowed(): Boolean =
        CaptureStatusResolver.mayCapture(settings.current(), access.isGranted())

    /**
     * Cheap pre-check that avoids touching notification extras when capture is off.
     * When it refuses a Messenger notification it records only the reason (a counter).
     */
    suspend fun shouldInspect(packageName: String?): Boolean {
        if (!CapturePolicy.isAllowedPackage(packageName)) return false
        val reason = CaptureStatusResolver.blockReason(settings.current(), access.isGranted())
        if (reason != null) {
            diagnostics.record(DiagnosticEvent.Skipped(reason))
            return false
        }
        return true
    }

    suspend fun process(snapshot: NotificationSnapshot): ProcessOutcome {
        if (!CapturePolicy.isAllowedPackage(snapshot.packageName)) return ProcessOutcome(ignored = true)
        if (!isCaptureAllowed()) return ProcessOutcome(blocked = true)

        // Structure only (yes/no and counts), never content.
        diagnostics.record(DiagnosticEvent.Shape(NotificationShape.of(snapshot)))

        val candidates = extractor.extract(snapshot, clock.nowMs())
        if (candidates.isEmpty()) {
            diagnostics.record(DiagnosticEvent.Skipped(extractor.skipReason(snapshot) ?: SkipReason.NO_USABLE_TEXT))
            return ProcessOutcome(ignored = true)
        }

        var saved = 0
        var duplicates = 0
        var failures = 0
        var blocked = false
        var lastFailure: StorageFailure? = null
        for (candidate in candidates) {
            when (val result = repository.save(candidate) { isCaptureAllowed() }) {
                is SaveResult.Saved -> saved++
                SaveResult.Duplicate -> duplicates++
                SaveResult.NotAllowed -> { blocked = true; break }
                is SaveResult.Failed -> { failures++; lastFailure = result.failure }
            }
        }
        if (saved > 0) diagnostics.record(DiagnosticEvent.Saved(saved))
        if (duplicates > 0) diagnostics.record(DiagnosticEvent.Duplicate(duplicates))
        if (failures > 0) diagnostics.record(DiagnosticEvent.StorageFailed(failures))
        if (saved > 0) {
            repository.enforceLimits(settings.current().retention)
            health.onResult(null)
        } else if (lastFailure != null) {
            health.onResult(lastFailure)
        }
        return ProcessOutcome(saved, duplicates, failures, blocked, lastFailure = lastFailure)
    }
}
