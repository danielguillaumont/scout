package io.github.danielguillaumont.scout.engine

/** Everything a rule can look at. Rules match against [text] (normalised, lowercase). */
class RuleContext(
    val original: String,
    val normalized: NormalizedText,
    val links: List<LinkReport>,
    val phones: List<Span>,
    val money: List<Span>,
) {
    val text: String get() = normalized.text

    fun find(regex: Regex): List<Span> = regex.findAll(text).map { normalized.toOriginal(it.range.first, it.range.last + 1) }.toList()

    fun has(regex: Regex): Boolean = regex.containsMatchIn(text)

    val hasLink: Boolean get() = links.isNotEmpty()
    val hasPhone: Boolean get() = phones.isNotEmpty()
    val hasMoney: Boolean get() = money.isNotEmpty()
    val hasContactRoute: Boolean get() = hasLink || hasPhone
}

/** A text rule: returns the spans that triggered it, or null when it doesn't fire. */
fun interface Rule {
    fun evaluate(ctx: RuleContext): List<Span>?
}

private fun rx(pattern: String) = Regex(pattern, setOf(RegexOption.IGNORE_CASE))

/** Fires when any of [patterns] match. */
private fun anyOf(vararg patterns: Regex) = Rule { ctx ->
    patterns.flatMap { ctx.find(it) }.takeIf { it.isNotEmpty() }
}

/** Fires when [main] matches AND [also] holds. Highlights [main] (and [highlightAlso] if given). */
private fun whenAlso(main: Regex, highlightAlso: Regex? = null, also: (RuleContext) -> Boolean) = Rule { ctx ->
    val spans = ctx.find(main)
    if (spans.isEmpty() || !also(ctx)) null else spans + (highlightAlso?.let { ctx.find(it) } ?: emptyList())
}

/**
 * Text rules for the red flags that can be spotted from wording alone. Phrases are matched on
 * normalised text, so "G I F T  C A R D S", "g1ft c@rds" and fullwidth letters all match.
 */
object Rules {
    // Shared vocabulary
    private val payVerb = rx("""\b(pay|paid|payment|send|sent|deposit|transfer|buy|purchase|load|wire|top ?up|cash ?out)\b""")
    private val problem = rx(
        """\b(suspend\w*|locked|lock(ed)? out|block(ed)?|unusual|suspicious|verify|verification|confirm|update (your|payment|billing|details|information|account|info)|failed|declined|expired?|held|on hold|unpaid|outstanding|owe|overdue|refund|reactivate|restore|security alert|limited|restricted|log ?in|sign ?in|re-?deliver\w*|missed delivery|customs|penalt\w*|fine|deactivat\w*|disabled|compromised|unauthori[sz]ed|fraud (alert|team|department|unit)|did you (make|attempt|authori[sz]e))\b"""
    )
    private val actionAsk =
        rx("""\b(click|tap|visit|go to|open|call|reply|text back|log ?in|sign ?in|follow (the|this) link|link below)\b""")

    /**
     * "You've won $2,000! To claim, call ..." A prize you never entered for, collected by contacting
     * them. The scorer treats a won prize plus a claim-by-contact ask as worth checking.
     */
    val prizeWon =
        rx(
            """\b(you('ve| have)? (won|been awarded)|winner|(was|were|has been|have been) awarded|awarded (a|an|you)|guaranteed (a )?(prize|award|cash)|(bonus|caller|cash) prize)\b"""
        )
    val claimAsk = rx("""\b(to (claim|collect|redeem)|claim (it|now|today|yours|your \w+))\b""")
    val contactVerb = rx("""\b(call|dial|text|txt|reply|send)\b""")

    /** "If you didn't make this purchase, call ..." The refund call-back trick. */
    val callBack =
        rx(
            """\b(if (this was not you|this wasn'?t you|you (did not|didn'?t|do not|don'?t) (make|place|authori[sz]e|recogni[sz]e|request|order)( (this|the) (purchase|order|charge|payment))?)|to (cancel|dispute) (this|the|your) (order|purchase|charge|payment|transaction))\b"""
        )

