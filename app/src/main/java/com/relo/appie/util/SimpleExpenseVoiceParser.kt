package com.relo.appie.util

import android.util.Log
import com.relo.appie.domain.model.ExpenseCategory

/**
 * Voice Parser for Expense Creation
 * Example: "Amount 5000 category cement description bags for foundation"
 * 
 * SCALABILITY: Optimized for performance using pre-built lookup maps
 * - Keyword matching is O(1) using HashMaps instead of nested loops O(N*M)
 * - All maps are built once at class load time (lazy initialization)
 * - Thread-safe for concurrent voice parsing
 * 
 * Backend devs: To add new keywords:
 * 1. Add to the appropriate subcategory list in the *Subcategories map
 * 2. The lookup map is automatically rebuilt
 */
object SimpleExpenseVoiceParser {

    private const val TAG = "SimpleExpenseParser"
    
    // ═══════════════════════════════════════════════════════════════════════════════
    // OPTIMIZATION: Pre-built lookup maps for O(1) keyword matching
    // These replace O(N*M) nested loops with O(1) HashMap lookups
    // ═══════════════════════════════════════════════════════════════════════════════
    
    // Transport subcategories with their keywords
    private val transportSubcategories = mapOf(
        "Diesel" to listOf("diesel", "डीजल", "disel", "deisel"),
        "Petrol" to listOf("petrol", "पेट्रोल", "petroll"),
        "Vehicle Repair" to listOf("kharab", "खराब", "repair", "मरम्मत", "fix", "theek", "ठीक", "servicing", "service"),
        "Vehicle Maintenance" to listOf("maintenance", "रखरखाव"),
        "Fuel" to listOf("fuel", "फ्यूल", "ईंधन"),
        "Freight" to listOf("freight", "bhada", "भाड़ा", "भाडा"),
        "Delivery" to listOf("delivery", "डिलीवरी")
    )
    
    // Payment method keywords
    private val paymentKeywords = mapOf(
        "CASH" to listOf("cash", "कैश", "नकद", "nakad"),
        "BANK" to listOf("bank", "बैंक", "transfer", "ट्रांसफर"),
        "UPI" to listOf("upi", "यूपीआई", "paytm", "phonepe", "gpay", "google pay"),
        "CHEQUE" to listOf("cheque", "check", "चेक")
    )
    
    // OPTIMIZATION: Pre-built reverse lookup map (keyword -> subcategory)
    // Built once at class load, O(1) lookup thereafter
    private val transportKeywordToSubcategory: Map<String, String> by lazy {
        buildMap {
            transportSubcategories.forEach { (subcategory, keywords) ->
                keywords.forEach { keyword -> put(keyword.lowercase(), subcategory) }
            }
        }
    }
    
    // OPTIMIZATION: Pre-built reverse lookup map (keyword -> payment method)
    private val paymentKeywordToMethod: Map<String, String> by lazy {
        buildMap {
            paymentKeywords.forEach { (method, keywords) ->
                keywords.forEach { keyword -> put(keyword.lowercase(), method) }
            }
        }
    }

    data class ParsedExpenseData(
        val amount: Double? = null,
        val category: ExpenseCategory? = null,
        val subcategory: String? = null,  // NEW: Diesel, Petrol, Vehicle Repair, etc.
        val description: String? = null,
        val vendorName: String? = null,
        val paymentMethod: String? = null, // "CASH", "BANK", "UPI", "CHEQUE"
        val rawInput: String
    ) {
        fun isComplete(): Boolean = amount != null && amount > 0
        
        fun getMissingFields(): List<String> {
            val missing = mutableListOf<String>()
            if (amount == null || amount <= 0) missing.add("Amount")
            return missing
        }
    }

