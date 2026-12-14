package com.example.data

import com.example.model.AegisLanguage
import com.example.model.BuiltinProtocol
import com.example.model.MemoryCategory
import com.example.model.MissionPriority
import com.example.model.PersonaTone
import com.example.model.ProtocolIconKey
import com.example.model.ReasoningMode
import com.example.model.VisionMode
import com.example.model.VoiceEmotion
import com.example.model.VoiceProfile

object BuiltinProtocols {
    val all: List<BuiltinProtocol> = listOf(
        BuiltinProtocol(
            id = "briefing",
            codeName = "AR-01",
            titleBn = "ডেইলি ব্রিফিং",
            titleEn = "Daily Briefing",
            subtitleBn = "দিন পরিকল্পনা, অগ্রাধিকার ও সিস্টেম সারাংশ",
            subtitleEn = "Daily plan, active priorities & system overview",
            promptBn = "আমাকে একটি সংক্ষিপ্ত কিন্তু কার্যকর ব্রিফিং দাও। আমার সক্রিয় রিমাইন্ডার, সংরক্ষিত মেমোরি, বর্তমান সময় ও ডিভাইসের স্ট্যাটাস বিবেচনা করে এখন সবচেয়ে গুরুত্বপূর্ণ ৩টি পদক্ষেপ সাজিয়ে দাও।",
            promptEn = "Deliver a crisp executive briefing. Weigh my active reminders, saved memory context, current time, and live device status, then recommend my top 3 immediate actions.",
            iconKey = ProtocolIconKey.BRIEFING,
        ),
        BuiltinProtocol(
            id = "diagnostic",
            codeName = "AR-02",
            titleBn = "ডিভাইস ডায়াগনস্টিক",
            titleEn = "System Diagnostic",
            subtitleBn = "ব্যাটারি, র‍্যাম, স্টোরেজ ও তাপমাত্রা বিশ্লেষণ",
            subtitleEn = "Analyze live battery, RAM, storage & thermals",
            promptBn = "আমার ডিভাইসের বর্তমান লাইভ টেলিমেট্রি (ব্যাটারি, তাপমাত্রা, র‍্যাম, ফ্রি স্টোরেজ, নেটওয়ার্ক ও অ্যাম্বিয়েন্ট লাইট) বিশ্লেষণ করে একটি পরিষ্কার হেলথ রিপোর্ট এবং ব্যাটারি-পারফরম্যান্স অপটিমাইজেশন পরামর্শ দাও।",
            promptEn = "Analyze my live device telemetry (battery, temperature, RAM, free storage, connectivity, and ambient light). Present a crisp health report with practical optimization recommendations.",
            iconKey = ProtocolIconKey.SHIELD,
        ),
        BuiltinProtocol(
            id = "focus",
            codeName = "AR-03",
            titleBn = "ডিপ ফোকাস প্রোটোকল",
            titleEn = "Deep Focus Protocol",
            subtitleBn = "৫০ মিনিটের মনোযোগ সেশন ও টাইমার অ্যাকশন",
            subtitleEn = "50-minute sprint plan with instant timer trigger",
            promptBn = "ডিপ ফোকাস প্রোটোকল চালু করো। আমার সবচেয়ে জরুরি কাজের জন্য ৫০ মিনিটের একটি নিখুঁত ফোকাস স্প্রিন্ট সাজিয়ে দাও এবং সাথে ৫০ মিনিটের টাইমার চালু করার অ্যাকশন ট্যাগ যুক্ত করো।",
            promptEn = "Initiate Deep Focus Protocol. Structure a focused 50-minute sprint for my top priority and attach an instant 50-minute timer action tag.",
            iconKey = ProtocolIconKey.FOCUS,
        ),
        BuiltinProtocol(
            id = "architect",
            codeName = "AR-04",
            titleBn = "কোড আর্কিটেক্ট মোড",
            titleEn = "Code Architect",
            subtitleBn = "প্রজেক্ট ডিজাইন, ডিবাগিং ও দ্রুত সমাধান",
            subtitleEn = "Architecture review, debugging & clean solutions",
            promptBn = "কোড আর্কিটেক্ট মোড সক্রিয় করো। জটিল সফটওয়্যার আর্কিটেকচার, বাগ ফিক্স, অথবা নতুন ফিচার পরিকল্পনার জন্য সংক্ষেপে জিজ্ঞাসা করো আমি এখন কী নিয়ে কাজ করছি।",
            promptEn = "Engage Code Architect mode. Briefly confirm readiness for architecture design, debugging, or optimization and ask what system we are engineering today.",
            iconKey = ProtocolIconKey.CODE,
        ),
        BuiltinProtocol(
            id = "strategist",
            codeName = "AR-05",
            titleBn = "কৌশলগত বিশ্লেষক",
            titleEn = "Strategic Analyst",
            subtitleBn = "জটিল সিদ্ধান্তে লাভ-ক্ষতি ও ঝুঁকি মূল্যায়ন",
            subtitleEn = "Structured pros, cons & risk breakdown",
            promptBn = "কৌশলগত বিশ্লেষণ মোডে প্রবেশ করো। যেকোনো কঠিন সিদ্ধান্তে ফার্স্ট-প্রিন্সিপলস চিন্তাভাবনা, ঝুঁকি ও সেরা বিকল্প বিশ্লেষণ করতে প্রস্তুত হয়ে আমাকে আমার সিদ্ধান্তটি জানাতে বলো।",
            promptEn = "Enter Strategic Analyst mode. Prepare to dissect any decision using first-principles reasoning, trade-offs, and risk mitigation, and ask for the scenario.",
            iconKey = ProtocolIconKey.BOLT,
        ),
        BuiltinProtocol(
            id = "launch",
            codeName = "AR-06",
            titleBn = "আইডিয়া অ্যাকসেলারেটর",
            titleEn = "Idea Accelerator",
            subtitleBn = "নতুন প্রজেক্টকে দ্রুত রোডম্যাপে রূপান্তর",
            subtitleEn = "Turn raw concepts into executable roadmaps",
            promptBn = "আমার যেকোনো নতুন আইডিয়াকে বাস্তবসম্মত ৭-দিনের অ্যাকশন রোডম্যাপে পরিণত করতে আইডিয়া অ্যাকসেলারেটর চালু করো এবং আমাকে মূল ধারণাটি সংক্ষেপে বলার আমন্ত্রণ জানাও।",
            promptEn = "Activate Idea Accelerator to convert a raw idea into a sharp 7-day execution roadmap, and invite me to pitch the core concept.",
            iconKey = ProtocolIconKey.ROCKET,
        ),
    )
}

