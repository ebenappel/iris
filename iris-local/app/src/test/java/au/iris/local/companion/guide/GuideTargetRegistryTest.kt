package au.iris.local.companion.guide

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GuideTargetRegistryTest {

    private val screenViewport = GuideRect(left = 0f, top = 0f, right = 1080f, bottom = 2200f)

    @Test
    fun registryDefinesAllRequiredStableTargets() {
        val required = setOf(
            GuideTargetId.TALK,
            GuideTargetId.GROUNDING,
            GuideTargetId.THEMES,
            GuideTargetId.HELP,
            GuideTargetId.LOW_ENERGY,
            GuideTargetId.REMINDERS,
        )
        assertEquals(required, GuideTargetId.entries.toSet())
        assertEquals(required.size, GuideTargetId.entries.map { it.stableId }.toSet().size)
    }

    @Test
    fun registersAndResolvesTargetInsideViewport() {
        val registry = GuideTargetRegistry()
        val talkBounds = GuideRect(left = 180f, top = 2000f, right = 360f, bottom = 2160f)

        registry.register(GuideTargetId.TALK, talkBounds)

        assertTrue(GuideTargetId.TALK in registry.registeredIds())
        assertEquals(talkBounds, registry.resolve(GuideTargetId.TALK, screenViewport))
        assertEquals(GuidePresentDirection.LEFT, registry.resolveDirection(GuideTargetId.TALK, screenViewport))
    }

    @Test
    fun unregistersTargetCleanly() {
        val registry = GuideTargetRegistry()
        registry.register(GuideTargetId.THEMES, GuideRect(700f, 120f, 900f, 200f))
        assertEquals(GuidePresentDirection.RIGHT, registry.resolveDirection(GuideTargetId.THEMES, screenViewport))

        registry.unregister(GuideTargetId.THEMES)

        assertNull(registry.resolve(GuideTargetId.THEMES, screenViewport))
        assertEquals(GuidePresentDirection.NONE, registry.resolveDirection(GuideTargetId.THEMES, screenViewport))
    }

    @Test
    fun missingOrOffScreenTargetReturnsNull() {
        val registry = GuideTargetRegistry()
        assertNull(registry.resolve(GuideTargetId.REMINDERS, screenViewport))

        // Off-screen below viewport after scroll
        registry.register(GuideTargetId.REMINDERS, GuideRect(40f, 2500f, 1000f, 2700f))
        assertNull(registry.resolve(GuideTargetId.REMINDERS, screenViewport))
        assertEquals(GuidePresentDirection.NONE, registry.resolveDirection(GuideTargetId.REMINDERS, screenViewport))
    }

    @Test
    fun boundsUpdateReflectsScrollAndLayoutChanges() {
        val registry = GuideTargetRegistry()
        val initial = GuideRect(40f, 1600f, 500f, 1750f)
        val afterScroll = GuideRect(40f, 800f, 500f, 950f)

        registry.register(GuideTargetId.HELP, initial)
        assertEquals(initial, registry.resolve(GuideTargetId.HELP, screenViewport))

        registry.register(GuideTargetId.HELP, afterScroll)
        assertEquals(afterScroll, registry.resolve(GuideTargetId.HELP, screenViewport))

        // Invalid zero-area bounds clear stale entry
        registry.register(GuideTargetId.HELP, GuideRect(0f, 0f, 0f, 0f))
        assertNull(registry.resolve(GuideTargetId.HELP, screenViewport))
    }
}
