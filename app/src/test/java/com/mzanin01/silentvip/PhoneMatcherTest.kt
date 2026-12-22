package com.mzanin01.silentvip

import com.mzanin01.silentvip.util.PhoneMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneMatcherTest {

    @Test
    fun `blocked 0X and 0X XX prefixes match both national and +33 international calls`() {
        val prefixes = listOf("01 62", "09 48", "04")

        // National format
        assertTrue(PhoneMatcher.matchesAnyPrefix(listOf("01 62 34 56 78"), prefixes))
        assertTrue(PhoneMatcher.matchesAnyPrefix(listOf("0948123456"), prefixes))
        assertTrue(PhoneMatcher.matchesAnyPrefix(listOf("04 72 00 11 22"), prefixes))

        // International +33 / 0033 format sent by mobile carriers
        assertTrue(PhoneMatcher.matchesAnyPrefix(listOf("+33 1 62 34 56 78"), prefixes))
        assertTrue(PhoneMatcher.matchesAnyPrefix(listOf("tel:+33162345678"), prefixes))
        assertTrue(PhoneMatcher.matchesAnyPrefix(listOf("0033 9 48 12 34 56"), prefixes))

        // Non-matching numbers
        assertFalse(PhoneMatcher.matchesAnyPrefix(listOf("06 12 34 56 78"), prefixes))
        assertFalse(PhoneMatcher.matchesAnyPrefix(listOf("+33 6 12 34 56 78"), prefixes))
        assertFalse(PhoneMatcher.matchesAnyPrefix(listOf("01 45 67 89 00"), prefixes))
    }

    @Test
    fun `validates and formats prefix cleanly`() {
        assertEquals("01 62", PhoneMatcher.normalizeAndValidatePrefixForDisplay("0162"))
        assertEquals("09", PhoneMatcher.normalizeAndValidatePrefixForDisplay("09"))
        assertEquals("01 62 3", PhoneMatcher.normalizeAndValidatePrefixForDisplay("01 62 3"))
        assertNull(PhoneMatcher.normalizeAndValidatePrefixForDisplay("0"))
        assertNull(PhoneMatcher.normalizeAndValidatePrefixForDisplay("abc"))
    }

    @Test
    fun `matches phone contacts by name, number, or combined contact picker entry`() {
        val vipList = listOf("Maman · 06 12 34 56 78", "Cabinet Médical")

        assertTrue(PhoneMatcher.matchesAnyPhoneEntry(listOf("Maman"), vipList))
        assertTrue(PhoneMatcher.matchesAnyPhoneEntry(listOf("+33 6 12 34 56 78"), vipList))
        assertTrue(PhoneMatcher.matchesAnyPhoneEntry(listOf("tel:0612345678"), vipList))
        assertTrue(PhoneMatcher.matchesAnyPhoneEntry(listOf("cabinet medical"), vipList))
        assertFalse(PhoneMatcher.matchesAnyPhoneEntry(listOf("+33 6 99 88 77 66"), vipList))
    }

    @Test
    fun `filters out generic dialer labels`() {
        assertTrue(PhoneMatcher.isGenericDialerLabel("Appel entrant"))
        assertTrue(PhoneMatcher.isGenericDialerLabel("Appel manqué"))
        assertTrue(PhoneMatcher.isGenericDialerLabel("Incoming call"))
        assertTrue(PhoneMatcher.isGenericDialerLabel("Llamada perdida"))
        assertFalse(PhoneMatcher.isGenericDialerLabel("+33 6 12 34 56 78"))
        assertFalse(PhoneMatcher.isGenericDialerLabel("Jean Dupont"))
    }
}