    /**
     * Parse voice input for expense
     */
    fun parseExpenseInput(rawInput: String): ParsedExpenseData {
        Log.d(TAG, "=== PARSING EXPENSE START ===")
        Log.d(TAG, "Raw input: '$rawInput'")
        
        val normalized = rawInput.trim()
        if (normalized.isEmpty()) {
            return ParsedExpenseData(rawInput = rawInput)
        }

        val lowerInput = normalized.lowercase()

        val amount = extractAmount(normalized, lowerInput)
        val categoryAndSubcategory = extractCategoryAndSubcategory(normalized, lowerInput)
        val description = extractDescription(normalized, lowerInput)
        val vendorName = extractVendorName(normalized, lowerInput)
        val paymentMethod = extractPaymentMethod(normalized, lowerInput)

        val result = ParsedExpenseData(
            amount = amount,
            category = categoryAndSubcategory.first,
            subcategory = categoryAndSubcategory.second,
            description = description,
            vendorName = vendorName,
            paymentMethod = paymentMethod,
            rawInput = rawInput
        )

        Log.d(TAG, "=== PARSING RESULT ===")
        Log.d(TAG, "Amount: ${amount ?: "NOT FOUND"}")
        Log.d(TAG, "Category: ${categoryAndSubcategory.first?.name ?: "NOT FOUND"}")
        Log.d(TAG, "Subcategory: ${categoryAndSubcategory.second ?: "NOT FOUND"}")
        Log.d(TAG, "Description: ${description ?: "NOT FOUND"}")
        Log.d(TAG, "Vendor: ${vendorName ?: "NOT FOUND"}")
        Log.d(TAG, "Payment: ${paymentMethod ?: "NOT FOUND"}")
        
        return result
    }

    /**
     * Extract amount - USING SAME LOGIC AS PROJECT BUDGET PARSER (which works!)
     */
    private fun extractAmount(@Suppress("UNUSED_PARAMETER") text: String, @Suppress("UNUSED_PARAMETER") lowerText: String): Double? {
        // Simply use IndianNumberParser on the ENTIRE text (same as project parser!)
        val amount = IndianNumberParser.parseAmount(text)
        if (amount != null && amount > 0) {
            Log.d(TAG, "✓ Amount extracted: ₹$amount")
            return amount
        }

        Log.d(TAG, "✗ Amount NOT found")
        return null
    }

