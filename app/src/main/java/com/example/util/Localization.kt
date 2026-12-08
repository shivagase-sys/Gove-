package com.example.util

enum class AppLanguage(val code: String, val label: String, val nativeLabel: String) {
    HINGLISH("hinglish", "Hinglish", "Hinglish"),
    HINDI("hi", "Hindi", "हिन्दी"),
    ENGLISH("en", "English", "English"),
    TAMIL("ta", "Tamil", "தமிழ்"),
    MARATHI("mr", "Marathi", "मराठी"),
    SPANISH("es", "Spanish", "Español");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: HINGLISH
    }
}

data class LocalizedCopy(
    val tagline: String,
    val oneTapMatchTitle: String,
    val oneTapMatchSubtitle: String,
    val startMatchCta: String,
    val practiceAiCta: String,
    val navLounge: String,
    val navWallet: String,
    val navSafety: String,
    val navProfile: String,
    val giftsButton: String,
    val beautyFilters: String,
    val safetyFirstTitle: String,
    val ageBadge: String,
    val earnCoinsTitle: String,
    val buyCoinsTitle: String,
    val translateAction: String,
    val reportAndBlock: String
)

fun localizedStrings(lang: AppLanguage): LocalizedCopy = when (lang) {
    AppLanguage.HINDI -> LocalizedCopy(
        tagline = "नए लोगों से मिलें, लाइव वीडियो चैट करें",
        oneTapMatchTitle = "वन-टैप रैंडम मैच",
        oneTapMatchSubtitle = "एक टैप में नए दोस्तों से HD वीडियो या वॉइस कॉल पर जुड़ें",
        startMatchCta = "रैंडम मैच शुरू करें",
        practiceAiCta = "AI होस्ट के साथ चैट करें",
        navLounge = "लाउंज",
        navWallet = "कॉइन्स",
        navSafety = "सुरक्षा",
        navProfile = "प्रोफ़ाइल",
        giftsButton = "गिफ्ट और स्टिकर",
        beautyFilters = "फ़िल्टर और इफ़ेक्ट्स",
        safetyFirstTitle = "सुरक्षा सबसे पहले (18+)",
        ageBadge = "18+ सत्यापित समुदाय",
        earnCoinsTitle = "कॉइन्स कमाएँ",
        buyCoinsTitle = "कॉइन पैक खरीदें",
        translateAction = "अनुवाद करें",
        reportAndBlock = "रिपोर्ट और ब्लॉक"
    )
    AppLanguage.HINGLISH -> LocalizedCopy(
        tagline = "Naye logon se milo, live video chat karo!",
        oneTapMatchTitle = "One-Tap Random Match",
        oneTapMatchSubtitle = "Ek tap mein naye dost banao — HD video, voice & text chat",
        startMatchCta = "Random Match Shuru Karo",
        practiceAiCta = "AI Host Lounge Try Karo",
        navLounge = "Lounge",
        navWallet = "Coins",
        navSafety = "Safety",
        navProfile = "Profile",
        giftsButton = "Gifts & Stickers",
        beautyFilters = "Filters & Effects",
        safetyFirstTitle = "Safety First (18+)",
        ageBadge = "18+ Community",
        earnCoinsTitle = "Coins Kamao",
        buyCoinsTitle = "Coin Packs",
        translateAction = "Translate",
        reportAndBlock = "Report & Block"
    )
    AppLanguage.TAMIL -> LocalizedCopy(
        tagline = "புதிய நண்பர்களை நேரலை வீடியோவில் சந்தியுங்கள்",
        oneTapMatchTitle = "ஒரே டேப் ரேண்டம் மேட்ச்",
        oneTapMatchSubtitle = "HD வீடியோ, குரல் மற்றும் உரை அரட்டை மூலம் இணையுங்கள்",
        startMatchCta = "நேரலை மேட்ச் தொடங்கு",
        practiceAiCta = "AI ஹோஸ்ட் அறை",
        navLounge = "முகப்பு",
        navWallet = "நாணயங்கள்",
        navSafety = "பாதுகாப்பு",
        navProfile = "சுயவிவரம்",
        giftsButton = "பரிசுகள் & ஸ்டிக்கர்கள்",
        beautyFilters = "வடிப்பான்கள்",
        safetyFirstTitle = "பாதுகாப்பு முதன்மை (18+)",
        ageBadge = "18+ சமூகம்",
        earnCoinsTitle = "நாணயங்கள் பெறுக",
        buyCoinsTitle = "நாணயத் தொகுப்புகள்",
        translateAction = "மொழிபெயர்",
        reportAndBlock = "புகார் & தடுப்பு"
    )
    AppLanguage.MARATHI -> LocalizedCopy(
        tagline = "नवीन मित्रांशी थेट व्हिडिओ चॅट करा",
        oneTapMatchTitle = "वन-टॅप रँडम मॅच",
        oneTapMatchSubtitle = "एका टॅपमध्ये HD व्हिडिओ आणि व्हॉइस कॉल सुरू करा",
        startMatchCta = "रँडम मॅच सुरू करा",
        practiceAiCta = "AI होस्ट लाउंज",
        navLounge = "लाउंज",
        navWallet = "कॉइन्स",
        navSafety = "सुरक्षा",
        navProfile = "प्रोफाइल",
        giftsButton = "गिफ्ट्स आणि स्टिकर्स",
        beautyFilters = "फिल्टर्स आणि इफेक्ट्स",
        safetyFirstTitle = "सुरक्षा प्रथम (18+)",
        ageBadge = "18+ समुदाय",
        earnCoinsTitle = "कॉइन्स मिळवा",
        buyCoinsTitle = "कॉइन पॅक्स",
        translateAction = "भाषांतर करा",
        reportAndBlock = "रिपोर्ट आणि ब्लॉक"
    )
    else -> LocalizedCopy(
        tagline = "Meet new people anywhere with live HD video chat",
        oneTapMatchTitle = "One-Tap Random Match",
        oneTapMatchSubtitle = "Connect face-to-face in seconds with HD video, voice & chat",
        startMatchCta = "Start Random Match",
        practiceAiCta = "Enter AI Host Lounge",
        navLounge = "Lounge",
        navWallet = "Coins",
        navSafety = "Safety",
        navProfile = "Profile",
        giftsButton = "Gifts & Stickers",
        beautyFilters = "Filters & Effects",
        safetyFirstTitle = "Safety First (18+)",
        ageBadge = "18+ Verified Community",
        earnCoinsTitle = "Earn Free Coins",
        buyCoinsTitle = "Coin Packs",
        translateAction = "Translate",
        reportAndBlock = "Report & Block"
    )
}