    /**
     * Payment diversion: "our bank details have changed", "pay the rent to my new account". The classic
     * invoice and landlord fraud. The scorer treats it as a reason to check before paying.
     */
    val accountChange =
        rx(
            """\b((bank|banking|account|payment) (details|information|info) (have |has )?(changed|been updated)|(to|into) (my|our|the) new (bank )?account|new (bank|banking) (details|information|info))\b"""
        )

    private fun problemOrAction(ctx: RuleContext) = ctx.has(problem) && (ctx.hasContactRoute || ctx.has(actionAsk) || ctx.has(payVerb))

    // Pressure
    private val pr01 = anyOf(
        rx(
            """\b(within|in the next|in|before)\s+(\d{1,3}|one|two|three|twenty[- ]?four|forty[- ]?eight)\s*(hours?|hrs?|h|minutes?|mins?|days?)\b"""
        ),
        rx(
            """\b(urgent(ly)?|immediately|act now|(pay|respond|call|reply) now|(today|tonight) (or|to avoid)|right away|asap|final (notice|warning|reminder|attempt)|(2nd|second|3rd|third) attempt|last (chance|warning|notice|attempt)|expires? (today|tonight|soon)|today only|time[- ]sensitive|respond now|without delay|as soon as possible)\b"""
        ),
    )
    private val threats = rx(
        """\b(arrest(ed)?|warrant|lawsuit|legal action|prosecut\w*|jail|prison|deport\w*|suspended|will be (locked|closed|suspended|terminated|disabled|deactivated|cancel+ed|block(ed)?|restricted)|permanently (closed|locked|deleted)|(will be|being) (disconnected|shut off|cut( off)?)|frozen|seiz(e|ed|ure)|penalt(y|ies)|criminal|charges (will|have))\b"""
    )

