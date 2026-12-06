package com.ihab.money.domain

/** Static catalog: categories, ready-made items, shops, tips, presets. Same ids as the web version / Google Sheet. */
data class Cat(val id: String, val e: String, val n: String, val type: String)

object Catalog {
    val OUT = listOf(
        Cat("food", "🍔", "أكل وشرب", "out"), Cat("grocery", "🛒", "بقالة", "out"), Cat("transport", "🚕", "مواصلات", "out"),
        Cat("rent", "🏠", "سكن", "out"), Cat("bills", "📱", "فواتير ونت", "out"), Cat("clothes", "👕", "لبس", "out"),
        Cat("fun", "🎮", "ترفيه", "out"), Cat("health", "💊", "علاج", "out"), Cat("family", "🇪🇬", "البيت في مصر", "out"),
        Cat("building", "🏗️", "العمارة", "out"), Cat("wedding", "💍", "الخطوبة", "out"), Cat("gifts", "🎁", "هدايا", "out"),
        Cat("savings", "🏦", "ادخار", "out"), Cat("other", "📦", "حاجات تانية", "out"),
    )
    val IN = listOf(
        Cat("salary", "💼", "مرتب", "in"), Cat("commission", "🏆", "عمولة وتارجت", "in"),
        Cat("side", "💡", "شغل جانبي", "in"), Cat("otherin", "💵", "دخل تاني", "in"),
    )
    val ALL = (OUT + IN).associateBy { it.id }
    fun cat(id: String?): Cat = ALL[id] ?: Cat(id ?: "other", "❔", id ?: "", "out")
    fun cats(type: String) = if (type == "in") IN else OUT

    /** Day-to-day categories (used for the daily allowance / streaks). */
    val VAR_CATS = listOf("food", "grocery", "transport", "clothes", "fun", "health", "gifts", "other")
    val SAVE_CATS = listOf("savings", "building", "wedding")

    val COLORS = listOf(0xFF22D3EE, 0xFFF472B6, 0xFFFBBF24, 0xFFA78BFA, 0xFFFB923C, 0xFF34D399, 0xFFF87171, 0xFF60A5FA, 0xFFFACC15, 0xFFC084FC, 0xFF2DD4BF, 0xFFE879F9, 0xFF94A3B8)

    val ITEM_EMOJIS = listOf("🍔","🍕","🌯","🍗","🍟","🥙","🍳","🥐","☕","🧃","🥤","🍩","🍽️","🛒","🥛","🍞","⛽","🚕","🚌","📱","💡","🧺","🧴","💊","🎮","🎬","👕","👟","💈","🎁","🏦","💵")
    val SUB_EMOJIS = listOf("👩","🏠","👨‍👩‍👦","🧾","👶","🎓","🚗","💊","🛒","🎁","💍","🕌","📱","✈️","🧑‍🍳","📦")
    val FUND_EMOJIS = listOf("✈️","🪪","💍","🌙","📱","🛟","🎁","🏗️","🚗","💻","🎓","🕋","🏠","👔","🩺","🎮")

    data class LibItem(val name: String, val e: String, val price: Double, val cat: String, val type: String = "out", val sub: String = "") {
        val cur get() = if (cat == "family") "EGP" else "SAR"
    }

    private fun g(vararg a: Any): List<LibItem> = a.toList().chunked(4).map { LibItem(it[0] as String, it[1] as String, (it[2] as Number).toDouble(), it[3] as String) }