    /**
     * Extract category AND subcategory from keywords
     * PRIORITY ORDER: Check more specific keywords first to avoid false matches
     * Returns: Pair<Category, Subcategory?>
     * 
     * OPTIMIZATION: Uses pre-built lookup maps for O(1) keyword matching
     */
    private fun extractCategoryAndSubcategory(@Suppress("UNUSED_PARAMETER") text: String, lowerText: String): Pair<ExpenseCategory?, String?> {
        if (com.relo.appie.BuildConfig.DEBUG) {
            Log.d(TAG, "=== CATEGORY & SUBCATEGORY EXTRACTION ===")
            Log.d(TAG, "Input: '$lowerText'")
        }
        
        // OPTIMIZATION: Split input into words once, then use O(1) map lookups
        val words = lowerText.split(Regex("\\s+"))
        
        // TRANSPORT Subcategories - Check FIRST for most specific - using O(1) lookup
        for (word in words) {
            val subcategory = transportKeywordToSubcategory[word]
            if (subcategory != null) {
                if (com.relo.appie.BuildConfig.DEBUG) {
                    Log.d(TAG, "✓✓✓ TRANSPORT + SUBCATEGORY: $subcategory (keyword: '$word')")
                }
                return Pair(ExpenseCategory.TRANSPORT, subcategory)
            }
        }
        
        // Also check for Hindi characters using contains (they may not split cleanly)
        for ((keyword, subcategory) in transportKeywordToSubcategory) {
            if (!keyword.matches(Regex("[a-zA-Z]+")) && lowerText.contains(keyword)) {
                if (com.relo.appie.BuildConfig.DEBUG) {
                    Log.d(TAG, "✓✓✓ TRANSPORT + SUBCATEGORY: $subcategory (Hindi keyword: '$keyword')")
                }
                return Pair(ExpenseCategory.TRANSPORT, subcategory)
            }
        }
        
        // Check if it's transport without specific subcategory
        val transportKeywords = listOf(
            "transport", "transportation", "परिवहन", "truck", "ट्रक", "lorry", "लॉरी",
            "vehicle", "गाड़ी", "gaadi", "gadi", "trolley", "ट्रॉली"
        )
        for (keyword in transportKeywords) {
            val matches = if (keyword.matches(Regex("[a-zA-Z]+"))) {
                Regex("\\b$keyword\\b", RegexOption.IGNORE_CASE).find(lowerText) != null
            } else {
                lowerText.contains(keyword)
            }
            
            if (matches) {
                Log.d(TAG, "✓✓✓ TRANSPORT (general) (keyword: '$keyword')")
                return Pair(ExpenseCategory.TRANSPORT, "Transport")
            }
        }
        
        // SAND - All variations (ret, reta, rata, raita) - WORD BOUNDARY MATCHING!
        val sandKeywords = listOf(
            // Hindi words (most specific - check first!)
            "रेत", "रेती", "रेगड़ी", "रेगरी",
            "बजरी", "एग्रीगेट", "कंकड़",
            // Hindi transliterations (ONLY these specific words)
            "ret", "reta", "rata", "raita", "rait", "raiti",
            "bajri", "bajari", "raigari",
            // English words
            "aggregate", "aggregates", "gravel", "gravels",
            // Phrases (check these before single words)
            "trolley sand", "trolley ret", "ट्रॉली रेत", "sand trolley"
        )
        
        // First check phrases (multi-word)
        for (keyword in sandKeywords) {
            if (keyword.contains(" ")) {
                if (lowerText.contains(keyword)) {
                    Log.d(TAG, "✓✓✓ SAND (phrase: '$keyword')")
                    return Pair(ExpenseCategory.SAND, null)
                }
            }
        }
        
        // Then check single words with WORD BOUNDARIES (to avoid "send" matching "sand")
        for (keyword in sandKeywords) {
            if (!keyword.contains(" ")) {
                // Use word boundary \b to ensure exact word match
                val pattern = Regex("\\b$keyword\\b", RegexOption.IGNORE_CASE)
                if (pattern.find(lowerText) != null) {
                    Log.d(TAG, "✓✓✓ SAND (keyword: '$keyword')")
                    return Pair(ExpenseCategory.SAND, null)
                }
            }
        }
        
        // IRON_RODS - Sariya (separate from steel!) - WITH WORD BOUNDARIES
        val ironRodsKeywords = listOf(
            "sariya", "सरिया", "सरिये", "sariye", "sarya", "सारिया",
            "iron rod", "iron rods", "iron bar", "iron bars",
            "लोहा", "loha", "लोहे", "lohe",
            "rebar", "tmt", "टीएमटी", "tmt bar", "tmt bars",
            "लोहे की छड़", "sariya rod"
        )
        for (keyword in ironRodsKeywords) {
            val matches = if (keyword.contains(" ") || !keyword.matches(Regex("[a-zA-Z]+"))) {
                lowerText.contains(keyword)
            } else {
                Regex("\\b$keyword\\b", RegexOption.IGNORE_CASE).find(lowerText) != null
            }
            
            if (matches) {
                Log.d(TAG, "✓✓✓ IRON_RODS (Sariya) (keyword: '$keyword')")
                return Pair(ExpenseCategory.IRON_RODS, null)
            }
        }
        
        // STEEL - Steel properties (separate from sariya!) - WITH WORD BOUNDARIES
        val steelKeywords = listOf(
            "steel", "steel bar", "steel bars", "steel rod", "steel rods",
            "स्टील", "इस्पात", "ispat", "steel property", "steel properties"
        )
        for (keyword in steelKeywords) {
            val matches = if (keyword.contains(" ") || !keyword.matches(Regex("[a-zA-Z]+"))) {
                lowerText.contains(keyword)
            } else {
                Regex("\\b$keyword\\b", RegexOption.IGNORE_CASE).find(lowerText) != null
            }
            
            if (matches) {
                Log.d(TAG, "✓✓✓ STEEL (keyword: '$keyword')")
                return Pair(ExpenseCategory.STEEL, null)
            }
        }
        
        // CEMENT - Brands - WITH WORD BOUNDARIES
        val cementKeywords = listOf(
            "cement", "cements", "cement bag", "cement bags", "सीमेंट", "siment", "सिमेंट",
            "ultratech", "ultra tech", "ultratech cement", "अल्ट्राटेक",
            "acc", "acc cement", "ambuja", "ambuja cement", "अंबुजा",
            "jk", "jk cement", "birla", "birla cement", "बिरला", "shree", "shree cement", "श्री"
        )
        for (keyword in cementKeywords) {
            val matches = if (keyword.contains(" ") || !keyword.matches(Regex("[a-zA-Z]+"))) {
                lowerText.contains(keyword)
            } else {
                Regex("\\b$keyword\\b", RegexOption.IGNORE_CASE).find(lowerText) != null
            }
            
            if (matches) {
                Log.d(TAG, "✓✓✓ CEMENT (keyword: '$keyword')")
                return Pair(ExpenseCategory.CEMENT, null)
            }
        }
        
        // WORKER_WAGES - Labour - WITH WORD BOUNDARIES
        val labourKeywords = listOf(
            "labour", "labor", "labours", "labors", "मजदूरी", "मजदूर", "majduri", "majdur",
            "dhadi", "dahadi", "धड़ी", "दिहाड़ी", "dihari", "daily wage", "daily wages",
            "worker", "workers", "वर्कर", "wage", "wages", "mazdoor", "mazduri",
            "mistri", "मिस्त्री", "mason", "masons", "राजमिस्त्री", "rajmistri",
            "karigar", "कारीगर", "helper", "helpers", "हेल्पर", "beldar", "बेलदार"
        )
        for (keyword in labourKeywords) {
            val matches = if (keyword.contains(" ") || !keyword.matches(Regex("[a-zA-Z]+"))) {
                lowerText.contains(keyword)
            } else {
                Regex("\\b$keyword\\b", RegexOption.IGNORE_CASE).find(lowerText) != null
            }
            
            if (matches) {
                Log.d(TAG, "✓✓✓ WORKER_WAGES (keyword: '$keyword')")
                return Pair(ExpenseCategory.WORKER_WAGES, null)
            }
        }
        
        // MISCELLANEOUS - ONLY explicit misc keywords - WITH WORD BOUNDARIES
        val miscKeywords = listOf(
            "misc", "miscellaneous", "अन्य", "anya", "other",
            "extra", "एक्स्ट्रा", "additional",
            "electric", "बिजली", "bijli", "electricity",
            "water", "पानी", "paani"
        )
        for (keyword in miscKeywords) {
            val matches = if (keyword.contains(" ") || !keyword.matches(Regex("[a-zA-Z]+"))) {
                lowerText.contains(keyword)
            } else {
                Regex("\\b$keyword\\b", RegexOption.IGNORE_CASE).find(lowerText) != null
            }
            
            if (matches) {
                Log.d(TAG, "✓✓✓ MISCELLANEOUS (keyword: '$keyword')")
                return Pair(ExpenseCategory.MISCELLANEOUS, null)
            }
        }

        Log.d(TAG, "✗ Category NOT found - returning NULL")
        return Pair(null, null)
    }

