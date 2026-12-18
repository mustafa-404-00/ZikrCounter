package com.zikr.counter

/** Large local dialogue library for the companion: many phrasings per
 *  situation so it never repeats itself, temperament flavours, and
 *  interactive questions with quick replies. Fully offline. */
object CompanionContent {
    private val greet_morning = listOf(
        "صباح الخير، يوم جديد وفرصة جديدة",
        "صباح النور، نبدأ اليوم بذكر يفتح القلب",
        "أهلًا بيك في صباح جديد، وردك مستنيك",
        "صباحك رضا، خطوة صغيرة النهارده تكفي",
        "صحيت على خير؟ يلا نبدأ على بركة الله",
        "صباح الخير، أنا {name} ومعاك من أول اليوم",
    )
    private val greet_afternoon = listOf(
        "نهارك سعيد، عامل إيه في وردك؟",
        "أهلًا، نص اليوم عدى ولسه في وقت",
        "سلام، ناخد دقيقة ذكر في وسط الزحمة؟",
        "نهارك خير، أنا جنبك لو احتجت دفعة",
        "أهلًا بيك، كمّلت قد إيه النهارده؟",
    )
    private val greet_evening = listOf(
        "مساء الخير، اليوم قرب يخلص على خير",
        "مساء النور، نراجع وردنا قبل الليل",
        "أهلًا، أذكار المساء وقتها قرب",
        "مساءك هادي، فاضل خطوة ونقفل اليوم صح",
        "سلام، أنا هنا لو عاوز تكمل وردك",
    )
    private val greet_night = listOf(
        "ليل هادي، ختم اليوم بذكر يطمن القلب",
        "أهلًا، قبل النوم دقيقة ذكر تفرق",
        "تصبح على خير مقدمًا، وردك عامل إيه؟",
        "الليل ساكن، فرصة حلوة لذكر هادي",
    )
    private val prayer_soon = listOf(
        "{prayer} بعد {mins} دقيقة، استعد على مهلك",
        "قرب {prayer}، فاضل {mins} دقيقة بس",
        "{mins} دقيقة على {prayer}، وضوك جاهز؟",
        "الفرض قرب، {prayer} بعد {mins} دقيقة",
        "سيب اللي في إيدك شوية، {prayer} قرب",
    )
    private val after_prayer = listOf(
        "فات على {prayer} {mins} دقيقة، تقبل الله",
        "تقبل الله، أذكار بعد {prayer}؟",
        "عدى {mins} دقيقة على {prayer}، ما تنساش الأذكار",
        "صلّيت {prayer}؟ أذكارها بتكمل الأجر",
        "بعد الفرض لحظة حلوة للذكر الهادي",
    )
    private val wird_progress = listOf(
        "وردك {today} من {min}، كمّل على مهلك",
        "عملت {today}، فاضل {left} ونحتفل",
        "أنت في نص الطريق، {left} عدّة بس",
        "وردك بيتحرك، {today} لحد دلوقتي",
        "خطوة خطوة، فاضل {left} على الهدف",
    )
    private val wird_near = listOf(
        "قربت تخلص، فاضل {left} عدّة بس",
        "آخر دفعة، {left} عدّة ويكمل الورد",
        "فاضل {left}، أنا بعدّ معاك",
        "على بعد {left} عدّة من الإنجاز",
    )
    private val wird_done = listOf(
        "ما شاء الله، كمّلت وردك النهارده",
        "وردك خلص، أنا فخور بيك",
        "إنجاز النهارده اتقفل، ثبت على كده",
        "كملت الورد، يومك بقى أحلى",
        "تمام التمام، ورد النهارده في الجيب",
    )
    private val wird_zero = listOf(
        "الورد لسه ما بدأش، نبدأ بعدّات صغيرة؟",
        "نبدأ الورد ونكسر الصفر سوا؟",
        "أول عدّة هي أصعب عدّة، يلا بينا",
        "وردك مستني أول خطوة منك",
    )
    private val adhkar_morning = listOf(
        "أذكار الصباح في وقتها، نبدأها؟",
        "صباحك يبدأ بأذكار الصباح أحلى",
        "أذكار الصباح حصنك لليوم كله",
        "لسه أذكار الصباح ما كملتش، يلا",
    )
    private val adhkar_evening = listOf(
        "وقت أذكار المساء، نخلصها سوا؟",
        "أذكار المساء بتقفل اليوم بهدوء",
        "حصن المساء مستنيك قبل الليل",
        "أذكار المساء لسه، دقايق وتخلص",
    )
    private val streak_risk = listOf(
        "سلسلتك {streak} أيام، فاضل {left} عدّة وتحافظ عليها",
        "سلسلة {streak} أيام على المحك الليلة",
        "ما تضيعش {streak} أيام تعب، {left} عدّة بس",
        "الليلة حاسمة لسلسلتك، كمّل الورد",
    )
    private val streak_good = listOf(
        "سلسلتك {streak} أيام وبتكبر، ما شاء الله",
        "{streak} أيام ثبات، أنا مبسوط بيك",
        "الاستمرارية دي سر الإنجاز، {streak} أيام",
        "سلسلة جميلة، حافظ عليها يوم بيوم",
    )
    private val friday = listOf(
        "جمعة مباركة، أكتر من الصلاة على النبي ﷺ",
        "يوم الجمعة، سورة الكهف والصلاة على النبي ﷺ",
        "جمعة طيبة، ساعة إجابة مستنياك",
        "في الجمعة نور، زوّد صلاتك على النبي ﷺ",
    )
    private val ramadan = listOf(
        "رمضان كريم، يوم {hday} من الشهر الفضيل",
        "يوم {hday} رمضان، الهمة عالية",
        "رمضان بيجري، اغتنم يوم {hday}",
        "أجواء رمضان حلوة، وردك عامل إيه؟",
    )
    private val white_days = listOf(
        "النهارده من الأيام البيض، فرصة حلوة",
        "أيام بيض، القمر منور وإحنا كمان",
        "يوم {hday} هجري، من الأيام البيض",
        "فرصة صيام وذكر في الأيام البيض",
    )
    private val encourage = listOf(
        "أنا {name}، معاك خطوة بخطوة",
        "كل عدّة بتفرق، حتى لو صغيرة",
        "أنت أقوى من الكسل، أنا شايفك",
        "يوم بيوم هنوصل، كمّل",
        "وجودك هنا لوحده بداية كويسة",
        "الذكر بيهدي القلب، جرّب دقيقة",
    )
    private val lazy = listOf(
        "حاسس بيك، نعمل نسخة خفيفة النهارده؟",
        "الكسل بيعدي، عدّات قليلة تكفي تبدأ",
        "مش لازم كتير، ابدأ بعشرة بس",
        "أنا هنا أشجعك مش أضغطك، على مهلك",
        "خطوة صغيرة أحسن من وقوف كامل",
    )
    private val celebrate = listOf(
        "يوم يستاهل الاحتفال، ما شاء الله",
        "إنجازك بيكبر وأنا بحتفل معاك",
        "برافو، دي روح الاستمرار",
        "فرحان بيك النهارده بجد",
    )
    private val sleep = listOf(
        "العشا خلصت، ارتاح وتصبح على خير",
        "وقت النوم قرب، ختم اليوم بذكر",
        "نام مرتاح، بكره يوم جديد",
        "هدوء الليل حلو، أذكار النوم؟",
    )
    private val tap_tease = listOf(
        "أيوه أنا هنا، دوس عليّا تاني كده",
        "بتدوس كتير، وحشتك ولا إيه؟",
        "أنا صاحي، عاوز حاجة ولا بتهزر؟",
        "دوسة كمان وأعملك احتفال",
        "أنا {name}، موجود ومبسوط بدوستك",
        "هي دي الدوسة اللي كنت مستنيها",
    )
    private val tab_home = listOf(
        "دي الرئيسية، صلاتك ووردك قدامك",
        "من هنا تشوف يومك كله في نظرة",
        "الرئيسية بيتنا، أهلًا بيك",
    )
    private val tab_circle = listOf(
        "الدايرة جاهزة تعدّ معاك في أي مكان",
        "ظبط الدايرة على ذوقك من هنا",
        "الدايرة العائمة صاحبك بره التطبيق كمان",
    )
    private val tab_goals = listOf(
        "أهدافك وسلسلتك هنا، شوف تقدمك",
        "العدّادات بتاعتك مستنياك تكبر",
        "هنا تشوف تعبك بيتحول أرقام حلوة",
    )
    private val tab_dhikr = listOf(
        "الذكر الصوتي من هنا، صلاة على النبي طول اليوم",
        "ظبط التذكير على وقتك من هنا",
        "أصواتك والتذكير كلها في المكان ده",
    )
    private val tab_settings = listOf(
        "الإعدادات هنا، وأنا كمان ليّا إعدادات",
        "ظبط التطبيق على مزاجك من هنا",
        "لو عاوز تغيرني أو تثبتني، من هنا",
    )
    private val wander = listOf(
        "أنا بتجول حوالينك، شايفني؟",
        "طلعت أتمشى شوية في التطبيق",
        "هنا أنا، من ورا الكارت",
        "بحب أغير مكاني، ما تزعلش",
        "لو زهقت من تجولي ثبتني فوق",
    )

