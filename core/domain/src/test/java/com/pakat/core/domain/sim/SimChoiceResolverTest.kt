package com.pakat.core.domain.sim

import org.junit.Assert.assertEquals
import org.junit.Test

class SimChoiceResolverTest {

    @Test
    fun `conversation SIM wins when active`() {
        assertEquals(
            SimChoice.Chosen(7, SimChoice.Source.CONVERSATION),
            SimChoiceResolver.resolve(
                conversationSim = 7,
                appDefaultSim = 3,
                deviceDefaultSmsSim = 3,
                activeSubscriptionIds = listOf(3, 7),
            ),
        )
    }

    @Test
    fun `stored conversation SIM gone asks instead of silently switching`() {
        assertEquals(
            SimChoice.StoredSimGone(7),
            SimChoiceResolver.resolve(
                conversationSim = 7,
                appDefaultSim = 3,
                deviceDefaultSmsSim = 3,
                activeSubscriptionIds = listOf(3),
            ),
        )
    }

    @Test
    fun `app default beats device default`() {
        assertEquals(
            SimChoice.Chosen(7, SimChoice.Source.APP_DEFAULT),
            SimChoiceResolver.resolve(null, 7, 3, listOf(3, 7)),
        )
    }

    @Test
    fun `stale app default falls through to device default`() {
        assertEquals(
            SimChoice.Chosen(3, SimChoice.Source.DEVICE_DEFAULT),
            SimChoiceResolver.resolve(null, 9, 3, listOf(3, 7)),
        )
    }

    @Test
    fun `single active SIM is chosen when nothing is stored`() {
        assertEquals(
            SimChoice.Chosen(5, SimChoice.Source.SINGLE_ACTIVE),
            SimChoiceResolver.resolve(null, null, null, listOf(5)),
        )
    }

    @Test
    fun `two active SIMs and no preference means no choice`() {
        assertEquals(
            SimChoice.NoSimAvailable,
            SimChoiceResolver.resolve(null, null, null, listOf(3, 7)),
        )
    }

    @Test
    fun `no SIMs at all means no choice`() {
        assertEquals(
            SimChoice.NoSimAvailable,
            SimChoiceResolver.resolve(null, null, null, emptyList()),
        )
    }

    @Test
    fun `display name prefers the custom label and never shows a carrier`() {
        assertEquals("کاری", SimDisplayName.of(slotIndex = 1, customLabel = "کاری"))
        assertEquals("SIM 2", SimDisplayName.of(slotIndex = 1, customLabel = null))
        assertEquals("SIM 1", SimDisplayName.of(slotIndex = 0, customLabel = "  "))
    }
}
