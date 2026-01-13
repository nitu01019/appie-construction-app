package com.relo.appie.util

import com.relo.appie.domain.model.ReminderAction
import java.util.regex.Pattern

/**
 * Multi-Language NLP Parser - On-Device AI Brain
 * 
 * Completely offline, no API needed!
 * 
 * Supports: Hindi (हिंदी), English, Hinglish (Mixed), Dogri (डोगरी)
 * 
 * Command Types:
 * 1. REMINDER - Give/Take money from someone
 *    - "Raju se 500 lene hain" → Person: Raju, Amount: 500, Action: RECEIVE
 *    - "Mohan ko 1000 dene hain" → Person: Mohan, Amount: 1000, Action: GIVE
 *    
 * 2. EXPENSE - Record spending
 *    - "500 rupees kharch kiya chai pe" → Amount: 500, Description: chai
 *    - "spent 200 on food" → Amount: 200, Description: food
 *    
 * 3. INCOME - Record earnings
 *    - "1000 rupees mile Raju se" → Amount: 1000, Description: Raju se
 *    - "earned 500 from client" → Amount: 500, Description: client
 */
object MultiLanguageNLPParser {

    // =====================================================================
    // DATA CLASSES
    // =====================================================================

    /**
     * Parsed reminder from voice input
     */
    data class ParsedReminder(
        val personName: String,
        val amount: Double,
        val action: ReminderAction,
        val displayMessage: String,
        val language: String,
        val confidence: Float = 1.0f
    )

    /**
     * Parsed expense from voice input
     */
    data class ParsedExpense(
        val amount: Double,
        val description: String?,
        val language: String,
        val confidence: Float = 1.0f
    )

    /**
     * Parsed income from voice input
     */
    data class ParsedIncome(
        val amount: Double,
        val description: String?,
        val language: String,
        val confidence: Float = 1.0f
    )

    /**
     * Result of parsing - can be Reminder, Expense, Income, Unclear, or Unknown
     */
    sealed class ParseResult {
        data class Reminder(val data: ParsedReminder) : ParseResult()
        data class Expense(val data: ParsedExpense) : ParseResult()
        data class Income(val data: ParsedIncome) : ParseResult()
        data class Unclear(val reason: String, val rawInput: String) : ParseResult()
        data class Unknown(val rawInput: String) : ParseResult()
    }

    // Keep old Success for backward compatibility
    sealed class LegacyParseResult {
        data class Success(val reminder: ParsedReminder) : LegacyParseResult()
        data class Unclear(val reason: String, val rawInput: String) : LegacyParseResult()
        data class Unknown(val rawInput: String) : LegacyParseResult()
    }

    // =====================================================================
    // KEYWORD PATTERNS - Hindi/Hinglish/English/Dogri
    // =====================================================================

    // EXPENSE keywords (spending money)
    private val expenseKeywordsHindi = listOf(
        "kharch", "kharcha", "खर्च", "खर्चा",
        "kharche", "खर्चे",
        "lagaya", "लगाया", "laga", "लगा",
        "diya", "दिया", "de diya", "दे दिया",
        "bhara", "भरा", "bharai", "भराई",
        "expense", "expenses"
    )

    private val expenseKeywordsEnglish = listOf(
        "spent", "spend", "spending",
        "paid", "pay", "paying",
        "bought", "buy", "buying",
        "expense", "expenses", "expensed",
        "cost", "costed"
    )

    // INCOME keywords (earning/receiving money)
    private val incomeKeywordsHindi = listOf(
        "mila", "mile", "mili", "मिला", "मिले", "मिली",
        "aaya", "aaye", "aayi", "आया", "आये", "आयी",
        "kamaya", "kamai", "कमाया", "कमाई",
        "prapt", "प्राप्त",
        "income", "kamai"
    )

    private val incomeKeywordsEnglish = listOf(
        "earned", "earn", "earning",
        "received", "receive", "receiving",
        "got", "get", "getting",
        "income", "payment",
        "collected", "collect"
    )

    // REMINDER patterns for "take money from" (लेना/lena) - Future action
    private val hindiReceivePatterns = listOf(
        "se.*lene",         // "Raju se lene hain"
        "से.*लेने",          // "राजू से लेने हैं"
        "se.*lena",         // "Raju se lena hai"
        "से.*लेना",          // "राजू से लेना है"
        "से\\s+पैसे\\s+लेने", // "से पैसे लेने"
        "se\\s+paise\\s+lene",
        "lene\\s+hain",     // "X rupees lene hain"
        "लेने\\s+हैं"
    )

