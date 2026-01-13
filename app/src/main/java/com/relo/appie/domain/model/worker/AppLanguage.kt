package com.relo.appie.domain.model.worker

/**
 * Supported App Languages for Worker Dashboard
 * Each language has native name and spoken transcription in that language
 */
enum class AppLanguage(
    val code: String,
    val nativeName: String,
    val englishName: String,
    val spokenText: String
) {
    HINDI(
        code = "hi",
        nativeName = "हिन्दी",
        englishName = "Hindi",
        spokenText = "इस ऐप को हिंदी में शुरू करें"
    ),
    ENGLISH(
        code = "en",
        nativeName = "English",
        englishName = "English",
        spokenText = "Start using this app in English"
    ),
    MARATHI(
        code = "mr",
        nativeName = "मराठी",
        englishName = "Marathi",
        spokenText = "हा ऐप मराठीत वापरा"
    ),
    TAMIL(
        code = "ta",
        nativeName = "தமிழ்",
        englishName = "Tamil",
        spokenText = "இந்த ஆப்பை தமிழில் பயன்படுத்தவும்"
    ),
    TELUGU(
        code = "te",
        nativeName = "తెలుగు",
        englishName = "Telugu",
        spokenText = "ఈ యాప్‌ను తెలుగులో ఉపయోగించండి"
    ),
    KANNADA(
        code = "kn",
        nativeName = "ಕನ್ನಡ",
        englishName = "Kannada",
        spokenText = "ಈ ಅಪ್ಲಿಕೇಶನ್ ಕನ್ನಡದಲ್ಲಿ ಬಳಸಿ"
    ),
    MALAYALAM(
        code = "ml",
        nativeName = "മലയാളം",
        englishName = "Malayalam",
        spokenText = "ഈ ആപ്പ് മലയാളത്തിൽ ഉപയോഗിക്കുക"
    ),
    BENGALI(
        code = "bn",
        nativeName = "বাংলা",
        englishName = "Bengali",
        spokenText = "এই অ্যাপটি বাংলায় ব্যবহার করুন"
    ),
    GUJARATI(
        code = "gu",
        nativeName = "ગુજરાતી",
        englishName = "Gujarati",
        spokenText = "આ એપ ગુજરાતીમાં વાપરો"
    ),
    PUNJABI(
        code = "pa",
        nativeName = "ਪੰਜਾਬੀ",
        englishName = "Punjabi",
        spokenText = "ਇਸ ਐਪ ਨੂੰ ਪੰਜਾਬੀ ਵਿੱਚ ਵਰਤੋ"
    ),
    ODIA(
        code = "or",
        nativeName = "ଓଡ଼ିଆ",
        englishName = "Odia",
        spokenText = "ଏହି ଆପ୍ ଓଡ଼ିଆରେ ବ୍ୟବହାର କରନ୍ତୁ"
    ),
    ASSAMESE(
        code = "as",
        nativeName = "অসমীয়া",
        englishName = "Assamese",
        spokenText = "এই এপটো অসমীয়াত ব্যৱহাৰ কৰক"
    );
    
    companion object {
        fun fromCode(code: String): AppLanguage {
            return entries.find { it.code == code } ?: ENGLISH
        }
    }
}