    /**
     * "Your account has been blocked", "we've locked your card". Banks do send this, but they tell you
     * to call the number on your card or open their app. With a link to tap, it's the locked-account scare.
     */
    private val lockedWithLink = rx(
        """\b((account|card|sim|id|wallet|profile)( has| have)? (been |is |was )?(temporarily |permanently )?(blocked|locked|restricted|deactivated|disabled|closed)|(we('ve| have)|has|have) (temporarily )?(locked|blocked|restricted|limited|disabled|deactivated) your)\b"""
    )
    private val pr02 = Rule { ctx ->
        val spans = ctx.find(threats) + (if (ctx.hasLink) ctx.find(lockedWithLink) else emptyList())
        spans.takeIf { it.isNotEmpty() }
    }
    private val pr03 = anyOf(
        rx(
            """\b(you('ve| have)? (won|been selected)|winner|congratulations|claim (your|the) (prize|reward|gift|refund|money|funds)|(was|were|has been|have been|been) awarded|awarded (a|an|you)|guaranteed (a )?(prize|award|cash)|(bonus|caller) prize|won (a |an )?(guaranteed |free )?[$£€]?\d|free (gift|iphone|ipad|reward|money)|unclaimed (refund|funds|prize|money)|cash prize|lottery|jackpot|eligible for (a|your) (refund|rebate|payment|grant)|tax refund|you('re| are) owed|(loan|debt) (forgiveness|relief|cancel+ation)|eligible for (forgiveness|relief|compensation|a (loan|grant|settlement))|(convert|redeem|cash) (your |the )?([a-z]+ )?points? (in|into|to|for|as) cash)\b"""
        ),
    )
    private val newNumber =
        rx(
            """\b(new (number|phone|mobile)|my (old )?phone (broke|is broken|died|fell|is (damaged|lost))|lost my phone|(dropped|broke) my phone|this is my new|save (this|my new) number|text me (on|at) this number)\b"""
        )
    private val familyAddress =
        rx(
            """\b(hi|hey|hello|hiya)\s+(mum|mom|mam|ma|dad|mummy|mommy|daddy|grandma|grandpa|nana|granny|gran)\b|\b(mum|mom|dad),""" +
                """|\b(mum|mom|mam|dad|grandma|grandpa|nana|granny|gran|auntie|aunt|uncle)\W+(it'?s|its) me\b""" +
                """|\bit'?s (me,? )?your (son|daughter|grandson|granddaughter|kid|child|nephew|niece)\b""",
        )
    private val helpAsk =
        rx("""\b(help|favou?r|bill|pay|money|transfer|urgent|need (some|a)|need \$?\d|in trouble|emergency|gift ?cards?|bail|lawyer|hospital)\b""")
    private val pr04 = Rule { ctx ->
        val nn = ctx.find(newNumber)
        if (nn.isEmpty()) return@Rule null
        val fam = ctx.find(familyAddress)
        if (fam.isNotEmpty() || ctx.has(helpAsk)) nn + fam else null
    }
    private val pr05 = anyOf(
        rx(
            """\b(keep (this|it) (between us|secret|private|confidential|to yourself|quiet)|don'?t (tell|inform|call|contact) (your |the )?(bank|family|anyone|anybody|husband|wife|kids|children|son|daughter|police|teller|branch|mom|mum|dad|parents|grandma|grandpa)|do not (tell|inform|discuss|mention|contact) (your |the )?(bank|family|anyone|husband|wife|kids|children|son|daughter|police|teller|branch|this)|tell no one|confidential matter|don'?t (mention|say) (this|it|anything) to|between you and me)\b"""
        ),
    )
    private val pr06 = anyOf(
        rx(
            """\b(my (love|darling|dear one|sweetheart|beloved|queen|king)|soul ?mate|meant to be|fell in love with you|can'?t stop thinking about you|i('ve| have) never felt this way|you('re| are) my (everything|destiny))\b"""
        ),
    )
    private val pr07 = whenAlso(
        rx(
            """\b(in (the )?hospital|surgery|stranded|stuck (at|in) (the )?(airport|border|customs)|had an accident|car accident|my (kids|children) are (hungry|sick)|can'?t afford|medical bills?|need help urgently|please help me|i'?m in trouble|bail)\b"""
        ),
    ) { it.has(payVerb) || it.hasMoney }
    private val pr08 = anyOf(
        rx(
            """\b(specially (selected|chosen)|you('ve| have) been (chosen|selected|pre-?approved|picked)|exclusive (offer|invitation|opportunity)|hand-?picked|lucky (customer|winner|visitor)|selected (customer|member))\b"""
        ),
    )
    private val pr09 = anyOf(
        rx(
            """\b((only )?(\d+|a few|a handful of) (spots?|places|seats) (left|remaining)|only \d+ (left|remaining)|limited (time|spots?|offer|places)|while (stocks?|supplies) last|spots? (are )?filling (up )?fast|almost gone|ends (tonight|today|at midnight)|lots of (people|interest)|(many|other|lots of) (people|buyers) (want|are (interested|asking))|first come,? first served|(deposit|pay) (\$?\d+ )?to hold)\b"""
        ),
    )
    private val pr10 = Rule { ctx ->
        val rec = ctx.find(
            rx(
                """\b(i (have|recorded|hacked|saw) (your|you)\b.{0,40}(video|camera|webcam|photos?|pictures?|device)|(video|photos?|pictures?|recording)s? of you|your (webcam|camera) (recorded|was)|intimate|explicit|adult (site|video))"""
            )
        )
        val threat = ctx.find(
            rx(
                """\b((share|send|post|release|leak) (it|them|this|the (video|photos?))( to| with)? (your|all your|every) (contacts|friends|family|followers)|or (i|we) (will|'ll) (share|send|post|release|leak))"""
            )
        )
        if (rec.isNotEmpty() && (threat.isNotEmpty() || ctx.has(payVerb))) rec + threat else null
    }
    private val pr11 = whenAlso(
        rx(
            """\b(is (this|that) (really )?you\b|looks? like you|saw (you|your (photo|picture|video))|you('re| are) in this (video|photo|picture)|guess who|you won'?t believe (this|what))"""
        ),
    ) { it.hasLink }
    private val pr12 = anyOf(
        rx(
            """\b((text|message|chat|contact|add|reach) (me|us) (on|via) (whatsapp|telegram|signal|wechat|line|kik|viber)|move (this|our chat|our conversation) (to )?(whatsapp|telegram|signal)|let'?s (talk|chat|continue) (on|over) (whatsapp|telegram|signal)|whatsapp me|telegram me)\b"""
        ),
        rx("""\b(t\.me/|wa\.me/)"""),
    )
    private val pr13 = anyOf(
        rx(
            """\b(sorry,? (wrong number|i think i (have|got) the wrong (number|person))|(is this|are you) [a-z]+\?\s*(it'?s|this is) [a-z]+|did i (text|message) the wrong (person|number)|oh sorry,? (i )?(must|might) have (the )?wrong number)"""
        ),
    )