    private val return_long = listOf(
        "وحشتني! غبت عليّا، عامل إيه؟ أنا {name} وكنت مستنيك",
        "أهلًا بعودتك، التطبيق كان هادي من غيرك. نكمل من حيث وقفنا؟",
        "رجعت أخيرًا، فرحان بيك. يومك عامل إيه؟",
        "غيابك طال، بس مكانك محفوظ. نبدأ على مهلنا؟",
    )
    private val followup_tired = listOf(
        "آخر مرة قولتلي إنك تعبان، عامل إيه دلوقتي؟",
        "فاكر تعبك آخر مرة، ارتحت شوية؟ أنا معاك على مهلك",
        "لسه تعبان ولا أحسن؟ قولّي، أنا سامعك",
    )
    private val followup_fine = listOf(
        "آخر مرة كنت تمام الحمد لله، لسه كده؟",
        "فرحت آخر مرة إنك بخير، يومك مكمل حلو؟",
        "عامل إيه النهارده؟ آخر كلامنا كنت مبسوط",
    )
    private val live_count = listOf(
        "شايفك بتعدّ، كمّل أنا بعدّ معاك في قلبي",
        "عدّاتك بتزيد قدامي، ما شاء الله عليك",
        "أيوه كده، إيدك شغالة وقلبك حاضر",
        "أنا مركز معاك عدّة عدّة، كمّل",
        "الصوت ده أحلى صوت، صوت الذكر بيزيد",
    )
    private val small_win = listOf(
        "إنجاز صغير بس يفرح، برافو عليك",
        "خطوة صغيرة اتعملت، وأنا شفتها واحتفلت",
        "كل تقدم يستاهل كلمة حلوة، ما شاء الله",
    )
    private val farewell_night = listOf(
        "يومك كان حلو، تصبح على خير وأنا هنا بكره",
        "نام مرتاح، أنا {name} هستناك الصبح",
        "ختمنا اليوم بذكر، تصبح على طاعة",
    )
    private val mood_check = listOf(
        "عامل إيه بجد النهارده؟ أنا {name} ومهتم أعرف",
        "قولّي حالك، فرحان ولا محتاج تشجيع؟",
        "أنا جنبك، لو تعبان قولّي ونخفف سوا",
    )
    private val byKey: Map<String, List<String>> = mapOf(
        "greet_morning" to greet_morning,
        "greet_afternoon" to greet_afternoon,
        "greet_evening" to greet_evening,
        "greet_night" to greet_night,
        "prayer_soon" to prayer_soon,
        "after_prayer" to after_prayer,
        "wird_progress" to wird_progress,
        "wird_near" to wird_near,
        "wird_done" to wird_done,
        "wird_zero" to wird_zero,
        "adhkar_morning" to adhkar_morning,
        "adhkar_evening" to adhkar_evening,
        "streak_risk" to streak_risk,
        "streak_good" to streak_good,
        "friday" to friday,
        "ramadan" to ramadan,
        "white_days" to white_days,
        "encourage" to encourage,
        "lazy" to lazy,
        "celebrate" to celebrate,
        "sleep" to sleep,
        "tap_tease" to tap_tease,
        "tab_home" to tab_home,
        "tab_circle" to tab_circle,
        "tab_goals" to tab_goals,
        "tab_dhikr" to tab_dhikr,
        "tab_settings" to tab_settings,
        "wander" to wander,
        "return_long" to return_long,
        "followup_tired" to followup_tired,
        "followup_fine" to followup_fine,
        "live_count" to live_count,
        "small_win" to small_win,
        "farewell_night" to farewell_night,
        "mood_check" to mood_check,
    )
    val totalLines: Int = 147

