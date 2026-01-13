package com.relo.appie.util

/**
 * Parses spoken or written Indian currency amounts like:
 * - 10 crore 50 lakh
 * - 2.5 crores
 * - 75 lakh
 * - 10,00,00,000
 * - 100000 crores
 * - 1.2 million (fallback international)
 */
object IndianNumberParser {
    
    // Hindi number words (1-100) - COMPLETE LIST
    private val hindiNumbers = mapOf(
        "ek" to 1.0, "एक" to 1.0, "one" to 1.0,
        "do" to 2.0, "दो" to 2.0, "two" to 2.0,
        "teen" to 3.0, "तीन" to 3.0, "three" to 3.0,
        "char" to 4.0, "chaar" to 4.0, "चार" to 4.0, "four" to 4.0,
        "panch" to 5.0, "paanch" to 5.0, "पांच" to 5.0, "five" to 5.0,
        "chhe" to 6.0, "chhay" to 6.0, "छह" to 6.0, "six" to 6.0,
        "saat" to 7.0, "साथ" to 7.0, "seven" to 7.0,
        "aath" to 8.0, "आठ" to 8.0, "eight" to 8.0,
        "nau" to 9.0, "नौ" to 9.0, "nine" to 9.0,
        "das" to 10.0, "दस" to 10.0, "ten" to 10.0,
        "gyarah" to 11.0, "ग्यारह" to 11.0, "eleven" to 11.0,
        "barah" to 12.0, "bara" to 12.0, "बारह" to 12.0, "twelve" to 12.0,
        "terah" to 13.0, "तेरह" to 13.0, "thirteen" to 13.0,
        "chaudah" to 14.0, "चौदह" to 14.0, "fourteen" to 14.0,
        "pandrah" to 15.0, "पंद्रह" to 15.0, "fifteen" to 15.0,
        "solah" to 16.0, "सोलह" to 16.0, "sixteen" to 16.0,
        "satrah" to 17.0, "सत्रह" to 17.0, "seventeen" to 17.0,
        "aṭhārah" to 18.0, "अठारह" to 18.0, "eighteen" to 18.0,
        "unnis" to 19.0, "उन्नीस" to 19.0, "nineteen" to 19.0,
        "bees" to 20.0, "बीस" to 20.0, "twenty" to 20.0,
        // 50 - ALL VARIATIONS contractors might say
        "pacha" to 50.0, "pachas" to 50.0, "pachaas" to 50.0, "pachās" to 50.0, "paachās" to 50.0,
        "पचास" to 50.0, "fifty" to 50.0, "fiftee" to 50.0, "fiftey" to 50.0,
        // 100 - ALL VARIATIONS
        "sau" to 100.0, "so" to 100.0, "sow" to 100.0, "सौ" to 100.0, 
        "hundred" to 100.0, "hundrad" to 100.0, "hunderd" to 100.0
    )
    
    private val unitMultipliers = mapOf(
        // 1,00,00,000 - ALL VARIATIONS (crore, karod)
        "crore" to 1e7,
        "crores" to 1e7,
        "cr" to 1e7,
        "करोड़" to 1e7,
        "करोड" to 1e7,
        "karod" to 1e7,
        "karodh" to 1e7,
        "karor" to 1e7,
        "karore" to 1e7,
        "kror" to 1e7,
        "krore" to 1e7,
        // 1,00,000 - ALL VARIATIONS (lakh, lac, lack)
        "lakh" to 1e5,
        "lakhs" to 1e5,
        "lac" to 1e5,
        "lacs" to 1e5,
        "लाख" to 1e5,
        "लख" to 1e5,
        "lack" to 1e5,
        "lacks" to 1e5,
        "laakh" to 1e5,
        "laakhs" to 1e5,
        "lak" to 1e5,
        // 1,000 - ALL VARIATIONS (hazar, thousand)
        "thousand" to 1e3,
        "thousands" to 1e3,
        "thousnd" to 1e3,
        "thouzand" to 1e3,
        "हजार" to 1e3,
        "hazar" to 1e3,
        "hazaar" to 1e3,
        "hazr" to 1e3,
        "hajaar" to 1e3,
        "k" to 1e3,
        "hundred" to 1e2,
        "hundreds" to 1e2,
        "सौ" to 1e2,
        "sau" to 1e2,
        "so" to 1e2,
        // international fallbacks
        "million" to 1e6,
        "millions" to 1e6,
        "billion" to 1e9,
        "billions" to 1e9
    )

