package com.relo.appie.domain.model.worker

/**
 * Selfie Instructions with multi-language support
 * Used to guide workers before taking selfie photo
 */
data class SelfieInstruction(
    val text: String,
    val spokenText: String
)

/**
 * Localized selfie instructions for all supported app languages
 */
object SelfieInstructions {
    
    fun getInstructions(languageCode: String): List<SelfieInstruction> {
        return when (languageCode) {
            "mr" -> marathiInstructions
            "hi" -> hindiInstructions
            "ta" -> tamilInstructions
            "te" -> teluguInstructions
            "kn" -> kannadaInstructions
            "ml" -> malayalamInstructions
            "bn" -> bengaliInstructions
            "gu" -> gujaratiInstructions
            "pa" -> punjabiInstructions
            "or" -> odiaInstructions
            "as" -> assameseInstructions
            else -> englishInstructions
        }
    }
    
    fun getTitle(languageCode: String): String {
        return when (languageCode) {
            "mr" -> "एक स्पष्ट सेल्फी घ्या"
            "hi" -> "एक साफ सेल्फी लें"
            "ta" -> "தெளிவான செல்ஃபி எடுங்கள்"
            "te" -> "స్పష్టమైన సెల్ఫీ తీసుకోండి"
            "kn" -> "ಸ್ಪಷ್ಟ ಸೆಲ್ಫಿ ತೆಗೆದುಕೊಳ್ಳಿ"
            "ml" -> "വ്യക്തമായ സെൽഫി എടുക്കുക"
            "bn" -> "একটি স্পষ্ট সেলফি তুলুন"
            "gu" -> "સ્પષ્ટ સેલ્ફી લો"
            "pa" -> "ਸਪੱਸ਼ਟ ਸੈਲਫੀ ਲਓ"
            "or" -> "ଏକ ସ୍ପଷ୍ଟ ସେଲ୍ଫି ନିଅ"
            "as" -> "এটা স্পষ্ট ছেল্ফি লওক"
            else -> "Take a Clear Selfie"
        }
    }
    
    fun getStartButtonText(languageCode: String): String {
        return when (languageCode) {
            "mr" -> "कॅमेरा सुरू करा"
            "hi" -> "कैमरा शुरू करें"
            "ta" -> "கேமரா தொடங்கு"
            "te" -> "కెమెరా ప్రారంభించండి"
            "kn" -> "ಕ್ಯಾಮೆರಾ ಪ್ರಾರಂಭಿಸಿ"
            "ml" -> "ക്യാമറ ആരംഭിക്കുക"
            "bn" -> "ক্যামেরা শুরু করুন"
            "gu" -> "કેમેરા શરૂ કરો"
            "pa" -> "ਕੈਮਰਾ ਸ਼ੁਰੂ ਕਰੋ"
            "or" -> "କ୍ୟାମେରା ଆରମ୍ଭ କରନ୍ତୁ"
            "as" -> "কেমেৰা আৰম্ভ কৰক"
            else -> "Start Camera"
        }
    }
    
    fun getListenButtonText(languageCode: String): String {
        return when (languageCode) {
            "mr" -> "सूचना ऐका"
            "hi" -> "निर्देश सुनें"
            "ta" -> "வழிமுறைகளைக் கேளுங்கள்"
            "te" -> "సూచనలు వినండి"
            "kn" -> "ಸೂಚನೆಗಳನ್ನು ಕೇಳಿ"
            "ml" -> "നിർദ്ദേശങ്ങൾ കേൾക്കുക"
            "bn" -> "নির্দেশনা শুনুন"
            "gu" -> "સૂચનાઓ સાંભળો"
            "pa" -> "ਹਦਾਇਤਾਂ ਸੁਣੋ"
            "or" -> "ନିର୍ଦ୍ଦେଶାବଳୀ ଶୁଣନ୍ତୁ"
            "as" -> "নিৰ্দেশনা শুনক"
            else -> "Listen Instructions"
        }
    }
    
    // English
    private val englishInstructions = listOf(
        SelfieInstruction("Keep your eyes open", "Keep your eyes open"),
        SelfieInstruction("Stand straight", "Stand straight"),
        SelfieInstruction("Look at the camera", "Look at the camera"),
        SelfieInstruction("Ensure good lighting", "Ensure good lighting"),
        SelfieInstruction("Fit yourself in the shape", "Fit yourself in the shape")
    )
    
    // Hindi (हिन्दी)
    private val hindiInstructions = listOf(
        SelfieInstruction("आंखें खुली रखें", "आंखें खुली रखें"),
        SelfieInstruction("सीधे खड़े रहें", "सीधे खड़े रहें"),
        SelfieInstruction("कैमरे की ओर देखें", "कैमरे की ओर देखें"),
        SelfieInstruction("अच्छी रोशनी सुनिश्चित करें", "अच्छी रोशनी सुनिश्चित करें"),
        SelfieInstruction("आकृति में खुद को फिट करें", "आकृति में खुद को फिट करें")
    )
    
