package com.example

import com.example.core.InviteTokenUtils
import com.example.data.model.FamilyRole
import com.example.data.model.InvitationStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InviteTokenUtilsTest {

    @Test
    fun `generated invite code matches FF-XXXX-XXXX-XXXX format and has uniqueness`() {
        val code1 = InviteTokenUtils.generateInviteCode()
        val code2 = InviteTokenUtils.generateInviteCode()
        val regex = Regex("^FF-[A-Z2-9]{4}-[A-Z2-9]{4}-[A-Z2-9]{4}$")

        assertTrue("Expected valid invite format, got $code1", regex.matches(code1))
        assertTrue("Expected valid invite format, got $code2", regex.matches(code2))
        assertNotEquals(code1, code2)
    }

    @Test
    fun `invite ID and SHA-256 token hash are deterministic and rules-compliant`() {
        val hashUpper = InviteTokenUtils.tokenHashFromCode("FF-9K4P-X7M2-Q8R5")
        val hashLower = InviteTokenUtils.tokenHashFromCode("  ff-9k4p-x7m2-q8r5  ")
        assertEquals(64, hashUpper.length)
        assertEquals(hashUpper, hashLower)

        val inviteId = InviteTokenUtils.inviteIdFromCode("ff-9k4p-x7m2-q8r5")
        assertTrue(inviteId.startsWith("inv_"))
        assertEquals(36, inviteId.length)
        assertTrue(Regex("^[a-zA-Z0-9_\\-]+$").matches(inviteId))
    }

    @Test
    fun `family name, description, and email validators match Firestore rule bounds`() {
        assertFalse(InviteTokenUtils.isValidFamilyName(""))
        assertFalse(InviteTokenUtils.isValidFamilyName("A"))
        assertTrue(InviteTokenUtils.isValidFamilyName("ab"))
        assertTrue(InviteTokenUtils.isValidFamilyName("Sunday Pasta Crew"))
        assertFalse(InviteTokenUtils.isValidFamilyName("x".repeat(61)))

        assertTrue(InviteTokenUtils.isValidFamilyDescription(""))
        assertTrue(InviteTokenUtils.isValidFamilyDescription("x".repeat(240)))
        assertFalse(InviteTokenUtils.isValidFamilyDescription("x".repeat(241)))

        assertTrue(InviteTokenUtils.isValidEmailOrBlank(""))
        assertTrue(InviteTokenUtils.isValidEmailOrBlank("chef@familyfeast.app"))
        assertFalse(InviteTokenUtils.isValidEmailOrBlank("not-an-email"))
        assertFalse(InviteTokenUtils.isValidEmailOrBlank("@missinglocal.com"))
    }

    @Test
    fun `role and invitation status parsing fall back safely on unknown wire values`() {
        assertEquals(FamilyRole.OWNER, FamilyRole.fromWire("owner"))
        assertEquals(FamilyRole.EDITOR, FamilyRole.fromWire("EDITOR"))
        assertEquals(FamilyRole.VIEWER, FamilyRole.fromWire("viewer"))
        assertEquals(FamilyRole.VIEWER, FamilyRole.fromWire("superadmin"))
        assertEquals(FamilyRole.VIEWER, FamilyRole.fromWire(null))

        assertEquals(InvitationStatus.PENDING, InvitationStatus.fromWire("pending"))
        assertEquals(InvitationStatus.ACCEPTED, InvitationStatus.fromWire("accepted"))
        assertEquals(InvitationStatus.REJECTED, InvitationStatus.fromWire("rejected"))
        assertEquals(InvitationStatus.REVOKED, InvitationStatus.fromWire("revoked"))
        assertEquals(InvitationStatus.PENDING, InvitationStatus.fromWire("unknown"))
    }
}
