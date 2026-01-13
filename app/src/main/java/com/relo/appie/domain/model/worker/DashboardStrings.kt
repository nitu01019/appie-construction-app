package com.relo.appie.domain.model.worker

/**
 * Localized Dashboard Strings for all 12 supported languages
 */
object DashboardStrings {
    
    // Get all strings for a language code
    fun getStrings(languageCode: String): DashboardText {
        return when (languageCode) {
            "hi" -> hindiStrings
            "mr" -> marathiStrings
            "ta" -> tamilStrings
            "te" -> teluguStrings
            "kn" -> kannadaStrings
            "ml" -> malayalamStrings
            "bn" -> bengaliStrings
            "gu" -> gujaratiStrings
            "pa" -> punjabiStrings
            "or" -> odiaStrings
            "as" -> assameseStrings
            else -> englishStrings
        }
    }
    
    // English (Default)
    private val englishStrings = DashboardText(
        welcomeBack = "Welcome back,",
        receivingBroadcasts = "Receiving Broadcasts",
        broadcastsOff = "Broadcasts Off",
        youWillReceiveJobs = "You will receive job requests",
        turnOnToReceiveJobs = "Turn on to receive jobs",
        broadcastingLocation = "Broadcasting your location...",
        yourLoginCode = "Your Login Code",
        noteThisCode = "Note this code for future login",
        earnings = "Earnings",
        today = "Today",
        thisWeek = "This Week",
        thisMonth = "This Month",
        jobs = "jobs",
        jobsDone = "Jobs Done",
        reviews = "Reviews",
        rating = "Rating",
        myProfile = "My Profile",
        changeLanguage = "Change Language",
        logout = "Logout",
        positionYourFace = "Position your face in the outline"
    )
    
    // Hindi
    private val hindiStrings = DashboardText(
        welcomeBack = "वापस स्वागत है,",
        receivingBroadcasts = "प्रसारण प्राप्त हो रहा है",
        broadcastsOff = "प्रसारण बंद",
        youWillReceiveJobs = "आपको काम के अनुरोध मिलेंगे",
        turnOnToReceiveJobs = "काम पाने के लिए चालू करें",
        broadcastingLocation = "आपका स्थान प्रसारित हो रहा है...",
        yourLoginCode = "आपका लॉगिन कोड",
        noteThisCode = "भविष्य के लॉगिन के लिए इस कोड को नोट करें",
        earnings = "कमाई",
        today = "आज",
        thisWeek = "इस सप्ताह",
        thisMonth = "इस महीने",
        jobs = "काम",
        jobsDone = "काम पूरे",
        reviews = "समीक्षाएं",
        rating = "रेटिंग",
        myProfile = "मेरी प्रोफ़ाइल",
        changeLanguage = "भाषा बदलें",
        logout = "लॉग आउट",
        positionYourFace = "अपना चेहरा रूपरेखा में रखें"
    )
    
    // Marathi
    private val marathiStrings = DashboardText(
        welcomeBack = "पुन्हा स्वागत,",
        receivingBroadcasts = "प्रसारण मिळत आहे",
        broadcastsOff = "प्रसारण बंद",
        youWillReceiveJobs = "तुम्हाला कामाच्या विनंत्या मिळतील",
        turnOnToReceiveJobs = "काम मिळवण्यासाठी चालू करा",
        broadcastingLocation = "तुमचे स्थान प्रसारित होत आहे...",
        yourLoginCode = "तुमचा लॉगिन कोड",
        noteThisCode = "भविष्यातील लॉगिनसाठी हा कोड लक्षात ठेवा",
        earnings = "कमाई",
        today = "आज",
        thisWeek = "या आठवड्यात",
        thisMonth = "या महिन्यात",
        jobs = "काम",
        jobsDone = "काम पूर्ण",
        reviews = "पुनरावलोकने",
        rating = "रेटिंग",
        myProfile = "माझी प्रोफाइल",
        changeLanguage = "भाषा बदला",
        logout = "लॉग आउट",
        positionYourFace = "तुमचा चेहरा आकृतीमध्ये ठेवा"
    )
    