    // Marathi (मराठी)
    private val marathiInstructions = listOf(
        SelfieInstruction("डोळे उघडे ठेवा", "डोळे उघडे ठेवा"),
        SelfieInstruction("सरळ उभे रहा", "सरळ उभे रहा"),
        SelfieInstruction("कॅमेराकडे बघा", "कॅमेराकडे बघा"),
        SelfieInstruction("चांगला प्रकाश असल्याची खात्री करा", "चांगला प्रकाश असल्याची खात्री करा"),
        SelfieInstruction("आकारात स्वतःला बसवा", "आकारात स्वतःला बसवा")
    )
    
    // Tamil (தமிழ்)
    private val tamilInstructions = listOf(
        SelfieInstruction("கண்களைத் திறந்து வைக்கவும்", "கண்களைத் திறந்து வைக்கவும்"),
        SelfieInstruction("நேராக நிற்கவும்", "நேராக நிற்கவும்"),
        SelfieInstruction("கேமராவைப் பாருங்கள்", "கேமராவைப் பாருங்கள்"),
        SelfieInstruction("நல்ல வெளிச்சம் இருப்பதை உறுதிப்படுத்தவும்", "நல்ல வெளிச்சம் இருப்பதை உறுதிப்படுத்தவும்"),
        SelfieInstruction("வடிவத்தில் உங்களை பொருத்துங்கள்", "வடிவத்தில் உங்களை பொருத்துங்கள்")
    )
    
    // Telugu (తెలుగు)
    private val teluguInstructions = listOf(
        SelfieInstruction("కళ్ళు తెరిచి ఉంచండి", "కళ్ళు తెరిచి ఉంచండి"),
        SelfieInstruction("నిటారుగా నిలబడండి", "నిటారుగా నిలబడండి"),
        SelfieInstruction("కెమెరా వైపు చూడండి", "కెమెరా వైపు చూడండి"),
        SelfieInstruction("మంచి లైటింగ్ ఉందని నిర్ధారించుకోండి", "మంచి లైటింగ్ ఉందని నిర్ధారించుకోండి"),
        SelfieInstruction("ఆకారంలో మిమ్మల్ని సరిచేయండి", "ఆకారంలో మిమ్మల్ని సరిచేయండి")
    )
    
    // Kannada (ಕನ್ನಡ)
    private val kannadaInstructions = listOf(
        SelfieInstruction("ಕಣ್ಣುಗಳನ್ನು ತೆರೆದಿಡಿ", "ಕಣ್ಣುಗಳನ್ನು ತೆರೆದಿಡಿ"),
        SelfieInstruction("ನೇರವಾಗಿ ನಿಲ್ಲಿ", "ನೇರವಾಗಿ ನಿಲ್ಲಿ"),
        SelfieInstruction("ಕ್ಯಾಮೆರಾ ಕಡೆ ನೋಡಿ", "ಕ್ಯಾಮೆರಾ ಕಡೆ ನೋಡಿ"),
        SelfieInstruction("ಉತ್ತಮ ಬೆಳಕು ಇರುವುದನ್ನು ಖಚಿತಪಡಿಸಿ", "ಉತ್ತಮ ಬೆಳಕು ಇರುವುದನ್ನು ಖಚಿತಪಡಿಸಿ"),
        SelfieInstruction("ಆಕಾರದಲ್ಲಿ ನಿಮ್ಮನ್ನು ಹೊಂದಿಸಿ", "ಆಕಾರದಲ್ಲಿ ನಿಮ್ಮನ್ನು ಹೊಂದಿಸಿ")
    )
    
    // Malayalam (മലയാളം)
    private val malayalamInstructions = listOf(
        SelfieInstruction("കണ്ണുകൾ തുറന്ന് വയ്ക്കുക", "കണ്ണുകൾ തുറന്ന് വയ്ക്കുക"),
        SelfieInstruction("നേരെ നിൽക്കുക", "നേരെ നിൽക്കുക"),
        SelfieInstruction("ക്യാമറയിലേക്ക് നോക്കുക", "ക്യാമറയിലേക്ക് നോക്കുക"),
        SelfieInstruction("നല്ല വെളിച്ചം ഉറപ്പാക്കുക", "നല്ല വെളിച്ചം ഉറപ്പാക്കുക"),
        SelfieInstruction("ആകൃതിയിൽ നിങ്ങളെ ഫിറ്റ് ചെയ്യുക", "ആകൃതിയിൽ നിങ്ങളെ ഫിറ്റ് ചെയ്യുക")
    )
    