    // Pretending
    private val bank =
        rx(
            """\b(td|bank|banking|rbc|royal bank|td bank|td canada trust|scotia ?bank|bmo|cibc|desjardins|tangerine|simplii|national bank|chase|wells fargo|bank of america|bofa|citi ?bank|capital one|hsbc|us bank|visa|mastercard|amex|american express|paypal|credit card|debit card|online banking""" +
                // Words only banks use, and big banks abroad whose fakes reach Canadian phones too.
                """|net ?banking|atm card|a/c|kyc|pan ?card|aadhaa?r|sbi|yono|hdfc|icici|kotak|indusind|pnb|barclays|lloyds|natwest|santander|monzo|commbank|westpac|nedbank|absa|maybank)\b"""
        )
    private val pt01 = whenAlso(bank) { problemOrAction(it) }
    private val taxAgency =
        rx(
            """\b(cra|canada revenue( agency)?|irs|internal revenue( service)?|hmrc|tax (office|agency|department|authority)|revenue agency|service canada|social insurance|sin number|social security|ssa""" +
                """|ato|australian taxation( office)?|income ?tax (department|refund|return)|hm revenue|my ?gov)\b"""
        )
    private val pt02 = whenAlso(taxAgency) { it.has(problem) || it.has(payVerb) || it.hasContactRoute || it.has(pr03Words) }
    private val pr03Words = rx("""\b(refund|rebate|benefit|credit|grant|payment)\b""")
    private val courier =
        rx(
            """\b(canada post|postes canada|usps|ups|fedex|dhl|purolator|royal mail|parcel|package|shipment|courier|delivery""" +
                """|auspost|australia post|evri|hermes|yodel|parcelforce|india post|speed post|postnl|dpd|gls|correos|aramex|an post|nz post|la poste|postal service|us-?postal)\b"""
        )
    private val pt03 = whenAlso(courier) {
        it.has(
            rx(
                """\b(held|on hold|unable to deliver|could not be delivered|failed delivery|delivery (failed|attempt)|missed delivery|redeliver\w*|re-?schedule|address (is )?(incomplete|incorrect|invalid|unclear)|customs|fee|pay|update (your )?(address|details)""" +
                    """|(cannot|can'?t|couldn'?t|unable to) be delivered|(incomplete|incorrect|invalid|wrong|insufficient|unclear) (street |house |door |shipping |delivery )?(address|information)""" +
                    """|(re-?)?confirm (your )?(delivery |shipping )?(address|details)|returned to (the )?(warehouse|sender|depot))\b"""
            )
        ) &&
            (it.hasLink || it.has(payVerb) || it.has(installApp))
    }
    private val installApp = rx("""\b((download|install) (this|the|our|an?) [\w ]{0,20}\b(app|apk|application)|\.apk\b)""")
    private val tech =
        rx(
            """\b(microsoft|windows|apple (support|care|id)|icloud|google|norton|mcafee|geek squad|tech(nical)? support|help ?desk|it department|antivirus)\b"""
        )
    private val pt04 = whenAlso(tech) {
        it.has(
            rx(
                """\b(virus|infected|hacked|compromised|malware|trojan|security (alert|warning|breach)|subscription|renew(al|ed)?|auto-?renew|invoice|charged|call (us|now|this number)|refund)\b"""
            )
        )
    }
    private val bossRole = rx("""\b(ceo|boss|manager|director|president|supervisor|this is [a-z]+ from (work|the office|hr))\b""")
    private val favour =
        rx(
            """\b(are you (available|free|at your desk|around)|i need a (quick |small |little )?favou?r|in a meeting|can'?t (talk|call|take calls) (right )?now|need you to (buy|get|pick up|handle))\b"""
        )
    private val pt05 = Rule { ctx ->
        val f = ctx.find(favour)
        if (f.isEmpty()) return@Rule null
        val r = ctx.find(bossRole)
        if (r.isNotEmpty() || ctx.has(rx("""\bgift ?cards?\b"""))) f + r else null
    }
    private val pt06 = anyOf(
        rx(
            """\b(it'?s (me|your) (son|daughter|grandson|granddaughter|nephew|niece|mom|mum|dad|kid)|this is your (son|daughter|grandson|granddaughter|nephew|niece|kid|grandchild)|it'?s me,? (your )?(son|daughter|grandson|granddaughter))\b"""
        ),
    )
    private val police =
        rx(
            """\b(police|rcmp|fbi|sheriff|officer|detective|court|judge|warrant|badge (number|#|no)|case (number|#|no)|border services|cbsa|immigration)\b"""
        )
    private val pt07 =
        whenAlso(police) { it.has(payVerb) || it.has(rx("""\b(fine|bail|arrest|penalt\w*|gift ?cards?|bitcoin|crypto)\b""")) }
    private val utility =
        rx(
            """\b(hydro|electric(ity)?|power (company|bill|service)|gas (company|bill|service)|enbridge|water (bill|service)|utility|utilities|bc hydro|hydro one|toronto hydro|con ?ed)\b"""
        )
    private val pt08 =
        whenAlso(utility) {
            it.has(rx("""\b(disconnect\w*|shut ?off|cut off|will be cut|overdue|unpaid|past due|final notice|bill (was |is )?not (updated?|paid))\b""")) &&
                (it.has(payVerb) || it.hasContactRoute || it.has(rx("""\b(call|contact)\b""")))
        }
    private val subscription =
        rx("""\b(netflix|amazon|prime|disney\+?|spotify|apple (id|music|tv)|itunes|hulu|crave|youtube premium|subscription|membership|geek squad|norton|mcafee|protection plan)\b""")
    private val pt09 = whenAlso(subscription) {
        it.has(rx("""\b(payment (failed|declined|issue|problem|unsuccessful)|update (your )?(payment|billing|card)|suspend\w*|expired|on hold|unusual (sign-?in|activity)|locked|verify (your )?(account|identity|payment)|(will be|has been) (cancel+ed|suspended|paused)|(auto-?)?renewed for|to cancel|(about|due|going) to (be )?(locked|suspended|expire))\b""")) &&
            (it.hasLink || it.has(actionAsk))
    }
    private val carrier =
        rx(
            """\b(rogers|bell|telus|fido|koodo|virgin( plus| mobile)|freedom mobile|chatr|public mobile|verizon|at&t|at ?and ?t|t-?mobile|sprint|your carrier|sim card|your (phone|mobile|wireless) (plan|service|account|bill)""" +
                """|your sim|sim (kyc|will|has|is)|jio|airtel|bsnl|vodafone|telstra|optus|your (mobile )?number (has been|will be))\b"""
        )
    private val pt10 = whenAlso(carrier) {
        it.has(rx("""\b(deactivat\w*|suspend\w*|block\w*|disconnect\w*|port(ed|ing)? out|reward points?|points? (expire|expiring)|verify|confirm|unpaid|overdue|bill (is )?due|upgrad\w*|kyc|clos(e|ed)|expired)\b""")) && (it.hasContactRoute || it.has(actionAsk))
    }
    private val jobCue =
        rx(
            """\b(job|position|role|hiring|recruit\w*|work from home|remote (work|job|position)|part[- ]time|flexible hours|data entry|personal assistant|mystery shopper|online tasks?|earn)\b"""
        )
    private val jobLure =
        rx(
            """(\$\s?\d{2,4}\s*(/|per|a)\s*(day|hour|hr)|\b(per day|daily pay|no experience( needed| required)?|interview (on|via|through) (telegram|whatsapp|chat|text)|we (found|saw|reviewed) your (resume|cv|profile)|simple tasks|like (videos|posts|products)|rate (products|hotels|apps)|commission per task|paid daily)\b)"""
        )
    private val pt11 = Rule { ctx ->
        val c = ctx.find(jobCue)
        val l = ctx.find(jobLure)
        if (c.isNotEmpty() && l.isNotEmpty()) c + l else null
    }
    private val marketplace =
        rx(
            """\b(marketplace|kijiji|craigslist|ebay|your (item|listing|ad)|still available|i'?ll (send|arrange) (a |my )?(courier|movers?|shipper|pick-?up|driver)|my (mover|courier|shipper|driver|cousin) will (pick|collect|come))\b"""
        )
    private val pt12 = whenAlso(marketplace) {
        it.has(
            rx(
                """\b(payment link|claim (your|the) (payment|money|funds)|receive (the |your )?(payment|money|funds)|verify (your )?(payment|account|email)|zelle|e-?transfer|cashier'?s (check|cheque)|money order|courier|paid more|extra (money|amount)|shipping (label|fee)|(talk|chat|text|message) (me )?on (whatsapp|telegram|signal)|my (number|cell) is)\b"""
            )
        )
    }
    private val crypto =
        rx(
            """\b(bitcoin|btc|crypto(currency)?|usdt|tether|ethereum|eth|coinbase|binance|kraken|blockchain|mining pool|trading (platform|account|signals?|bot)|forex)\b"""
        )
    private val pt13 = whenAlso(crypto) {
        it.has(
            rx(
                """\b(support (team|agent)|advisor|adviser|account manager|mentor|recover\w*|frozen|withdraw\w*|unlock|verify|guarantee\w*|profit|returns|invest\w*|deposit)\b"""
            )
        )
    }

