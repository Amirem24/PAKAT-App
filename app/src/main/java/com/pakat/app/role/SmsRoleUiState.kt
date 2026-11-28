package com.pakat.app.role

/**
 * M0 role-gate states (spec 04 — M0 scope item 3: Granted / Denied / Later / Revoked).
 *
 * M0 additions beyond the four spec states:
 *  - [UNKNOWN]   : role not checked yet (first frame)
 *  - [NOT_HELD]  : role available, never requested
 */
enum class SmsRoleUiState {
    UNKNOWN,
    NOT_HELD,
    LATER,
    HELD,
    DENIED,
    REVOKED,
}
