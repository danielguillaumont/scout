package io.github.danielguillaumont.scout.help

import io.github.danielguillaumont.scout.engine.Verdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlansTest {
    @Test
    fun `every risky verdict leads to at least one real action`() {
        for (region in Region.entries) {
            for (v in listOf(Verdict.LIKELY_SCAM, Verdict.BE_CAREFUL)) {
                assertTrue("$v in $region has no steps", Plans.whatNow(v, region).isNotEmpty())
            }
            val scam = Plans.whatNow(Verdict.LIKELY_SCAM, region)
            assertTrue("A scam plan in $region must offer one-tap actions", scam.any { it.actions.isNotEmpty() })
            assertTrue("A scam plan must include 7726", scam.any { StepAction.Text7726 in it.actions })
        }
        assertTrue(Plans.whatNow(Verdict.NO_RED_FLAGS, Region.CA).isEmpty())
    }

    @Test
    fun `reporting goes to the right agency for the region`() {
        val ca = Plans.report(Region.CA).actions
        assertTrue(StepAction.Web(Links.CAFC_REPORT) in ca)
        assertTrue(StepAction.Dial(Links.CAFC_PHONE) in ca)
        assertEquals(listOf(StepAction.Web(Links.FTC_REPORT)), Plans.report(Region.US).actions)
    }

    @Test
    fun `every link the plans open is https on an official site`() {
        val official = listOf("antifraudcentre-centreantifraude.ca", "reportfraud.ftc.gov", "www.identitytheft.gov", "www.ic3.gov")
        val all = Region.entries.flatMap { r ->
            Plans.whatNow(Verdict.LIKELY_SCAM, r) + Plans.emergency(Happened.entries.toSet(), r)
        }.flatMap { it.actions }.filterIsInstance<StepAction.Web>()
        assertTrue(all.isNotEmpty())
        all.forEach { a ->
            assertTrue(a.url, a.url.startsWith("https://"))
            assertTrue(a.url, official.any { host -> a.url.removePrefix("https://").startsWith("$host/") })
        }
    }

    @Test
    fun `money that can still be stopped comes first`() {
        val steps = Plans.emergency(setOf(Happened.CLICKED, Happened.PASSWORD, Happened.TRANSFER), Region.CA)
        assertEquals("bank_call", steps.first().key)
        assertTrue(steps.indexOfFirst { it.key == "pw_change" } < steps.indexOfFirst { it.key == "close_page" })
    }

    @Test
    fun `emergency plan always ends with report and tell someone, without repeats`() {
        for (r in Region.entries) {
            for (h in Happened.entries) {
                val keys = Plans.emergency(setOf(h), r).map { it.key }
                assertEquals(listOf("em_report", "tell"), keys.takeLast(2))
                assertEquals(keys.size, keys.toSet().size)
            }
            val all = Plans.emergency(Happened.entries.toSet(), r).map { it.key }
            assertEquals(all.size, all.toSet().size)
        }
        assertTrue(Plans.emergency(emptySet(), Region.US).isEmpty())
    }

    @Test
    fun `identity theft steps match the region`() {
        assertTrue(Plans.emergency(setOf(Happened.ID), Region.CA).any { it.key == "id_ca" })
        val us = Plans.emergency(setOf(Happened.ID), Region.US).map { it.key }
        assertTrue("id_us" in us && "id_freeze" in us && "id_ca" !in us)
    }

    @Test
    fun `losing money triggers the recovery scam warning`() {
        assertTrue(Plans.lostMoney(setOf(Happened.GIFT_CARD)))
        assertTrue(!Plans.lostMoney(setOf(Happened.CLICKED, Happened.PASSWORD)))
    }
}