object AegisCopy {
    fun t(lang: AegisLanguage, bn: String, en: String): String = if (lang == AegisLanguage.BN) bn else en

    fun tabLabel(lang: AegisLanguage, name: String): String = when (name) {
        "HOME" -> t(lang, "হোম", "Home")
        "CORE" -> t(lang, "চ্যাট", "Chat")
        "VISION" -> t(lang, "ভিশন", "Vision")
        "TOOLS" -> t(lang, "টুলস", "Tools")
        "MISSIONS" -> t(lang, "মেমোরি", "Memory")
        "VOICE" -> t(lang, "ভয়েস", "Voice")
        "PHONE_CONTROL" -> t(lang, "কন্ট্রোল", "Control")
        "PROTOCOLS" -> t(lang, "প্রোটোকল", "Protocols")
        else -> t(lang, "সেটিংস", "Settings")
    }

    fun toneLabel(lang: AegisLanguage, tone: PersonaTone): String = when (tone) {
        PersonaTone.WARM -> t(lang, "আন্তরিক ও আবেগময়", "Warm & Soulful")
        PersonaTone.TACTICAL -> t(lang, "শান্ত ও পেশাদার", "Calm & Executive")
        PersonaTone.WITTY -> t(lang, "চৌকস রসিক", "Sharp Wit")
        PersonaTone.ANALYTICAL -> t(lang, "বিশ্লেষণধর্মী", "Analytical")
        PersonaTone.CONCISE -> t(lang, "সংক্ষিপ্ত", "Concise")
    }

