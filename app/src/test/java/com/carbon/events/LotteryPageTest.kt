/*
 * LotteryPageTest.kt (Suvir)
 *
 * Purpose: Unit tests for the lottery page and My Lotteries: the price range of a lottery's
 * campsites, which lotteries a campsite page lists (open first, then opening later), and one My
 * Lotteries row per lottery however many campsites are in it.
 *
 * AI use: written with AI assistance (November 30, 2026). Prompt: "Write tests for the lottery
 * page's price range and the lists of lotteries." Reviewed, edited and run by Team Carbon.
 *
 * Outstanding issues: none known.
 */
package com.carbon.events

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LotteryPageTest {
    private val now = TestData.NOW
    private val day = TestData.DAY
    private fun site(id: String, price: Int) = TestData.campsite(id, id).copy(pricePerNight = price)
    private fun lot(id: String, campsite: String = "two-jack", start: Long = now - day, end: Long = now + day, group: String = "") =
        Lottery(id, campsite, campsite, "parks", start, end, 2, groupId = group)

    @Test fun priceRange_runsFromTheCheapestCampsiteToTheDearest() {
        val sites = listOf(LotterySite(lot("a"), site("a", 80)), LotterySite(lot("b"), site("b", 45)), LotterySite(lot("c"), null))
        assertEquals(45..80, priceRange(sites))
        assertEquals("$45 – $80 / night", priceRangeText(45..80))
        assertEquals("$65 / night", priceRangeText(65..65))
        assertNull(priceRange(listOf(LotterySite(lot("c"), null))))
    }

    @Test fun aCampsitePage_listsOpenLotteriesFirst_thenThoseOpeningLater_notDrawnOnes() {
        val open = lot("open", end = now + 2 * day)
        val closingSooner = lot("sooner", end = now + day)
        val later = lot("later", start = now + 5 * day, end = now + 9 * day)
        val drawn = lot("drawn").copy(status = LotteryStatus.DRAWN)
        assertEquals(listOf("sooner", "open", "later"), listedLotteries(listOf(later, drawn, open, closingSooner), now).map { it.id })
    }

    @Test fun myLotteries_showsALotteryOverSeveralCampsitesOnce_asTheEntryThatMattersMost() {
        fun item(id: String, status: EntryStatus, group: String = "grp") = MyLotteryItem(WaitlistEntry(id, "me", "Me", now, status), lot(id, group = group), null)
        val rows = onePerLottery(listOf(item("a", EntryStatus.LOST), item("b", EntryStatus.WON), item("c", EntryStatus.WAITING, group = "")))
        assertEquals(2, rows.size)
        val shared = rows.single { it.lottery!!.groupId == "grp" }
        assertEquals("the win shows", "b", shared.lottery!!.id)
        assertEquals(2, shared.campsites)
        assertEquals(1, rows.single { it.lottery!!.id == "c" }.campsites)
    }
}