    // Payment
    private val pY01 = anyOf(
        rx(
            """\b(gift ?cards?|giftcards?|google play (gift )?cards?|apple (gift )?cards?|itunes (gift )?cards?|steam (gift )?(cards?|wallet)|amazon (gift )?cards?|vanilla (visa|card|gift)|ebay (gift )?cards?|prepaid (visa|cards?)|scratch (off )?the (back|card)|(card|claim) numbers? (on|from) the back)\b"""
        ),
    )
    private val pY02 = whenAlso(
        rx(
            """\b(bitcoin|btc|crypto(currency)?|usdt|tether|ethereum|eth|bitcoin atm|crypto atm|coin ?atm|bitcoin machine|wallet address)\b"""
        ),
    ) { it.has(payVerb) || it.has(rx("""\b(atm|wallet address|send (it )?to (this|my|the) wallet)\b""")) }
    private val pY03 =
        whenAlso(
            rx(
                """\b(wire (transfer|the money|the funds|funds|it|the payment|payment)|western union|moneygram|swift (code|transfer)|bank transfer|ria money""" +
                    """|(bank|banking|account|payment) (details|information|info) (have |has )?(changed|been updated)|pay (the )?(rent|invoice|it|this) (to|into) (my|our|the) new (bank )?account)\b"""
            )
        ) {
            it.has(payVerb) || it.has(rx("""\b(wire|rent|invoice)\b"""))
        }
    private val pY04 = whenAlso(rx("""\b(e-?transfer|interac|zelle|venmo|cash ?app|send (me|us) (the )?money)\b""")) {
        it.has(payVerb) && !it.has(rx("""\b(you('ve| have) received|deposited (to|into) your|has been deposited|auto-?deposit)\b"""))
    }
    private val pY05 = anyOf(
        rx(
            """\b(over ?pa(id|yment)|paid (you )?(too much|extra|more than)|sent (you )?(too much|extra|more than)|refund (me )?the (difference|extra|balance|excess)|send (back|me) the (difference|extra|balance|rest|excess)|accidentally (sent|paid|transferred|deposited))\b"""
        ),
    )
    private val pY06 = anyOf(
        rx(
            """\b(small|minor|one-?time|processing|release|redelivery|re-?delivery|customs|clearance|handling|activation|unlock(ing)?|verification|admin(istrative)?|insurance|transfer) (fee|charge|cost|payment)\b"""
        ),
        rx("""\bpay (a|the) (small )?fee\b"""),
    )
    private val pY07 = anyOf(
        rx(
            """\b(anydesk|any ?desk|teamviewer|team viewer|quick ?support|quick ?assist|rustdesk|ultraviewer|logmein|supremo|airdroid|screen ?connect|remote (access|control|desktop|support app)|let me (connect|access|control) (to )?your (phone|computer|device|screen)|share your screen)\b"""
        ),
    )
    private val pY08 = whenAlso(
        rx(
            """\b(i'?ll (pay|send|give) (you )?(it )?back|pay you back|reimburse(d|ment)?|we'?ll (refund|reimburse)|you'?ll get (it|the money|your money) back|front (the|me) (money|cash)|lend me|borrow (some|money))\b"""
        ),
    ) { it.has(payVerb) || it.hasMoney || it.has(rx("""\b(money|cash|bill)\b""")) }
    private val pY09 = anyOf(
        rx(
            """\b(guarantee(d)? (returns?|profits?|income|earnings)|risk[- ]free (investment|returns?|profit)|no risk|zero risk|double your (money|investment|crypto)|\d{2,3}\s?% (returns?|profit|a (month|week|day)|monthly|weekly|daily)|passive income|financial freedom|get rich|profits? (daily|every day)|(get|receive) (double|twice|2x|3x)|send [^!?\n]{1,40}? (and|to) (get|receive) [^!?\n]{1,30}? back)\b"""
        ),
    )
    private val pY10 = anyOf(
        rx(
            """\b(starter kit|training fee|registration fee|equipment fee|onboarding fee|pay for (your )?(training|equipment|kit|uniform|background check|starter)|buy (the )?(equipment|kit|supplies|software) (first|upfront|up front)|upfront (fee|payment|cost)|deposit to (start|activate|unlock) (your )?(account|tasks|job|work))\b"""
        ),
    )
    private val pY11 = whenAlso(
        rx(
            """\b(tolls?|407 ?etr|e-?zpass|fastrak|sunpass|parking (ticket|fine|violation)|traffic (ticket|fine|violation)|speeding (ticket|fine)|unpaid (toll|fine|ticket|invoice)|outstanding (toll|fine|balance))\b"""
        ),
    ) { it.hasLink || it.has(payVerb) }
    private val pY12 = Rule { ctx ->
        val ask = ctx.find(
            rx(
                """\b((send|tell|give|read|share|forward|text|provide|confirm) (me|us|it to me|it to us)( back)?( the| that| your)?( \d-digit| six-digit| 6-digit| 4-digit| verification| security| one-time)? (code|otp|pin|passcode|password)|what('?s| is) the (\d-digit |6-digit )?(code|otp|pin)|(code|otp|pin) (you|that you) (just )?(got|received)|reply with (the|your)( \d-digit| six-digit| 6-digit| verification| security| one-time)? (code|otp|pin)|(sent|texted) you a (\d-digit |six-digit |verification |security )?code (by mistake|by accident|accidentally)|(read|tell) (it|them|the numbers) (back )?to me|we sent you a code.{0,40}(send|tell|share|reply))"""
            ),
        )
        ask.takeIf { it.isNotEmpty() }
    }
    private val pY13 = anyOf(
        rx(
            """\b(safe account|secure account|protected account|move (your )?(money|funds|savings) (to|into) (a )?(new|safe|secure|holding|protected)|holding account|transfer (your )?(funds|money|savings) to (a )?(safe|secure|new|protected) account)\b"""
        ),
    )

