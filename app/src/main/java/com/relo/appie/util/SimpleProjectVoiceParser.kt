package com.relo.appie.util

import android.util.Log

/**
 * Simplified Voice Parser - More Reliable Extraction
 * Works with: "Project naam Hospital budget 50 lakh location Delhi client Sharma"
 */
object SimpleProjectVoiceParser {

    private const val TAG = "SimpleProjectParser"

    data class ParsedProjectData(
        val projectName: String? = null,
        val budget: Double? = null,
        val location: String? = null,
        val clientName: String? = null,
        val rawInput: String,
        val confidence: Float = 1.0f
    ) {
        fun isComplete(): Boolean = !projectName.isNullOrBlank() && budget != null && budget > 0
        
        fun getMissingFields(): List<String> {
            val missing = mutableListOf<String>()
            if (projectName.isNullOrBlank()) missing.add("Project Name")
            if (budget == null || budget <= 0) missing.add("Budget")
            return missing
        }
    }

    // Transliteration map: Hindi to English
    private val hindiToEnglish = mapOf(
        "अ" to "a", "आ" to "aa", "इ" to "i", "ई" to "ee", "उ" to "u", "ऊ" to "oo",
        "ए" to "e", "ऐ" to "ai", "ओ" to "o", "औ" to "au",
        "क" to "k", "ख" to "kh", "ग" to "g", "घ" to "gh", "ङ" to "ng",
        "च" to "ch", "छ" to "chh", "ज" to "j", "झ" to "jh", "ञ" to "ny",
        "ट" to "t", "ठ" to "th", "ड" to "d", "ढ" to "dh", "ण" to "n",
        "त" to "t", "थ" to "th", "द" to "d", "ध" to "dh", "न" to "n",
        "प" to "p", "फ" to "ph", "ब" to "b", "भ" to "bh", "म" to "m",
        "य" to "y", "र" to "r", "ल" to "l", "व" to "v", "श" to "sh",
        "ष" to "sh", "स" to "s", "ह" to "h",
        "ा" to "a", "ि" to "i", "ी" to "ee", "ु" to "u", "ू" to "oo",
        "े" to "e", "ै" to "ai", "ो" to "o", "ौ" to "au", "्" to "",
        "ं" to "n", "ः" to "h", "़" to ""
    )

    /**
     * Transliterate Hindi text to English
     */
    private fun transliterateToEnglish(text: String): String {
        var result = text
        hindiToEnglish.forEach { (hindi, english) ->
            result = result.replace(hindi, english)
        }
        return result
    }

    /**
     * Parse voice input - SIMPLIFIED APPROACH
     */
    fun parseProjectInput(rawInput: String): ParsedProjectData {
        Log.d(TAG, "=== PARSING START ===")
        Log.d(TAG, "Raw input: '$rawInput'")
        
        val normalized = rawInput.trim()
        if (normalized.isEmpty()) {
            return ParsedProjectData(rawInput = rawInput, confidence = 0f)
        }

        // Convert to lowercase for matching
        val lowerInput = normalized.lowercase()
        
        // Transliterate Hindi to English
        val transliterated = transliterateToEnglish(normalized)
        Log.d(TAG, "Transliterated: '$transliterated'")

        // Extract fields using SIMPLE regex patterns
        val projectName = extractProjectName(transliterated, lowerInput)
        val budget = extractBudget(transliterated, lowerInput)
        val location = extractLocation(transliterated, lowerInput)
        val clientName = extractClientName(transliterated, lowerInput)

        val result = ParsedProjectData(
            projectName = projectName,
            budget = budget,
            location = location,
            clientName = clientName,
            rawInput = rawInput
        )

        Log.d(TAG, "=== PARSING RESULT ===")
        Log.d(TAG, "Project Name: ${projectName ?: "NOT FOUND"}")
        Log.d(TAG, "Budget: ${budget ?: "NOT FOUND"}")
        Log.d(TAG, "Location: ${location ?: "NOT FOUND"}")
        Log.d(TAG, "Client: ${clientName ?: "NOT FOUND"}")
        
        return result
    }

    /**
     * Extract project name - FLEXIBLE APPROACH
     */
    private fun extractProjectName(text: String, lowerText: String): String? {
        // Look for "project" keyword, then extract until next keyword
        val projectIndex = lowerText.indexOf("project")
        if (projectIndex == -1) {
            Log.d(TAG, "✗ Project name NOT found - no 'project' keyword")
            return null
        }
        
        // Skip "project" word and optional "ka/ki/name/naam"
        var startIndex = projectIndex + 7 // "project" length
        val afterProject = lowerText.substring(startIndex).trim()
        
        // Skip optional words: "ka", "ki", "name", "naam"
        val skipWords = listOf("ka ", "ki ", "name ", "naam ")
        for (skipWord in skipWords) {
            if (afterProject.startsWith(skipWord)) {
                startIndex += afterProject.indexOf(skipWord) + skipWord.length
                break
            }
        }
        
        val remainingText = text.substring(startIndex).trim()
        
        // Find where project name ends (at next keyword: budget, location, client, etc.)
        val endKeywords = listOf("budget", "location", "jagah", "client", "klein", "customer")
        var endIndex = remainingText.length
        
        for (keyword in endKeywords) {
            val keywordIndex = remainingText.lowercase().indexOf(keyword)
            if (keywordIndex > 0 && keywordIndex < endIndex) {
                endIndex = keywordIndex
            }
        }
        
        val extracted = remainingText.substring(0, endIndex).trim()
        if (extracted.isNotBlank()) {
            Log.d(TAG, "✓ Project name extracted: '$extracted'")
            return extracted
        }
        
        Log.d(TAG, "✗ Project name NOT found - empty after 'project'")
        return null
    }

