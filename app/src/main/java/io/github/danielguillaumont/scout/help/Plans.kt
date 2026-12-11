package io.github.danielguillaumont.scout.help

import androidx.annotation.StringRes
import io.github.danielguillaumont.scout.R
import io.github.danielguillaumont.scout.engine.Verdict
import java.util.Locale

/** Where the user lives decides who to report to. Canada and the US first (PLAN.md §12). */
enum class Region {
    CA,
    US,
    ;

    companion object {
        fun fromLocale(locale: Locale = Locale.getDefault()): Region = if (locale.country.equals("US", true)) US else CA
    }
}

/** A one-tap thing a step can do. Every one opens another app where the user confirms. */
sealed interface StepAction {
    @get:StringRes val label: Int

    data class Web(val url: String, override val label: Int = R.string.step_report_button) : StepAction
    data class Dial(val number: String, override val label: Int = R.string.step_report_call) : StepAction
    data object Text7726 : StepAction {
        override val label = R.string.step_7726_button
    }
}

data class Step(
    /** Stable id, used to remember which steps are ticked off. */
    val key: String,
    @StringRes val title: Int,
    @StringRes val body: Int,
    val actions: List<StepAction> = emptyList(),
)

/** What the user says already happened, in the "I think I've been scammed" flow. */
enum class Happened(@StringRes val label: Int) {
    CLICKED(R.string.happened_clicked),
    CARD(R.string.happened_card),
    GIFT_CARD(R.string.happened_gift_card),
    TRANSFER(R.string.happened_transfer),
    CRYPTO(R.string.happened_crypto),
    PASSWORD(R.string.happened_password),
    CODE(R.string.happened_code),
    ID(R.string.happened_id),
    APP(R.string.happened_app),
}

object Links {
    const val CAFC_REPORT = "https://antifraudcentre-centreantifraude.ca/report-signalez-eng.htm"
    const val CAFC_PHONE = "18884958501"
    const val FTC_REPORT = "https://reportfraud.ftc.gov/"
    const val IDENTITY_THEFT = "https://www.identitytheft.gov/"
    const val IC3 = "https://www.ic3.gov/"
    const val SPAM = "7726"
}

/**
 * The plans Scout gives after a verdict, and the emergency checklist. Pure data so it can be tested:
 * every risky verdict must lead to at least one real action.
 */
object Plans {
    fun report(region: Region): Step = when (region) {
        Region.CA -> Step(
            "report",
            R.string.step_report_ca,
            R.string.step_report_ca_body,
            listOf(StepAction.Web(Links.CAFC_REPORT), StepAction.Dial(Links.CAFC_PHONE)),
        )
        Region.US -> Step("report", R.string.step_report_us, R.string.step_report_us_body, listOf(StepAction.Web(Links.FTC_REPORT)))
    }

    /** The plan behind "What do I do now?" or "How do I check safely?". Empty for no red flags. */
    fun whatNow(verdict: Verdict, region: Region): List<Step> = when (verdict) {
        Verdict.LIKELY_SCAM -> listOf(
            Step("dont_reply", R.string.step_dont_reply, R.string.step_dont_reply_body),
            Step("block", R.string.step_block, R.string.step_block_body),
            Step("7726", R.string.step_7726, R.string.step_7726_body, listOf(StepAction.Text7726)),
            report(region),
            Step("delete", R.string.step_delete, R.string.step_delete_body),
        )
        Verdict.BE_CAREFUL -> listOf(
            Step("no_links", R.string.step_no_links, R.string.step_no_links_body),
            Step("own_way", R.string.step_own_way, R.string.step_own_way_body),
            Step("know_them", R.string.step_know_them, R.string.step_know_them_body),
            Step("slow", R.string.step_slow, R.string.step_slow_body),
        )
        Verdict.NO_RED_FLAGS -> emptyList()
    }

