package tv.zman.display.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VariantsTest {
    @Test
    fun textWithoutChoicesIsUnchanged() {
        assertEquals("Shacharit", pickVariants("Shacharit", 3))
        assertEquals("{not a choice} Mincha", pickVariants("{not a choice} Mincha", 3))
        assertEquals("Mincha | Maariv", pickVariants("Mincha | Maariv", 3))
    }

    @Test
    fun picksOneChoice() {
        val shown = pickVariants("{🥞|🐟|🍳} Breakfast", 5)
        assertTrue(shown, shown in setOf("🥞 Breakfast", "🐟 Breakfast", "🍳 Breakfast"))
    }

    @Test
    fun everyChoiceComesUpAndNeverTwiceInARow() {
        for (count in 2..6) {
            val choices = (1..count).map { "c$it" }
            val text = "{" + choices.joinToString("|") + "} Kiddush"
            val shown = (0 until 200).map { pickVariants(text, it) }
            assertEquals(choices.map { "$it Kiddush" }.toSet(), shown.toSet())
            shown.zipWithNext().forEach { (a, b) -> assertNotEquals("count $count", a, b) }
        }
    }

    @Test
    fun emptyChoiceLeavesNoExtraSpace() {
        val shown = (0 until 10).map { pickVariants("{🎉|} Kiddush", it) }.toSet()
        assertEquals(setOf("🎉 Kiddush", "Kiddush"), shown)
    }

    @Test
    fun severalGroupsInOneCell() {
        val shown = pickVariants("{A|B} and {C|D}", 1)
        assertTrue(shown, Regex("[AB] and [CD]").matches(shown))
    }
}