    /**
     * Extract budget - SIMPLE APPROACH
     */
    private fun extractBudget(text: String, lowerText: String): Double? {
        // Find "budget" keyword and extract number after it
        val budgetIndex = lowerText.indexOf("budget")
        if (budgetIndex != -1) {
            val afterBudget = text.substring(budgetIndex + 6).trim()
            val amount = IndianNumberParser.parseAmount(afterBudget)
            if (amount != null && amount > 0) {
                Log.d(TAG, "✓ Budget extracted: ₹$amount")
                return amount
            }
        }

        Log.d(TAG, "✗ Budget NOT found")
        return null
    }

    /**
     * Extract location - FLEXIBLE APPROACH
     */
    private fun extractLocation(text: String, lowerText: String): String? {
        // Look for "location" or "jagah" keyword
        val locationIndex = when {
            lowerText.contains("location") -> lowerText.indexOf("location")
            lowerText.contains("jagah") -> lowerText.indexOf("jagah")
            else -> -1
        }
        
        if (locationIndex == -1) {
            Log.d(TAG, "✗ Location NOT found - no 'location' or 'jagah' keyword")
            return null
        }
        
        // Skip "location" or "jagah" word
        val keyword = if (lowerText.substring(locationIndex).startsWith("location")) "location" else "jagah"
        var startIndex = locationIndex + keyword.length
        
        // Skip optional words: "hai", "ka", "naam"
        val afterKeyword = lowerText.substring(startIndex).trim()
        val skipWords = listOf("hai ", "ka ", "naam ")
        for (skipWord in skipWords) {
            if (afterKeyword.startsWith(skipWord)) {
                startIndex += afterKeyword.indexOf(skipWord) + skipWord.length
                break
            }
        }
        
        val remainingText = text.substring(startIndex).trim()
        
        // Find where location ends (at next keyword: client, klein, customer, etc.)
        val endKeywords = listOf("client", "klein", "customer", "ke liye")
        var endIndex = remainingText.length
        
        for (endKeyword in endKeywords) {
            val keywordIndex = remainingText.lowercase().indexOf(endKeyword)
            if (keywordIndex > 0 && keywordIndex < endIndex) {
                endIndex = keywordIndex
            }
        }
        
        val extracted = remainingText.substring(0, endIndex).trim()
        
        // Take only first 1-3 words
        val words = extracted.split(Regex("\\s+"))
        val locationName = words.take(3).joinToString(" ")
        
        if (locationName.isNotBlank()) {
            Log.d(TAG, "✓ Location extracted: '$locationName'")
            return locationName
        }
        
        Log.d(TAG, "✗ Location NOT found - empty after 'location'")
        return null
    }

    /**
     * Extract client name - FLEXIBLE APPROACH (handles "klein" misheard as "client")
     */
    private fun extractClientName(text: String, lowerText: String): String? {
        // Look for "client", "klein", or "customer" keyword (speech recognition often mishears "client" as "klein")
        val clientIndex = when {
            lowerText.contains("client") -> lowerText.indexOf("client")
            lowerText.contains("klein") -> lowerText.indexOf("klein")
            lowerText.contains("customer") -> lowerText.indexOf("customer")
            else -> -1
        }
        
        if (clientIndex == -1) {
            Log.d(TAG, "✗ Client name NOT found - no 'client', 'klein', or 'customer' keyword")
            return null
        }
        
        // Skip the keyword
        val keyword = when {
            lowerText.substring(clientIndex).startsWith("client") -> "client"
            lowerText.substring(clientIndex).startsWith("klein") -> "klein"
            else -> "customer"
        }
        var startIndex = clientIndex + keyword.length
        
        // Skip optional words: "ka", "naam", "name"
        val afterKeyword = lowerText.substring(startIndex).trim()
        val skipWords = listOf("ka ", "naam ", "name ")
        for (skipWord in skipWords) {
            if (afterKeyword.startsWith(skipWord)) {
                startIndex += afterKeyword.indexOf(skipWord) + skipWord.length
                break
            }
        }
        
        val extracted = text.substring(startIndex).trim()
        
        // Take only first 1-4 words
        val words = extracted.split(Regex("\\s+"))
        val clientName = words.take(4).joinToString(" ")
        
        if (clientName.isNotBlank()) {
            Log.d(TAG, "✓ Client name extracted: '$clientName'")
            return clientName
        }
        
        Log.d(TAG, "✗ Client name NOT found - empty after 'client/klein'")
        return null
    }
}
