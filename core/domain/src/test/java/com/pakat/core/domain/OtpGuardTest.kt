package com.pakat.core.domain

import com.pakat.core.domain.model.OtpGuard
import com.pakat.core.domain.model.WarningFlag
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The spec 02 §4.3 / doc 04 M3a OTP test matrix: protection and
 * warnings are independent outputs, and warnings fire with or
 * without a URL.
 */
class OtpGuardTest {

    private val known = setOf("BankMellat", "9830001234")

    private fun guard(sender: String, body: String) =
        OtpGuard.evaluate(sender, body, known)

    @Test
    fun validOtpFromKnownBankIsProtectedWithoutFlags() {
        val result = guard(
            "BankMellat",
            "رمز یکبار مصرف شما 123456 است. بانک ملت",
        )
        assertTrue(result.protectedTransactional)
        assertTrue(result.warningFlags.isEmpty())
    }

    @Test
    fun unknownSenderWithOtpContextIsProtected() {
        val result = guard("989351112233", "کد تایید ورود شما: 8472")
        assertTrue(result.protectedTransactional)
        assertTrue(result.warningFlags.isEmpty())
    }

    @Test
    fun promoFromKnownBankSenderIsNotProtected() {
        val result = guard(
            "BankMellat",
            "جشنواره فروش! تخفیف ویژه تا پایان هفته در شعب بانک ملت",
        )
        assertFalse(result.protectedTransactional)
        assertFalse(result.warningFlags.contains(WarningFlag.SENDER_ID_CONTENT_MISMATCH))
    }

    @Test
    fun spoofedSenderSharingRequestWarnsDespiteProtection() {
        // Known Sender ID, real OTP pattern — but it asks the user to
        // disclose the code and links out. Protection holds (the
        // message stays in the Inbox); the warning fires anyway.
        val result = guard(
            "BankMellat",
            "رمز یکبار مصرف: 123456 برای فعال سازی کد را اعلام کنید http://evil-bank.xyz",
        )
        assertTrue(result.protectedTransactional)
        assertTrue(result.warningFlags.contains(WarningFlag.OTP_SHARING_REQUEST))
    }

    @Test
    fun templateMismatchFromKnownSenderIsFlagged() {
        val result = guard(
            "BankMellat",
            "شما برنده جایزه شدید! برای دریافت جایزه به bank-mellat.xyz مراجعه کنید",
        )
        assertFalse(result.protectedTransactional)
        assertTrue(result.warningFlags.contains(WarningFlag.SENDER_ID_CONTENT_MISMATCH))
    }

    @Test
    fun otpWithMaliciousUrlStaysProtected() {
        val result = guard(
            "989121110099",
            "کد تایید شما 998877 است http://phish.example.com/verify",
        )
        assertTrue(result.protectedTransactional)
        assertTrue(result.otpCodePresent)
    }

    @Test
    fun callAndShareRequestInBankingContextIsFlagged() {
        val result = guard(
            "989121110099",
            "بانک ملت: حساب شما مسدود شده است. فورا با شماره 02187654321 " +
                "تماس بگیرید و کد تایید را اعلام کنید",
        )
        assertFalse(result.protectedTransactional)
        assertTrue(result.warningFlags.contains(WarningFlag.SUSPICIOUS_CALL_REQUEST))
        assertTrue(result.warningFlags.contains(WarningFlag.OTP_SHARING_REQUEST))
    }

    @Test
    fun ussdDialRequestInBankingContextIsFlaggedWithoutUrl() {
        val result = guard(
            "989121110099",
            "بانک ملت: برای رفع مسدودی حساب، کد *720# را شماره گیری کنید",
        )
        assertTrue(result.warningFlags.contains(WarningFlag.SUSPICIOUS_USSD_ACTION))
    }

    @Test
    fun ussdInInnocentContextIsNotFlagged() {
        val result = guard(
            "989121110099",
            "برای مشاهده شارژ خط خود کد *140# را بگیرید",
        )
        assertTrue(result.warningFlags.isEmpty())
    }

    @Test
    fun balanceMessageFromKnownSenderIsProtected() {
        val result = guard(
            "BankMellat",
            "موجودی حساب شما 5000 تومان است. بانک ملت",
        )
        assertTrue(result.protectedTransactional)
        assertTrue(result.warningFlags.isEmpty())
    }

    @Test
    fun ordinaryMessageIsNeitherProtectedNorFlagged() {
        val result = guard("989121112233", "سلام، فردا ساعت ۵ می بینمت")
        assertFalse(result.protectedTransactional)
        assertTrue(result.warningFlags.isEmpty())
        assertFalse(result.otpCodePresent)
    }
}
