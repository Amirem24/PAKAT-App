package com.pakat.core.domain.model

/**
 * Protection mode (spec 02 §1.1). ADVISORY labels and warns only —
 * nothing ever moves on its own. PROTECTIVE additionally allows
 * automatic, message-level quarantine behind every §8.3 safety
 * gate, and only while the active AI Core pack is eligible
 * (`protection.eligible=true`, §5.4) and the user has opted in.
 */
enum class ProtectionMode {
    ADVISORY,
    PROTECTIVE,
}