    val EG_LIB: Map<String, List<LibItem>> = mapOf(
        "wife" to listOf("مصروف الزوجة الشهري" to "👛" to 2000, "لبس الزوجة" to "👗" to 800, "جزمة / شنطة" to "👠" to 600, "كوافير" to "💇‍♀️" to 300, "مكياج وعناية" to "💄" to 400, "عطور" to "🌸" to 400, "دكتورة" to "🩺" to 400, "علاج الزوجة" to "💊" to 200, "رصيد وباقة" to "📱" to 150, "مواصلات الزوجة" to "🚕" to 200, "خروجة مع الزوجة" to "🎡" to 300, "هدية للزوجة" to "🎁" to 500, "دهب" to "💍" to 5000, "جيم / كورس" to "📚" to 400, "مصروف الحمل والولادة" to "🤰" to 2000, "عيد ميلاد" to "🎂" to 500).map { LibItem(it.first.first, it.first.second, it.second.toDouble(), "family", "out", "wife") },
        "house" to listOf("بقالة الشهر" to "🛒" to 3000, "خضار وفاكهة" to "🥕" to 800, "لحمة البيت" to "🥩" to 1200, "فراخ" to "🍗" to 600, "سمك" to "🐟" to 400, "عيش" to "🍞" to 150, "لبن وجبنة" to "🧀" to 400, "رز ومكرونة وزيت" to "🍚" to 500, "أنبوبة غاز" to "🔥" to 200, "منظفات البيت" to "🧴" to 300, "أدوات منزلية" to "🍳" to 400, "صيانة / سباك / كهربائي" to "🔧" to 300, "أجهزة كهربائية" to "📺" to 3000, "عفش" to "🛋️" to 5000, "مفروشات" to "🛏️" to 800, "ستائر وسجاد" to "🪟" to 700, "أكل من برة" to "🍕" to 300, "مياه معدنية" to "💧" to 150, "زرع وتنظيف" to "🧹" to 150).map { LibItem(it.first.first, it.first.second, it.second.toDouble(), "family", "out", "house") },
        "parents" to listOf("مصروف أبويا" to "👴" to 1000, "مصروف أمي" to "👵" to 1000, "علاج ودوا" to "💊" to 500, "دكتور / تحاليل" to "🩺" to 400, "هدية للأهل" to "🎁" to 500, "عيدية الأهل" to "💵" to 500, "لحمة العيد" to "🐑" to 2000, "مساعدة إخواتي" to "🤝" to 500, "رحلة عمرة / حج (ادخار)" to "🕋" to 2000, "تصليح في بيت العيلة" to "🔧" to 500).map { LibItem(it.first.first, it.first.second, it.second.toDouble(), "family", "out", "parents") },
        "egbills" to listOf("كهربا مصر" to "💡" to 400, "مية مصر" to "🚰" to 100, "غاز طبيعي" to "🔥" to 80, "نت أرضي" to "🌐" to 300, "كارت شحن" to "📲" to 100, "اشتراك دش / تلفزيون" to "📺" to 100, "تليفون أرضي" to "☎️" to 50, "زبالة ونظافة" to "🗑️" to 30).map { LibItem(it.first.first, it.first.second, it.second.toDouble(), "family", "out", "egbills") },
    )