    fun voiceProfileLabel(lang: AegisLanguage, voice: VoiceProfile): String = when (voice) {
        VoiceProfile.AOEDE -> t(lang, "অয়োডি • মায়াময় মধুর", "Aoede • Melodic")
        VoiceProfile.SULAFAT -> t(lang, "সুলাফাত • মিষ্টি ও কোমল", "Sulafat • Sweet & Soft")
        VoiceProfile.LEDA -> t(lang, "লেদা • স্নিগ্ধ তরুণী", "Leda • Sweet Youthful")
        VoiceProfile.DESPINA -> t(lang, "দেসপিনা • মৃদু ও আন্তরিক", "Despina • Smooth & Tender")
        VoiceProfile.ZEPHYR -> t(lang, "জেফার • কোমল উজ্জ্বল", "Zephyr • Bright & Sweet")
    }

    fun voiceEmotionLabel(lang: AegisLanguage, emotion: VoiceEmotion): String = when (emotion) {
        VoiceEmotion.EMPATHETIC -> t(lang, "আবেগময় ও আন্তরিক", "Warm & Emotional")
        VoiceEmotion.SOOTHING -> t(lang, "শান্ত ও স্নিগ্ধ", "Soft & Soothing")
        VoiceEmotion.CHEERFUL -> t(lang, "হাসিখুশি ও প্রাণবন্ত", "Warm & Cheerful")
        VoiceEmotion.POETIC -> t(lang, "মায়াময় ও কাব্যিক", "Soulful & Poetic")
    }

    fun reasoningLabel(lang: AegisLanguage, mode: ReasoningMode): String = when (mode) {
        ReasoningMode.BALANCED -> t(lang, "ব্যালেন্সড", "Balanced")
        ReasoningMode.FAST -> t(lang, "আল্ট্রা ফাস্ট", "Ultra Fast")
        ReasoningMode.DEEP -> t(lang, "ডিপ রিজনিং", "Deep Think")
    }

    fun visionModeLabel(lang: AegisLanguage, mode: VisionMode): String = when (mode) {
        VisionMode.DESCRIBE -> t(lang, "বর্ণনা", "Describe")
        VisionMode.OCR -> t(lang, "টেক্সট (OCR)", "Read Text")
        VisionMode.OBJECTS -> t(lang, "বস্তু শনাক্ত", "Objects")
        VisionMode.VIDEO -> t(lang, "ভিডিও", "Video")
        VisionMode.DOCUMENT -> t(lang, "ডকুমেন্ট", "Document")
        VisionMode.SCREENSHOT -> t(lang, "স্ক্রিনশট", "Screenshot")
    }

    fun visionDefaultPrompt(lang: AegisLanguage, mode: VisionMode): String = when (mode) {
        VisionMode.DESCRIBE -> t(
            lang,
            "এই ছবিতে কী কী বস্তু, দৃশ্য বা গুরুত্বপূর্ণ বিষয় আছে তা স্পষ্ট ও সুন্দরভাবে বর্ণনা করো।",
            "Describe the objects, scene, and key visual details in this image clearly.",
        )
        VisionMode.OCR -> t(
            lang,
            "এই ছবিতে থাকা সমস্ত লেখা (বাংলা, ইংরেজি বা সংখ্যা) সঠিকভাবে বের করে পড়ো এবং পরিষ্কারভাবে সাজিয়ে দাও।",
            "Extract and transcribe all visible text (Bengali, English, numbers) accurately and cleanly.",
        )
        VisionMode.OBJECTS -> t(
            lang,
            "এই ছবিতে দৃশ্যমান প্রতিটি প্রধান বস্তু, ব্র্যান্ড, যন্ত্র বা চিহ্ন চিহ্নিত করে তাদের অবস্থান ও ভূমিকা তালিকাভুক্ত করো।",
            "Identify all distinct objects, labels, devices, or landmarks visible in this frame with positions and purpose.",
        )
        VisionMode.VIDEO -> t(
            lang,
            "ভিডিও থেকে নেওয়া এই মূল ফ্রেমগুলো ধারাবাহিকভাবে বিশ্লেষণ করে কী ঘটছে, সময়ক্রম ও মূল তথ্য ব্যাখ্যা করো।",
            "Analyze these sequential video keyframes chronologically and explain what happens and key takeaways.",
        )
        VisionMode.DOCUMENT -> t(
            lang,
            "এই ডকুমেন্টটি মনোযোগ দিয়ে পড়ে মূল বিষয়বস্তু, গুরুত্বপূর্ণ তারিখ/সংখ্যা এবং সহজ সারাংশ তুলে ধরো।",
            "Read this document carefully and provide the main points, key figures/dates, and a clear summary.",
        )
        VisionMode.SCREENSHOT -> t(
            lang,
            "এই স্ক্রিনশটটি বিশ্লেষণ করো, এতে কী দেখানো হচ্ছে ব্যাখ্যা করো এবং প্রয়োজনীয় পরবর্তী পদক্ষেপ বলো।",
            "Analyze this screenshot, explain what it shows, and recommend any helpful next steps.",
        )
    }