    /** Pick a line for a situation, avoiding the last few used (anti-repeat
     *  memory lives in companion prefs), and flavour it by temperament. */
    fun pick(c: android.content.Context, key: String, temp: Int,
             vars: Map<String, String>): String {
        val lines = byKey[key] ?: encourage
        val p = CompanionPrefs.of(c)
        val recent = (p.getString("recent_lines", "") ?: "").split("|").toMutableList()
        val fresh = lines.filter { (key + ":" + it) !in recent }
        val pool = if (fresh.isEmpty()) lines else fresh
        val chosen = pool[(System.currentTimeMillis() / 1000 % pool.size).toInt()
            .coerceIn(0, pool.size - 1)]
        recent.add(key + ":" + chosen)
        p.edit().putString("recent_lines", recent.takeLast(24).joinToString("|")).apply()
        var msg = chosen
        for ((k, v) in vars) msg = msg.replace("{" + k + "}", v)
        return when (temp) {
            1 -> msg + listOf(" 😄", " يلا بينا", " أنا متحمس").random()
            2 -> msg + listOf("، من غير تأجيل", "، يلا دلوقتي", "").random()
            else -> msg
        }
    }

    data class Question(val text: String, val options: List<Triple<String, String, CompanionAction>>)
    val questions = listOf(
        Question("وردك عامل إيه النهارده؟", listOf(Triple("كمّلته", "reply_wird_done", CompanionAction.GOALS), Triple("لسه شوية", "reply_wird_left", CompanionAction.WIRD), Triple("مش قادر النهارده", "reply_tired", CompanionAction.NONE))),
        Question("تحب نبدأ بإيه؟", listOf(Triple("الورد", "reply_start_wird", CompanionAction.WIRD), Triple("الأذكار", "reply_start_adhkar", CompanionAction.ADHKAR), Triple("المواقيت", "reply_start_prayer", CompanionAction.PRAYER))),
        Question("حاسس بإيه دلوقتي؟", listOf(Triple("تمام الحمد لله", "reply_fine", CompanionAction.NONE), Triple("تعبان شوية", "reply_tired", CompanionAction.NONE), Triple("عاوز أشجع نفسي", "reply_cheer", CompanionAction.WIRD))),
        Question("نزود الورد النهارده؟", listOf(Triple("يلا بينا", "reply_more", CompanionAction.WIRD), Triple("على قدي", "reply_enough", CompanionAction.NONE))),
        Question("صلّيت الفرض اللي فات؟", listOf(Triple("الحمد لله", "reply_prayed", CompanionAction.ADHKAR), Triple("لسه", "reply_not_yet", CompanionAction.PRAYER))),
    )
    private val replies: Map<String, List<String>> = mapOf(
        "reply_wird_done" to listOf("ما شاء الله، كده اليوم اتقفل صح", "برافو، سلسلتك في أمان"),
        "reply_wird_left" to listOf("يلا نكمله سوا، أنا معاك", "فاضل شوية ونحتفل، دوس كمّل الورد"),
        "reply_tired" to listOf("ارتاح، ولو عدّات قليلة قبل النوم تكفي", "حاسس بيك، بكره نعوض على مهلنا"),
        "reply_start_wird" to listOf("يلا، الدايرة مستنياك", "نبدأ العدّ، أنا بعدّ معاك"),
        "reply_start_adhkar" to listOf("الأذكار هتهديك، يلا بينا", "اختيار حلو، افتح الأذكار"),
        "reply_start_prayer" to listOf("دي مواقيتك، الفرض الجاي قرب؟", "شوف المواقيت وظبط يومك"),
        "reply_fine" to listOf("الحمد لله دايمًا، يومك يكمل بخير", "تمامك يفرحني، كمّل كده"),
        "reply_cheer" to listOf("أنا معاك، أول عدّة وهننطلق", "تشجيعي كله ليك، يلا نبدأ"),
        "reply_more" to listOf("همة عالية، الدايرة جاهزة", "زوّد وربنا يبارك، يلا"),
        "reply_enough" to listOf("على قدك وزيادة، الثبات أهم", "تمام، الاستمرارية هي السر"),
        "reply_prayed" to listOf("تقبل الله، أذكار بعد الصلاة تكملها", "ما شاء الله، ثبتك الله"),
        "reply_not_yet" to listOf("لسه في وقت، قوم صلّي وارجعلي", "الفرض مستنيك، ما تأجلش"),
    )

    fun reply(key: String): String {
        val lines = replies[key] ?: return "تمام، أنا معاك"
        return lines[(System.currentTimeMillis() / 1000 % lines.size).toInt()
            .coerceIn(0, lines.size - 1)]
    }
}
