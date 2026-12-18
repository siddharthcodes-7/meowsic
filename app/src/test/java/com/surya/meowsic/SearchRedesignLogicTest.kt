package com.surya.meowsic

import com.surya.meowsic.data.search.BrowseCategory
import com.surya.meowsic.data.search.BrowseCategoryGroup
import com.surya.meowsic.data.search.MeowsicBrowseCategories
import com.surya.meowsic.presentation.search.easedColorStops
import com.surya.meowsic.presentation.search.meowsicCategoryGradient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchRedesignLogicTest {

    @Test
    fun curatedCategories_groupIntoSixExactSectionsTotalling49() {
        val sections = MeowsicBrowseCategories.groupBrowseCategories(
            MeowsicBrowseCategories.curatedCategories
        )

        assertEquals(BrowseCategoryGroup.entries, sections.map { it.group })
        assertEquals(
            listOf(12, 10, 13, 5, 7, 2),
            sections.map { it.categories.size }
        )
        assertEquals(49, sections.sumOf { it.categories.size })

        // Verify "See all" visibility rule (size > 6)
        assertTrue(sections[0].categories.size > 6)  // Moods & Activities
        assertTrue(sections[1].categories.size > 6)  // Languages
        assertTrue(sections[2].categories.size > 6)  // Genres
        assertFalse(sections[3].categories.size > 6) // Classical & Devotional
        assertTrue(sections[4].categories.size > 6)  // World
        assertFalse(sections[5].categories.size > 6) // More
    }

    @Test
    fun languageQuickChips_resolveExactTargetsIncludingHindiBollywood() {
        val chips = MeowsicBrowseCategories.languageQuickChips
        assertEquals(9, chips.size)

        val hindiChip = chips.first()
        assertEquals("Hindi/Bollywood", hindiChip.label)
        val hindiTarget = MeowsicBrowseCategories.resolveQuickChipCategory(
            chip = hindiChip,
            categories = MeowsicBrowseCategories.curatedCategories
        )
        assertEquals("bollywood_desi", hindiTarget.id)
        assertEquals("Bollywood & Desi", hindiTarget.title)

        chips.forEach { chip ->
            val resolved = MeowsicBrowseCategories.resolveQuickChipCategory(
                chip = chip,
                categories = MeowsicBrowseCategories.curatedCategories
            )
            assertEquals(chip.targetCategoryId, resolved.id)
            assertEquals(chip.targetCategoryTitle, resolved.title)
        }
    }

    @Test
    fun assignNonAdjacentSectionPalettes_preventsHorizontalAndVerticalSameHueNeighbors() {
        // Feed worst-case identical hue tiles to force reassignment
        val allRed = (0 until 12).map { idx ->
            BrowseCategory(
                id = "cat_$idx",
                title = "Cat $idx",
                searchQuery = "cat $idx",
                startColorHex = 0xFFDC2626,
                endColorHex = 0xFF991B1B
            )
        }

        val recolored = MeowsicBrowseCategories.assignNonAdjacentSectionPalettes(allRed)
        for (i in recolored.indices) {
            val hue = MeowsicBrowseCategories.hueFamilyOf(recolored[i].startColorHex)
            if (i % 2 == 1) {
                val leftHue = MeowsicBrowseCategories.hueFamilyOf(recolored[i - 1].startColorHex)
                assertNotEquals("Horizontal clash at $i", leftHue, hue)
            }
            if (i >= 2) {
                val topHue = MeowsicBrowseCategories.hueFamilyOf(recolored[i - 2].startColorHex)
                assertNotEquals("Vertical clash at $i", topHue, hue)
            }
        }

        // Also assert every grouped curated section obeys the neighbor hue guard
        val sections = MeowsicBrowseCategories.groupBrowseCategories(
            MeowsicBrowseCategories.curatedCategories
        )
        for (section in sections) {
            val cats = section.categories
            for (i in cats.indices) {
                val hue = MeowsicBrowseCategories.hueFamilyOf(cats[i].startColorHex)
                if (i % 2 == 1) {
                    val leftHue = MeowsicBrowseCategories.hueFamilyOf(cats[i - 1].startColorHex)
                    assertNotEquals("${section.group} horizontal clash at $i", leftHue, hue)
                }
                if (i >= 2) {
                    val topHue = MeowsicBrowseCategories.hueFamilyOf(cats[i - 2].startColorHex)
                    assertNotEquals("${section.group} vertical clash at $i", topHue, hue)
                }
            }
        }
    }

    @Test
    fun resolveCategoryGroup_handlesRnbAndExactOrder() {
        assertEquals(
            BrowseCategoryGroup.GENRES,
            MeowsicBrowseCategories.resolveCategoryGroup("rnb_soul", "R&B & Soul")
        )
        assertEquals(
            BrowseCategoryGroup.CLASSICAL_AND_DEVOTIONAL,
            MeowsicBrowseCategories.resolveCategoryGroup("carnatic_classical", "Carnatic Classical")
        )
        assertEquals(
            BrowseCategoryGroup.MORE,
            MeowsicBrowseCategories.resolveCategoryGroup("family", "Family")
        )
    }

    @Test
    fun meowsicCategoryGradient_isDeterministicVibrantAndSmoothstepped() {
        val first = meowsicCategoryGradient("Chill & Relax")
        val second = meowsicCategoryGradient("Chill & Relax")
        val other = meowsicCategoryGradient("Tamil")

        assertEquals(2, first.size)
        assertEquals(first, second)
        assertNotEquals(first, other)

        first.forEach { color ->
            assertEquals(1f, color.alpha, 0.0001f)
            assertTrue(color.red in 0f..1f)
            assertTrue(color.green in 0f..1f)
            assertTrue(color.blue in 0f..1f)
        }

        val stops = easedColorStops(first)
        assertEquals(25, stops.size)
        assertEquals(0f, stops.first().first, 0.0001f)
        assertEquals(1f, stops.last().first, 0.0001f)
        assertEquals(first[0], stops.first().second)
        assertEquals(first[1], stops.last().second)
        assertEquals(0.5f, stops[12].first, 0.0001f)
    }
}