    // Tamil
    private val tamilStrings = DashboardText(
        welcomeBack = "மீண்டும் வரவேற்கிறோம்,",
        receivingBroadcasts = "ஒளிபரப்பு பெறுகிறது",
        broadcastsOff = "ஒளிபரப்பு நிறுத்தப்பட்டது",
        youWillReceiveJobs = "வேலை கோரிக்கைகள் வரும்",
        turnOnToReceiveJobs = "வேலை பெற இயக்கவும்",
        broadcastingLocation = "உங்கள் இருப்பிடம் ஒளிபரப்பாகிறது...",
        yourLoginCode = "உங்கள் உள்நுழைவு குறியீடு",
        noteThisCode = "எதிர்கால உள்நுழைவுக்கு இந்த குறியீட்டை குறிக்கவும்",
        earnings = "வருவாய்",
        today = "இன்று",
        thisWeek = "இந்த வாரம்",
        thisMonth = "இந்த மாதம்",
        jobs = "வேலைகள்",
        jobsDone = "வேலைகள் முடிந்தது",
        reviews = "மதிப்புரைகள்",
        rating = "மதிப்பீடு",
        myProfile = "என் சுயவிவரம்",
        changeLanguage = "மொழியை மாற்றவும்",
        logout = "வெளியேறு",
        positionYourFace = "உங்கள் முகத்தை வடிவத்தில் வைக்கவும்"
    )
    
    // Telugu
    private val teluguStrings = DashboardText(
        welcomeBack = "తిరిగి స్వాగతం,",
        receivingBroadcasts = "ప్రసారాలు అందుతున్నాయి",
        broadcastsOff = "ప్రసారాలు ఆఫ్",
        youWillReceiveJobs = "మీకు పని అభ్యర్థనలు వస్తాయి",
        turnOnToReceiveJobs = "పని పొందడానికి ఆన్ చేయండి",
        broadcastingLocation = "మీ స్థానం ప్రసారమవుతోంది...",
        yourLoginCode = "మీ లాగిన్ కోడ్",
        noteThisCode = "భవిష్యత్ లాగిన్ కోసం ఈ కోడ్ గుర్తుంచుకోండి",
        earnings = "ఆదాయం",
        today = "ఈ రోజు",
        thisWeek = "ఈ వారం",
        thisMonth = "ఈ నెల",
        jobs = "పనులు",
        jobsDone = "పనులు పూర్తయ్యాయి",
        reviews = "సమీక్షలు",
        rating = "రేటింగ్",
        myProfile = "నా ప్రొఫైల్",
        changeLanguage = "భాషను మార్చండి",
        logout = "లాగ్ అవుట్",
        positionYourFace = "మీ ముఖాన్ని ఆకారంలో ఉంచండి"
    )
    