    val LIB: List<Pair<String, List<LibItem>>> = listOf(
        "🍽️ مطاعم ووجبات" to g("شاورما","🌯",10,"food","صحن شاورما","🌯",22,"food","برجر","🍔",25,"food","وجبة برجر كاملة","🍟",35,"food","بروست","🍗",25,"food","وجبة بروست عائلي","🍗",60,"food","كبسة دجاج","🍛",30,"food","رز بخاري","🍛",30,"food","مندي","🍖",35,"food","مضغوط","🍛",30,"food","مشويات","🍢",45,"food","بيتزا","🍕",40,"food","معكرونة","🍝",30,"food","ساندويتش","🥪",12,"food","زنجر","🌶️",18,"food","فلافل","🧆",6,"food","فول وتميس","🫘",10,"food","مطبق","🥟",10,"food","فطاير","🥐",8,"food","فطار مطعم","🍳",15,"food","وجبة غدا","🍽️",30,"food","وجبة عشا","🍽️",30,"food","أكل مصري (كشري/فول)","🍲",20,"food","سوشي","🍣",45,"food","سلطة","🥗",18,"food","بطاطس","🍟",8,"food","حلويات","🍩",15,"food","آيس كريم","🍦",10,"food","كيك","🍰",18,"food","طلب توصيل","🛵",45,"food","رسوم توصيل","🛵",10,"food"),
        "☕ مشروبات" to g("قهوة","☕",12,"food","قهوة مختصة","☕",18,"food","آيس لاتيه","🧋",18,"food","كابتشينو","☕",15,"food","قهوة عربية","🫖",10,"food","شاي","🍵",2,"food","شاي كرك","🍵",4,"food","عصير فريش","🧃",12,"food","عصير علبة","🧃",3,"food","سموذي","🥤",16,"food","ميلك شيك","🥤",15,"food","مشروب طاقة","⚡",9,"food","بيبسي","🥤",3,"food","مية","💧",2,"food"),
        "🛒 بقالة ومطبخ" to g("مقاضي الأسبوع","🛒",100,"grocery","مقاضي الشهر","🛒",350,"grocery","خبز","🍞",2,"grocery","حليب","🥛",7,"grocery","لبن رايب","🥛",5,"grocery","بيض","🥚",15,"grocery","جبنة","🧀",12,"grocery","زبادي","🥣",5,"grocery","تونة","🐟",7,"grocery","فول معلب","🥫",4,"grocery","رز","🍚",25,"grocery","مكرونة","🍝",5,"grocery","زيت","🫗",20,"grocery","سكر","🧂",10,"grocery","شاي وقهوة للبيت","🫖",25,"grocery","دجاج","🍗",25,"grocery","لحمة","🥩",45,"grocery","خضار","🥕",15,"grocery","فاكهة","🍎",15,"grocery","تمر","🌴",20,"grocery","سناكس وشيبس","🍿",6,"grocery","شوكولاتة","🍫",5,"grocery","كرتونة مية","📦",12,"grocery","وجبات مجمدة","🧊",20,"grocery"),
        "🧴 بيت ونظافة" to g("منظفات","🧴",25,"grocery","مسحوق غسيل","🧺",25,"grocery","مناديل","🧻",15,"grocery","معجون وفرشة","🪥",15,"grocery","شامبو وصابون","🧼",20,"grocery","أكياس زبالة","🗑️",8,"grocery","أدوات مطبخ","🍳",40,"other"),
        "🚕 مواصلات وعربية" to g("أوبر / كريم","🚕",20,"transport","بولت","🚕",15,"transport","تاكسي","🚖",20,"transport","أتوبيس","🚌",5,"transport","بنزين","⛽",50,"transport","غسيل عربية","🚿",25,"transport","زيت العربية","🛢️",150,"transport","صيانة العربية","🔧",200,"transport","موقف","🅿️",5,"transport"),
        "📱 فواتير واشتراكات" to g("نت البيت","🌐",230,"bills","باقة الجوال","📱",100,"bills","شحن رصيد","📲",30,"bills","كهربا","💡",100,"bills","مية البيت","🚰",30,"bills","يوتيوب بريميوم","▶️",27,"bills","جيميناي برو","✨",80,"bills","Claude برو","🤖",86,"bills","نتفليكس","🎬",45,"bills","شاهد","📺",30,"bills","سبوتيفاي","🎵",22,"bills","آي كلاود / جوجل ون","☁️",11,"bills","بلايستيشن بلس","🎮",40,"bills","جيم","🏋️",150,"bills"),
        "🏠 سكن" to g("الإيجار","🏠",1000,"rent","صيانة البيت","🔧",50,"rent","عفش وأجهزة","🛋️",300,"rent"),
        "👕 لبس وعناية" to g("حلاقة","💈",30,"clothes","مغسلة هدوم","🧺",20,"clothes","كوي هدوم","👔",10,"clothes","عطر","🧴",100,"clothes","ثوب / جلابية","🥻",120,"clothes","تيشيرت","👕",50,"clothes","بنطلون","👖",90,"clothes","جزمة","👟",150,"clothes","شبشب","🩴",30,"clothes","ساعة / إكسسوار","⌚",80,"clothes"),
        "🎮 ترفيه وخروج" to g("شحن ألعاب","🎮",40,"fun","لعبة جديدة","🕹️",250,"fun","قعدة مع الشباب","☕",25,"fun","شيشة / كافيه","💨",30,"fun","سينما","🎬",50,"fun","خروجة","🎉",60,"fun","مول وتسوق","🛍️",100,"fun","رحلة","🏕️",200,"fun","معدات تصوير / ستريم","🎙️",150,"fun"),
        "💊 صحة" to g("صيدلية","💊",30,"health","دكتور","🩺",150,"health","تحاليل","🧪",100,"health","دكتور أسنان","🦷",200,"health","فيتامينات","💪",50,"health"),
        "📚 تعلم وشغل" to g("كورس","📚",100,"other","كتاب","📖",40,"other","أدوات شغل","🧰",50,"other","طباعة وأوراق","🖨️",10,"other"),
        "📄 إقامة ورسوم" to g("تجديد إقامة","🪪",600,"other","رسوم حكومية","🏛️",100,"other","تذكرة طيران","✈️",900,"other","شنطة سفر","🧳",150,"other","شحن لمصر","📦",100,"family"),
        "🎁 مناسبات" to g("هدية","🎁",100,"gifts","عيدية","💵",200,"gifts","صدقة","🤲",20,"other","زكاة","🕋",100,"other","عزومة","🍽️",150,"food"),
        "🎯 أهداف وادخار" to g("ادخار الشهر","🏦",3000,"savings","العمارة","🏗️",1000,"building","الخطوبة","💍",500,"wedding","شبكة / دهب","💎",2000,"wedding","طوارئ","🛟",300,"savings"),
        "🇪🇬 البيت في مصر" to EG_LIB.values.flatten(),
        "💵 دخل" to listOf(LibItem("المرتب","💼",6000.0,"salary","in"), LibItem("عمولة","🏆",500.0,"commission","in"), LibItem("شغل جانبي","💡",200.0,"side","in"), LibItem("مكافأة","🎉",500.0,"otherin","in"), LibItem("بيع حاجة","🏷️",100.0,"otherin","in")),
    )
    val LIBF: List<LibItem> = LIB.flatMap { it.second }