    fun providerLabel(lang: AegisLanguage, provider: com.example.model.AiProviderChoice): String = when (provider) {
        com.example.model.AiProviderChoice.AUTO -> t(lang, "স্মার্ট অটো", "Smart Auto")
        com.example.model.AiProviderChoice.GEMINI -> "Gemini"
        com.example.model.AiProviderChoice.OPENAI -> "OpenAI"
        com.example.model.AiProviderChoice.CLAUDE -> "Claude"
        com.example.model.AiProviderChoice.OFFLINE -> t(lang, "লোকাল অফলাইন", "Local Offline")
    }

    fun weatherConditionLabel(lang: AegisLanguage, code: Int): String = when (code) {
        0 -> t(lang, "পরিষ্কার আকাশ", "Clear sky")
        1, 2 -> t(lang, "হালকা মেঘলা", "Partly cloudy")
        3 -> t(lang, "মেঘলা", "Overcast")
        45, 48 -> t(lang, "কুয়াশাচ্ছন্ন", "Foggy")
        51, 53, 55, 56, 57 -> t(lang, "গুঁড়ি গুঁড়ি বৃষ্টি", "Drizzle")
        61, 63, 65, 66, 67, 80, 81, 82 -> t(lang, "বৃষ্টিপাত", "Rain")
        71, 73, 75, 77, 85, 86 -> t(lang, "তুষারপাত", "Snow")
        95, 96, 99 -> t(lang, "বজ্রবৃষ্টি", "Thunderstorm")
        else -> t(lang, "স্বাভাবিক আবহাওয়া", "Fair weather")
    }

    fun greetingForHour(lang: AegisLanguage, hour24: Int): String = when (hour24) {
        in 5..11 -> t(lang, "শুভ সকাল", "Good morning")
        in 12..16 -> t(lang, "শুভ দুপুর", "Good afternoon")
        in 17..20 -> t(lang, "শুভ সন্ধ্যা", "Good evening")
        else -> t(lang, "শুভ রাত্রি", "Good night")
    }

    fun memoryCategoryLabel(lang: AegisLanguage, cat: MemoryCategory): String = when (cat) {
        MemoryCategory.IDENTITY -> t(lang, "পরিচয়", "Identity")
        MemoryCategory.WORK_STYLE -> t(lang, "কাজের ধরণ", "Work Style")
        MemoryCategory.ROUTINE -> t(lang, "দৈনন্দিন রুটিন", "Routine")
        MemoryCategory.PREFERENCE -> t(lang, "পছন্দ ও চাওয়া", "Likes & Wants")
        MemoryCategory.DISLIKE -> t(lang, "অপছন্দ", "Dislikes")
        MemoryCategory.PROJECT -> t(lang, "প্রজেক্ট", "Project")
        MemoryCategory.INTEL -> t(lang, "তথ্য", "Intel")
    }

    fun timeBucketLabel(lang: AegisLanguage, bucket: String): String = when (bucket.uppercase()) {
        "EARLY_MORNING" -> t(lang, "ভোরবেলা", "Early Morning")
        "MORNING" -> t(lang, "সকাল", "Morning")
        "AFTERNOON" -> t(lang, "দুপুর-বিকেল", "Afternoon")
        "EVENING" -> t(lang, "সন্ধ্যা", "Evening")
        "NIGHT" -> t(lang, "রাত", "Night")
        "LATE_NIGHT" -> t(lang, "গভীর রাত", "Late Night")
        else -> t(lang, "দৈনিক", "Daily")
    }

    fun priorityLabel(lang: AegisLanguage, priority: MissionPriority): String = when (priority) {
        MissionPriority.CRITICAL -> t(lang, "জরুরি", "Critical")
        MissionPriority.HIGH -> t(lang, "উচ্চ", "High")
        MissionPriority.NORMAL -> t(lang, "সাধারণ", "Normal")
    }
}
