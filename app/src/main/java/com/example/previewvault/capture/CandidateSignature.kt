package com.example.previewvault.capture

import com.example.previewvault.domain.model.MessageCandidate

/**
 * Describes what goes into the keyed dedupe signature (docs/03). The parts are fed to an HMAC,
 * so no raw text or notification key is ever stored.
 */
object CandidateSignature {

    /** source package, notification key, sender, conversation, normalized text [, message timestamp]. */
    fun parts(candidate: MessageCandidate): List<String> = buildList {
        add(candidate.sourcePackage)
        add(candidate.notificationKey)
        add(candidate.sender.orEmpty())
        add(candidate.conversation.orEmpty())
        add(candidate.previewText)
        candidate.messageTimestampEpochMs?.let { add(it.toString()) }
    }

    /** True when the signature includes a reliable per-message timestamp. */
    fun hasReliableTimestamp(candidate: MessageCandidate): Boolean = candidate.messageTimestampEpochMs != null
}