    val FAMOUS = listOf("البيك","هرفي","ماكدونالدز","كنتاكي","كودو","برجر كنج","شاورمر","ماما نورة","الطازج","بيتزا هت","دومينوز","ستاربكس","دانكن","تيم هورتنز","بارنز","كوفي","هنقرستيشن","جاهز","مرسول","كيتا","بنده","العثيم","الدانوب","لولو","كارفور","التميمي","صيدلية النهدي","صيدلية الدواء","محطة بنزين")

    val TIPS = listOf(
        "🔒 أول ما المرتب ينزل، حوّل الادخار لحساب تاني قبل أي صرف — اللي مش قدامك مش هتصرفه.",
        "🧾 سجّل المصروف أول ما تدفع، مش آخر اليوم — الحاجات الصغيرة هي اللي بتسرّب.",
        "🍳 وجبة واحدة من البيت في اليوم (حتى لو جبنة وعيش) بتوفر حوالي 400–600 ريال في الشهر.",
        "⏳ قاعدة الـ 24 ساعة: أي حاجة مش ضرورية فوق 100 ريال، استنى يوم قبل ما تشتريها.",
        "📵 امسح تطبيقات التوصيل من الشاشة الرئيسية — خطوة زيادة بتقلل الطلبات.",
        "🛒 روح البقالة بليستة، وما تروحش وانت جعان.",
        "💡 الاشتراكات الصغيرة بتتجمع: راجعهم كل شهر واقفل اللي مابتستخدموش.",
        "🎯 حط لكل ريال وظيفة: الميزانية مش تقييد، دي خطة لفلوسك.",
        "🔥 مش لازم تبقى مثالي — المهم ما تكسرش السلسلة يومين ورا بعض.",
        "📊 بص على «أكتر أصناف صرفت عليها» كل أسبوع — هتلاقي التسريب هناك.",
        "🤝 لو خارج مع الشباب، حدد المبلغ قبل ما تنزل.",
        "🏦 أي فلوس زيادة آخر الشهر (عمولة، مكافأة) نصها على الأقل للادخار.",
        "☕ القهوة اليومية بـ 15 ريال = 450 في الشهر = 5400 في السنة.",
        "🧠 الادخار عادة مش مبلغ: ابدأ بأي رقم والتزم بيه، وزوده كل شهرين.",
        "🇪🇬 حدد مصروف مصر كرقم ثابت في الشهر عشان ما ياكلش من ادخارك.",
    )

    data class FundPreset(val name: String, val e: String, val amount: Double)
    val FUND_PRESETS = listOf(FundPreset("تذكرة مصر","✈️",1500.0), FundPreset("تجديد الإقامة","🪪",650.0), FundPreset("الخطوبة","💍",10000.0), FundPreset("رمضان والعيد","🌙",1500.0), FundPreset("موبايل جديد","📱",3500.0), FundPreset("طوارئ","🛟",3000.0), FundPreset("هدايا الإجازة","🎁",1000.0))

    val MONTHS = listOf("يناير","فبراير","مارس","أبريل","مايو","يونيو","يوليو","أغسطس","سبتمبر","أكتوبر","نوفمبر","ديسمبر")
    val DAYS = listOf("الأحد","الاتنين","التلات","الأربع","الخميس","الجمعة","السبت")

    data class Level(val xp: Int, val name: String, val e: String)
    val LEVELS = listOf(Level(0,"مبتدئ","🐣"), Level(100,"متعلّم","📘"), Level(300,"منتظم","📅"), Level(600,"مدبّر","🧮"), Level(1000,"شاطر","💪"), Level(1600,"محترف","🎯"), Level(2500,"خبير","🧠"), Level(4000,"معلّم","🏅"), Level(6000,"أسطورة","🔥"), Level(9000,"ملك الفلوس","👑"))

    /** Plan presets: savings per month. */
    val PLANS = listOf(Triple("easy", "🟢 مريحة", 2500.0), Triple("goal", "🎯 الهدف", 3000.0), Triple("hard", "🔥 الطموح", 4000.0))
    val VAR_W = linkedMapOf("food" to .55, "grocery" to .08, "transport" to .10, "clothes" to .08, "fun" to .08, "other" to .11)
}