    // Kannada
    private val kannadaStrings = DashboardText(
        welcomeBack = "ಮರಳಿ ಸ್ವಾಗತ,",
        receivingBroadcasts = "ಪ್ರಸಾರಗಳನ್ನು ಸ್ವೀಕರಿಸುತ್ತಿದೆ",
        broadcastsOff = "ಪ್ರಸಾರಗಳು ಆಫ್",
        youWillReceiveJobs = "ನೀವು ಕೆಲಸದ ವಿನಂತಿಗಳನ್ನು ಪಡೆಯುತ್ತೀರಿ",
        turnOnToReceiveJobs = "ಕೆಲಸ ಪಡೆಯಲು ಆನ್ ಮಾಡಿ",
        broadcastingLocation = "ನಿಮ್ಮ ಸ್ಥಳವನ್ನು ಪ್ರಸಾರ ಮಾಡಲಾಗುತ್ತಿದೆ...",
        yourLoginCode = "ನಿಮ್ಮ ಲಾಗಿನ್ ಕೋಡ್",
        noteThisCode = "ಭವಿಷ್ಯದ ಲಾಗಿನ್‌ಗಾಗಿ ಈ ಕೋಡ್ ಅನ್ನು ಗಮನಿಸಿ",
        earnings = "ಗಳಿಕೆ",
        today = "ಇಂದು",
        thisWeek = "ಈ ವಾರ",
        thisMonth = "ಈ ತಿಂಗಳು",
        jobs = "ಕೆಲಸಗಳು",
        jobsDone = "ಕೆಲಸಗಳು ಮುಗಿದವು",
        reviews = "ವಿಮರ್ಶೆಗಳು",
        rating = "ರೇಟಿಂಗ್",
        myProfile = "ನನ್ನ ಪ್ರೊಫೈಲ್",
        changeLanguage = "ಭಾಷೆ ಬದಲಾಯಿಸಿ",
        logout = "ಲಾಗ್ ಔಟ್",
        positionYourFace = "ನಿಮ್ಮ ಮುಖವನ್ನು ಬಾಹ್ಯರೇಖೆಯಲ್ಲಿ ಇರಿಸಿ"
    )
    
    // Malayalam
    private val malayalamStrings = DashboardText(
        welcomeBack = "തിരികെ സ്വാഗതം,",
        receivingBroadcasts = "പ്രക്ഷേപണം ലഭിക്കുന്നു",
        broadcastsOff = "പ്രക്ഷേപണം ഓഫ്",
        youWillReceiveJobs = "നിങ്ങൾക്ക് ജോലി അഭ്യർത്ഥനകൾ ലഭിക്കും",
        turnOnToReceiveJobs = "ജോലി ലഭിക്കാൻ ഓൺ ചെയ്യുക",
        broadcastingLocation = "നിങ്ങളുടെ ലൊക്കേഷൻ പ്രക്ഷേപണം ചെയ്യുന്നു...",
        yourLoginCode = "നിങ്ങളുടെ ലോഗിൻ കോഡ്",
        noteThisCode = "ഭാവിയിലെ ലോഗിനായി ഈ കോഡ് കുറിക്കുക",
        earnings = "വരുമാനം",
        today = "ഇന്ന്",
        thisWeek = "ഈ ആഴ്ച",
        thisMonth = "ഈ മാസം",
        jobs = "ജോലികൾ",
        jobsDone = "ജോലികൾ പൂർത്തിയായി",
        reviews = "അവലോകനങ്ങൾ",
        rating = "റേറ്റിംഗ്",
        myProfile = "എന്റെ പ്രൊഫൈൽ",
        changeLanguage = "ഭാഷ മാറ്റുക",
        logout = "ലോഗ് ഔട്ട്",
        positionYourFace = "നിങ്ങളുടെ മുഖം രൂപരേഖയിൽ വയ്ക്കുക"
    )
    
    // Bengali
    private val bengaliStrings = DashboardText(
        welcomeBack = "ফিরে আসার জন্য স্বাগতম,",
        receivingBroadcasts = "সম্প্রচার প্রাপ্তি হচ্ছে",
        broadcastsOff = "সম্প্রচার বন্ধ",
        youWillReceiveJobs = "আপনি কাজের অনুরোধ পাবেন",
        turnOnToReceiveJobs = "কাজ পেতে চালু করুন",
        broadcastingLocation = "আপনার অবস্থান সম্প্রচার হচ্ছে...",
        yourLoginCode = "আপনার লগইন কোড",
        noteThisCode = "ভবিষ্যতের লগইনের জন্য এই কোডটি নোট করুন",
        earnings = "আয়",
        today = "আজ",
        thisWeek = "এই সপ্তাহ",
        thisMonth = "এই মাস",
        jobs = "কাজ",
        jobsDone = "কাজ সম্পন্ন",
        reviews = "পর্যালোচনা",
        rating = "রেটিং",
        myProfile = "আমার প্রোফাইল",
        changeLanguage = "ভাষা পরিবর্তন করুন",
        logout = "লগ আউট",
        positionYourFace = "আপনার মুখ রূপরেখায় রাখুন"
    )
    