    // REMINDER patterns for "give money to" (देना/dena) - Future action
    private val hindiGivePatterns = listOf(
        "ko.*dene",         // "Mohan ko dene hain"
        "को.*देने",          // "मोहन को देने हैं"
        "ko.*dena",         // "Mohan ko dena hai"
        "को.*देना",          // "मोहन को देना है"
        "को\\s+पैसे\\s+देने", // "को पैसे देने"
        "ko\\s+paise\\s+dene",
        "dene\\s+hain",     // "X rupees dene hain"
        "देने\\s+हैं"
    )

    // English reminder patterns
    private val englishReceivePatterns = listOf(
        "take.*from",       // "take 500 from Raju"
        "receive.*from",    // "receive money from Mohan"
        "collect.*from",    // "collect 1000 from Ramu"
        "get.*from",        // "get 500 from Raju"
        "need.*from",       // "need to take from"
        "remind.*take",
        "remind.*collect"
    )

    private val englishGivePatterns = listOf(
        "give.*to",         // "give 500 to Raju"
        "pay.*to",          // "pay 1000 to Mohan"
        "send.*to",         // "send money to Ramu"
        "need.*give",
        "remind.*pay",
        "remind.*give"
    )

    // Dogri patterns (regional)
    private val dogriReceivePatterns = listOf(
        "कोला.*लैना",         
        "कन्नै.*लेणा",        
        "थमां.*लेणा"          
    )

    private val dogriGivePatterns = listOf(
        "गी.*देणा",          
        "कन्नै.*देणा"         
    )

    // Amount patterns (works for all languages)
    private val amountPatterns = listOf(
        Pattern.compile("₹\\s*(\\d+(?:,\\d{3})*(?:\\.\\d+)?)", Pattern.CASE_INSENSITIVE), // ₹500, ₹1,000
        Pattern.compile("(\\d+(?:,\\d{3})*(?:\\.\\d+)?)\\s*(?:rs|rupees|rupaye|रुपये|रुपए)", Pattern.CASE_INSENSITIVE), // 500 rupees
        Pattern.compile("(\\d+(?:,\\d{3})*(?:\\.\\d+)?)", Pattern.CASE_INSENSITIVE)  // 500, 1,000
    )

    // Hindi number words
    private val hindiNumberWords = mapOf(
        "सौ" to 100.0, "sau" to 100.0,
        "हज़ार" to 1000.0, "हजार" to 1000.0, "hazar" to 1000.0, "hazaar" to 1000.0,
        "लाख" to 100000.0, "lakh" to 100000.0
    )

    // =====================================================================
    // MAIN PARSING FUNCTIONS
    // =====================================================================

    /**
     * Main parse function - analyzes voice input and determines type
     */
    fun parseCommand(rawInput: String): ParseResult {
        val normalized = rawInput.trim()
        if (normalized.isEmpty()) {
            return ParseResult.Unknown(rawInput)
        }

        val language = detectLanguage(normalized)
        val lowerInput = normalized.lowercase()

        // Priority 1: Check for REMINDER patterns (give/take FROM/TO someone)
        if (hasReminderPattern(lowerInput)) {
            return parseReminder(normalized, language)
        }

        // Priority 2: Check for EXPENSE keywords
        if (hasExpenseKeyword(lowerInput)) {
            return parseExpense(normalized, language)
        }

        // Priority 3: Check for INCOME keywords
        if (hasIncomeKeyword(lowerInput)) {
            return parseIncome(normalized, language)
        }

        // Priority 4: If there's an amount but no clear intent, try to infer
        val amount = extractAmount(normalized)
        if (amount != null) {
            // Check context clues
            return inferIntent(normalized, amount, language)
        }

        return ParseResult.Unknown(rawInput)
    }

    /**
     * Legacy parse function for backward compatibility
     */
    fun parse(rawInput: String): LegacyParseResult {
        val result = parseCommand(rawInput)
        return when (result) {
            is ParseResult.Reminder -> LegacyParseResult.Success(result.data)
            is ParseResult.Unclear -> LegacyParseResult.Unclear(result.reason, result.rawInput)
            else -> LegacyParseResult.Unknown(rawInput)
        }
    }

    // =====================================================================
    // DETECTION HELPERS
    // =====================================================================

