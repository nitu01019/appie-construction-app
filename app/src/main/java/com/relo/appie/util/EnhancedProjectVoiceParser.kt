package com.relo.appie.util

import android.util.Log

/**
 * Enhanced Voice Parser for Single-Line Project Creation
 * 
 * Supports keyword-based extraction from continuous speech:
 * Example: "Project name Satwari budget is 50 lakh started on 15 January notes need to order cement"
 * 
 * Keywords:
 * - "project name" / "प्रोजेक्ट का नाम" → Extract project name
 * - "budget" / "बजट" → Extract budget amount
 * - "started" / "start" / "शुरू" → Extract start date/notes
 * - "notes" / "note" / "नोट" → Extract additional notes
 * - "location" / "जगह" → Extract location
 * - "client" / "ग्राहक" → Extract client name
 */
object EnhancedProjectVoiceParser {

    private const val TAG = "EnhancedProjectParser"

    /**
     * Result of parsing voice input for project creation
     */
    data class ParsedProjectData(
        val projectName: String? = null,
        val budget: Double? = null,
        val location: String? = null,
        val clientName: String? = null,
        val startDate: String? = null,
        val notes: String? = null,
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

    // =====================================================================
    // KEYWORD PATTERNS
    // =====================================================================

    private val projectNameKeywords = listOf(
        "project ka naam", "project ki naam", "project name", 
        "project naam", "naam", "नाम", "प्रोजेक्ट का नाम"
    )

    private val budgetKeywords = listOf(
        "budget hai", "budget is", "budget",
        "बजट है", "बजट", "cost", "amount", "रकम", "राशि"
    )

    private val locationKeywords = listOf(
        "location hai", "location ka naam", "location", 
        "jagah hai", "jagah", "जगह है", "जगह", 
        "स्थान", "place hai", "place"
    )

    private val clientKeywords = listOf(
        "client ka naam", "client naam", "client name", "client",
        "customer ka naam", "customer name", "customer",
        "ग्राहक का नाम", "ग्राहक", "के लिए"
    )

    private val startDateKeywords = listOf(
        "started", "start", "starting", "शुरू", "शुरुआत",
        "start date", "starting on", "शुरू किया"
    )

    private val notesKeywords = listOf(
        "notes", "note", "नोट", "टिप्पणी",
        "details", "description", "विवरण"
    )

    // =====================================================================
    // MAIN PARSING FUNCTION
    // =====================================================================

    /**
     * Parse single-line voice input and extract all project fields
     */
    fun parseProjectInput(rawInput: String): ParsedProjectData {
        Log.d(TAG, "Parsing input: $rawInput")
        
        val normalized = rawInput.trim()
        if (normalized.isEmpty()) {
            return ParsedProjectData(rawInput = rawInput, confidence = 0f)
        }

        val lowerInput = normalized.lowercase()

        // Extract each field based on keywords
        val projectName = extractProjectName(normalized, lowerInput)
        val budget = extractBudget(normalized, lowerInput)
        val location = extractLocation(normalized, lowerInput)
        val clientName = extractClientName(normalized, lowerInput)
        val startDate = extractStartDate(normalized, lowerInput)
        val notes = extractNotes(normalized, lowerInput)

        val result = ParsedProjectData(
            projectName = projectName,
            budget = budget,
            location = location,
            clientName = clientName,
            startDate = startDate,
            notes = notes,
            rawInput = rawInput,
            confidence = calculateConfidence(projectName, budget)
        )

        Log.d(TAG, "Parsed result: $result")
        return result
    }

    // =====================================================================
    // FIELD EXTRACTION FUNCTIONS
    // =====================================================================

    private fun extractProjectName(text: String, lowerText: String): String? {
        // Try to find "project name XXX" pattern - PRIORITIZE LONGER KEYWORDS FIRST
        val sortedKeywords = projectNameKeywords.sortedByDescending { it.length }
        
        for (keyword in sortedKeywords) {
            val keywordIndex = lowerText.indexOf(keyword)
            if (keywordIndex != -1) {
                // Extract text after the keyword until next keyword or delimiter
                val afterKeyword = text.substring(keywordIndex + keyword.length).trim()
                
                // Find the end point - either next keyword or punctuation
                val endIndex = findNextKeywordOrDelimiter(afterKeyword.lowercase())
                
                val extracted = if (endIndex > 0) {
                    afterKeyword.substring(0, endIndex).trim()
                } else {
                    // Take first few words only (max 4 words)
                    val words = afterKeyword.split(Regex("\\s+"))
                    words.take(4).joinToString(" ")
                }

                if (extracted.isNotBlank()) {
                    val cleaned = cleanExtractedText(extracted)
                    Log.d(TAG, "✓ Extracted project name: '$cleaned' from keyword '$keyword'")
                    return cleaned
                }
            }
        }

        return null
    }

    private fun extractBudget(text: String, lowerText: String): Double? {
        // Try to extract using budget keyword - PRIORITIZE LONGER KEYWORDS FIRST
        val sortedKeywords = budgetKeywords.sortedByDescending { it.length }
        
        for (keyword in sortedKeywords) {
            val keywordIndex = lowerText.indexOf(keyword)
            if (keywordIndex != -1) {
                val afterKeyword = text.substring(keywordIndex + keyword.length).trim()
                
                // Extract amount from the text after keyword
                val amount = IndianNumberParser.parseAmount(afterKeyword)
                if (amount != null && amount > 0) {
                    Log.d(TAG, "✓ Extracted budget: ₹$amount from keyword '$keyword'")
                    return amount
                }
            }
        }

        return null
    }

    private fun extractLocation(text: String, lowerText: String): String? {
        // PRIORITIZE LONGER KEYWORDS FIRST (e.g., "location hai" before "location")
        val sortedKeywords = locationKeywords.sortedByDescending { it.length }
        
        for (keyword in sortedKeywords) {
            val keywordIndex = lowerText.indexOf(keyword)
            if (keywordIndex != -1) {
                val afterKeyword = text.substring(keywordIndex + keyword.length).trim()
                val endIndex = findNextKeywordOrDelimiter(afterKeyword.lowercase())
                
                val extracted = if (endIndex > 0) {
                    afterKeyword.substring(0, endIndex).trim()
                } else {
                    // Take first few words only (max 3 words for location)
                    val words = afterKeyword.split(Regex("\\s+"))
                    words.take(3).joinToString(" ")
                }

                if (extracted.isNotBlank()) {
                    val cleaned = cleanExtractedText(extracted)
                    Log.d(TAG, "✓ Extracted location: '$cleaned' from keyword '$keyword'")
                    return cleaned
                }
            }
        }
        
        Log.d(TAG, "✗ No location found in: $lowerText")
        return null
    }

    private fun extractClientName(text: String, lowerText: String): String? {
        // PRIORITIZE LONGER KEYWORDS FIRST (e.g., "client ka naam" before "client")
        val sortedKeywords = clientKeywords.sortedByDescending { it.length }
        
        for (keyword in sortedKeywords) {
            val keywordIndex = lowerText.indexOf(keyword)
            if (keywordIndex != -1) {
                val afterKeyword = text.substring(keywordIndex + keyword.length).trim()
                val endIndex = findNextKeywordOrDelimiter(afterKeyword.lowercase())
                
                val extracted = if (endIndex > 0) {
                    afterKeyword.substring(0, endIndex).trim()
                } else {
                    // Take first few words only (max 4 words for client name)
                    val words = afterKeyword.split(Regex("\\s+"))
                    words.take(4).joinToString(" ")
                }

                if (extracted.isNotBlank()) {
                    val cleaned = cleanExtractedText(extracted)
                    Log.d(TAG, "✓ Extracted client: '$cleaned' from keyword '$keyword'")
                    return cleaned
                }
            }
        }
        
        Log.d(TAG, "✗ No client name found in: $lowerText")
        return null
    }

    private fun extractStartDate(text: String, lowerText: String): String? {
        for (keyword in startDateKeywords) {
            val keywordIndex = lowerText.indexOf(keyword)
            if (keywordIndex != -1) {
                val afterKeyword = text.substring(keywordIndex + keyword.length).trim()
                val endIndex = findNextKeywordOrDelimiter(afterKeyword.lowercase())
                
                val extracted = if (endIndex > 0) {
                    afterKeyword.substring(0, endIndex).trim()
                } else {
                    afterKeyword.trim()
                }

                if (extracted.isNotBlank()) {
                    Log.d(TAG, "Extracted start date: '$extracted'")
                    return cleanExtractedText(extracted)
                }
            }
        }
        return null
    }

    private fun extractNotes(text: String, lowerText: String): String? {
        for (keyword in notesKeywords) {
            val keywordIndex = lowerText.indexOf(keyword)
            if (keywordIndex != -1) {
                // For notes, take everything after the keyword (no delimiter)
                val afterKeyword = text.substring(keywordIndex + keyword.length).trim()

                if (afterKeyword.isNotBlank()) {
                    Log.d(TAG, "Extracted notes: '$afterKeyword'")
                    return cleanExtractedText(afterKeyword)
                }
            }
        }
        return null
    }

    // =====================================================================
    // HELPER FUNCTIONS
    // =====================================================================

    /**
     * Find the next keyword or delimiter (comma, "and", etc.)
     */
    private fun findNextKeywordOrDelimiter(text: String): Int {
        val allKeywords = projectNameKeywords + budgetKeywords + locationKeywords + 
                         clientKeywords + startDateKeywords + notesKeywords
        
        val delimiters = listOf(",", " and ", " aur ", " और ")
        
        var minIndex = -1

        // Find closest keyword
        for (keyword in allKeywords) {
            val index = text.indexOf(keyword)
            if (index > 0) {
                if (minIndex == -1 || index < minIndex) {
                    minIndex = index
                }
            }
        }

        // Find closest delimiter
        for (delimiter in delimiters) {
            val index = text.indexOf(delimiter)
            if (index > 0) {
                if (minIndex == -1 || index < minIndex) {
                    minIndex = index
                }
            }
        }

        return minIndex
    }

    /**
     * Check if text contains any keyword
     */
    private fun containsAnyKeyword(text: String): Boolean {
        val allKeywords = projectNameKeywords + budgetKeywords + locationKeywords + 
                         clientKeywords + startDateKeywords + notesKeywords
        return allKeywords.any { text.contains(it) }
    }

    /**
     * Clean extracted text - remove extra spaces, "is", "hai", etc.
     */
    private fun cleanExtractedText(text: String): String {
        val fillerWords = listOf("is", "hai", "है", "the", "a", "an", "on", "at", "in")
        
        val words = text.split(Regex("\\s+"))
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .dropWhile { it.lowercase() in fillerWords }
        
        return words.joinToString(" ").trim()
    }

    /**
     * Calculate confidence based on what was extracted
     */
    private fun calculateConfidence(projectName: String?, budget: Double?): Float {
        var confidence = 0f
        
        if (!projectName.isNullOrBlank()) confidence += 0.5f
        if (budget != null && budget > 0) confidence += 0.5f
        
        return confidence
    }

    // =====================================================================
    // COMMAND GUIDE
    // =====================================================================

    /**
     * Get instruction text to show users
     */
    fun getCommandGuide(): String {
        return """
            📝 How to Create Project with Voice:
            
            Speak naturally in one line or step by step:
            
            Example 1 (One Line):
            "Project name Satwari budget is 50 lakh location Jammu client Mr. Sharma started on 15 January notes need to order cement"
            
            Example 2 (Hindi Mix):
            "Project naam Railway Road budget 25 lakh jagah Delhi notes material order karna hai"
            
            Example 3 (Step by Step):
            First say: "Project name Hospital Building"
            Then say: "Budget 1 crore"
            Finally say: "Notes construction starts next month"
            
            Keywords you can use:
            • Project name / naam
            • Budget / बजट
            • Location / jagah
            • Client / ग्राहक
            • Started / शुरू
            • Notes / note
        """.trimIndent()
    }

    fun getCommandGuideShort(): String {
        return "Say: 'Project name [NAME] budget [AMOUNT] notes [DETAILS]'"
    }
}
