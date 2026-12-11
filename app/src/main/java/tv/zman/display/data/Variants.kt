package tv.zman.display.data

import kotlin.random.Random

/**
 * Lets the sheet offer a choice: "{🥞|🐟|🍳} Breakfast" shows one of the three, a different one
 * each [round]. Only braces with a "|" inside count, so other braces are shown as typed. A
 * choice may be empty ("{🎉|}" shows the icon only some of the time).
 *
 * Each choice is shown in turn in a shuffled order, so all of them come up and the same one is
 * never shown twice in a row.
 */
fun pickVariants(text: String, round: Int): String {
    if ('|' !in text) return text
    var group = 0
    val picked = variantPattern.replace(text) { match ->
        val choices = match.groupValues[1].split('|').map { it.trim() }
        choices[pick(text.hashCode() * 31 + group++, round, choices.size)]
    }
    return picked.replace(extraSpaces, " ").trim()
}

/** The text shown in [round], with every "{a|b|c}" choice made. Memorial names are left alone. */
fun ShulData.forDisplay(round: Int) = copy(
    settings = settings.mapValues { pickVariants(it, round) },
    davening = davening.map {
        it.copy(
            section = pickVariants(it.section, round),
            name = pickVariants(it.name, round),
            time = pickVariants(it.time, round),
        )
    },
)

private fun pick(key: Int, round: Int, count: Int): Int {
    if (count == 1) return 0
    if (count == 2) return Math.floorMod(round + key, 2)
    val cycle = Math.floorDiv(round, count)
    val order = shuffledOrder(key, cycle, count)
    // A new cycle mustn't start with the choice the last one ended on. Swapping the first two
    // never changes a cycle's last choice (with 3 or more), so the previous cycle's last is known.
    if (order[0] == shuffledOrder(key, cycle - 1, count).last()) {
        order[0] = order[1].also { order[1] = order[0] }
    }
    return order[Math.floorMod(round, count)]
}

private fun shuffledOrder(key: Int, cycle: Int, count: Int) =
    (0 until count).shuffled(Random(key.toLong() * 1_000_003 + cycle)).toMutableList()

private val variantPattern = Regex("""\{([^{}]*\|[^{}]*)\}""")
private val extraSpaces = Regex(""" {2,}""")