    // Bengali (বাংলা)
    private val bengaliInstructions = listOf(
        SelfieInstruction("চোখ খোলা রাখুন", "চোখ খোলা রাখুন"),
        SelfieInstruction("সোজা হয়ে দাঁড়ান", "সোজা হয়ে দাঁড়ান"),
        SelfieInstruction("ক্যামেরার দিকে তাকান", "ক্যামেরার দিকে তাকান"),
        SelfieInstruction("ভালো আলো নিশ্চিত করুন", "ভালো আলো নিশ্চিত করুন"),
        SelfieInstruction("আকৃতিতে নিজেকে ফিট করুন", "আকৃতিতে নিজেকে ফিট করুন")
    )
    
    // Gujarati (ગુજરાતી)
    private val gujaratiInstructions = listOf(
        SelfieInstruction("આંખો ખુલ્લી રાખો", "આંખો ખુલ્લી રાખો"),
        SelfieInstruction("સીધા ઊભા રહો", "સીધા ઊભા રહો"),
        SelfieInstruction("કેમેરા તરફ જુઓ", "કેમેરા તરફ જુઓ"),
        SelfieInstruction("સારી લાઇટિંગ સુનિશ્ચિત કરો", "સારી લાઇટિંગ સુનિશ્ચિત કરો"),
        SelfieInstruction("આકારમાં તમને ફિટ કરો", "આકારમાં તમને ફિટ કરો")
    )
    
    // Punjabi (ਪੰਜਾਬੀ)
    private val punjabiInstructions = listOf(
        SelfieInstruction("ਅੱਖਾਂ ਖੁੱਲ੍ਹੀਆਂ ਰੱਖੋ", "ਅੱਖਾਂ ਖੁੱਲ੍ਹੀਆਂ ਰੱਖੋ"),
        SelfieInstruction("ਸਿੱਧੇ ਖੜ੍ਹੇ ਹੋਵੋ", "ਸਿੱਧੇ ਖੜ੍ਹੇ ਹੋਵੋ"),
        SelfieInstruction("ਕੈਮਰੇ ਵੱਲ ਦੇਖੋ", "ਕੈਮਰੇ ਵੱਲ ਦੇਖੋ"),
        SelfieInstruction("ਚੰਗੀ ਰੋਸ਼ਨੀ ਯਕੀਨੀ ਬਣਾਓ", "ਚੰਗੀ ਰੋਸ਼ਨੀ ਯਕੀਨੀ ਬਣਾਓ"),
        SelfieInstruction("ਆਕਾਰ ਵਿੱਚ ਆਪਣੇ ਆਪ ਨੂੰ ਫਿੱਟ ਕਰੋ", "ਆਕਾਰ ਵਿੱਚ ਆਪਣੇ ਆਪ ਨੂੰ ਫਿੱਟ ਕਰੋ")
    )
    
    // Odia (ଓଡ଼ିଆ)
    private val odiaInstructions = listOf(
        SelfieInstruction("ଆଖି ଖୋଲା ରଖନ୍ତୁ", "ଆଖି ଖୋଲା ରଖନ୍ତୁ"),
        SelfieInstruction("ସିଧା ଛିଡ଼ା ହୁଅନ୍ତୁ", "ସିଧା ଛିଡ଼ା ହୁଅନ୍ତୁ"),
        SelfieInstruction("କ୍ୟାମେରା ଆଡକୁ ଦେଖନ୍ତୁ", "କ୍ୟାମେରା ଆଡକୁ ଦେଖନ୍ତୁ"),
        SelfieInstruction("ଭଲ ଆଲୋକ ନିଶ୍ଚିତ କରନ୍ତୁ", "ଭଲ ଆଲୋକ ନିଶ୍ଚିତ କରନ୍ତୁ"),
        SelfieInstruction("ଆକାରରେ ନିଜକୁ ଫିଟ୍ କରନ୍ତୁ", "ଆକାରରେ ନିଜକୁ ଫିଟ୍ କରନ୍ତୁ")
    )
    
    // Assamese (অসমীয়া)
    private val assameseInstructions = listOf(
        SelfieInstruction("চকু মেলি ৰাখক", "চকু মেলি ৰাখক"),
        SelfieInstruction("পোনকৈ থিয় হওক", "পোনকৈ থিয় হওক"),
        SelfieInstruction("কেমেৰালৈ চাওক", "কেমেৰালৈ চাওক"),
        SelfieInstruction("ভাল পোহৰ নিশ্চিত কৰক", "ভাল পোহৰ নিশ্চিত কৰক"),
        SelfieInstruction("আকৃতিত নিজকে ফিট কৰক", "আকৃতিত নিজকে ফিট কৰক")
    )
}
