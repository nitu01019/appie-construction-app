package com.relo.appie.domain.model.hire

/**
 * Company data for autocomplete in corporate registration.
 * Logo URLs auto-generated using Clearbit Logo API.
 */
data class Company(
    val name: String,
    val domain: String,
    val industry: String
) {
    /** Get logo URL from Clearbit */
    fun logoUrl(): String = "https://logo.clearbit.com/$domain"
}

/**
 * 200+ Popular Indian Companies for autocomplete
 */
object CompanyDatabase {
    
    val POPULAR_COMPANIES: List<Company> = listOf(
        // ═══════════════════════════════════════════════════════════════════
        // IT SERVICES & TECHNOLOGY
        // ═══════════════════════════════════════════════════════════════════
        Company("TCS", "tcs.com", "IT Services"),
        Company("Infosys", "infosys.com", "IT Services"),
        Company("Wipro", "wipro.com", "IT Services"),
        Company("HCL Technologies", "hcltech.com", "IT Services"),
        Company("Tech Mahindra", "techmahindra.com", "IT Services"),
        Company("Cognizant", "cognizant.com", "IT Services"),
        Company("Accenture", "accenture.com", "IT Consulting"),
        Company("Capgemini", "capgemini.com", "IT Services"),
        Company("IBM", "ibm.com", "Technology"),
        Company("Oracle", "oracle.com", "Technology"),
        Company("SAP", "sap.com", "Technology"),
        Company("Microsoft", "microsoft.com", "Technology"),
        Company("Google", "google.com", "Technology"),
        Company("Amazon", "amazon.com", "Technology"),
        Company("Meta", "meta.com", "Technology"),
        Company("Apple", "apple.com", "Technology"),
        Company("Cisco", "cisco.com", "Technology"),
        Company("Dell", "dell.com", "Technology"),
        Company("HP", "hp.com", "Technology"),
        Company("Intel", "intel.com", "Technology"),
        Company("Nvidia", "nvidia.com", "Technology"),
        Company("Adobe", "adobe.com", "Technology"),
        Company("Salesforce", "salesforce.com", "Technology"),
        Company("ServiceNow", "servicenow.com", "Technology"),
        Company("Mphasis", "mphasis.com", "IT Services"),
        Company("Mindtree", "mindtree.com", "IT Services"),
        Company("L&T Infotech", "ltimindtree.com", "IT Services"),
        Company("Persistent Systems", "persistent.com", "IT Services"),
        Company("NIIT Technologies", "niit-tech.com", "IT Services"),
        Company("Cyient", "cyient.com", "IT Services"),
        Company("Hexaware", "hexaware.com", "IT Services"),
        Company("Zensar", "zensar.com", "IT Services"),
        Company("Coforge", "coforge.com", "IT Services"),
        Company("Birlasoft", "birlasoft.com", "IT Services"),
        
        // ═══════════════════════════════════════════════════════════════════
        // BPO & KPO
        // ═══════════════════════════════════════════════════════════════════
        Company("eClerx", "eclerx.com", "BPO"),
        Company("Genpact", "genpact.com", "BPO"),
        Company("WNS", "wns.com", "BPO"),
        Company("Firstsource", "firstsource.com", "BPO"),
        Company("EXL Service", "exlservice.com", "BPO"),
        Company("Concentrix", "concentrix.com", "BPO"),
        Company("Teleperformance", "teleperformance.com", "BPO"),
        Company("TTEC", "ttec.com", "BPO"),
        Company("iQor", "iqor.com", "BPO"),
        Company("Sutherland", "sutherlandglobal.com", "BPO"),
        
        // ═══════════════════════════════════════════════════════════════════
        // CONSULTING
        // ═══════════════════════════════════════════════════════════════════
        Company("Deloitte", "deloitte.com", "Consulting"),
        Company("PwC", "pwc.com", "Consulting"),
        Company("EY", "ey.com", "Consulting"),
        Company("KPMG", "kpmg.com", "Consulting"),
        Company("McKinsey", "mckinsey.com", "Consulting"),
        Company("BCG", "bcg.com", "Consulting"),
        Company("Bain & Company", "bain.com", "Consulting"),
        
        // ═══════════════════════════════════════════════════════════════════
        // BANKING & FINANCE
        // ═══════════════════════════════════════════════════════════════════
        Company("HDFC Bank", "hdfcbank.com", "Banking"),
        Company("ICICI Bank", "icicibank.com", "Banking"),
        Company("State Bank of India", "sbi.co.in", "Banking"),
        Company("Axis Bank", "axisbank.com", "Banking"),
        Company("Kotak Mahindra Bank", "kotak.com", "Banking"),
        Company("Yes Bank", "yesbank.in", "Banking"),
        Company("IndusInd Bank", "indusind.com", "Banking"),
        Company("IDFC First Bank", "idfcfirstbank.com", "Banking"),
        Company("RBL Bank", "rblbank.com", "Banking"),
        Company("Federal Bank", "federalbank.co.in", "Banking"),
        Company("Punjab National Bank", "pnbindia.in", "Banking"),
        Company("Bank of Baroda", "bankofbaroda.in", "Banking"),
        Company("Canara Bank", "canarabank.com", "Banking"),
        Company("Union Bank", "unionbankofindia.co.in", "Banking"),
        Company("IDBI Bank", "idbibank.in", "Banking"),
        Company("Bajaj Finance", "bajajfinserv.in", "NBFC"),
        Company("Bajaj Finserv", "bajajfinserv.in", "NBFC"),
        Company("HDFC Ltd", "hdfc.com", "NBFC"),
        Company("LIC Housing", "lichousing.com", "NBFC"),
        Company("Muthoot Finance", "muthootfinance.com", "NBFC"),
        Company("Shriram Finance", "shriramfinance.in", "NBFC"),
        
        // ═══════════════════════════════════════════════════════════════════
        // FINTECH
        // ═══════════════════════════════════════════════════════════════════
        Company("Paytm", "paytm.com", "FinTech"),
        Company("PhonePe", "phonepe.com", "FinTech"),
        Company("Razorpay", "razorpay.com", "FinTech"),
        Company("PolicyBazaar", "policybazaar.com", "FinTech"),
        Company("Zerodha", "zerodha.com", "FinTech"),
        Company("Groww", "groww.in", "FinTech"),
        Company("CRED", "cred.club", "FinTech"),
        Company("Slice", "sliceit.com", "FinTech"),
        Company("Bharatpe", "bharatpe.com", "FinTech"),
        Company("Pine Labs", "pinelabs.com", "FinTech"),
        Company("Lendingkart", "lendingkart.com", "FinTech"),
        Company("Mobikwik", "mobikwik.com", "FinTech"),
        Company("Jupiter", "jupiter.money", "FinTech"),
        Company("Fi", "fi.money", "FinTech"),
        Company("Niyo", "goniyo.com", "FinTech"),
        
        // ═══════════════════════════════════════════════════════════════════
        // E-COMMERCE
        // ═══════════════════════════════════════════════════════════════════
        Company("Flipkart", "flipkart.com", "E-commerce"),
        Company("Amazon India", "amazon.in", "E-commerce"),
        Company("Myntra", "myntra.com", "E-commerce"),
        Company("Nykaa", "nykaa.com", "E-commerce"),
        Company("BigBasket", "bigbasket.com", "E-commerce"),
        Company("Meesho", "meesho.com", "E-commerce"),
        Company("JioMart", "jiomart.com", "E-commerce"),
        Company("Tata Cliq", "tatacliq.com", "E-commerce"),
        Company("Snapdeal", "snapdeal.com", "E-commerce"),
        Company("1mg", "1mg.com", "E-commerce"),
        Company("Pharmeasy", "pharmeasy.in", "E-commerce"),
        Company("Netmeds", "netmeds.com", "E-commerce"),
        Company("FirstCry", "firstcry.com", "E-commerce"),
        Company("Lenskart", "lenskart.com", "E-commerce"),
        Company("CarDekho", "cardekho.com", "E-commerce"),
        Company("Cars24", "cars24.com", "E-commerce"),
        Company("Pepperfry", "pepperfry.com", "E-commerce"),
        Company("Urban Ladder", "urbanladder.com", "E-commerce"),
        
        // ═══════════════════════════════════════════════════════════════════
        // FOOD TECH & DELIVERY
        // ═══════════════════════════════════════════════════════════════════
        Company("Zomato", "zomato.com", "Food Tech"),
        Company("Swiggy", "swiggy.com", "Food Tech"),
        Company("Dunzo", "dunzo.com", "Delivery"),
        Company("Blinkit", "blinkit.com", "Quick Commerce"),
        Company("Zepto", "zeptonow.com", "Quick Commerce"),
        Company("Instamart", "swiggy.com", "Quick Commerce"),
        Company("Dominos", "dominos.co.in", "Food"),
        Company("Pizza Hut", "pizzahut.co.in", "Food"),
        Company("McDonald's", "mcdonalds.co.in", "Food"),
        Company("KFC", "kfc.co.in", "Food"),
        Company("Subway", "subway.com", "Food"),
        Company("Starbucks", "starbucks.in", "Food"),
        Company("CCD", "cafecoffeeday.com", "Food"),
        
        // ═══════════════════════════════════════════════════════════════════
        // TRANSPORT & LOGISTICS
        // ═══════════════════════════════════════════════════════════════════
        Company("Ola", "olacabs.com", "Transport"),
        Company("Uber", "uber.com", "Transport"),
        Company("Rapido", "rapido.bike", "Transport"),
        Company("BlueSmart", "bluesmart.co.in", "Transport"),
        Company("Delhivery", "delhivery.com", "Logistics"),
        Company("Blue Dart", "bluedart.com", "Logistics"),
        Company("DTDC", "dtdc.in", "Logistics"),
        Company("Ekart", "ekartlogistics.com", "Logistics"),
        Company("Shadowfax", "shadowfax.in", "Logistics"),
        Company("Ecom Express", "ecomexpress.in", "Logistics"),
        Company("XpressBees", "xpressbees.com", "Logistics"),
        Company("Shiprocket", "shiprocket.in", "Logistics"),
        
        // ═══════════════════════════════════════════════════════════════════
        // EDTECH
        // ═══════════════════════════════════════════════════════════════════
        Company("BYJU'S", "byjus.com", "EdTech"),
        Company("Unacademy", "unacademy.com", "EdTech"),
        Company("Vedantu", "vedantu.com", "EdTech"),
        Company("upGrad", "upgrad.com", "EdTech"),
        Company("Simplilearn", "simplilearn.com", "EdTech"),
        Company("Great Learning", "greatlearning.in", "EdTech"),
        Company("Scaler", "scaler.com", "EdTech"),
        Company("Coding Ninjas", "codingninjas.com", "EdTech"),
        Company("Physics Wallah", "pw.live", "EdTech"),
        Company("Toppr", "toppr.com", "EdTech"),
        Company("Doubtnut", "doubtnut.com", "EdTech"),
        Company("WhiteHat Jr", "whitehatjr.com", "EdTech"),
        
        // ═══════════════════════════════════════════════════════════════════
        // SAAS & STARTUPS
        // ═══════════════════════════════════════════════════════════════════
        Company("Zoho", "zoho.com", "SaaS"),
        Company("Freshworks", "freshworks.com", "SaaS"),
        Company("Postman", "postman.com", "SaaS"),
        Company("Chargebee", "chargebee.com", "SaaS"),
        Company("BrowserStack", "browserstack.com", "SaaS"),
        Company("Druva", "druva.com", "SaaS"),
        Company("Clevertap", "clevertap.com", "SaaS"),
        Company("WebEngage", "webengage.com", "SaaS"),
        Company("MoEngage", "moengage.com", "SaaS"),
        Company("Whatfix", "whatfix.com", "SaaS"),
        Company("Leadsquared", "leadsquared.com", "SaaS"),
        Company("Darwinbox", "darwinbox.com", "SaaS"),
        Company("Mindtickle", "mindtickle.com", "SaaS"),
        Company("Zetwerk", "zetwerk.com", "Manufacturing"),
        
        // ═══════════════════════════════════════════════════════════════════
        // TELECOM
        // ═══════════════════════════════════════════════════════════════════
        Company("Jio", "jio.com", "Telecom"),
        Company("Airtel", "airtel.in", "Telecom"),
        Company("Vi (Vodafone Idea)", "myvi.in", "Telecom"),
        Company("BSNL", "bsnl.co.in", "Telecom"),
        
        // ═══════════════════════════════════════════════════════════════════
        // CONGLOMERATES
        // ═══════════════════════════════════════════════════════════════════
        Company("Reliance Industries", "ril.com", "Conglomerate"),
        Company("Tata Group", "tata.com", "Conglomerate"),
        Company("Adani Group", "adani.com", "Conglomerate"),
        Company("Mahindra Group", "mahindra.com", "Conglomerate"),
        Company("Aditya Birla Group", "adityabirla.com", "Conglomerate"),
        Company("ITC", "itcportal.com", "Conglomerate"),
        Company("Hindustan Unilever", "hul.co.in", "FMCG"),
        Company("Nestle", "nestle.in", "FMCG"),
        Company("P&G", "pg.com", "FMCG"),
        Company("Dabur", "dabur.com", "FMCG"),
        Company("Godrej", "godrej.com", "Conglomerate"),
        Company("RPG Group", "rpggroup.com", "Conglomerate"),
        Company("Hero Group", "heromotocorp.com", "Automotive"),
        Company("TVS Motor", "tvsmotor.com", "Automotive"),
        Company("Bajaj Auto", "bajajauto.com", "Automotive"),
        Company("Maruti Suzuki", "marutisuzuki.com", "Automotive"),
        Company("Tata Motors", "tatamotors.com", "Automotive"),
        Company("Ashok Leyland", "ashokleyland.com", "Automotive"),
        Company("Eicher Motors", "eicher.in", "Automotive"),
        
        // ═══════════════════════════════════════════════════════════════════
        // HEALTHCARE & PHARMA
        // ═══════════════════════════════════════════════════════════════════
        Company("Apollo Hospitals", "apollohospitals.com", "Healthcare"),
        Company("Fortis Healthcare", "fortishealthcare.com", "Healthcare"),
        Company("Max Healthcare", "maxhealthcare.in", "Healthcare"),
        Company("Manipal Hospitals", "manipalhospitals.com", "Healthcare"),
        Company("Narayana Health", "narayanahealth.org", "Healthcare"),
        Company("Practo", "practo.com", "HealthTech"),
        Company("Dr. Lal PathLabs", "lalpathlabs.com", "Diagnostics"),
        Company("Thyrocare", "thyrocare.com", "Diagnostics"),
        Company("SRL Diagnostics", "srlworld.com", "Diagnostics"),
        Company("Sun Pharma", "sunpharma.com", "Pharma"),
        Company("Cipla", "cipla.com", "Pharma"),
        Company("Dr. Reddy's", "drreddys.com", "Pharma"),
        Company("Lupin", "lupin.com", "Pharma"),
        Company("Aurobindo Pharma", "aurobindo.com", "Pharma"),
        Company("Biocon", "biocon.com", "Pharma"),
        Company("Glenmark", "glenmarkpharma.com", "Pharma"),
        Company("Zydus Cadila", "zyduscadila.com", "Pharma"),
        Company("Torrent Pharma", "torrentpharma.com", "Pharma"),
        
        // ═══════════════════════════════════════════════════════════════════
        // MEDIA & ENTERTAINMENT
        // ═══════════════════════════════════════════════════════════════════
        Company("Times Group", "timesgroup.com", "Media"),
        Company("HT Media", "htmedia.in", "Media"),
        Company("Zee Entertainment", "zee.com", "Media"),
        Company("Star India", "hotstar.com", "Media"),
        Company("Sony India", "sonypictures.com", "Media"),
        Company("Netflix", "netflix.com", "OTT"),
        Company("Amazon Prime", "primevideo.com", "OTT"),
        Company("Disney+ Hotstar", "hotstar.com", "OTT"),
        Company("Voot", "voot.com", "OTT"),
        Company("JioCinema", "jiocinema.com", "OTT"),
        Company("MX Player", "mxplayer.in", "OTT"),
        Company("Spotify", "spotify.com", "Music"),
        Company("Gaana", "gaana.com", "Music"),
        Company("JioSaavn", "jiosaavn.com", "Music"),
        
        // ═══════════════════════════════════════════════════════════════════
        // REAL ESTATE
        // ═══════════════════════════════════════════════════════════════════
        Company("DLF", "dlf.in", "Real Estate"),
        Company("Godrej Properties", "godrejproperties.com", "Real Estate"),
        Company("Prestige Group", "prestigeconstructions.com", "Real Estate"),
        Company("Sobha Ltd", "sobha.com", "Real Estate"),
        Company("Lodha Group", "lodhagroup.in", "Real Estate"),
        Company("Brigade Group", "brigadegroup.com", "Real Estate"),
        Company("Magicbricks", "magicbricks.com", "PropTech"),
        Company("99acres", "99acres.com", "PropTech"),
        Company("Housing.com", "housing.com", "PropTech"),
        Company("NoBroker", "nobroker.in", "PropTech"),
        Company("Square Yards", "squareyards.com", "PropTech"),
        Company("OYO", "oyorooms.com", "Hospitality"),
        Company("MakeMyTrip", "makemytrip.com", "Travel"),
        Company("Goibibo", "goibibo.com", "Travel"),
        Company("Yatra", "yatra.com", "Travel"),
        Company("Cleartrip", "cleartrip.com", "Travel")
    ).sortedBy { it.name }
    
    /** Search companies by name (case-insensitive) */
    fun search(query: String): List<Company> {
        if (query.isBlank()) return POPULAR_COMPANIES.take(20)
        return POPULAR_COMPANIES.filter { 
            it.name.contains(query, ignoreCase = true) ||
            it.industry.contains(query, ignoreCase = true)
        }.take(10)
    }
    
    /** Find exact company by name */
    fun findByName(name: String): Company? {
        return POPULAR_COMPANIES.find { it.name.equals(name, ignoreCase = true) }
    }
    
    /** Get all industries */
    fun getAllIndustries(): List<String> {
        return POPULAR_COMPANIES.map { it.industry }.distinct().sorted()
    }
}
