package com.pakat.core.domain.model

/**
 * The Banking/OTP operational gate (spec 02 §4.3). Runs before any
 * scoring decision and produces two INDEPENDENT outputs that must
 * never be merged into one label:
 *
 * - `protectedTransactional`: the message is a genuine transactional /
 *   OTP message. It stays in the Inbox in every mode; no score,
 *   reputation or personal offset may auto-quarantine it.
 * - `warningFlags`: dangerous ACTION requests inside the message
 *   (dial a USSD code, call a number, disclose the code, sender /
 *   content mismatch). These fire with or without any URL, and they
 *   also fire on protected messages — protection stops quarantine,
 *   never the warning.
 *
 * A Sender ID is not cryptographic proof of identity (§4.3): the
 * known-sender list is one signal, always combined with a template /
 * structure check, and a known sender with non-transactional,
 * risk-bearing content earns a mismatch flag instead of trust.
 */
object OtpGuard {

    data class Result(
        val protectedTransactional: Boolean,
        val warningFlags: Set<WarningFlag>,
        val otpCodePresent: Boolean,
    )

    private val USSD_REGEX = Regex("""\*[\d*#]{2,}#""")
    private val PHONE_REGEX = Regex("""(?<!\d)(?:09\d{9}|0\d{2,3}[- ]?\d{7,8}|\d{3,5})(?!\d)""")

    /** Words that make a context banking/security-sensitive. */
    private val SENSITIVE_CONTEXT = listOf(
        "بانک", "حساب", "کارت", "رمز", "کد تایید", "کد ورود", "مسدود",
        "پرداخت", "تراکنش", "موجودی", "برداشت", "واریز", "بانکی",
        "bank", "account", "card", "payment", "transaction",
    )

    /** Transactional template markers: code or money movement. */
    private val TEMPLATE_MARKERS = listOf(
        "مبلغ", "موجودی", "برداشت", "واریز", "خرید", "پرداخت", "تراکنش",
        "مانده", "گردش", "رسید",
        "balance", "withdraw", "deposit", "purchase", "amount",
    )

    /** Login/payment/verification context for criterion 3. */
    private val TRANSACTIONAL_CONTEXT = listOf(
        "ورود", "پرداخت", "تایید تراکنش", "خرید اینترنتی", "احراز",
        "login", "sign in", "payment", "verify",
    )

    /** Imperatives asking the user to dial / run a code. */
    private val DIAL_REQUESTS = listOf(
        "شماره گیری", "شماره‌گیری", "بگیرید", "وارد کنید", "اجرا کنید",
        "dial", "enter the code",
    )

    /** Imperatives asking the user to call. */
    private val CALL_REQUESTS = listOf(
        "تماس بگیرید", "تماس حاصل", "زنگ بزنید", "call us", "call now",
        "با پشتیبانی", "پشتیبانی تماس",
    )

    /** Requests to disclose a code / secret. */
    private val SHARING_PHRASES = listOf(
        "کد را اعلام", "رمز را اعلام", "کد را ارسال", "رمز را ارسال",
        "کد را بگویید", "کد را بفرستید", "رمز را بفرستید",
        "کد تایید را اعلام", "کد تایید را ارسال",
        "share your code", "share the code", "send us the code",
        "tell us the code",
    )

    fun evaluate(
        sender: String,
        body: String,
        knownTransactionalSenders: Set<String>,
    ): Result {
        val normalized = SearchNormalizer.normalize(body)
        val code = OtpDetector.extractCode(body)
        val strongOtpContext = OtpDetector.hasStrongContext(body)
        val sensitive = SENSITIVE_CONTEXT.any { normalized.contains(it) }
        val templateMatch = TEMPLATE_MARKERS.any { normalized.contains(it) } ||
            code != null
        val knownSender = knownTransactionalSenders.any { known ->
            senderMatches(sender, known)
        }

        // --- protected_transactional (§4.3 criteria) ---
        val highConfidenceOtp = code != null && strongOtpContext
        val knownSenderAndTemplate = knownSender && templateMatch
        val transactionalWithStrongCode = code != null &&
            TRANSACTIONAL_CONTEXT.any { normalized.contains(it) }
        val isProtected = highConfidenceOtp || knownSenderAndTemplate ||
            transactionalWithStrongCode

        // --- security warning flags (independent of protection) ---
        val flags = mutableSetOf<WarningFlag>()

        val ussd = USSD_REGEX.find(normalized)?.value
        if (ussd != null && sensitive &&
            DIAL_REQUESTS.any { normalized.contains(it) }
        ) {
            flags += WarningFlag.SUSPICIOUS_USSD_ACTION
        }

        val asksToCall = CALL_REQUESTS.any { normalized.contains(it) }
        val hasPhone = PHONE_REGEX.containsMatchIn(normalized.replace(" ", ""))
        if (sensitive && asksToCall && (hasPhone || normalized.contains("پشتیبانی"))) {
            flags += WarningFlag.SUSPICIOUS_CALL_REQUEST
        }

        if (SHARING_PHRASES.any { normalized.contains(it) }) {
            flags += WarningFlag.OTP_SHARING_REQUEST
            // Being asked to disclose a code by phone/message is also a
            // call/contact request pattern when a number is present.
            if (hasPhone) flags += WarningFlag.SUSPICIOUS_CALL_REQUEST
        }

        // Known sender, but the content is not a transactional template
        // and carries risk content → mismatch evidence (§4.3). Without
        // risk content (e.g. a plain promo from the bank) no claim.
        val hasRiskContent = ussd != null ||
            RuleEngine.extractDomains(body).isNotEmpty() ||
            flags.isNotEmpty() ||
            SHARING_PHRASES.any { normalized.contains(it) }
        if (knownSender && !templateMatch && hasRiskContent) {
            flags += WarningFlag.SENDER_ID_CONTENT_MISMATCH
        }

        return Result(
            protectedTransactional = isProtected,
            warningFlags = flags,
            otpCodePresent = code != null,
        )
    }

    private fun senderMatches(sender: String, known: String): Boolean {
        val a = sender.trim()
        val b = known.trim()
        if (a.equals(b, ignoreCase = true)) return true
        // Numeric senders compare on their digit tails (AddressMatch style).
        val digitsA = a.filter { it.isDigit() }
        val digitsB = b.filter { it.isDigit() }
        if (digitsA.length >= 7 && digitsB.length >= 7) {
            return digitsA.takeLast(10) == digitsB.takeLast(10)
        }
        return false
    }
}
