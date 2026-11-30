package com.pakat.core.domain

import com.pakat.core.domain.model.OtpDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OtpDetectorTest {

    @Test
    fun `persian digits after a strong keyword`() {
        assertEquals(
            "123456",
            OtpDetector.extractCode("کد تایید شما: ۱۲۳۴۵۶ — در اختیار دیگران قرار ندهید"),
        )
    }

    @Test
    fun `english verification code`() {
        assertEquals(
            "483920",
            OtpDetector.extractCode("Your verification code is 483920. It expires in 2 minutes."),
        )
    }

    @Test
    fun `amount without any keyword is not a code`() {
        assertNull(OtpDetector.extractCode("خرید شما به مبلغ 50000 ریال انجام شد. مانده: 1250000"))
    }

    @Test
    fun `date fragments are not candidates`() {
        assertNull(OtpDetector.extractCode("کد تایید تا تاریخ 1403/09/15 معتبر است"))
    }

    @Test
    fun `weak keyword with several numbers stays silent`() {
        assertNull(OtpDetector.extractCode("کد پیگیری 778899 برای سفارش 445566 ثبت شد"))
    }

    @Test
    fun `weak keyword with exactly one number`() {
        assertEquals("778899", OtpDetector.extractCode("کد پیگیری شما 778899 است"))
    }

    @Test
    fun `strong keyword picks the nearest candidate among several`() {
        assertEquals(
            "246810",
            OtpDetector.extractCode(
                "مبلغ 75000 ریال — کد تایید: 246810 — لطفا وارد کنید",
            ),
        )
    }

    @Test
    fun `phone number runs are not candidates`() {
        assertNull(
            OtpDetector.extractCode("برای پشتیبانی با 09123456789 تماس بگیرید"),
        )
    }

    @Test
    fun `plain text has no code`() {
        assertNull(OtpDetector.extractCode("سلام، فردا ساعت ۵ می‌بینمت"))
    }
}