    /** Steps for everything that happened, most urgent first, without repeats, then report and tell someone. */
    fun emergency(happened: Set<Happened>, region: Region): List<Step> {
        if (happened.isEmpty()) return emptyList()
        val steps = linkedMapOf<String, Step>()
        fun add(vararg s: Step) = s.forEach { steps.putIfAbsent(it.key, it) }
        // Money first: the sooner the bank or card company hears, the better the odds.
        for (h in Happened.entries.sortedBy { urgency(it) }) {
            if (h !in happened) continue
            when (h) {
                Happened.TRANSFER -> add(Step("bank_call", R.string.em_bank_call, R.string.em_bank_call_body))
                Happened.CARD -> add(
                    Step("card_call", R.string.em_call_card, R.string.em_call_card_body),
                    Step("statement", R.string.em_check_statement, R.string.em_check_statement_body),
                )
                Happened.GIFT_CARD -> add(
                    Step("gift_call", R.string.em_gift_call, R.string.em_gift_call_body),
                    Step("gift_keep", R.string.em_gift_keep, R.string.em_gift_keep_body),
                )
                Happened.CRYPTO -> {
                    add(Step("crypto_call", R.string.em_crypto_call, R.string.em_crypto_call_body))
                    if (region == Region.US) add(Step("ic3", R.string.em_crypto_ic3, R.string.em_crypto_ic3_body, listOf(StepAction.Web(Links.IC3))))
                }
                Happened.APP -> add(
                    Step("app_offline", R.string.em_app_offline, R.string.em_app_offline_body),
                    Step("app_remove", R.string.em_app_remove, R.string.em_app_remove_body),
                    Step("app_bank", R.string.em_app_bank, R.string.em_app_bank_body),
                    Step("app_pw", R.string.em_app_pw, R.string.em_app_pw_body),
                )
                Happened.CODE -> add(
                    Step("code_lock", R.string.em_code_lock, R.string.em_code_lock_body),
                    Step("code_call", R.string.em_code_call, R.string.em_code_call_body),
                )
                Happened.PASSWORD -> add(
                    Step("pw_change", R.string.em_pw_change, R.string.em_pw_change_body),
                    Step("pw_reuse", R.string.em_pw_reuse, R.string.em_pw_reuse_body),
                    Step("pw_2step", R.string.em_pw_2step, R.string.em_pw_2step_body),
                )
                Happened.ID -> when (region) {
                    Region.CA -> add(Step("id_ca", R.string.em_id_ca, R.string.em_id_ca_body))
                    Region.US -> add(
                        Step("id_us", R.string.em_id_us, R.string.em_id_us_body, listOf(StepAction.Web(Links.IDENTITY_THEFT))),
                        Step("id_freeze", R.string.em_id_freeze, R.string.em_id_freeze_body),
                    )
                }
                Happened.CLICKED -> add(
                    Step("close_page", R.string.em_close_page, R.string.em_close_page_body),
                    Step("only_tapped", R.string.em_only_tapped, R.string.em_only_tapped_body),
                )
            }
        }
        val reportActions = if (region == Region.CA) {
            listOf(StepAction.Dial(Links.CAFC_PHONE), StepAction.Web(Links.CAFC_REPORT))
        } else {
            listOf(StepAction.Web(Links.FTC_REPORT))
        }
        add(Step("em_report", R.string.em_report, if (region == Region.CA) R.string.em_report_ca_body else R.string.em_report_us_body, reportActions))
        add(Step("tell", R.string.em_tell, R.string.em_tell_body))
        return steps.values.toList()
    }

    /** Lower is more urgent. Money that can still be stopped comes first; access to devices next. */
    fun urgency(h: Happened): Int = when (h) {
        Happened.TRANSFER -> 0
        Happened.CARD -> 1
        Happened.GIFT_CARD -> 2
        Happened.CRYPTO -> 3
        Happened.APP -> 4
        Happened.CODE -> 5
        Happened.PASSWORD -> 6
        Happened.ID -> 7
        Happened.CLICKED -> 8
    }

    /** Losing money to these makes "recovery" scammers likely to call next. */
    fun lostMoney(happened: Set<Happened>) =
        happened.any { it == Happened.CARD || it == Happened.GIFT_CARD || it == Happened.TRANSFER || it == Happened.CRYPTO }
}