    private fun hasReminderPattern(text: String): Boolean {
        val allPatterns = hindiReceivePatterns + hindiGivePatterns + 
                         englishReceivePatterns + englishGivePatterns +
                         dogriReceivePatterns + dogriGivePatterns
        return allPatterns.any { text.contains(Regex(it, RegexOption.IGNORE_CASE)) }
    }

    private fun hasExpenseKeyword(text: String): Boolean {
        return expenseKeywordsHindi.any { text.contains(it.lowercase()) } ||
               expenseKeywordsEnglish.any { text.contains(it.lowercase()) }
    }

    private fun hasIncomeKeyword(text: String): Boolean {
        return incomeKeywordsHindi.any { text.contains(it.lowercase()) } ||
               incomeKeywordsEnglish.any { text.contains(it.lowercase()) }
    }

    // =====================================================================
    // SPECIFIC PARSERS
    // =====================================================================

    private fun parseReminder(text: String, language: String): ParseResult {
        val amount = extractAmount(text)
        if (amount == null) {
            return ParseResult.Unclear("Amount not understood", text)
        }

        val action = detectAction(text, language)
        if (action == null) {
            return ParseResult.Unclear("Could not determine if giving or receiving", text)
        }

        val personName = extractPersonName(text)
        if (personName.isNullOrBlank()) {
            return ParseResult.Unclear("Person name not found", text)
        }

        val displayMessage = buildReminderMessage(personName, amount, action, language)

        return ParseResult.Reminder(
            ParsedReminder(
                personName = personName,
                amount = amount,
                action = action,
                displayMessage = displayMessage,
                language = language
            )
        )
    }

    private fun parseExpense(text: String, language: String): ParseResult {
        val amount = extractAmount(text)
        if (amount == null) {
            return ParseResult.Unclear("Amount not understood for expense", text)
        }

        val description = extractDescription(text, expenseKeywordsHindi + expenseKeywordsEnglish)

        return ParseResult.Expense(
            ParsedExpense(
                amount = amount,
                description = description,
                language = language
            )
        )
    }

    private fun parseIncome(text: String, language: String): ParseResult {
        val amount = extractAmount(text)
        if (amount == null) {
            return ParseResult.Unclear("Amount not understood for income", text)
        }

        val description = extractDescription(text, incomeKeywordsHindi + incomeKeywordsEnglish)

        return ParseResult.Income(
            ParsedIncome(
                amount = amount,
                description = description,
                language = language
            )
        )
    }

    private fun inferIntent(text: String, amount: Double, language: String): ParseResult {
        val lowerText = text.lowercase()
        
        // Look for contextual clues
        val expenseContexts = listOf("pe", "पे", "par", "पर", "ke liye", "के लिए", "on", "for")
        val incomeContexts = listOf("se mila", "से मिला", "aaya", "आया", "from work", "salary")

        if (expenseContexts.any { lowerText.contains(it) }) {
            val description = extractDescription(text, listOf())
            return ParseResult.Expense(ParsedExpense(amount, description, language))
        }

        if (incomeContexts.any { lowerText.contains(it) }) {
            val description = extractDescription(text, listOf())
            return ParseResult.Income(ParsedIncome(amount, description, language))
        }

        // Default: treat as expense (most common use case)
        return ParseResult.Expense(ParsedExpense(amount, null, language, 0.6f))
    }

    // =====================================================================
    // EXTRACTION HELPERS
    // =====================================================================

    private fun detectLanguage(text: String): String {
        val hasDevanagari = text.any { it in '\u0900'..'\u097F' }
        
        if (hasDevanagari) {
            val isDogri = dogriReceivePatterns.any { text.contains(Regex(it, RegexOption.IGNORE_CASE)) } ||
                         dogriGivePatterns.any { text.contains(Regex(it, RegexOption.IGNORE_CASE)) }
            return if (isDogri) "doi" else "hi"
        }
        
        val hindiRomanized = listOf("lene", "dene", "lena", "dena", "paise", "rupaye", "se", "ko", "hain", "hai", "kharch", "mila", "aaya")
        if (hindiRomanized.any { text.lowercase().contains(it) }) {
            return "hi"
        }
        
        return "en"
    }

