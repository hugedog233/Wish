package com.mt.wish

import com.mt.wish.ui.about.LegalDocuments
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LegalConsentTest {
    @Test
    fun pendingDocumentsFollowAcceptedVersions() {
        assertEquals(
            listOf(LegalDocuments.USER_AGREEMENT_KEY, LegalDocuments.PRIVACY_POLICY_KEY),
            LegalDocuments.pendingDocuments(0, 0).map { it.key },
        )
        assertTrue(
            LegalDocuments.pendingDocuments(
                LegalDocuments.USER_AGREEMENT_VERSION,
                LegalDocuments.PRIVACY_POLICY_VERSION,
            ).isEmpty(),
        )
        assertEquals(
            listOf(LegalDocuments.PRIVACY_POLICY_KEY),
            LegalDocuments.pendingDocuments(LegalDocuments.USER_AGREEMENT_VERSION, 0).map { it.key },
        )
    }
}
