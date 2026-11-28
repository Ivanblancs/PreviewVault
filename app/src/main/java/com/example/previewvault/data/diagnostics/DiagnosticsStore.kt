package com.example.previewvault.data.diagnostics

import android.content.Context
import com.example.previewvault.core.time.Clock
import com.example.previewvault.domain.diagnostics.DiagnosticEvent
import com.example.previewvault.domain.diagnostics.DiagnosticsJson
import com.example.previewvault.domain.diagnostics.DiagnosticsSink
import com.example.previewvault.domain.diagnostics.DiagnosticsSnapshot
import com.example.previewvault.domain.diagnostics.apply
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Where the counters survive process restarts. */
interface DiagnosticsPersistence {
    fun load(): String?
    fun save(json: String)
}

class PrefsDiagnosticsPersistence(context: Context) : DiagnosticsPersistence {
    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    override fun load(): String? = try { prefs.getString(KEY, null) } catch (e: RuntimeException) { null }
    override fun save(json: String) {
        try { prefs.edit().putString(KEY, json).apply() } catch (e: RuntimeException) { /* diagnostics must never break capture */ }
    }

    private companion object {
        const val FILE = "previewvault_diagnostics"
        const val KEY = "snapshot"
    }
}

/** Thread-safe counter store. [record] never throws, so the capture pipeline can call it freely. */
class DiagnosticsStore(
    private val persistence: DiagnosticsPersistence,
    private val clock: Clock,
) : DiagnosticsSink {

    private val lock = Any()
    private val _state = MutableStateFlow(DiagnosticsJson.decode(persistence.load()))
    val state: StateFlow<DiagnosticsSnapshot> = _state.asStateFlow()

    override fun record(event: DiagnosticEvent) {
        try {
            synchronized(lock) {
                val next = _state.value.apply(event, clock.nowMs())
                _state.value = next
                persistence.save(DiagnosticsJson.encode(next))
            }
        } catch (e: RuntimeException) {
            // Never let diagnostics affect capture.
        }
    }

    fun reset() {
        synchronized(lock) {
            val fresh = DiagnosticsSnapshot(countingSince = clock.nowMs())
            _state.value = fresh
            persistence.save(DiagnosticsJson.encode(fresh))
        }
    }
}
