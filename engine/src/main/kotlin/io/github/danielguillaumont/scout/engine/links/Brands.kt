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

    /** The brands built into this version of the engine. */
    val builtIn: List<Brand> = listOf(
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
        b("PayByPhone", listOf("paybyphone"), "paybyphone.com", "paybyphone.ca"),
        b("HonkMobile", listOf("honkmobile"), "honkmobile.com"),
        b("Canada Post", listOf("canadapost", "postescanada"), "canadapost.ca", "canadapost-postescanada.ca", "postescanada.ca"),
        b("USPS", listOf("usps"), "usps.com"),
        b("UPS", listOf("ups"), "ups.com"),
        b("FedEx", listOf("fedex"), "fedex.com"),
        b("DHL", listOf("dhl"), "dhl.com", "dhl.ca"),
        b("Purolator", listOf("purolator"), "purolator.com"),

        // Shopping and subscriptions
        b("Amazon", listOf("amazon", "amzn"), "amazon.com", "amazon.ca", "amazon.co.uk", "amzn.to", "a.co", "primevideo.com", "amazonaws.com", "media-amazon.com", "ssl-images-amazon.com", "amazon.dev", "a2z.com"),
        b("Netflix", listOf("netflix"), "netflix.com"),
        b("Disney+", listOf("disneyplus"), "disneyplus.com"),
        b("Spotify", listOf("spotify"), "spotify.com"),
        b("eBay", listOf("ebay"), "ebay.com", "ebay.ca"),
        b("Walmart", listOf("walmart"), "walmart.com", "walmart.ca"),
        b("Costco", listOf("costco"), "costco.com", "costco.ca"),

        // Tech
        b("Apple", listOf("apple", "icloud", "appleid"), "apple.com", "icloud.com", "me.com", "mzstatic.com", "apple.co", "icloud-content.com", "cdn-apple.com", "apple-dns.net"),
        b(
            "Microsoft",
            listOf("microsoft", "outlook", "office365", "hotmail"),
            "microsoft.com",
            "live.com",
            "outlook.com",
            "office.com",
            "microsoftonline.com",
            "office365.com",
            "office365.us",
            "office.net",
            "microsoft365.com",
            "sharepoint.com",
            "onedrive.com",
            "bing.com",
            "msn.com",
            "azure.com",
            "windows.com",
            "windows.net",
            "skype.com",
            "xbox.com",
            "hotmail.com",
            "msft.net",
            "azureedge.net",
            "live.net"
        ),
        b(
            "Google",
            listOf("google", "gmail"),
            "google.com", "google.ca", "gmail.com", "youtube.com", "youtu.be", "googleapis.com", "gstatic.com",
            "googleusercontent.com", "googlesyndication.com", "googleadservices.com", "googletagservices.com",
            "googletagmanager.com", "google-analytics.com", "googlevideo.com", "doubleclick.net", "ytimg.com", "ggpht.com",
            "android.com", "goo.gl", "g.co", "withgoogle.com", "googledomains.com", "blogger.com", "blogspot.com"
        ),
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
        // More banks, payments and investing
        b("EQ Bank", listOf("eqbank"), "eqbank.ca"),
        b("ATB", listOf("atbfinancial", "atbonline"), "atb.com"),
        b("PC Financial", listOf("pcfinancial"), "pcfinancial.ca"),
        b("Wealthsimple", listOf("wealthsimple"), "wealthsimple.com"),
        b("Questrade", listOf("questrade"), "questrade.com"),
        b("Discover", listOf("discovercard"), "discover.com"),
        b("PNC", listOf("pncbank"), "pnc.com"),
        b("Truist", listOf("truist"), "truist.com"),
        b("Navy Federal", listOf("navyfederal"), "navyfederal.org"),
        b("USAA", listOf("usaa"), "usaa.com"),
        b("Cash App", listOf("cashapp"), "cash.app", "squareup.com", "block.xyz"),
        b("Western Union", listOf("westernunion"), "westernunion.com", "westernunion.ca"),
        b("MoneyGram", listOf("moneygram"), "moneygram.com"),
        b("Wise", listOf("transferwise"), "wise.com", "transferwise.com"),
        b("Klarna", listOf("klarna"), "klarna.com"),
        b("Robinhood", listOf("robinhood"), "robinhood.com"),

        // More government and tolls
        b("Government of Canada", listOf("canadagov", "gccanada"), "canada.ca", "gc.ca"),
        b("ServiceOntario", listOf("serviceontario"), "serviceontario.ca", "ontario.ca"),
        b("Medicare", listOf("medicare"), "medicare.gov"),
        b("USCIS", listOf("uscis"), "uscis.gov"),
        b("SunPass", listOf("sunpass"), "sunpass.com"),
        b("FasTrak", listOf("fastrak"), "bayareafastrak.org"),

        // More couriers
        b("Canpar", listOf("canpar"), "canpar.com"),
        b("Loomis Express", listOf("loomisexpress"), "loomis-express.com"),

        // More phone and internet
        b("Virgin Plus", listOf("virginplus", "virginmobile"), "virginplus.ca"),
        b("Videotron", listOf("videotron"), "videotron.com"),
        b("Xfinity", listOf("xfinity", "comcast"), "xfinity.com", "comcast.com", "comcast.net"),
        b("Spectrum", listOf("charterspectrum"), "spectrum.com", "spectrum.net"),

        // More shopping
        b("Best Buy", listOf("bestbuy", "geeksquad"), "bestbuy.com", "bestbuy.ca", "geeksquad.com"),
        b("Target", listOf("target"), "target.com"),
        b("Home Depot", listOf("homedepot"), "homedepot.com", "homedepot.ca"),
        b("Canadian Tire", listOf("canadiantire"), "canadiantire.ca"),
        b("Shoppers Drug Mart", listOf("shoppersdrugmart"), "shoppersdrugmart.ca"),
        b("PC Optimum", listOf("pcoptimum"), "pcoptimum.ca"),
        b("Loblaws", listOf("loblaws"), "loblaws.ca"),
        b("Temu", listOf("temu"), "temu.com"),
        b("Shein", listOf("shein"), "shein.com"),
        b("AliExpress", listOf("aliexpress"), "aliexpress.com", "aliexpress.us"),
        b("Etsy", listOf("etsy"), "etsy.com"),
        b("Kijiji", listOf("kijiji"), "kijiji.ca"),
        b("Craigslist", listOf("craigslist"), "craigslist.org"),
        b("Instacart", listOf("instacart"), "instacart.com", "instacart.ca"),

        // More streaming and games
        b("Hulu", listOf("hulu"), "hulu.com"),
        b("Crave", listOf("crave"), "crave.ca"),
        b("Max", listOf("hbomax"), "max.com", "hbomax.com"),
        b("Paramount+", listOf("paramountplus"), "paramountplus.com"),
        b("Steam", listOf("steampowered", "steamcommunity"), "steampowered.com", "steamcommunity.com"),
        b("Roblox", listOf("roblox"), "roblox.com"),
        b("Epic Games", listOf("epicgames", "fortnite"), "epicgames.com", "fortnite.com"),
        b("PlayStation", listOf("playstation"), "playstation.com"),
        b("Nintendo", listOf("nintendo"), "nintendo.com"),

        // More tech and social
        b("TikTok", listOf("tiktok"), "tiktok.com", "tiktokv.com", "tiktokv.us", "tiktokv.eu", "tiktokw.us", "tiktokcdn.com", "tiktokcdn-us.com", "byteoversea.com"),
        b("Snapchat", listOf("snapchat"), "snapchat.com"),
        b("X (Twitter)", listOf("twitter"), "x.com", "twitter.com", "t.co"),
        b("Discord", listOf("discord"), "discord.com", "discord.gg", "discordapp.com", "discordapp.net"),
        b("Telegram", listOf("telegram"), "telegram.org", "t.me", "telegram.me"),
        b("Zoom", listOf("zoomus"), "zoom.us", "zoom.com"),
        b("Adobe", listOf("adobe"), "adobe.com", "adobe.io"),
        b("Norton", listOf("norton", "nortonlifelock"), "norton.com", "gen.com"),
        b("McAfee", listOf("mcafee"), "mcafee.com"),
        b("Yahoo", listOf("yahoo"), "yahoo.com", "yahoo.ca", "yimg.com"),
        b("Samsung", listOf("samsung"), "samsung.com", "samsungcloud.com"),

        // Travel and services
        b("Uber", listOf("uber"), "uber.com"),
        b("DoorDash", listOf("doordash"), "doordash.com"),
        b("SkipTheDishes", listOf("skipthedishes"), "skipthedishes.com"),
        b("Airbnb", listOf("airbnb"), "airbnb.com", "airbnb.ca"),
        b("Booking.com", listOf("bookingcom"), "booking.com"),
        b("Expedia", listOf("expedia"), "expedia.com", "expedia.ca"),
        b("Air Canada", listOf("aircanada", "aeroplan"), "aircanada.com", "aeroplan.com"),
        b("WestJet", listOf("westjet"), "westjet.com"),
        b("Ticketmaster", listOf("ticketmaster"), "ticketmaster.com", "ticketmaster.ca"),
        b("Marriott", listOf("marriott", "bonvoy"), "marriott.com"),

        // More crypto
        b("Crypto.com", listOf("cryptocom"), "crypto.com"),
        b("MetaMask", listOf("metamask"), "metamask.io"),
        b("Ledger", listOf("ledgerlive", "ledgerwallet"), "ledger.com"),
        b("Trust Wallet", listOf("trustwallet"), "trustwallet.com"),
        b("Shakepay", listOf("shakepay"), "shakepay.com"),
        b("Bitbuy", listOf("bitbuy"), "bitbuy.ca"),

        // More utilities
        b("Toronto Hydro", listOf("torontohydro"), "torontohydro.com"),
        b("BC Hydro", listOf("bchydro"), "bchydro.com"),
        b("Hydro-Québec", listOf("hydroquebec"), "hydroquebec.com"),
        b("PG&E", listOf("pge"), "pge.com"),
        b("Con Edison", listOf("coned", "conedison"), "coned.com"),
    )

    /**
     * Brand keywords that are also everyday words. A one-letter change turns them into other real
     * words (crave → brave, target → targe), so they skip the typo check and only match with lure words.
     */
    val everydayWords: Set<String> = setOf(
        "crave", "target", "chase", "discover", "spectrum", "steam", "uber", "zoom", "adobe", "norton", "shein", "temu",
        "hulu", "etsy", "kraken", "fido", "bell", "koodo", "wise", "telegram", "discord", "medicare",
    )

    private class Known(val all: List<Brand>) {
        val owned: Set<String> = all.flatMap { it.domains }.toSet()
    }

    @Volatile
    private var known = Known(builtIn)

    /** Built-in brands plus any from the installed rule pack. */
    val all: List<Brand> get() = known.all

    /** Every registrable domain owned by a known brand. */
    val ownedDomains: Set<String> get() = known.owned

    /** Rule packs add brands here; see [io.github.danielguillaumont.scout.engine.RulePacks]. */
    internal fun setExtra(extra: List<Brand>) {
        known = Known(builtIn + extra)
    }

    fun ownerOf(registrableDomain: String): Brand? = all.firstOrNull { registrableDomain in it.domains }
}