    // Gujarati
    private val gujaratiStrings = DashboardText(
        welcomeBack = "પાછા સ્વાગત છે,",
        receivingBroadcasts = "પ્રસારણ મળી રહ્યું છે",
        broadcastsOff = "પ્રસારણ બંધ",
        youWillReceiveJobs = "તમને કામની વિનંતીઓ મળશે",
        turnOnToReceiveJobs = "કામ મેળવવા માટે ચાલુ કરો",
        broadcastingLocation = "તમારું સ્થાન પ્રસારિત થઈ રહ્યું છે...",
        yourLoginCode = "તમારો લોગિન કોડ",
        noteThisCode = "ભવિષ્યના લોગિન માટે આ કોડ નોંધો",
        earnings = "કમાણી",
        today = "આજે",
        thisWeek = "આ અઠવાડિયે",
        thisMonth = "આ મહિને",
        jobs = "કામ",
        jobsDone = "કામ પૂર્ણ",
        reviews = "સમીક્ષાઓ",
        rating = "રેટિંગ",
        myProfile = "મારી પ્રોફાઇલ",
        changeLanguage = "ભાષા બદલો",
        logout = "લોગ આઉટ",
        positionYourFace = "તમારો ચહેરો રૂપરેખામાં મૂકો"
    )
    
    // Punjabi
    private val punjabiStrings = DashboardText(
        welcomeBack = "ਵਾਪਸ ਸੁਆਗਤ ਹੈ,",
        receivingBroadcasts = "ਪ੍ਰਸਾਰਣ ਮਿਲ ਰਿਹਾ ਹੈ",
        broadcastsOff = "ਪ੍ਰਸਾਰਣ ਬੰਦ",
        youWillReceiveJobs = "ਤੁਹਾਨੂੰ ਕੰਮ ਦੀਆਂ ਬੇਨਤੀਆਂ ਮਿਲਣਗੀਆਂ",
        turnOnToReceiveJobs = "ਕੰਮ ਪ੍ਰਾਪਤ ਕਰਨ ਲਈ ਚਾਲੂ ਕਰੋ",
        broadcastingLocation = "ਤੁਹਾਡਾ ਸਥਾਨ ਪ੍ਰਸਾਰਿਤ ਹੋ ਰਿਹਾ ਹੈ...",
        yourLoginCode = "ਤੁਹਾਡਾ ਲੌਗਇਨ ਕੋਡ",
        noteThisCode = "ਭਵਿੱਖ ਦੇ ਲੌਗਇਨ ਲਈ ਇਹ ਕੋਡ ਨੋਟ ਕਰੋ",
        earnings = "ਕਮਾਈ",
        today = "ਅੱਜ",
        thisWeek = "ਇਸ ਹਫ਼ਤੇ",
        thisMonth = "ਇਸ ਮਹੀਨੇ",
        jobs = "ਕੰਮ",
        jobsDone = "ਕੰਮ ਪੂਰੇ",
        reviews = "ਸਮੀਖਿਆਵਾਂ",
        rating = "ਰੇਟਿੰਗ",
        myProfile = "ਮੇਰੀ ਪ੍ਰੋਫਾਈਲ",
        changeLanguage = "ਭਾਸ਼ਾ ਬਦਲੋ",
        logout = "ਲੌਗ ਆਊਟ",
        positionYourFace = "ਆਪਣਾ ਚਿਹਰਾ ਰੂਪਰੇਖਾ ਵਿੱਚ ਰੱਖੋ"
    )
    