    // Phony links (text-level parts; link-level parts come from LinkAnalyzer)
    private val pL10 = anyOf(
        rx(
            """\b((download|install) (this|the|our|the attached|the following) (app|apk|application|file|update|security app|software)|\.apk\b|sideload|install from (this|the) link|unknown sources)"""
        ),
    )

    val textRules: Map<String, Rule> = linkedMapOf(
        "PR01" to pr01, "PR02" to pr02, "PR03" to pr03, "PR04" to pr04, "PR05" to pr05, "PR06" to pr06, "PR07" to pr07,
        "PR08" to pr08, "PR09" to pr09, "PR10" to pr10, "PR11" to pr11, "PR12" to pr12, "PR13" to pr13,
        "PT01" to pt01, "PT02" to pt02, "PT03" to pt03, "PT04" to pt04, "PT05" to pt05, "PT06" to pt06, "PT07" to pt07,
        "PT08" to pt08, "PT09" to pt09, "PT10" to pt10, "PT11" to pt11, "PT12" to pt12, "PT13" to pt13,
        "PY01" to pY01, "PY02" to pY02, "PY03" to pY03, "PY04" to pY04, "PY05" to pY05, "PY06" to pY06, "PY07" to pY07,
        "PY08" to pY08, "PY09" to pY09, "PY10" to pY10, "PY11" to pY11, "PY12" to pY12, "PY13" to pY13,
        "PL10" to pL10,
    )
}
