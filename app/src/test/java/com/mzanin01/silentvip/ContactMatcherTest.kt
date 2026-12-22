package com.mzanin01.silentvip

import com.mzanin01.silentvip.util.ContactMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactMatcherTest {

    @Test
    fun `matches multi-account prefix and space differences`() {
        // Exact bug reported: "Monpseudo : la personne" must match "Lapersonne"
        assertTrue(ContactMatcher.matches("Monpseudo : la personne", "Lapersonne"))
        assertTrue(ContactMatcher.matches("Monpseudo: la personne", "Lapersonne"))
        assertTrue(ContactMatcher.matches("[Monpseudo] la personne", "Lapersonne"))
        assertTrue(ContactMatcher.matches("Monpseudo : la personne", "la personne"))
        assertTrue(ContactMatcher.matches("la personne", "Monpseudo : la personne"))
    }

    @Test
    fun `does not falsely match own account prefix before colon`() {
        assertFalse(ContactMatcher.matches("Monpseudo : autre personne", "Monpseudo"))
        assertFalse(ContactMatcher.matches("[Monpseudo] autre personne", "Monpseudo"))
    }

    @Test
    fun `matches accents, bidi invisible chars, and leading at-sign`() {
        val bidiWrapped = "\u2068Monpseudo\u2069 : \u200ELéa Martin\u200E"
        assertTrue(ContactMatcher.matches(bidiWrapped, "lea martin"))
        assertTrue(ContactMatcher.matches(bidiWrapped, "@LeaMartin"))
        assertEquals("Léa Martin", ContactMatcher.extractDisplayContact(bidiWrapped))
    }

    @Test
    fun `filters out sending message and system notification titles`() {
        assertTrue(ContactMatcher.isSystemNotificationTitle("Envoi du message"))
        assertTrue(ContactMatcher.isSystemNotificationTitle("Envoi du message..."))
        assertTrue(ContactMatcher.isSystemNotificationTitle("Envoi du message…"))
        assertTrue(ContactMatcher.isSystemNotificationTitle("Envoie du message"))
        assertTrue(ContactMatcher.isSystemNotificationTitle("Monpseudo : Envoi du message..."))
        assertTrue(ContactMatcher.isSystemNotificationTitle("Sending message..."))
        assertTrue(ContactMatcher.isSystemNotificationTitle("Enviando mensaje..."))
        assertTrue(ContactMatcher.isSystemNotificationTitle("Instagram"))
        assertTrue(ContactMatcher.isSystemNotificationTitle("3 nouveaux messages"))
        assertTrue(ContactMatcher.isSystemNotificationTitle("2 new messages"))
        assertTrue(ContactMatcher.isSystemNotificationTitle("4 nuevos mensajes"))
    }

    @Test
    fun `keeps real contacts even if their name starts with similar letters`() {
        assertFalse(ContactMatcher.isSystemNotificationTitle("Enzo"))
        assertFalse(ContactMatcher.isSystemNotificationTitle("Monpseudo : Enzo"))
        assertFalse(ContactMatcher.isSystemNotificationTitle("Sarah ❤️"))
    }
}