    // Odia
    private val odiaStrings = DashboardText(
        welcomeBack = "ଫେରି ସ୍ୱାଗତ,",
        receivingBroadcasts = "ପ୍ରସାରଣ ପ୍ରାପ୍ତ ହେଉଛି",
        broadcastsOff = "ପ୍ରସାରଣ ବନ୍ଦ",
        youWillReceiveJobs = "ଆପଣଙ୍କୁ କାର୍ଯ୍ୟ ଅନୁରୋଧ ମିଳିବ",
        turnOnToReceiveJobs = "କାର୍ଯ୍ୟ ପାଇବା ପାଇଁ ଚାଲୁ କରନ୍ତୁ",
        broadcastingLocation = "ଆପଣଙ୍କ ଅବସ୍ଥାନ ପ୍ରସାରଣ ହେଉଛି...",
        yourLoginCode = "ଆପଣଙ୍କ ଲଗଇନ୍ କୋଡ୍",
        noteThisCode = "ଭବିଷ୍ୟତ ଲଗଇନ୍ ପାଇଁ ଏହି କୋଡ୍ ନୋଟ୍ କରନ୍ତୁ",
        earnings = "ରୋଜଗାର",
        today = "ଆଜି",
        thisWeek = "ଏହି ସପ୍ତାହ",
        thisMonth = "ଏହି ମାସ",
        jobs = "କାର୍ଯ୍ୟ",
        jobsDone = "କାର୍ଯ୍ୟ ସମ୍ପୂର୍ଣ୍ଣ",
        reviews = "ସମୀକ୍ଷା",
        rating = "ରେଟିଂ",
        myProfile = "ମୋ ପ୍ରୋଫାଇଲ୍",
        changeLanguage = "ଭାଷା ବଦଳାନ୍ତୁ",
        logout = "ଲଗ୍ ଆଉଟ୍",
        positionYourFace = "ଆପଣଙ୍କ ମୁହଁକୁ ରୂପରେଖାରେ ରଖନ୍ତୁ"
    )
    
    // Assamese
    private val assameseStrings = DashboardText(
        welcomeBack = "পুনৰ স্বাগতম,",
        receivingBroadcasts = "সম্প্ৰচাৰ লাভ কৰি আছে",
        broadcastsOff = "সম্প্ৰচাৰ বন্ধ",
        youWillReceiveJobs = "আপুনি কামৰ অনুৰোধ পাব",
        turnOnToReceiveJobs = "কাম পাবলৈ অন কৰক",
        broadcastingLocation = "আপোনাৰ অৱস্থান সম্প্ৰচাৰ হৈ আছে...",
        yourLoginCode = "আপোনাৰ লগইন ক'ড",
        noteThisCode = "ভৱিষ্যতৰ লগইনৰ বাবে এই ক'ড টোকা কৰক",
        earnings = "উপাৰ্জন",
        today = "আজি",
        thisWeek = "এই সপ্তাহ",
        thisMonth = "এই মাহ",
        jobs = "কাম",
        jobsDone = "কাম সম্পূৰ্ণ",
        reviews = "পৰ্যালোচনা",
        rating = "ৰেটিং",
        myProfile = "মোৰ প্ৰ'ফাইল",
        changeLanguage = "ভাষা সলনি কৰক",
        logout = "লগ আউট",
        positionYourFace = "আপোনাৰ মুখখন ৰূপৰেখাত ৰাখক"
    )
}

/**
 * Data class holding all dashboard text strings
 */
data class DashboardText(
    val welcomeBack: String,
    val receivingBroadcasts: String,
    val broadcastsOff: String,
    val youWillReceiveJobs: String,
    val turnOnToReceiveJobs: String,
    val broadcastingLocation: String,
    val yourLoginCode: String,
    val noteThisCode: String,
    val earnings: String,
    val today: String,
    val thisWeek: String,
    val thisMonth: String,
    val jobs: String,
    val jobsDone: String,
    val reviews: String,
    val rating: String,
    val myProfile: String,
    val changeLanguage: String,
    val logout: String,
    val positionYourFace: String
)
