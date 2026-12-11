package io.github.danielguillaumont.scout.engine.links

/**
 * Brands that scammers commonly impersonate (Canada and the US first), with the domains they
 * really own. A link that mentions a brand but isn't on one of its domains is suspicious.
 */
data class Brand(
    val name: String,
    /** Lowercase words that identify the brand inside a domain, e.g. "rbc", "royalbank". */
    val keywords: List<String>,
    /** Registrable domains the brand actually owns. */
    val domains: Set<String>,
)

object Brands {
    private fun b(name: String, keywords: List<String>, vararg domains: String) = Brand(name, keywords, domains.toSet())

    val all: List<Brand> = listOf(
        // Banks and payments
        b("RBC", listOf("rbc", "royalbank", "rbcroyalbank"), "rbc.com", "rbcroyalbank.com"),
        b("TD", listOf("tdbank", "tdcanadatrust", "easyweb"), "td.com", "tdbank.com", "tdcanadatrust.com"),
        b("Scotiabank", listOf("scotiabank", "scotia"), "scotiabank.com"),
        b("BMO", listOf("bmo"), "bmo.com"),
        b("CIBC", listOf("cibc"), "cibc.com"),
        b("Desjardins", listOf("desjardins"), "desjardins.com"),
        b("Tangerine", listOf("tangerine"), "tangerine.ca"),
        b("Simplii", listOf("simplii"), "simplii.com"),
        b("National Bank", listOf("nationalbank", "bnc"), "nbc.ca", "bnc.ca"),
        b("Chase", listOf("chase"), "chase.com"),
        b("Wells Fargo", listOf("wellsfargo"), "wellsfargo.com"),
        b("Bank of America", listOf("bankofamerica", "bofa"), "bankofamerica.com", "bofa.com"),
        b("Citi", listOf("citibank", "citi"), "citi.com", "citibank.com"),
        b("Capital One", listOf("capitalone"), "capitalone.com", "capitalone.ca"),
        b("U.S. Bank", listOf("usbank"), "usbank.com"),
        b("PayPal", listOf("paypal"), "paypal.com", "paypal.me"),
        b("Interac", listOf("interac", "etransfer"), "interac.ca"),
        b("Zelle", listOf("zelle", "zellepay"), "zellepay.com"),
        b("Venmo", listOf("venmo"), "venmo.com"),
        b("American Express", listOf("americanexpress", "amex"), "americanexpress.com"),
        b("Visa", listOf("visa"), "visa.com", "visa.ca"),
        b("Mastercard", listOf("mastercard"), "mastercard.com", "mastercard.ca"),

        // Government
        b("Canada Revenue Agency", listOf("cra", "craarc", "canadarevenue", "cra-arc"), "canada.ca", "cra-arc.gc.ca", "gc.ca"),
        b("Service Canada", listOf("servicecanada"), "canada.ca", "gc.ca"),
        b("IRS", listOf("irs"), "irs.gov"),
        b("Social Security", listOf("ssa", "socialsecurity"), "ssa.gov"),

        // Couriers
        b("Canada Post", listOf("canadapost", "postescanada"), "canadapost.ca", "canadapost-postescanada.ca", "postescanada.ca"),
        b("USPS", listOf("usps"), "usps.com"),
        b("UPS", listOf("ups"), "ups.com"),
        b("FedEx", listOf("fedex"), "fedex.com"),
        b("DHL", listOf("dhl"), "dhl.com", "dhl.ca"),
        b("Purolator", listOf("purolator"), "purolator.com"),

        // Shopping and subscriptions
        b("Amazon", listOf("amazon", "amzn"), "amazon.com", "amazon.ca", "amazon.co.uk", "amzn.to", "a.co"),
        b("Netflix", listOf("netflix"), "netflix.com"),
        b("Disney+", listOf("disneyplus"), "disneyplus.com"),
        b("Spotify", listOf("spotify"), "spotify.com"),
        b("eBay", listOf("ebay"), "ebay.com", "ebay.ca"),
        b("Walmart", listOf("walmart"), "walmart.com", "walmart.ca"),
        b("Costco", listOf("costco"), "costco.com", "costco.ca"),

        // Tech
        b("Apple", listOf("apple", "icloud", "appleid"), "apple.com", "icloud.com"),
        b(
            "Microsoft",
            listOf("microsoft", "outlook", "office365", "hotmail"),
            "microsoft.com",
            "live.com",
            "outlook.com",
            "office.com",
            "microsoftonline.com"
        ),
        b("Google", listOf("google", "gmail"), "google.com", "google.ca", "gmail.com", "youtube.com"),
        b("Facebook", listOf("facebook", "instagram", "whatsapp"), "facebook.com", "fb.com", "meta.com", "instagram.com", "whatsapp.com"),
        b("DocuSign", listOf("docusign"), "docusign.com", "docusign.net"),
        b("Dropbox", listOf("dropbox"), "dropbox.com"),
        b("LinkedIn", listOf("linkedin"), "linkedin.com", "lnkd.in"),

        // Phone companies
        b("Rogers", listOf("rogers"), "rogers.com"),
        b("Bell", listOf("bell", "bellcanada"), "bell.ca"),
        b("Telus", listOf("telus"), "telus.com"),
        b("Fido", listOf("fido"), "fido.ca"),
        b("Koodo", listOf("koodo"), "koodomobile.com"),
        b("Freedom Mobile", listOf("freedommobile"), "freedommobile.ca"),
        b("Verizon", listOf("verizon"), "verizon.com"),
        b("AT&T", listOf("att"), "att.com"),
        b("T-Mobile", listOf("tmobile", "t-mobile"), "t-mobile.com"),

        // Crypto
        b("Coinbase", listOf("coinbase"), "coinbase.com"),
        b("Binance", listOf("binance"), "binance.com"),
        b("Kraken", listOf("kraken"), "kraken.com"),

        // Tolls and utilities
        b("407 ETR", listOf("407etr"), "407etr.com"),
        b("E-ZPass", listOf("ezpass", "e-zpass"), "e-zpassny.com", "ezpassnj.com", "ezpassva.com", "ezpassmd.com"),
        b("Hydro One", listOf("hydroone"), "hydroone.com"),
        b("Enbridge", listOf("enbridge"), "enbridge.com", "enbridgegas.com"),
    )

    /** Every registrable domain owned by a known brand. */
    val ownedDomains: Set<String> = all.flatMap { it.domains }.toSet()

    fun ownerOf(registrableDomain: String): Brand? = all.firstOrNull { registrableDomain in it.domains }
}