    private fun detectAction(text: String, language: String): ReminderAction? {
        val lowerText = text.lowercase()
        
        val receivePatterns = when (language) {
            "hi" -> hindiReceivePatterns
            "doi" -> dogriReceivePatterns
            else -> englishReceivePatterns
        }
        
        for (pattern in receivePatterns) {
            if (lowerText.contains(Regex(pattern, RegexOption.IGNORE_CASE))) {
                return ReminderAction.RECEIVE
            }
        }
        
        val givePatterns = when (language) {
            "hi" -> hindiGivePatterns
            "doi" -> dogriGivePatterns
            else -> englishGivePatterns
        }
        
        for (pattern in givePatterns) {
            if (lowerText.contains(Regex(pattern, RegexOption.IGNORE_CASE))) {
                return ReminderAction.GIVE
            }
        }
        
        return null
    }

    private fun extractAmount(text: String): Double? {
        for (pattern in amountPatterns) {
            val matcher = pattern.matcher(text)
            if (matcher.find()) {
                val numStr = matcher.group(1)?.replace(",", "")
                numStr?.toDoubleOrNull()?.let { return it }
            }
        }
        
        val lowerText = text.lowercase()
        for ((word, multiplier) in hindiNumberWords) {
            if (lowerText.contains(word)) {
                val numPattern = Pattern.compile("(\\d+)\\s*$word", Pattern.CASE_INSENSITIVE)
                val matcher = numPattern.matcher(lowerText)
                if (matcher.find()) {
                    matcher.group(1)?.toDoubleOrNull()?.let { return it * multiplier }
                }
                return multiplier
            }
        }
        
        return Regex("\\d+").find(text)?.value?.toDoubleOrNull()
    }

    private fun extractPersonName(text: String): String? {
        val words = text.split(Regex("[\\s,]+"))
        
        val skipWords = setOf(
            "se", "ko", "से", "को", "from", "to", "lene", "dene", "लेने", "देने",
            "hain", "hai", "है", "हैं", "paise", "rupaye", "पैसे", "रुपये", "rs", "rupees",
            "take", "give", "pay", "collect", "receive", "send", "get",
            "aaj", "kal", "आज", "कल", "today", "tomorrow", "remind", "reminder",
            "need", "want", "please", "kindly"
        )
        
        for (word in words) {
            val cleanWord = word.trim().replace(Regex("\\d+"), "").replace("₹", "")
            if (cleanWord.isNotBlank() && 
                cleanWord.lowercase() !in skipWords &&
                cleanWord.length > 1) {
                if (cleanWord[0].isUpperCase() || cleanWord.any { it in '\u0900'..'\u097F' }) {
                    return cleanWord
                }
            }
        }
        
        for (word in words) {
            val cleanWord = word.trim().replace(Regex("\\d+"), "").replace("₹", "")
            if (cleanWord.isNotBlank() && cleanWord.lowercase() !in skipWords && cleanWord.length > 1) {
                return cleanWord.replaceFirstChar { it.uppercase() }
            }
        }
        
        return null
    }

    private fun extractDescription(text: String, skipKeywords: List<String>): String? {
        val words = text.split(Regex("[\\s,]+"))
        
        val skipWords = setOf(
            "rupees", "rupaye", "rs", "पैसे", "रुपये", "₹",
            "kharch", "kharcha", "खर्च", "खर्चा", "spent", "spend", "paid", "pay",
            "mila", "mile", "मिला", "मिले", "earned", "earn", "got", "get",
            "kiya", "किया", "hua", "हुआ", "today", "aaj", "आज"
        ) + skipKeywords.map { it.lowercase() }.toSet()
        
        val significantWords = words.filter { word ->
            val cleanWord = word.trim().replace(Regex("\\d+"), "").replace("₹", "").lowercase()
            cleanWord.isNotBlank() && cleanWord.length > 1 && cleanWord !in skipWords
        }
        
        return if (significantWords.isNotEmpty()) {
            significantWords.joinToString(" ").take(50)
        } else null
    }

    private fun buildReminderMessage(personName: String, amount: Double, action: ReminderAction, language: String): String {
        val formattedAmount = if (amount >= 1000) {
            "₹${String.format("%,.0f", amount)}"
        } else {
            "₹${amount.toInt()}"
        }
        
        return when (language) {
            "hi", "doi" -> {
                if (action == ReminderAction.RECEIVE) {
                    "$personName से $formattedAmount लेने हैं"
                } else {
                    "$personName को $formattedAmount देने हैं"
                }
            }
            else -> {
                if (action == ReminderAction.RECEIVE) {
                    "Take $formattedAmount from $personName"
                } else {
                    "Give $formattedAmount to $personName"
                }
            }
        }
    }
}