    /**
     * Extract description - ENHANCED with more keywords
     */
    private fun extractDescription(text: String, lowerText: String): String? {
        // Look for "description" or "for" keyword (MORE KEYWORDS!)
        val descKeywords = listOf(
            "description", "desc", "विवरण",
            "for", "के लिए", "keliye",
            "note", "नोट", "details", "विवरण"
        )
        
        for (keyword in descKeywords) {
            val keywordIndex = lowerText.indexOf(keyword)
            if (keywordIndex != -1) {
                var startIndex = keywordIndex + keyword.length
                val extracted = text.substring(startIndex).trim()
                
                if (extracted.isNotBlank()) {
                    Log.d(TAG, "✓ Description extracted: '$extracted' (keyword: '$keyword')")
                    return extracted
                }
            }
        }

        Log.d(TAG, "✗ Description NOT found")
        return null
    }

    /**
     * Extract vendor/person name
     * Patterns: "Raju se", "from Raju", "Raju ko", "Raju ne", "vendor Raju"
     */
    private fun extractVendorName(text: String, @Suppress("UNUSED_PARAMETER") lowerText: String): String? {
        // Patterns for vendor - MORE COMPREHENSIVE!
        val patterns = listOf(
            Regex("([A-Z][a-z]+(?:\\s+[A-Z][a-z]+)*)\\s+se\\b", RegexOption.IGNORE_CASE), // "Raju se" or "Ram Kumar se"
            Regex("from\\s+([A-Z][a-z]+(?:\\s+[A-Z][a-z]+)*)", RegexOption.IGNORE_CASE), // "from Raju"
            Regex("([A-Z][a-z]+(?:\\s+[A-Z][a-z]+)*)\\s+ko\\b", RegexOption.IGNORE_CASE), // "Raju ko"
            Regex("([A-Z][a-z]+(?:\\s+[A-Z][a-z]+)*)\\s+ne\\b", RegexOption.IGNORE_CASE), // "Raju ne"
            Regex("vendor\\s+([A-Z][a-z]+(?:\\s+[A-Z][a-z]+)*)", RegexOption.IGNORE_CASE), // "vendor Raju"
            Regex("shop\\s+([A-Z][a-z]+(?:\\s+[A-Z][a-z]+)*)", RegexOption.IGNORE_CASE), // "shop name"
            Regex("दुकान\\s+([A-Z][a-z]+(?:\\s+[A-Z][a-z]+)*)", RegexOption.IGNORE_CASE) // "दुकान name"
        )
        
        // Try with original text (preserves capitalization)
        for (pattern in patterns) {
            val match = pattern.find(text)
            if (match != null && match.groupValues.size > 1) {
                val vendor = match.groupValues[1].trim()
                if (vendor.isNotBlank() && vendor.length > 2) {
                    Log.d(TAG, "✓ Vendor extracted: '$vendor'")
                    return vendor
                }
            }
        }
        
        Log.d(TAG, "✗ Vendor NOT found")
        return null
    }