    /**
     * Try to parse an amount from free-form text.
     * Returns null if not confident.
     * 
     * Enhanced to handle:
     * - "do rupaye" (₹2)
     * - "sau rupiya" (₹100)
     * - "50 hazar" (₹50,000)
     * - "bara crore" (₹12,00,00,000)
     * - "50,000" (₹50,000) - handles commas correctly
     */
    fun parseAmount(text: String): Double? {
        val cleaned = text
            .lowercase()
            .replace("rupees", "")
            .replace("rupaye", "")
            .replace("rupiya", "")
            .replace("रुपये", "")
            .replace("रुपया", "")
            .replace("rs.", "")
            .replace("rs", "")
            .replace("inr", "")
            .trim()
        
        android.util.Log.d("IndianNumberParser", "========================================")
        android.util.Log.d("IndianNumberParser", "Parsing: '$text'")
        android.util.Log.d("IndianNumberParser", "Cleaned: '$cleaned'")

        // PRIORITY 1: Plain numeric digits (highest priority!)
        // "50000" should be ₹50,000 - check this BEFORE word matching
        val pureNumber = Regex("^[0-9]+$").find(cleaned)
        if (pureNumber != null) {
            val result = pureNumber.value.toDoubleOrNull()
            if (result != null) {
                android.util.Log.d("IndianNumberParser", "✓ PURE NUMBER: ${pureNumber.value} = ₹$result")
                return result
            }
        }

        // PRIORITY 2: Comma-separated numbers
        // "50,000" should be ₹50,000 NOT ₹5 crore!
        val commaNumber = Regex("([0-9]{1,3}(?:,[0-9]{3})+)").find(text)
        if (commaNumber != null) {
            val numberStr = commaNumber.value.replace(",", "")
            val parsed = numberStr.toDoubleOrNull()
            if (parsed != null) {
                android.util.Log.d("IndianNumberParser", "✓ COMMA NUMBER: '${commaNumber.value}' = ₹$parsed")
                return parsed
            }
        }
        
        // PRIORITY 3: Number + Unit (50 hazar, 2 lakh, etc.)
        // Extract ALL numbers and check for units
        val allNumbers = Regex("[0-9]+\\.?[0-9]*")
            .findAll(cleaned)
            .map { it.value.toDoubleOrNull() }
            .filterNotNull()
            .toList()
        
        if (allNumbers.isNotEmpty()) {
            android.util.Log.d("IndianNumberParser", "Found numbers: $allNumbers")
            
            // Check if ANY unit word exists
            val unit = unitMultipliers.keys.firstOrNull { 
                val pattern = Regex("\\b$it\\b", RegexOption.IGNORE_CASE)
                pattern.find(cleaned) != null
            }
            
            if (unit != null) {
                // Has a unit - use FIRST number × unit
                val number = allNumbers.first()
                val result = number * (unitMultipliers[unit] ?: 1.0)
                android.util.Log.d("IndianNumberParser", "✓ NUMBER + UNIT: $number × '$unit' = ₹$result")
                return result
            } else {
                // NO unit - use the LARGEST number as-is
                val largestNumber = allNumbers.maxOrNull() ?: 0.0
                android.util.Log.d("IndianNumberParser", "✓ PLAIN NUMBER (no unit): ₹$largestNumber")
                return largestNumber
            }
        }

        // PRIORITY 4: Hindi number words (pacha, pachas, fifty, etc.)
        // Only check if NO digits found above
        val sortedHindiNumbers = hindiNumbers.entries.sortedByDescending { it.key.length }
        
        for ((word, value) in sortedHindiNumbers) {
            // Use word boundary matching to avoid partial matches
            val wordPattern = Regex("\\b$word\\b", RegexOption.IGNORE_CASE)
            if (wordPattern.find(cleaned) != null) {
                android.util.Log.d("IndianNumberParser", "Found Hindi word: '$word' = $value")
                
                // Check if followed by a unit (hazar, lakh, crore)
                val unit = unitMultipliers.keys.firstOrNull { 
                    val pattern = Regex("\\b$it\\b", RegexOption.IGNORE_CASE)
                    pattern.find(cleaned) != null
                }
                
                if (unit != null) {
                    val result = value * (unitMultipliers[unit] ?: 1.0)
                    android.util.Log.d("IndianNumberParser", "✓ HINDI WORD + UNIT: '$word' ($value) × '$unit' = ₹$result")
                    return result
                } else {
                    // Just the number word (e.g., "pacha" = ₹50, "do rupaye" = ₹2)
                    android.util.Log.d("IndianNumberParser", "✓ HINDI WORD ALONE: '$word' = ₹$value")
                    return value
                }
            }
        }

        // PRIORITY 5: Multiple unit chunks e.g. "10 crore 50 lakh 20 thousand"
        val tokens = cleaned.split(" ")
        var total = 0.0
        var consumed = false
        var i = 0
        while (i < tokens.size) {
            val num = tokens[i].toDoubleOrNull()
            if (num != null && i + 1 < tokens.size) {
                val u = tokens[i + 1]
                val mult = unitMultipliers[u]
                if (mult != null) {
                    total += num * mult
                    consumed = true
                    android.util.Log.d("IndianNumberParser", "Multi-unit: $num × $u = ${num * mult}")
                    i += 2
                    continue
                }
            }
            i++
        }
        if (consumed && total > 0) {
            android.util.Log.d("IndianNumberParser", "✓ MULTI-UNIT TOTAL: ₹$total")
            return total
        }

        // PRIORITY 6: Decimal + unit pattern (fallback)
        val decUnit = Regex("([0-9]*\\.?[0-9]+)\\s*(crores?|l(ak|ac)hs?|l(ak|ac)ks?|thousands?|hundreds?|millions?|billions?|करोड़?|लाख?|हजार?|सौ?|karod?|lack?|hazar?|sau|so|k)")
            .find(cleaned)
        if (decUnit != null) {
            val value = decUnit.groups[1]?.value?.toDoubleOrNull()
            val uKey = decUnit.groups[2]?.value?.lowercase()
            if (value != null && uKey != null) {
                val result = value * (unitMultipliers[uKey] ?: 1.0)
                android.util.Log.d("IndianNumberParser", "✓ DECIMAL UNIT PATTERN: $value × $uKey = ₹$result")
                return result
            }
        }

        android.util.Log.d("IndianNumberParser", "✗ Could not parse amount")
        android.util.Log.d("IndianNumberParser", "========================================")
        return null
    }
}
