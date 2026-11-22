package com.example.previewvault.core.time

/** Injectable time source so retention and dedupe windows are deterministic in tests. */
fun interface Clock {
    fun nowMs(): Long
}

object SystemClock : Clock {
    override fun nowMs(): Long = System.currentTimeMillis()
}