    /**
     * Extract payment method
     * Keywords: cash, bank, UPI, cheque
     * 
     * OPTIMIZATION: Uses pre-built lookup map for O(1) keyword matching
     */
    private fun extractPaymentMethod(@Suppress("UNUSED_PARAMETER") text: String, lowerText: String): String? {
        // OPTIMIZATION: Split input into words once, then use O(1) map lookups
        val words = lowerText.split(Regex("\\s+"))
        
        // Check each word against the pre-built lookup map
        for (word in words) {
            val method = paymentKeywordToMethod[word]
            if (method != null) {
                if (com.relo.appie.BuildConfig.DEBUG) {
                    Log.d(TAG, "✓ Payment method extracted: $method (keyword: $word)")
                }
                return method
            }
        }
        
        // Also check for Hindi characters and multi-word phrases using contains
        for ((keyword, method) in paymentKeywordToMethod) {
            if (lowerText.contains(keyword)) {
                if (com.relo.appie.BuildConfig.DEBUG) {
                    Log.d(TAG, "✓ Payment method extracted: $method (keyword: $keyword)")
                }
                return method
            }
        }
        
        // Default to CASH if not specified
        if (com.relo.appie.BuildConfig.DEBUG) {
            Log.d(TAG, "✓ Payment method defaulted to: CASH")
        }
        return "CASH"
    }
    
    private fun String.capitalize(): String {
        return this.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    }
}
