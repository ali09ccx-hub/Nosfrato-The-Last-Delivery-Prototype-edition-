package com.example.game.i18n

import com.example.game.model.DeathCutsceneKind
import com.example.game.model.DifficultyLevel
import com.example.game.model.DoorId
import com.example.game.model.EnemyType
import com.example.game.model.FloorLevel
import com.example.game.model.FurnitureKind
import com.example.game.model.GameLanguage
import com.example.game.model.GraphicsQuality
import com.example.game.model.ItemId
import com.example.game.model.PuzzleProgress
import com.example.game.world.EscapeEndingKind

enum class ToastKey {
    NO_FLASHLIGHT,
    BATTERY_EMPTY,
    FLASHLIGHT_PICKED,
    BATTERY_CHARGED,
    DART_PICKED,
    BAG_FULL,
    GUN_PICKED,
    ITEM_PICKED,
    GUN_FULL,
    NO_RESERVE_DARTS,
    GUN_RELOADED,
    OUT_OF_DARTS,
    ENEMY_TOO_FAR,
    AIM_CLOSER,
    NOSFERATU_DASHED,
    ENEMY_TRANQUILIZED,
    SHOVED_AWAY,
    NEED_MECH_HANDLE_FIRST,
    NEED_ROAD_KEY_FIRST,
    NEED_MOUNTAIN_GATE_KEY,
    MOUNTAIN_GATE_OPENED,
    GARDEN_BARRIER_CUT,
    NEED_PLIERS,
    DOOR_UNLOCKED,
    DOOR_LOCKED_NEED,
    SCIENTIST_PROVOKED,
    SAFE_LOCKED_NEED,
    RED_SAFE_OPENED,
    SAFE_OPENED,
    FOUND_ITEM_INSIDE,
    FURNITURE_EMPTY,
    HID_INSIDE,
    MECH_ALREADY_INSTALLED,
    NEED_MECH_HANDLE,
    MECH_INSTALLED,
    ROAD_ALREADY_OPEN,
    NEED_ROAD_KEY,
    ROAD_UNLOCKED,
    NEED_MINECART_HANDLE,
    MINECART_MOVED,
    NEED_BLAST_CHARGE,
    CHARGE_PLACED,
    NEED_DETONATOR,
    MINE_WALL_BREACHED,
    BAT_AMBUSH,
    NOISE_TRAP_TRIGGERED,
    BETA_DOOR_SEALED,
    DISC_PLACED,
    DISC_WRONG_ORDER,
    RECORD_PLAYER_SOLVED,
    PAINTING_MOVED,
    LAB_SAFE_OPENED,
    LANTERN_PLACED,
    GENIE_SUMMONED,
    LAMP_COLLECTED,
    GENIE_KEY_GIVEN,
    GENIE_DOOR_OPENED,
    MAZE_ENTERED,
    MAZE_RETURNED,
    KNIFE_PICKED,
    GHOST_BANISHED,
    STAIR_DROP_LANDED,
    WARDROBE_FOUND,
    NEED_CROWBAR,
    NEED_GENERATOR_POWER,
    NEED_BREAKER_WIRED,
    GENERATOR_WIRED,
    GENERATOR_FUELED,
    GENERATOR_POWERED
}

/**
 * 100% Full-Game World Localization across all 16 supported languages.
 * Guarantees ZERO Arabic text leaks when any non-Arabic language is chosen.
 */
object GameWorldLocalization {

    private fun pick(
        lang: GameLanguage,
        ar: String, en: String, fr: String, tr: String, fa: String, es: String,
        zh: String, ru: String, ko: String, ja: String, it: String, hi: String,
        ur: String, de: String, pt: String, id: String
    ): String = when (lang) {
        GameLanguage.AR -> ar
        GameLanguage.EN -> en
        GameLanguage.FR -> fr
        GameLanguage.TR -> tr
        GameLanguage.FA -> fa
        GameLanguage.ES -> es
        GameLanguage.ZH -> zh
        GameLanguage.RU -> ru
        GameLanguage.KO -> ko
        GameLanguage.JA -> ja
        GameLanguage.IT -> it
        GameLanguage.HI -> hi
        GameLanguage.UR -> ur
        GameLanguage.DE -> de
        GameLanguage.PT -> pt
        GameLanguage.ID -> id
    }

    fun difficultyName(lang: GameLanguage, level: DifficultyLevel): String = when (level) {
        DifficultyLevel.GHOST -> pick(lang, "الشبح", "Ghost", "Fantôme", "Hayalet", "شبح", "Fantasma", "幽灵", "Призрак", "유령", "ゴースト", "Fantasma", "भूत", "بھوت", "Geist", "Fantasma", "Hantu")
        DifficultyLevel.EASY -> pick(lang, "السهل", "Easy", "Facile", "Kolay", "آسان", "Fácil", "简单", "Лёгкий", "쉬움", "簡単", "Facile", "आसान", "آسان", "Leicht", "Fácil", "Mudah")
        DifficultyLevel.NORMAL -> pick(lang, "المتوسط", "Normal", "Normal", "Orta", "متوسط", "Normal", "普通", "Средний", "보통", "普通", "Normale", "सामान्य", "درمیانہ", "Normal", "Normal", "Normal")
        DifficultyLevel.HARD -> pick(lang, "الصعب", "Hard", "Difficile", "Zor", "سخت", "Difícil", "困难", "Сложный", "어려움", "難しい", "Difficile", "कठिन", "مشکل", "Schwer", "Difícil", "Sulit")
        DifficultyLevel.IMPOSSIBLE -> pick(lang, "المستحيل", "Impossible", "Impossible", "İmkansız", "غیرممکن", "Imposible", "地狱", "Невозможный", "불가능", "不可能", "Impossibile", "असंभव", "ناممکن", "Unmöglich", "Impossível", "Mustahil")
    }

    fun difficultySubtitle(lang: GameLanguage, level: DifficultyLevel): String = when (level) {
        DifficultyLevel.GHOST -> pick(
            lang,
            "استكشاف حر بدون أعداء أو خطر",
            "Free exploration — no enemies or danger",
            "Exploration libre — sans ennemis",
            "Serbest keşif — düşman yok",
            "گشت‌وگذار آزاد — بدون دشمن",
            "Exploración libre — sin enemigos",
            "自由探索 — 无敌人无危险",
            "Свободное исследование — без врагов",
            "자유 탐험 — 적 없음",
            "自由探索 — 敵なし",
            "Esplorazione libera — nessun nemico",
            "मुक्त अन्वेषण — कोई दुश्मन नहीं",
            "آزادانہ تلاش — کوئی دشمن نہیں",
            "Freie Erkundung — keine Gegner",
            "Exploração livre — sem inimigos",
            "Eksplorasi bebas — tanpa musuh"
        )
        DifficultyLevel.EASY -> pick(
            lang,
            "اللاعب أسرع من الجميع — تخدير دقيقتان",
            "Player faster than all — 2 min knockout",
            "Joueur plus rapide — KO 2 min",
            "Oyuncu herkesten hızlı — 2 dk bayıltma",
            "بازیکن سریع‌تر از همه — ۲ دقیقه بیهوشی",
            "Jugador más rápido — 2 min sedación",
            "玩家速度最快 — 麻醉2分钟",
            "Игрок быстрее всех — сон 2 мин",
            "플레이어가 가장 빠름 — 2분 기절",
            "プレイヤー最速 — 麻酔2分間",
            "Giocatore più veloce — KO 2 min",
            "खिलाड़ी सबसे तेज़ — 2 मिनट बेहोशी",
            "کھلاڑی سب سے تیز — 2 منٹ بے ہوشی",
            "Spieler am schnellsten — 2 Min. K.O.",
            "Jogador mais rápido — 2 min sedado",
            "Pemain tercepat — pingsan 2 menit"
        )
        DifficultyLevel.NORMAL -> pick(
            lang,
            "توازن رعب كلاسيكي — تخدير دقيقة ونصف",
            "Classic horror balance — 90s knockout",
            "Équilibre classique — KO 90s",
            "Klasik korku dengesi — 90 sn bayıltma",
            "تعادل کلاسیک ترس — ۹۰ ثانیه بیهوشی",
            "Equilibrio clásico — 90s sedación",
            "经典恐怖平衡 — 麻醉90秒",
            "Классический баланс — сон 90с",
            "클래식 공포 밸런스 — 90초 기절",
            "クラシックバランス — 麻酔90秒",
            "Equilibrio classico — KO 90s",
            "क्लासिक संतुलन — 90 सेकंड बेहोशी",
            "کلاسک توازن — 90 سیکنڈ بے ہوشی",
            "Klassische Balance — 90s K.O.",
            "Equilíbrio clássico — 90s sedado",
            "Seimbang klasik — pingsan 90 detik"
        )
        DifficultyLevel.HARD -> pick(
            lang,
            "أعداء أسرع قليلاً — تخدير 45 ثانية",
            "Faster enemies — 45s knockout",
            "Ennemis rapides — KO 45s",
            "Daha hızlı düşmanlar — 45 sn bayıltma",
            "دشمنان سریع‌تر — ۴۵ ثانیه بیهوشی",
            "Enemigos más rápidos — 45s sedación",
            "敌人更快 — 麻醉45秒",
            "Враги быстрее — сон 45с",
            "더 빠른 적 — 45초 기절",
            "敵が高速 — 麻酔45秒",
            "Nemici veloci — KO 45s",
            "तेज़ दुश्मन — 45 सेकंड बेहोशी",
            "تیز دشمن — 45 سیکنڈ بے ہوشی",
            "Schnellere Gegner — 45s K.O.",
            "Inimigos rápidos — 45s sedado",
            "Musuh lebih cepat — pingsan 45 detik"
        )
        DifficultyLevel.IMPOSSIBLE -> pick(
            lang,
            "أقصى سرعة ورعب — تخدير 20 ثانية فقط",
            "Maximum terror & speed — 20s knockout",
            "Terreur maximale — KO 20s",
            "Maksimum hız ve korku — 20 sn bayıltma",
            "نهایت سرعت و وحشت — فقط ۲۰ ثانیه",
            "Máximo terror y velocidad — 20s sedación",
            "极限速度与恐怖 — 仅麻醉20秒",
            "Максимум ужаса — сон 20с",
            "최고 속도와 공포 — 20초 기절",
            "最速・最恐 — 麻酔20秒のみ",
            "Massimo terrore — KO 20s",
            "अधिकतम डर और गति — केवल 20 सेकंड",
            "انتہائی خوف اور رفتار — صرف 20 سیکنڈ",
            "Maximaler Terror — nur 20s K.O.",
            "Terror máximo — apenas 20s sedado",
            "Teror maksimal — pingsan 20 detik"
        )
    }

    fun floorName(lang: GameLanguage, floor: FloorLevel): String = when (floor) {
        FloorLevel.BASEMENT -> pick(lang, "الطابق السفلي", "Basement", "Sous-sol", "Bodrum Kat", "زیرزمین", "Sótano", "地下室", "Подвал", "지하실", "地下室", "Seminterrato", "तहखाना", "تہہ خانہ", "Keller", "Porão", "Ruang Bawah Tanah")
        FloorLevel.MAIN_FLOOR -> pick(lang, "الطابق الرئيسي", "Main Floor", "Rez-de-chaussée", "Ana Kat", "طبقه اصلی", "Planta Principal", "一楼大厅", "Главный этаж", "1층 메인홀", "1階メインフロア", "Piano Principale", "मुख्य मंजिल", "مرکزی منزل", "Erdgeschoss", "Andar Principal", "Lantai Utama")
        FloorLevel.KINGS_FLOOR -> pick(lang, "طابق الملوك", "Kings' Floor", "Étage des Rois", "Krallar Katı", "طبقه شاهان", "Piso de Reyes", "王者之层", "Этаж Королей", "왕의 층", "王の階", "Piano dei Re", "राजाओं की मंजिल", "شاہی منزل", "Königsetage", "Andar dos Reis", "Lantai Raja")
        FloorLevel.THIRD_FLOOR -> pick(lang, "الطابق الثالث — صالة الأسطوانات", "Third Floor — Disc Hall", "3e Étage — Salle des Disques", "3. Kat — Plak Salonu", "طبقه سوم — تالار صفحه‌ها", "Tercer Piso — Sala de Discos", "三楼 — 唱片大厅", "3-й этаж — Зал пластинок", "3층 — 음반 홀", "3階 — レコード広間", "Terzo Piano — Sala Dischi", "तीसरी मंजिल — डिस्क कक्ष", "تیسری منزل — ریکارڈ ہال", "3. Stock — Plattensaal", "3º Andar — Salão de Discos", "Lantai 3 — Aula Piringan")
        FloorLevel.YELLOW_MAZE -> pick(lang, "متاهة المصابيح الصفراء", "Yellow Lamp Maze", "Labyrinthe Jaune", "Sarı Lamba Labirenti", "هزارتوی زرد چراغ‌ها", "Laberinto Amarillo", "黄色明灯迷宫", "Жёлтый лабиринт", "노란 램프 미로", "黄色いランプ迷路", "Labirinto Giallo", "पीली लैम्प भूलभुलैया", "پیلی لیمپ بھول بھلیاں", "Gelbes Lampenlabyrinth", "Labirinto Amarelo", "Labirin Lampu Kuning")
        FloorLevel.DARK_FOREST -> pick(lang, "الجزء الثاني — الغابة المظلمة", "Part 2 — The Dark Forest", "Partie 2 — La Forêt Sombre", "Bölüm 2 — Karanlık Orman", "بخش ۲ — جنگل تاریک", "Parte 2 — El Bosque Oscuro", "第二部 — 黑暗森林", "Часть 2 — Тёмный лес", "파트 2 — 어두운 숲", "パート2 — 暗黒の森", "Parte 2 — La Foresta Oscura", "भाग 2 — अंधेरा जंगल", "حصہ 2 — تاریک جنگل", "Teil 2 — Der Dunkle Wald", "Parte 2 — A Floresta Sombria", "Bagian 2 — Hutan Gelap")
        FloorLevel.SUB_BASEMENT -> pick(lang, "السرداب تحت السفلي", "Sub-Basement Crypt", "Sous-sol Profond", "Alt Bodrum Mahzeni", "سرداب زیرین", "Subsuelo — Cripta", "最底层 — 骨窖", "Нижний склеп", "최하층 — 지하 납골당", "地下深層 — 地下墓地", "Sottopiano — Cripta", "तहखाने के नीचे — तहखाना", "تہہ خانے کے نیچے — سرداب", "Tiefkeller — Gruft", "Subsolo — Cripta", "Bawah Tanah — Ruang Bawah")
    }

    fun graphicsName(lang: GameLanguage, q: GraphicsQuality): String = when (q) {
        GraphicsQuality.PERFORMANCE -> pick(lang, "أداء", "Performance", "Perf.", "Performans", "عملکرد", "Rend.", "性能", "Произв.", "성능", "軽量", "Prest.", "प्रदर्शन", "کارکردگی", "Leistung", "Desemp.", "Performa")
        GraphicsQuality.STANDARD -> pick(lang, "متوازن", "Balanced", "Équilibré", "Dengeli", "متعادل", "Equil.", "均衡", "Баланс", "균형", "標準", "Bilanc.", "संतुलित", "متوازن", "Ausgew.", "Equil.", "Seimbang")
        GraphicsQuality.HIGH -> pick(lang, "فائق", "Ultra", "Ultra", "Yüksek", "عالی", "Alto", "极高", "Ультра", "높음", "最高", "Alto", "उच्च", "اعلیٰ", "Hoch", "Alto", "Tinggi")
    }

    fun enemyName(lang: GameLanguage, type: EnemyType): String = when (type) {
        EnemyType.NOSFERATU -> pick(lang, "نوسفراتو", "Nosferatu", "Nosferatu", "Nosferatu", "نوسفراتو", "Nosferatu", "诺斯费拉图", "Носферату", "노스페라투", "ノスフェラトゥ", "Nosferatu", "नोस्फेरातु", "نوسفراتو", "Nosferatu", "Nosferatu", "Nosferatu")
        EnemyType.OLD_ASSISTANT -> pick(lang, "مساعد نوسفراتو العجوز", "Old Assistant", "Vieil Assistant", "Yaşlı Yardımcı", "دستیار پیر", "Viejo Asistente", "老助手", "Старый помощник", "늙은 조수", "老いた助手", "Vecchio Assistente", "बूढ़ा सहायक", "بوڑھا معاون", "Alter Gehilfe", "Velho Assistente", "Asisten Tua")
        EnemyType.SKELETON_MAIN -> pick(lang, "الهيكل العظمي", "Hall Skeleton", "Squelette du Hall", "İskelet (Ana Kat)", "اسکلت سالن", "Esqueleto", "大厅骷髅", "Скелет", "해골 (1층)", "ガイコツ(1階)", "Scheletro", "कंकाल", "ڈھانچہ", "Skelett", "Esqueleto", "Kerangka")
        EnemyType.SKELETON_SECOND -> pick(lang, "هيكل السرداب العظمي", "Crypt Skeleton", "Squelette de la Crypte", "Mahzen İskeleti", "اسکلت سرداب", "Esqueleto de la Cripta", "骨窖骷髅", "Скелет склепа", "지하 납골당 해골", "地下墓地のガイコツ", "Scheletro della Cripta", "तहखाना कंकाल", "سرداب کا ڈھانچہ", "Gruftskelett", "Esqueleto da Cripta", "Kerangka Ruang Bawah")
        EnemyType.SKELETON_GARDEN -> pick(lang, "هيكل الحديقة", "Garden Skeleton", "Squelette du Jardin", "Bahçe İskeleti", "اسکلت باغ", "Esqueleto del Jardín", "花园骷髅", "Садовый скелет", "정원 해골", "庭園のガイコツ", "Scheletro del Giardino", "बगीचे का कंकाल", "باغ کا ڈھانچہ", "Gartenskelett", "Esqueleto do Jardim", "Kerangka Taman")
        EnemyType.FAT_COOK -> pick(lang, "الطباخ السمين", "Fat Cook", "Gros Cuisinier", "Şişman Aşçı", "آشپز چاق", "Cocinero Gordo", "胖厨师", "Толстый повар", "뚱뚱한 요리사", "太った料理人", "Cuoco Grasso", "मोटा रसोइया", "موٹا باورچی", "Dicker Koch", "Cozinheiro Gordo", "Koki Gemuk")
        EnemyType.MAD_SCIENTIST -> pick(lang, "العالم المجنون", "Mad Scientist", "Savant Fou", "Çılgın Bilim İnsanı", "دانشمند دیوانه", "Científico Loco", "疯狂科学家", "Безумный учёный", "미친 과학자", "狂気の科学者", "Scienziato Pazzo", "पागल वैज्ञानिक", "پاگل سائنسدان", "Verrückter Forscher", "Cientista Louco", "Ilmuwan Gila")
        EnemyType.MINE_GIANT -> pick(lang, "مارد المنجم", "Mine Giant", "Géant de la Mine", "Maden Devi", "غول معدن", "Gigante de la Mina", "矿洞巨人", "Шахтный гигант", "광산 거인", "鉱山の巨人", "Gigante della Miniera", "खान का दैत्य", "کان کا دیو", "Minenriese", "Gigante da Mina", "Raksasa Tambang")
        EnemyType.MAZE_SPIDER -> pick(lang, "العنكبوت الضخم", "Giant Spider", "Araignée Géante", "Dev Örümcek", "عنکبوت غول‌پیکر", "Araña Gigante", "巨型蜘蛛", "Гигантский паук", "거대 거미", "巨大グモ", "Ragno Gigante", "विशाल मकड़ी", "دیوہیکل مکڑی", "Riesenspinne", "Aranha Gigante", "Laba-laba Raksasa")
        EnemyType.NOSFERATU_GHOST -> pick(lang, "شبح نوسفراتو", "Nosferatu Ghost", "Fantôme Nosferatu", "Nosferatu Hayaleti", "شبح نوسفراتو", "Fantasma Nosferatu", "诺斯费拉图幽灵", "Призрак Носферату", "노스페라투 유령", "ノスフェラトゥの亡霊", "Fantasma Nosferatu", "नोस्फेरातु प्रेत", "نوسفراتو کا بھوت", "Nosferatu-Geist", "Fantasma Nosferatu", "Hantu Nosferatu")
        EnemyType.GUEST_WORKER -> pick(lang, "عامل بيت الضيوف", "Guest House Worker", "Employé du Pavillon", "Misafirhane İşçisi", "کارگر مهمانسرا", "Trabajador del Hostal", "客房工人", "Работник флигеля", "별관 일꾼", "別館の作業員", "Lavoratore della Dependance", "अतिथि गृह कर्मी", "مہمان خانے کا مزدور", "Gästehaus-Arbeiter", "Trabalhador da Pousada", "Pekerja Rumah Tamu")
        EnemyType.DEAF_DWARF -> pick(lang, "القزم الأصم", "The Deaf Dwarf", "Le Nain Sourd", "Sağır Cüce", "کوتوله ناشنوا", "El Enano Sordo", "失聪矮人", "Глухой карлик", "귀머거리 난쟁이", "耳の聞こえない小人", "Il Nano Sordo", "बहरा बौना", "بہرا بونا", "Der Taube Zwerg", "O Anão Surdo", "Kurcaci Tuli")
    }

    fun itemName(lang: GameLanguage, id: ItemId): String = when (id) {
        ItemId.CELL_KEY -> pick(lang, "مفتاح الزنزانة", "Cell Key", "Clé de Cellule", "Hücre Anahtarı", "کلید سلول", "Llave de Celda", "牢房钥匙", "Ключ от камеры", "감방 열쇠", "独房の鍵", "Chiave Cella", "कोठरी की चाबी", "قیدخانے کی چابی", "Zellenschlüssel", "Chave da Cela", "Kunci Sel")
        ItemId.FLASHLIGHT -> pick(lang, "مصباح يدوي", "Flashlight", "Lampe Torche", "El Feneri", "چراغ‌قوه", "Linterna", "手电筒", "Фонарик", "손전등", "懐中電灯", "Torcia", "टॉर्च", "ٹارچ", "Taschenlampe", "Lanterna", "Senter")
        ItemId.BATTERY -> pick(lang, "بطارية", "Battery", "Batterie", "Pil", "باتری", "Batería", "电池", "Батарейка", "배터리", "電池", "Batteria", "बैटरी", "بیٹری", "Batterie", "Bateria", "Baterai")
        ItemId.RUSTY_KEY -> pick(lang, "المفتاح الصدئ", "Rusty Key", "Clé Rouillée", "Paslı Anahtar", "کلید زنگ‌زده", "Llave Oxidada", "生锈钥匙", "Ржавый ключ", "녹슨 열쇠", "錆びた鍵", "Chiave Arrugginita", "जंग लगी चाबी", "زنگ آلود چابی", "Rostiger Schlüssel", "Chave Enferrujada", "Kunci Berkarat")
        ItemId.OFFICE_KEY -> pick(lang, "مفتاح المكتب", "Office Key", "Clé du Bureau", "Ofis Anahtarı", "کلید دفتر", "Llave de Oficina", "办公室钥匙", "Ключ от офиса", "사무실 열쇠", "事務室の鍵", "Chiave Ufficio", "दफ्तर की चाबी", "دفتر کی چابی", "Büroschlüssel", "Chave do Escritório", "Kunci Kantor")
        ItemId.SAFE_KEY -> pick(lang, "مفتاح الخزنة", "Safe Key", "Clé du Coffre", "Kasa Anahtarı", "کلید گاوصندوق", "Llave de Caja Fuerte", "保险箱钥匙", "Ключ от сейфа", "금고 열쇠", "金庫の鍵", "Chiave Cassaforte", "तिजोरी की चाबी", "تجوری کی چابی", "Tresorschlüssel", "Chave do Cofre", "Kunci Brankas")
        ItemId.PLIERS -> pick(lang, "الكماشة", "Pliers", "Pinces", "Pense", "انبردست", "Alicates", "钳子", "Плоскогубцы", "펜치", "ペンチ", "Pinze", "प्लास", "پلاس", "Zange", "Alicate", "Tang")
        ItemId.MOUNTAIN_GATE_KEY -> if (com.example.game.model.BETA_010_ACTIVE) {
            pick(lang, "مفتاح البوابة", "Gate Key", "Clé du Portail", "Kapı Anahtarı", "کلید دروازه", "Llave del Portón", "大门钥匙", "Ключ от ворот", "정문 열쇠", "正門の鍵", "Chiave Cancello", "गेट की चाबी", "گیٹ کی چابی", "Torschlüssel", "Chave do Portão", "Kunci Gerbang")
        } else {
            pick(lang, "مفتاح بوابة الجبل", "Mountain Gate Key", "Clé Portail Montagne", "Dağ Kapısı Anahtarı", "کلید دروازه کوه", "Llave Portón Montaña", "山门钥匙", "Ключ от горных ворот", "산문 열쇠", "山門の鍵", "Chiave Cancello", "पहाड़ी गेट की चाबी", "پہاڑی گیٹ کی چابی", "Bergtor-Schlüssel", "Chave Portão Montanha", "Kunci Gerbang Gunung")
        }
        ItemId.LIBRARY_KEY -> pick(lang, "مفتاح المكتبة", "Library Key", "Clé Bibliothèque", "Kütüphane Anahtarı", "کلید کتابخانه", "Llave Biblioteca", "图书馆钥匙", "Ключ библиотеки", "도서관 열쇠", "図書館の鍵", "Chiave Biblioteca", "पुस्तकालय चाबी", "لائبریری چابی", "Bibliotheksschlüssel", "Chave Biblioteca", "Kunci Perpustakaan")
        ItemId.STORAGE_B_KEY -> pick(lang, "مفتاح المخزن B", "Storage B Key", "Clé Réserve B", "Depo B Anahtarı", "کلید انبار B", "Llave Almacén B", "B号储藏室钥匙", "Ключ склада B", "창고 B 열쇠", "倉庫Bの鍵", "Chiave Deposito B", "स्टोर B चाबी", "اسٹور B چابی", "Lager-B-Schlüssel", "Chave Depósito B", "Kunci Gudang B")
        ItemId.BLUE_KEY -> pick(lang, "المفتاح الأزرق", "Blue Key", "Clé Bleue", "Mavi Anahtar", "کلید آبی", "Llave Azul", "蓝钥匙", "Синий ключ", "파란 열쇠", "青い鍵", "Chiave Blu", "नीली चाबी", "نیلی چابی", "Blauer Schlüssel", "Chave Azul", "Kunci Biru")
        ItemId.RED_KEY -> pick(lang, "المفتاح الأحمر", "Red Key", "Clé Rouge", "Kırmızı Anahtar", "کلید قرمز", "Llave Roja", "红钥匙", "Красный ключ", "빨간 열쇠", "赤い鍵", "Chiave Rossa", "लाल चाबी", "سرخ چابی", "Roter Schlüssel", "Chave Vermelha", "Kunci Merah")
        ItemId.GREEN_KEY -> pick(lang, "المفتاح الأخضر", "Green Key", "Clé Verte", "Yeşil Anahtar", "کلید سبز", "Llave Verde", "绿钥匙", "Зелёный ключ", "초록 열쇠", "緑の鍵", "Chiave Verde", "हरी चाबी", "سبز چابی", "Grüner Schlüssel", "Chave Verde", "Kunci Hijau")
        ItemId.MECHANICAL_HANDLE -> pick(lang, "المقبض الميكانيكي", "Mechanical Handle", "Poignée Mécanique", "Mekanik Kol", "دسته مکانیکی", "Manivela Mecánica", "机械手柄", "Механическая ручка", "기계 손잡이", "機械ハンドル", "Maniglia Meccanica", "मैकेनिकल हैंडल", "مکینیکل ہینڈل", "Mechanikgriff", "Alavanca Mecânica", "Tuas Mekanik")
        ItemId.ROAD_KEY -> pick(lang, "مفتاح الطريق", "Road Key", "Clé de la Route", "Yol Anahtarı", "کلید جاده", "Llave del Camino", "山路钥匙", "Ключ от дороги", "산길 열쇠", "山道の鍵", "Chiave Strada", "रास्ते की चाबी", "سڑک کی چابی", "Straßenschlüssel", "Chave da Estrada", "Kunci Jalan")
        ItemId.MINE_KEY -> pick(lang, "مفتاح المنجم", "Mine Key", "Clé de la Mine", "Maden Anahtarı", "کلید معدن", "Llave de la Mina", "矿洞钥匙", "Ключ от шахты", "광산 열쇠", "鉱山の鍵", "Chiave Miniera", "खान की चाबी", "کان کی چابی", "Minenschlüssel", "Chave da Mina", "Kunci Tambang")
        ItemId.MINECART_HANDLE -> pick(lang, "مقبض عربة المنجم", "Minecart Handle", "Levier Wagonnet", "Vagon Kolu", "دسته واگن", "Palanca Vagoneta", "矿车手柄", "Рычаг вагонетки", "광산 수레 손잡이", "トロッコのレバー", "Leva Carrello", "खान गाड़ी हैंडल", "کان گاڑی ہینڈل", "Lorenhebel", "Alavanca Vagoneta", "Tuas Kereta Tambang")
        ItemId.MINE_CONTROL_KEY -> pick(lang, "مفتاح غرفة التحكم", "Control Room Key", "Clé Salle Contrôle", "Kontrol Odası Anahtarı", "کلید اتاق کنترل", "Llave Sala Control", "控制室钥匙", "Ключ от диспетчерской", "제어실 열쇠", "制御室の鍵", "Chiave Controllo", "नियंत्रण कक्ष चाबी", "کنٹرول روم چابی", "Kontrollraum-Schlüssel", "Chave Sala Controle", "Kunci Ruang Kontrol")
        ItemId.BLAST_CHARGE -> pick(lang, "عبوة تفجير جاهزة", "Blast Charge", "Charge Explosive", "Patlayıcı Yük", "بسته انفجاری", "Carga Explosiva", "爆破包", "Взрывпакет", "폭파 장치", "爆破チャージ", "Carica Esplosiva", "विस्फोटक पैक", "دھماکہ خیز چارج", "Sprengladung", "Carga Explosiva", "Bahan Peledak")
        ItemId.DETONATOR_TRIGGER -> pick(lang, "جهاز التفعيل", "Detonator", "Détonateur", "Fünye", "چاشنی", "Detonador", "引爆器", "Детонатор", "기폭 장치", "起爆装置", "Detonatore", "डिटोनेटर", "ڈیٹونیٹر", "Zünder", "Detonador", "Detonator")
        ItemId.DEFENSE_KEY -> pick(lang, "مفتاح الدفاع", "Defense Key", "Clé de Défense", "Savunma Anahtarı", "کلید دفاع", "Llave de Defensa", "防御钥匙", "Ключ защиты", "방어실 열쇠", "防衛室の鍵", "Chiave Difesa", "रक्षा चाबी", "دفاعی چابی", "Verteidigungsschlüssel", "Chave de Defesa", "Kunci Pertahanan")
        ItemId.WOODEN_TRANQ_GUN -> pick(lang, "مسدس التخدير الخشبي", "Wooden Tranq Gun", "Pistolet Tranquillisant", "Ahşap Bayıltıcı Silah", "تفنگ بیهوشی چوبی", "Pistola Sedante", "木刺麻醉枪", "Транквилизатор", "나무 마취총", "木製麻酔銃", "Pistola Sedativa", "लकड़ी की बेहोशी गन", "لکڑی کی بے ہوشی گن", "Betäubungspistole", "Pistola Tranquilizante", "Pistol Bius Kayu")
        ItemId.WOODEN_DART -> pick(lang, "إبرة تخدير خشبية", "Wooden Dart", "Fléchette en Bois", "Ahşap İğne", "سوزن چوبی", "Dardo de Madera", "木制麻醉针", "Деревянный дротик", "나무 마취침", "木製麻酔針", "Dardo di Legno", "लकड़ी की सुई", "لکڑی کی سوئی", "Holzpfeil", "Dardo de Madeira", "Jarum Kayu")
        ItemId.MUSIC_DISC_1 -> pick(lang, "الأسطوانة الحمراء #1", "Red Gramophone Disc #1", "Disque Rouge #1", "Kırmızı Plak #1", "صفحه قرمز #1", "Disco Rojo #1", "红色唱片 #1", "Красная пластинка #1", "빨간 음반 #1", "赤いレコード #1", "Disco Rosso #1", "लाल डिस्क #1", "سرخ ڈسک #1", "Rote Schallplatte #1", "Disco Vermelho #1", "Piringan Merah #1")
        ItemId.MUSIC_DISC_2 -> pick(lang, "الأسطوانة الزرقاء #2", "Blue Gramophone Disc #2", "Disque Bleu #2", "Mavi Plak #2", "صفحه آبی #2", "Disco Azul #2", "蓝色唱片 #2", "Синяя пластинка #2", "파란 음반 #2", "青いレコード #2", "Disco Blu #2", "नीली डिस्क #2", "نیلی ڈسک #2", "Blaue Schallplatte #2", "Disco Azul #2", "Piringan Biru #2")
        ItemId.MUSIC_DISC_3 -> pick(lang, "الأسطوانة الخضراء #3", "Green Gramophone Disc #3", "Disque Vert #3", "Yeşil Plak #3", "صفحه سبز #3", "Disco Verde #3", "绿色唱片 #3", "Зелёная пластинка #3", "초록 음반 #3", "緑のレコード #3", "Disco Verde #3", "हरी डिस्क #3", "سبز ڈسک #3", "Grüne Schallplatte #3", "Disco Verde #3", "Piringan Hijau #3")
        ItemId.MUSIC_DISC_4 -> pick(lang, "الأسطوانة الذهبية #4", "Gold Gramophone Disc #4", "Disque Or #4", "Altın Plak #4", "صفحه طلایی #4", "Disco Dorado #4", "金色唱片 #4", "Золотая пластинка #4", "황금 음반 #4", "金のレコード #4", "Disco Oro #4", "सुनहरी डिस्क #4", "سنہری ڈسک #4", "Goldene Schallplatte #4", "Disco Dourado #4", "Piringan Emas #4")
        ItemId.LAB_SAFE_KEY -> pick(lang, "مفتاح خزنة المعمل", "Lab Safe Key", "Clé Coffre Labo", "Lab Kasa Anahtarı", "کلید گاوصندوق آزمایشگاه", "Llave Caja Lab", "实验室保险箱钥匙", "Ключ от сейфа лаб.", "실험실 금고 열쇠", "実験室金庫の鍵", "Chiave Cassaforte Lab", "लैब तिजोरी चाबी", "لیب تجوری چابی", "Labortresor-Schlüssel", "Chave Cofre Lab", "Kunci Brankas Lab")
        ItemId.ANCIENT_LANTERN -> pick(lang, "الفانوس القديم", "Ancient Lantern", "Lanterne Ancienne", "Antik Fener", "فانوس کهن", "Linterna Antigua", "古老神灯", "Древний фонарь", "고대 랜턴", "古のランタン", "Lanterna Antica", "प्राचीन लालटेन", "قدیم فانوس", "Antike Laterne", "Lanterna Antiga", "Lentera Kuno")
        ItemId.LOWER_CORRIDOR_KEY -> pick(lang, "مفتاح الممر السفلي", "Lower Corridor Key", "Clé Couloir Bas", "Alt Koridor Anahtarı", "کلید راهروی زیرین", "Llave Pasillo Bajo", "下层走廊钥匙", "Ключ нижнего коридора", "하층 복도 열쇠", "下層廊下の鍵", "Chiave Corridoio Basso", "निचले गलियारे की चाबी", "نچلی راہداری کی چابی", "Unterer-Gang-Schlüssel", "Chave Corredor Baixo", "Kunci Lorong Bawah")
        ItemId.SMALL_LAMP -> pick(lang, "مصباح صغير", "Small Lamp", "Petite Lampe", "Küçük Lamba", "چراغ کوچک", "Lámpara Pequeña", "小灯", "Маленькая лампа", "작은 램프", "小さなランプ", "Piccola Lampada", "छोटा लैम्प", "چھوٹا لیمپ", "Kleine Lampe", "Pequena Lâmpada", "Lampu Kecil")
        ItemId.GENIE_ESCAPE_KEY -> pick(lang, "مفتاح هروب المارد", "Genie Escape Key", "Clé d'Évasion du Génie", "Cin Kaçış Anahtarı", "کلید فرار غول", "Llave Escape Genio", "灯神逃生钥匙", "Ключ побега Джинна", "지니 탈출 열쇠", "魔人の脱出鍵", "Chiave Fuga Genio", "जिन्न निकास चाबी", "جن فرار چابی", "Flaschengeist-Schlüssel", "Chave Fuga do Gênio", "Kunci Kabur Jin")
        ItemId.RECORDS_KEY -> pick(lang, "مفتاح السجلات", "Records Room Key", "Clé des Archives", "Kayıt Odası Anahtarı", "کلید اتاق اسناد", "Llave de Archivos", "档案室钥匙", "Ключ от архива", "기록실 열쇠", "記録室の鍵", "Chiave Archivio", "अभिलेख कक्ष चाबी", "ریکارڈ کمرے کی چابی", "Archivschlüssel", "Chave dos Arquivos", "Kunci Ruang Arsip")
        ItemId.SURVEILLANCE_KEYCARD -> pick(lang, "بطاقة المراقبة", "Surveillance Keycard", "Carte Surveillance", "Gözetim Kartı", "کارت اتاق دوربین", "Tarjeta Vigilancia", "监控室门禁卡", "Карта охраны", "감시실 카드키", "監視室のカードキー", "Tessera Sorveglianza", "निगरानी कार्ड", "نگرانی کارڈ", "Überwachungskarte", "Cartão Vigilância", "Kartu Pengawas")
        ItemId.INTERROGATION_KEY -> pick(lang, "مفتاح التحقيق", "Interrogation Key", "Clé d'Interrogatoire", "Sorgu Anahtarı", "کلید بازجویی", "Llave Interrogatorio", "审讯室钥匙", "Ключ допросной", "심문실 열쇠", "尋問室の鍵", "Chiave Interrogatori", "पूछताछ कक्ष चाबी", "تفتیشی کمرے کی چابی", "Verhörschlüssel", "Chave Interrogatório", "Kunci Ruang Interogasi")
        ItemId.EVIDENCE_SAFE_KEY -> pick(lang, "مفتاح خزنة الأدلة", "Evidence Safe Key", "Clé Coffre Preuves", "Delil Kasa Anahtarı", "کلید گاوصندوق مدارک", "Llave Caja Pruebas", "证物保险箱钥匙", "Ключ сейфа улик", "증거 금고 열쇠", "証拠金庫の鍵", "Chiave Cassaforte Prove", "सबूत तिजोरी चाबी", "ثبوت تجوری چابی", "Beweistresorschlüssel", "Chave Cofre Provas", "Kunci Brankas Bukti")
        ItemId.RUSTED_CROWBAR -> if (com.example.game.model.BETA_010_ACTIVE) {
            pick(lang, "عتلة حديدية", "Crowbar", "Pied-de-biche", "Levye", "دیلم", "Palanca", "撬棍", "Лом", "쇠지렛대", "バール", "Piede di Porco", "क्रोबार", "لوہے کی سلاخ", "Brechstange", "Pé de Cabra", "Linggis")
        } else {
            pick(lang, "العتلة الحديدية", "Rusted Crowbar", "Pied-de-biche", "Paslı Levye", "دیلم زنگ‌زده", "Palanca Oxidada", "生锈撬棍", "Ржавый лом", "녹슨 쇠지렛대", "錆びたバール", "Piede di Porco", "जंग लगा क्रोबार", "زنگ آلود لوہے کی سلاخ", "Rostige Brechstange", "Pé de Cabra", "Linggis Berkarat")
        }
        ItemId.GUESTHOUSE_PASS -> pick(lang, "مفتاح بيت الضيوف", "Guest House Key", "Clé du Pavillon", "Misafirhane Anahtarı", "کلید مهمانسرا", "Llave del Hostal", "客房大楼钥匙", "Ключ от флигеля", "별관 열쇠", "別館の鍵", "Chiave Dependance", "अतिथि गृह चाबी", "مہمان خانے کی چابی", "Gästehausschlüssel", "Chave da Pousada", "Kunci Rumah Tamu")
        ItemId.GENERATOR_ROOM_KEY -> pick(lang, "مفتاح غرفة المولد", "Generator Room Key", "Clé Salle Générateur", "Jeneratör Anahtarı", "کلید اتاق ژنراتور", "Llave Generador", "发电机房钥匙", "Ключ от генераторной", "발전기실 열쇠", "発電機室の鍵", "Chiave Generatore", "जनरेटर कक्ष चाबी", "جنریٹر کمرے کی چابی", "Generatorraumschlüssel", "Chave Gerador", "Kunci Ruang Generator")
        ItemId.INSULATED_SCREWDRIVER -> pick(lang, "مفك كهربائي معزول", "Insulated Screwdriver", "Tournevis Isolé", "Yalıtımlı Tornavida", "پیچ‌گوشتی عایق", "Destornillador Aislado", "绝缘螺丝刀", "Изолированная отвёртка", "절연 드라이버", "絶縁ドライバー", "Cacciavite Isolato", "इंसुलेटेड पेचकस", "موصل پیچ کس", "Isolierter Schraubendreher", "Chave de Fenda Isolada", "Obeng Terisolasi")
        ItemId.GENERATOR_FUEL -> pick(lang, "جالون وقود", "Generator Fuel Can", "Bidon de Carburant", "Yakıt Bidonu", "گالن سوخت", "Bidón de Gasolina", "发电机燃料桶", "Канистра топлива", "발전기 연료통", "発電機の燃料缶", "Tanica di Carburante", "ईंधन का डिब्बा", "ایندھن کا کین", "Benzinkanister", "Galão de Combustível", "Jerigen Bahan Bakar")
        ItemId.HIGH_VOLTAGE_FUSE -> if (com.example.game.model.BETA_010_ACTIVE) {
            pick(lang, "الفيوز", "Fuse", "Fusible", "Sigorta", "فیوز", "Fusible", "保险丝", "Предохранитель", "퓨즈", "ヒューズ", "Fusibile", "फ्यूज", "فیوز", "Sicherung", "Fusível", "Sekring")
        } else {
            pick(lang, "صمام الجهد العالي", "High-Voltage Fuse", "Fusible Haute Tension", "Yüksek Voltaj Sigortası", "فیوز ولتاژ بالا", "Fusible Alta Tensión", "高压保险丝", "Высоковольтный предохранитель", "고전압 퓨즈", "高電圧ヒューズ", "Fusibile Alta Tensione", "हाई-वोल्टेज फ्यूज", "ہائی وولٹیج فیوز", "Hochspannungssicherung", "Fusível Alta Tensão", "Sekring Tegangan Tinggi")
        }
        ItemId.GATE_CRANK_WHEEL -> pick(lang, "عجلة تدوير البوابة", "Gate Crank Wheel", "Volant du Portail", "Kapı Çevirme Çarkı", "چرخ‌دنده دروازه", "Volante del Portón", "大门摇柄轮", "Штурвал ворот", "대문 크랭크 휠", "門のクランク輪", "Volantino del Cancello", "गेट क्रैंक पहिया", "گیٹ گھمانے والا پہیہ", "Tor-Handrad", "Volante do Portão", "Roda Engkol Gerbang")
        ItemId.FOREST_KNIFE -> pick(lang, "السكين", "Forest Knife", "Couteau", "Bıçak", "چاقو", "Cuchillo", "猎刀", "Нож", "나이프", "ナイフ", "Coltello", "चाकू", "چاقو", "Messer", "Faca", "Pisau")
    }

    fun itemShortLabel(lang: GameLanguage, id: ItemId): String = when (lang) {
        GameLanguage.AR -> id.shortLabelAr
        GameLanguage.EN -> when (id) {
            ItemId.CELL_KEY -> "Cell"
            ItemId.FLASHLIGHT -> "Light"
            ItemId.BATTERY -> "Batt"
            ItemId.RUSTY_KEY -> "Rusty"
            ItemId.OFFICE_KEY -> "Office"
            ItemId.SAFE_KEY -> "Safe"
            ItemId.PLIERS -> "Pliers"
            ItemId.MOUNTAIN_GATE_KEY -> "Gate"
            ItemId.MECHANICAL_HANDLE -> "Handle"
            ItemId.ROAD_KEY -> "Road"
            ItemId.MINE_KEY -> "Mine"
            ItemId.MINECART_HANDLE -> "Cart"
            ItemId.MINE_CONTROL_KEY -> "Ctrl"
            ItemId.BLAST_CHARGE -> "Blast"
            ItemId.DETONATOR_TRIGGER -> "Deton"
            ItemId.DEFENSE_KEY -> "DefKey"
            ItemId.WOODEN_TRANQ_GUN -> "Gun"
            ItemId.WOODEN_DART -> "Dart"
            ItemId.MUSIC_DISC_1 -> "Disc1"
            ItemId.MUSIC_DISC_2 -> "Disc2"
            ItemId.MUSIC_DISC_3 -> "Disc3"
            ItemId.MUSIC_DISC_4 -> "Disc4"
            ItemId.LAB_SAFE_KEY -> "LabKey"
            ItemId.ANCIENT_LANTERN -> "Lantern"
            ItemId.LOWER_CORRIDOR_KEY -> "CorKey"
            ItemId.SMALL_LAMP -> "Lamp"
            ItemId.GENIE_ESCAPE_KEY -> "Genie"
            ItemId.RECORDS_KEY -> "Records"
            ItemId.SURVEILLANCE_KEYCARD -> "SurvCard"
            ItemId.INTERROGATION_KEY -> "Interrog"
            ItemId.EVIDENCE_SAFE_KEY -> "EvSafe"
            ItemId.RUSTED_CROWBAR -> "Crowbar"
            ItemId.GUESTHOUSE_PASS -> "GuestKey"
            ItemId.GENERATOR_ROOM_KEY -> "GenKey"
            ItemId.INSULATED_SCREWDRIVER -> "Driver"
            ItemId.GENERATOR_FUEL -> "Fuel"
            ItemId.HIGH_VOLTAGE_FUSE -> "Fuse"
            ItemId.GATE_CRANK_WHEEL -> "Crank"
            ItemId.FOREST_KNIFE -> "Knife"
            ItemId.LIBRARY_KEY -> "Library"
            ItemId.STORAGE_B_KEY -> "StorB"
            ItemId.BLUE_KEY -> "BlueKey"
            ItemId.RED_KEY -> "RedKey"
            ItemId.GREEN_KEY -> "GreenKey"
        }
        else -> itemName(lang, id).take(7)
    }

    fun doorName(lang: GameLanguage, id: DoorId): String = when (id) {
        DoorId.CELL_1_DOOR -> pick(lang, "باب الزنزانة الأولى", "Cell #1 Door", "Porte Cellule 1", "Hücre 1 Kapısı", "در سلول اول", "Puerta Celda 1", "1号牢门", "Дверь камеры 1", "1번 감방 문", "第1独房の扉", "Porta Cella 1", "कोठरी 1 दरवाजा", "سیل 1 دروازہ", "Zellentür 1", "Porta Cela 1", "Pintu Sel 1")
        DoorId.CELL_2_DOOR -> pick(lang, "باب الزنزانة الثانية", "Cell #2 Door", "Porte Cellule 2", "Hücre 2 Kapısı", "در سلول دوم", "Puerta Celda 2", "2号牢门", "Дверь камеры 2", "2번 감방 문", "第2独房の扉", "Porta Cella 2", "कोठरी 2 दरवाजा", "سیل 2 دروازہ", "Zellentür 2", "Porta Cela 2", "Pintu Sel 2")
        DoorId.WORKERS_DOOR -> pick(lang, "باب غرفة العمال", "Workers' Door", "Porte Ouvriers", "İşçi Odası Kapısı", "در اتاق کارگران", "Puerta Obreros", "工人房门", "Дверь рабочих", "일꾼 방 문", "作業員室の扉", "Porta Operai", "मजदूर कक्ष द्वार", "مزدور کمرہ دروازہ", "Arbeitertür", "Porta Operários", "Pintu Pekerja")
        DoorId.LAB_DOOR -> pick(lang, "باب معمل العالم المجنون", "Lab Door", "Porte Laboratoire", "Laboratuvar Kapısı", "در آزمایشگاه", "Puerta Laboratorio", "实验室门", "Дверь лаборатории", "실험실 문", "実験室の扉", "Porta Laboratorio", "प्रयोगशाला द्वार", "لیب کا دروازہ", "Labortür", "Porta Laboratório", "Pintu Lab")
        DoorId.BASEMENT_IRON_STORAGE_DOOR -> pick(lang, "باب مخزن القبو الحديدي", "Iron Storage Door", "Porte Entrepôt Fer", "Demir Depo Kapısı", "در انبار آهنی", "Puerta Almacén", "铁储藏室门", "Дверь склада", "철제 창고 문", "鉄倉庫の扉", "Porta Deposito", "लोहे का गोदाम", "آہنی اسٹور دروازہ", "Eisenspeichertür", "Porta Depósito", "Pintu Gudang Besi")
        DoorId.MINE_CONTROL_DOOR -> pick(lang, "باب غرفة تحكم المنجم", "Mine Control Door", "Porte Contrôle Mine", "Maden Kontrol Kapısı", "در کنترل معدن", "Puerta Control Mina", "矿洞控制室门", "Дверь диспетчерской", "광산 제어실 문", "鉱山制御室の扉", "Porta Controllo", "खान नियंत्रण द्वार", "کان کنٹرول دروازہ", "Kontrollraumtür", "Porta Controle", "Pintu Kontrol Tambang")
        DoorId.MINE_ENTRANCE_GATE -> pick(lang, "بوابة مدخل المنجم", "Mine Entrance Gate", "Grille de la Mine", "Maden Giriş Kapısı", "دروازه ورودی معدن", "Reja de la Mina", "矿洞铁门", "Ворота шахты", "광산 입구 문", "鉱山入口ゲート", "Cancello Miniera", "खान प्रवेश द्वार", "کان کا گیٹ", "Minentor", "Portão da Mina", "Gerbang Tambang")
        DoorId.WEST_LIBRARY_DOOR -> pick(lang, "باب المكتبة الغربية", "West Library Door", "Porte Bibliothèque Ouest", "Batı Kütüphane", "در کتابخانه غربی", "Biblioteca Oeste", "西图书馆门", "Западная библиотека", "서쪽 도서관 문", "西図書館の扉", "Biblioteca Ovest", "पश्चिमी पुस्तकालय", "مغربی لائبریری", "Westbibliothek", "Biblioteca Oeste", "Perpustakaan Barat")
        DoorId.EAST_LIBRARY_DOOR -> pick(lang, "باب المكتبة الشرقية", "East Library Door", "Porte Bibliothèque Est", "Doğu Kütüphane", "در کتابخانه شرقی", "Biblioteca Este", "东图书馆门", "Восточная библиотека", "동쪽 도서관 문", "東図書館の扉", "Biblioteca Est", "पूर्वी पुस्तकालय", "مشرقی لائبریری", "Ostbibliothek", "Biblioteca Leste", "Perpustakaan Timur")
        DoorId.GUEST_EAST_DOOR -> pick(lang, "باب غرفة الضيوف الشرقية", "East Guest Door", "Chambre Est", "Doğu Misafir Odası", "اتاق مهمان شرقی", "Habitación Este", "东客房门", "Восточная гостевая", "동쪽 객실 문", "東客室の扉", "Camera Est", "पूर्वी अतिथि कक्ष", "مشرقی مہمان خانہ", "Ost-Gästezimmer", "Quarto Leste", "Kamar Tamu Timur")
        DoorId.MAIN_STORAGE_DOOR -> pick(lang, "باب مخزن الطابق الرئيسي", "Main Storage Door", "Réserve Principale", "Ana Depo Kapısı", "انبار طبقه اصلی", "Almacén Principal", "主储藏室门", "Главный склад", "1층 창고 문", "主倉庫の扉", "Deposito Principale", "मुख्य भंडार", "مرکزی اسٹور", "Hauptlager", "Depósito Principal", "Gudang Utama")
        DoorId.GUEST_WEST_DOOR -> pick(lang, "باب غرفة الضيوف الغربية", "West Guest Door", "Chambre Ouest", "Batı Misafir Odası", "اتاق مهمان غربی", "Habitación Oeste", "西客房门", "Западная гостевая", "서쪽 객실 문", "西客室の扉", "Camera Ovest", "पश्चिमी अतिथि कक्ष", "مغربی مہمان خانہ", "West-Gästezimmer", "Quarto Oeste", "Kamar Tamu Barat")
        DoorId.BATHROOM_DOOR -> pick(lang, "باب الحمام", "Bathroom Door", "Salle de Bain", "Banyo Kapısı", "در حمام", "Baño", "浴室门", "Ванная", "욕실 문", "浴室の扉", "Bagno", "बाथरूम", "غسل خانہ", "Badezimmer", "Banheiro", "Kamar Mandi")
        DoorId.EAST_OFFICE_DOOR -> pick(lang, "باب المكتب الشرقي", "East Office Door", "Bureau Est", "Doğu Ofisi", "دفتر شرقی", "Oficina Este", "东办公室门", "Восточный офис", "동쪽 사무실 문", "東事務室の扉", "Ufficio Est", "पूर्वी कार्यालय", "مشرقی دفتر", "Ostbüro", "Escritório Leste", "Kantor Timur")
        DoorId.MANAGER_OFFICE_DOOR -> pick(lang, "باب مكتب الإدارة", "Manager Office Door", "Bureau du Directeur", "Yönetici Ofisi", "دفتر مدیریت", "Oficina Gerente", "管理办公室门", "Кабинет управляющего", "관리실 문", "管理室の扉", "Ufficio Direttore", "प्रबंधक कार्यालय", "منیجر دفتر", "Direktorbüro", "Escritório Gerente", "Kantor Manajer")
        DoorId.GARDEN_SERVICE_DOOR -> pick(lang, "باب الخدمة للحديقة", "Garden Service Door", "Porte du Jardin", "Bahçe Servis Kapısı", "در سرویس باغ", "Puerta del Jardín", "花园服务门", "Дверь в сад", "정원 출입문", "庭園サービス扉", "Porta Giardino", "बगीचा दरवाजा", "باغ کا دروازہ", "Gartentür", "Porta do Jardim", "Pintu Taman")
        DoorId.MOUNTAIN_EXIT_GATE -> pick(lang, "بوابة طريق الجبل", "Mountain Exit Gate", "Portail Montagne", "Dağ Çıkış Kapısı", "دروازه جاده کوه", "Portón Montaña", "山路铁门", "Горные ворота", "산길 출구 문", "山道ゲート", "Cancello Montagna", "पहाड़ी निकास द्वार", "پہاڑی نکلنے کا گیٹ", "Bergtor", "Portão Montanha", "Gerbang Gunung")
        DoorId.DINING_WEST_DOOR -> pick(lang, "باب قاعة الطعام الغربية", "West Dining Door", "Salle à Manger Ouest", "Batı Yemek Salonu", "سالن غذاخوری غربی", "Comedor Oeste", "西餐厅门", "Западная столовая", "서쪽 식당 문", "西食堂の扉", "Sala Pranzo Ovest", "पश्चिमी भोजन कक्ष", "مغربی ڈائننگ ہال", "West-Speisesaal", "Refeitório Oeste", "Ruang Makan Barat")
        DoorId.DINING_CENTER_DOOR -> pick(lang, "باب قاعة الطعام الوسطى", "Grand Dining Door", "Grande Salle à Manger", "Orta Yemek Salonu", "سالن غذاخوری مرکزی", "Gran Comedor", "中央餐厅门", "Главная столовая", "중앙 식당 문", "大食堂の扉", "Sala Pranzo Centrale", "मुख्य भोजन कक्ष", "مرکزی ڈائننگ ہال", "Großer Speisesaal", "Refeitório Central", "Ruang Makan Utama")
        DoorId.DINING_EAST_DOOR -> pick(lang, "باب قاعة الطعام الشرقية", "East Dining Door", "Salle à Manger Est", "Doğu Yemek Salonu", "سالن غذاخوری شرقی", "Comedor Este", "东餐厅门", "Восточная столовая", "동쪽 식당 문", "東食堂の扉", "Sala Pranzo Est", "पूर्वी भोजन कक्ष", "مشرقی ڈائننگ ہال", "Ost-Speisesaal", "Refeitório Leste", "Ruang Makan Timur")
        DoorId.KITCHEN_DOOR -> pick(lang, "باب المطبخ الملكي", "Royal Kitchen Door", "Cuisine Royale", "Kraliyet Mutfağı", "آشپزخانه شاهی", "Cocina Real", "皇家厨房门", "Королевская кухня", "왕실 주방 문", "王室厨房の扉", "Cucina Reale", "शाही रसोई", "شاہی باورچی خانہ", "Königliche Küche", "Cozinha Real", "Dapur Kerajaan")
        DoorId.NOSFERATU_CHAMBER_DOOR -> pick(lang, "باب غرفة نوسفراتو", "Nosferatu's Chamber", "Chambre Nosferatu", "Nosferatu Odası", "اتاق نوسفراتو", "Cámara Nosferatu", "诺斯费拉图寝室", "Покои Носферату", "노스페라투 침실", "ノスフェラトゥの部屋", "Camera Nosferatu", "नोस्फेरातु कक्ष", "نوسفراتو کا کمرہ", "Nosferatus Kammer", "Quarto Nosferatu", "Kamar Nosferatu")
        DoorId.ASSISTANT_CHAMBER_DOOR -> pick(lang, "باب غرفة مساعد نوسفراتو", "Assistant's Chamber", "Chambre Assistant", "Yardımcı Odası", "اتاق دستیار", "Cámara Asistente", "助手房间", "Комната помощника", "조수의 방", "助手の部屋", "Camera Assistente", "सहायक कक्ष", "معاون کا کمرہ", "Gehilfenkammer", "Quarto Assistente", "Kamar Asisten")
        DoorId.DEFENSE_ROOM_DOOR -> pick(lang, "باب غرفة الدفاع", "Defense Room Door", "Salle de Défense", "Savunma Odası", "اتاق دفاع", "Sala de Defensa", "防御室门", "Комната защиты", "방어실 문", "防衛室の扉", "Sala Difesa", "रक्षा कक्ष", "دفاعی کمرہ", "Verteidigungsraum", "Sala de Defesa", "Ruang Pertahanan")
        DoorId.LOWER_CORRIDOR_DOOR -> pick(lang, "باب الممر السفلي السري", "Lower Corridor Door", "Porte Couloir Bas", "Alt Koridor Kapısı", "در راهروی زیرین", "Puerta Pasillo Bajo", "秘密下层走廊门", "Дверь нижнего коридора", "비밀 하층 복도 문", "秘密の下層扉", "Porta Corridoio Basso", "गुप्त निचला गलियारा", "خفیہ نچلی راہداری", "Geheimer Unterer Gang", "Porta Corredor Baixo", "Pintu Lorong Bawah")
        DoorId.GENIE_MAZE_PORTAL_DOOR -> pick(lang, "بوابة المتاهة الصفراء", "Yellow Maze Portal", "Portail Labyrinthe Jaune", "Sarı Labirent Kapısı", "دروازه هزارتوی زرد", "Portal Laberinto Amarillo", "黄色迷宫传送门", "Портал Жёлтого лабиринта", "노란 미로 포털", "黄色い迷路の扉", "Portale Labirinto Giallo", "पीली भूलभुलैया द्वार", "پیلی بھول بھلیاں دروازہ", "Gelbes Labyrinth-Tor", "Portal Labirinto Amarelo", "Gerbang Labirin Kuning")
        DoorId.GENIE_ESCAPE_DOOR -> pick(lang, "باب الهروب الثالث (المارد)", "Third Escape Door (Genie)", "3e Porte d'Évasion", "3. Kaçış Kapısı (Cin)", "در فرار سوم (غول)", "3.ª Puerta de Escape", "第三逃生门（灯神）", "Третья дверь побега", "제3 탈출문 (지니)", "第3の脱出扉（魔人）", "Terza Porta di Fuga", "तीसरा निकास द्वार", "تیسرا فرار دروازہ", "Drittes Fluchttor", "3ª Porta de Fuga", "Pintu Kabur Ketiga")
        DoorId.BETA_DOOR_1 -> pick(lang, "بوابة الجناح العلوي الغربي", "West Beta Wing Door", "Porte Aile Bêta Ouest", "Batı Beta Kanadı", "در بخش بتای غربی", "Puerta Ala Beta Oeste", "西侧测试翼门", "Дверь Бета-крыла (Запад)", "서쪽 베타 구역 문", "西ベータ翼の扉", "Porta Ala Beta Ovest", "पश्चिमी बीटा द्वार", "مغربی بیٹا دروازہ", "West-Beta-Flügel", "Porta Ala Beta Oeste", "Pintu Sayap Beta Barat")
        DoorId.BETA_DOOR_2 -> pick(lang, "بوابة الجناح العلوي الشرقي", "East Beta Wing Door", "Porte Aile Bêta Est", "Doğu Beta Kanadı", "در بخش بتای شرقی", "Puerta Ala Beta Este", "东侧测试翼门", "Дверь Бета-крыла (Восток)", "동쪽 베타 구역 문", "東ベータ翼の扉", "Porta Ala Beta Est", "पूर्वी बीटा द्वार", "مشرقی بیٹا دروازہ", "Ost-Beta-Flügel", "Porta Ala Beta Leste", "Pintu Sayap Beta Timur")
        DoorId.FOREST_EXIT_GATE -> pick(lang, "بوابة الخروج من الغابة", "Forest Sanctuary Exit", "Sortie de la Forêt", "Orman Çıkış Kapısı", "خروجی جنگل", "Salida del Bosque", "森林出口大门", "Выход из леса", "숲 탈출구", "森の脱出ゲート", "Uscita della Foresta", "जंगल निकास द्वार", "جنگل سے نکلنے کا گیٹ", "Waldausgang", "Saída da Floresta", "Gerbang Keluar Hutan")
        DoorId.RECORDS_ROOM_DOOR -> pick(lang, "باب غرفة السجلات", "Records Room Door", "Porte des Archives", "Kayıt Odası Kapısı", "در اتاق اسناد", "Puerta de Archivos", "档案室门", "Дверь архива", "기록실 문", "記録室の扉", "Porta Archivio", "अभिलेख कक्ष द्वार", "ریکارڈ کمرے کا دروازہ", "Archivtür", "Porta dos Arquivos", "Pintu Ruang Arsip")
        DoorId.SURVEILLANCE_DOOR -> pick(lang, "باب غرفة المراقبة", "Surveillance Room Door", "Porte Surveillance", "Gözetim Odası Kapısı", "در اتاق مراقبت", "Puerta Vigilancia", "监控室门", "Дверь охраны", "감시실 문", "監視室の扉", "Porta Sorveglianza", "निगरानी कक्ष द्वार", "نگرانی کمرے کا دروازہ", "Überwachungstür", "Porta Vigilância", "Pintu Ruang Pengawas")
        DoorId.INTERROGATION_DOOR -> pick(lang, "باب غرفة التحقيق", "Interrogation Room Door", "Porte d'Interrogatoire", "Sorgu Odası Kapısı", "در اتاق بازجویی", "Puerta Interrogatorio", "审讯室门", "Дверь допросной", "심문실 문", "尋問室の扉", "Porta Interrogatori", "पूछताछ कक्ष द्वार", "تفتیشی کمرے کا دروازہ", "Verhörtür", "Porta Interrogatório", "Pintu Ruang Interogasi")
        DoorId.MANOR_EAST_GARDEN_DOOR -> pick(lang, "باب الحديقة الشرقية", "East Garden Door", "Porte Jardin Est", "Doğu Bahçe Kapısı", "در باغ شرقی", "Puerta Jardín Este", "东花园门", "Дверь в восточный сад", "동쪽 정원 문", "東庭園の扉", "Porta Giardino Est", "पूर्वी बगीचा द्वार", "مشرقی باغ کا دروازہ", "Ostgartentür", "Porta Jardim Leste", "Pintu Taman Timur")
        DoorId.GUESTHOUSE_FRONT_DOOR -> pick(lang, "مدخل بيت الضيوف", "Guest House Entrance", "Entrée du Pavillon", "Misafirhane Girişi", "ورودی مهمانسرا", "Entrada del Hostal", "客房大楼入口", "Вход во флигель", "별관 입구 문", "別館の玄関", "Ingresso Dependance", "अतिथि गृह द्वार", "مہمان خانے کا دروازہ", "Gästehauseingang", "Entrada da Pousada", "Pintu Masuk Rumah Tamu")
        DoorId.GUESTHOUSE_ROOM_1_DOOR -> pick(lang, "باب غرفة الضيوف #1", "Guest Room #1 Door", "Porte Chambre 1", "Misafir Odası 1", "در اتاق مهمان ۱", "Puerta Habitación 1", "1号客房门", "Гостевая №1", "객실 1 문", "客室1の扉", "Camera Ospiti 1", "अतिथि कक्ष 1", "مہمان کمرہ 1", "Gästezimmer 1", "Quarto Hóspedes 1", "Kamar Tamu 1")
        DoorId.GUESTHOUSE_ROOM_2_DOOR -> pick(lang, "باب غرفة الضيوف #2", "Guest Room #2 Door", "Porte Chambre 2", "Misafir Odası 2", "در اتاق مهمان ۲", "Puerta Habitación 2", "2号客房门", "Гостевая №2", "객실 2 문", "客室2の扉", "Camera Ospiti 2", "अतिथि कक्ष 2", "مہمان کمرہ 2", "Gästezimmer 2", "Quarto Hóspedes 2", "Kamar Tamu 2")
        DoorId.GUESTHOUSE_WORKERS_DOOR -> pick(lang, "باب غرفة عمال الضيوف", "Staff Quarters Door", "Porte du Personnel", "Personel Odası", "در اتاق کارکنان", "Puerta Personal", "员工宿舍门", "Комната персонала", "직원 숙소 문", "従業員室の扉", "Stanza Personale", "कर्मचारी कक्ष द्वार", "ملازمین کا کمرہ", "Personalquartier", "Quarto da Equipe", "Pintu Ruang Staf")
        DoorId.GUESTHOUSE_BATHROOM_DOOR -> pick(lang, "باب حمام بيت الضيوف", "Guest House Bathroom", "Salle de Bain Pavillon", "Misafirhane Banyosu", "در حمام مهمانسرا", "Baño del Hostal", "客房浴室门", "Ванная флигеля", "별관 욕실 문", "別館の浴室扉", "Bagno Dependance", "अतिथि गृह बाथरूम", "مہمان خانے کا غسل خانہ", "Gästehausbad", "Banheiro da Pousada", "Kamar Mandi Tamu")
        DoorId.GENERATOR_ROOM_DOOR -> pick(lang, "باب غرفة المولد الضخم", "Generator Room Door", "Porte Salle Générateur", "Jeneratör Odası Kapısı", "در اتاق ژنراتور", "Puerta del Generador", "发电机房门", "Дверь генераторной", "발전기실 문", "発電機室の扉", "Porta Generatore", "जनरेटर कक्ष द्वार", "جنریٹر کمرے کا دروازہ", "Generatorraumtür", "Porta do Gerador", "Pintu Ruang Generator")
        DoorId.BETA_SUB_BASEMENT_DOOR -> pick(lang, "بوابة السرداب العميق (البيتا)", "Deep Crypt Tomb (Beta)", "Tombe de la Crypte (Bêta)", "Derin Mahzen (Beta)", "در سرداب عمیق (بتا)", "Tumba Cripta (Beta)", "深层地穴门（测试版）", "Гробница склепа (Бета)", "심층 납골당 (베타)", "深層墓所（ベータ）", "Tomba Cripta (Beta)", "गहरा तहखाना (बीटा)", "گہرا سرداب (بیٹا)", "Tiefe Gruft (Beta)", "Tumba da Cripta (Beta)", "Makam Bawah Tanah (Beta)")
        DoorId.BETA_GUEST_SUITE_DOOR -> pick(lang, "الجناح الفاخر (البيتا)", "Luxury Suite (Beta)", "Suite de Luxe (Bêta)", "Lüks Süit (Beta)", "سوئیت لوکس (بتا)", "Suite de Lujo (Beta)", "豪华套房（测试版）", "Люкс-номер (Бета)", "특실 (베타)", "特別スイート（ベータ）", "Suite di Lusso (Beta)", "लक्ज़री सुइट (बीटा)", "شاہی کمرہ (بیٹا)", "Luxus-Suite (Beta)", "Suíte de Luxo (Beta)", "Suite Mewah (Beta)")
        DoorId.START_BEDROOM_DOOR -> pick(lang, "باب غرفة النوم", "Bedroom Door", "Porte Chambre", "Yatak Odası", "در اتاق خواب", "Puerta Dormitorio", "卧室门", "Дверь спальни", "침실 문", "寝室の扉", "Porta Camera", "शयनकक्ष द्वार", "بیڈروم کا دروازہ", "Schlafzimmertür", "Porta Quarto", "Pintu Kamar Tidur")
        DoorId.PIANO_ROOM_DOOR -> pick(lang, "باب غرفة البيانو", "Piano Room Door", "Porte Salon Piano", "Piyano Odası", "در اتاق پیانو", "Sala de Piano", "钢琴房门", "Комната с пианино", "피아노실 문", "ピアノ室の扉", "Sala Pianoforte", "पियानो कक्ष", "پیانو روم دروازہ", "Klavierzimmer", "Sala do Piano", "Ruang Piano")
        DoorId.FIREPLACE_ROOM_DOOR -> pick(lang, "باب غرفة المدفأة", "Fireplace Room Door", "Porte Cheminée", "Şömine Odası", "در اتاق شومینه", "Sala Chimenea", "壁炉厅门", "Каминный зал", "벽난로실 문", "暖炉室の扉", "Sala Camino", "चिमनी कक्ष", "آتش دان کمرہ", "Kaminzimmer", "Sala da Lareira", "Ruang Perapian")
        DoorId.DINING_A_DOOR -> pick(lang, "باب غرفة الطعام A", "Dining Room A", "Salle à Manger A", "Yemek Odası A", "سالن غذاخوری A", "Comedor A", "A餐厅门", "Столовая A", "식당 A 문", "食堂Aの扉", "Sala Pranzo A", "भोजन कक्ष A", "ڈائننگ روم A", "Speisesaal A", "Refeitório A", "Ruang Makan A")
        DoorId.DINING_B_DOOR -> pick(lang, "باب غرفة الطعام B", "Dining Room B", "Salle à Manger B", "Yemek Odası B", "سالن غذاخوری B", "Comedor B", "B餐厅门", "Столовая B", "식당 B 문", "食堂Bの扉", "Sala Pranzo B", "भोजन कक्ष B", "ڈائننگ روم B", "Speisesaal B", "Refeitório B", "Ruang Makan B")
        DoorId.STORAGE_B_DOOR -> pick(lang, "باب المخزن الصغير B", "Small Storage B", "Petite Réserve B", "Küçük Depo B", "انبار کوچک B", "Almacén B", "B号小储藏室", "Малый склад B", "작은 창고 B", "小倉庫Bの扉", "Deposito B", "छोटा स्टोर B", "چھوٹا اسٹور B", "Kleines Lager B", "Depósito B", "Gudang Kecil B")
        DoorId.F2_BEDROOM_WEST_DOOR -> pick(lang, "غرفة النوم الغربية", "West Bedroom Door", "Chambre Ouest", "Batı Yatak Odası", "اتاق خواب غربی", "Dormitorio Oeste", "西卧室门", "Западная спальня", "서쪽 침실 문", "西寝室の扉", "Camera Ovest", "पश्चिमी शयनकक्ष", "مغربی بیڈروم", "Westschlafzimmer", "Quarto Oeste", "Kamar Barat")
        DoorId.F2_BEDROOM_EAST_DOOR -> pick(lang, "غرفة النوم الشرقية", "East Bedroom Door", "Chambre Est", "Doğu Yatak Odası", "اتاق خواب شرقی", "Dormitorio Este", "东卧室门", "Восточная спальня", "동쪽 침실 문", "東寝室の扉", "Camera Est", "पूर्वी शयनकक्ष", "مشرقی بیڈروم", "Ostschlafzimmer", "Quarto Leste", "Kamar Timur")
        DoorId.ANNEX_FRONT_DOOR -> pick(lang, "باب المبنى الخارجي", "Annex Entrance", "Entrée Annexe", "Ek Bina Girişi", "ورودی ساختمان بیرونی", "Entrada Anexo", "附属建筑入口", "Вход в пристройку", "별관 입구", "別棟の玄関", "Ingresso Dependance", "बाहरी भवन द्वार", "بیرونی عمارت کا دروازہ", "Nebengebäude-Eingang", "Entrada do Anexo", "Pintu Gedung Luar")
        DoorId.ANNEX_WORKER_1_DOOR -> pick(lang, "غرفة العمال #1", "Workers' Room #1", "Salle Ouvriers #1", "İşçi Odası #1", "اتاق کارگران ۱", "Cuarto Obreros #1", "1号工人房", "Комната рабочих 1", "일꾼 방 #1", "作業員室 #1", "Stanza Operai #1", "मजदूर कक्ष #1", "مزدور کمرہ 1", "Arbeiterzimmer 1", "Quarto Operários #1", "Kamar Pekerja #1")
        DoorId.ANNEX_WORKER_2_DOOR -> pick(lang, "غرفة العمال #2", "Workers' Room #2", "Salle Ouvriers #2", "İşçi Odası #2", "اتاق کارگران ۲", "Cuarto Obreros #2", "2号工人房", "Комната рабочих 2", "일꾼 방 #2", "作業員室 #2", "Stanza Operai #2", "मजदूर कक्ष #2", "مزدور کمرہ 2", "Arbeiterzimmer 2", "Quarto Operários #2", "Kamar Pekerja #2")
        DoorId.ANNEX_GUEST_1_DOOR -> pick(lang, "غرفة الضيوف #1", "Guest Room #1", "Chambre #1", "Misafir Odası #1", "اتاق مهمان ۱", "Habitación #1", "1号客房", "Гостевая #1", "객실 #1", "客室 #1", "Camera Ospiti #1", "अतिथि कक्ष #1", "مہمان کمرہ 1", "Gästezimmer 1", "Quarto #1", "Kamar Tamu #1")
        DoorId.ANNEX_GUEST_2_DOOR -> pick(lang, "غرفة الضيوف #2", "Guest Room #2", "Chambre #2", "Misafir Odası #2", "اتاق مهمان ۲", "Habitación #2", "2号客房", "Гостевая #2", "객실 #2", "客室 #2", "Camera Ospiti #2", "अतिथि कक्ष #2", "مہمان کمرہ 2", "Gästezimmer 2", "Quarto #2", "Kamar Tamu #2")
        DoorId.ANNEX_LOCKED_DOOR -> pick(lang, "غرفة مغلقة", "Locked Room", "Pièce Verrouillée", "Kilitli Oda", "اتاق قفل‌شده", "Cuarto Cerrado", "上锁房间", "Запертая комната", "잠긴 방", "施錠された部屋", "Stanza Chiusa", "बंद कक्ष", "بند کمرہ", "Verschlossener Raum", "Sala Trancada", "Ruang Terkunci")
        DoorId.ELECTRIC_FENCE_GATE -> pick(lang, "السياج الكهربائي", "Electric Fence", "Clôture Électrique", "Elektrikli Çit", "حصار برقی", "Cerca Eléctrica", "电网大门", "Электрозабор", "전기 울타리", "電気柵", "Recinzione Elettrica", "विद्युत बाड़", "برقی باڑ", "Elektrozaun", "Cerca Elétrica", "Pagar Listrik")
        DoorId.MAIN_ENTRANCE_DOOR -> pick(lang, "المدخل الرئيسي للقصر", "Main Entrance Door", "Entrée Principale", "Ana Giriş Kapısı", "ورودی اصلی عمارت", "Puerta Principal", "庄园正门", "Главный вход", "정문", "正面玄関", "Ingresso Principale", "मुख्य प्रवेश द्वार", "مرکزی دروازہ", "Haupteingang", "Entrada Principal", "Pintu Masuk Utama")
        DoorId.BIG_CLOSET_DOOR -> pick(lang, "باب الخزان الكبير", "Big Closet Door", "Porte Grand Placard", "Büyük Dolap Kapısı", "در انبار بزرگ", "Puerta Armario Grande", "大储藏柜门", "Дверь большой кладовой", "큰 벽장 문", "大クローゼットの扉", "Porta Grande Ripostiglio", "बड़ी अलमारी द्वार", "بڑی الماری کا دروازہ", "Große Schranktür", "Porta Armário Grande", "Pintu Lemari Besar")
        DoorId.LIVING_ROOM_DOOR -> pick(lang, "باب غرفة الجلوس", "Living Room Door", "Porte du Salon", "Oturma Odası Kapısı", "در اتاق نشیمن", "Puerta Sala de Estar", "客厅门", "Дверь гостиной", "거실 문", "居間の扉", "Porta Soggiorno", "बैठक कक्ष द्वार", "دیوان خانہ دروازہ", "Wohnzimmertür", "Porta Sala de Estar", "Pintu Ruang Tamu")
        DoorId.STABLE_FRONT_DOOR -> pick(lang, "باب اصطبل الأحصنة", "Horse Stable Door", "Porte de l'Écurie", "At Ahırı Kapısı", "در اصطبل اسب‌ها", "Puerta del Establo", "马厩大门", "Дверь конюшни", "마구간 문", "馬小屋の扉", "Porta Scuderia", "अस्तबल द्वार", "اصطبل کا دروازہ", "Pferdestalltür", "Porta do Estábulo", "Pintu Kandang Kuda")
        DoorId.F2_STUDY_DOOR -> pick(lang, "باب المكتبة وغرفة الدراسة", "Library & Study Door", "Porte Bibliothèque & Étude", "Kütüphane ve Çalışma Odası", "در کتابخانه و اتاق مطالعه", "Puerta Biblioteca y Estudio", "图书馆与书房门", "Дверь библиотеки и кабинета", "도서관 및 서재 문", "図書館・書斎の扉", "Porta Biblioteca e Studio", "पुस्तकालय व अध्ययन द्वार", "لائبریری اور اسٹڈی دروازہ", "Bibliothek- & Studiertür", "Porta Biblioteca e Estudo", "Pintu Perpustakaan & Belajar")
        DoorId.F2_BATHROOM_DOOR -> pick(lang, "باب حمام الطابق الثاني", "Upper Bathroom Door", "Porte Salle de Bain 2e", "Üst Kat Banyo Kapısı", "در حمام طبقه دوم", "Puerta Baño Superior", "二楼浴室门", "Дверь ванной (2 эт.)", "2층 욕실 문", "2階浴室の扉", "Porta Bagno Superiore", "ऊपरी बाथरूम द्वार", "اوپری غسل خانہ دروازہ", "Oberes Badezimmer", "Porta Banheiro Superior", "Pintu Kamar Mandi Atas")
        DoorId.F2_HOBBIES_DOOR -> pick(lang, "باب غرفة الهوايات والعمل", "Hobbies & Work Room Door", "Porte Atelier et Loisirs", "Hobi ve Çalışma Odası", "در اتاق سرگرمی و کار", "Puerta Taller y Aficiones", "爱好与工作室门", "Дверь мастерской", "취미 및 작업실 문", "趣味・作業室の扉", "Porta Stanza Hobby", "शौक व कार्य कक्ष द्वार", "شوق اور ورک روم دروازہ", "Hobby- & Werkraumtür", "Porta Oficina e Hobbies", "Pintu Ruang Hobi & Kerja")
        DoorId.F2_LARGE_STORAGE_DOOR -> pick(lang, "باب غرفة التخزين الكبيرة", "Large Storage Room Door", "Porte Grande Réserve", "Büyük Depo Odası Kapısı", "در اتاق انبار بزرگ", "Puerta Gran Almacén", "大储藏室门", "Дверь большой кладовой", "대형 창고 문", "大倉庫の扉", "Porta Grande Deposito", "बड़ा भंडार कक्ष द्वार", "بڑے اسٹور روم کا دروازہ", "Großer Lagerraum", "Porta Grande Depósito", "Pintu Ruang Gudang Besar")
    }

    fun furnitureKindName(lang: GameLanguage, kind: FurnitureKind): String = when (kind) {
        FurnitureKind.DRAWER -> pick(lang, "درج خشبي", "Wooden Drawer", "Tiroir", "Çekmece", "کشو", "Cajón", "抽屉", "Ящик", "서랍", "引き出し", "Cassetto", "दराज", "دراز", "Schublade", "Gaveta", "Laci")
        FurnitureKind.CABINET -> pick(lang, "خزانة خشبية", "Cabinet", "Armoire", "Dolap", "کمد", "Armario", "柜子", "Шкаф", "캐비닛", "戸棚", "Armadietto", "अलमारी", "الماری", "Schrank", "Armário", "Lemari")
        FurnitureKind.CHEST -> pick(lang, "صندوق خشبي", "Chest", "Coffre", "Sandık", "صندوق", "Cofre", "木箱", "Сундук", "상자", "宝箱", "Baule", "संदूक", "صندوق", "Truhe", "Baú", "Peti")
        FurnitureKind.SAFE -> pick(lang, "الخزنة الحديدية", "Iron Safe", "Coffre-fort", "Demir Kasa", "گاوصندوق آهنی", "Caja Fuerte", "铁保险箱", "Сейф", "철제 금고", "鉄の金庫", "Cassaforte", "लोहे की तिजोरी", "آہنی تجوری", "Stahltresor", "Cofre de Ferro", "Brankas Besi")
        FurnitureKind.RED_SAFE -> pick(lang, "الخزنة الحمراء", "Red Safe", "Coffre Rouge", "Kırmızı Kasa", "گاوصندوق قرمز", "Caja Fuerte Roja", "红色保险箱", "Красный сейф", "붉은 금고", "赤い金庫", "Cassaforte Rossa", "लाल तिजोरी", "سرخ تجوری", "Roter Tresor", "Cofre Vermelho", "Brankas Merah")
        FurnitureKind.BLUE_SAFE -> pick(lang, "الخزنة الزرقاء", "Blue Safe", "Coffre Bleu", "Mavi Kasa", "گاوصندوق آبی", "Caja Fuerte Azul", "蓝色保险箱", "Синий сейф", "파란 금고", "青い金庫", "Cassaforte Blu", "नीली तिजोरी", "نیلی تجوری", "Blauer Tresor", "Cofre Azul", "Brankas Biru")
        FurnitureKind.GREEN_SAFE -> pick(lang, "الخزنة الخضراء", "Green Safe", "Coffre Vert", "Yeşil Kasa", "گاوصندوق سبز", "Caja Fuerte Verde", "绿色保险箱", "Зелёный сейф", "초록 금고", "緑の金庫", "Cassaforte Verde", "हरी तिजोरी", "سبز تجوری", "Grüner Tresor", "Cofre Verde", "Brankas Hijau")
        FurnitureKind.BOOKSHELF_SECRET -> pick(lang, "رف كتب سري", "Secret Bookshelf", "Bibliothèque Secrète", "Gizli Kitaplık", "قفسه کتاب مخفی", "Estantería Secreta", "秘密书架", "Тайный шкаф", "비밀 책장", "秘密の本棚", "Libreria Segreta", "गुप्त किताबों की अलमारी", "خفیہ کتابوں کی الماری", "Geheimregal", "Estante Secreta", "Rak Buku Rahasia")
        FurnitureKind.LAB_APPARATUS -> pick(lang, "أجهزة المعمل", "Lab Apparatus", "Appareil Labo", "Lab Cihazları", "تجهیزات آزمایشگاه", "Aparatos de Lab", "实验装置", "Приборы лаб.", "실험 장치", "実験器具", "Strumenti Lab", "प्रयोगशाला उपकरण", "لیب کے آلات", "Laborgeräte", "Aparelhos Lab", "Alat Lab")
        FurnitureKind.NOTE_STAND -> pick(lang, "مخطوطة القصر", "Palace Note", "Manuscrit", "Not", "یادداشت قصر", "Nota", "宫殿笔记", "Записка", "저택 기록", "屋敷の手記", "Nota", "नोट", "تحریر", "Notiz", "Nota", "Catatan")
        FurnitureKind.ALPHA2_SIGN -> pick(lang, "لافتة الطابق الثالث", "Third Floor Plaque", "Plaque 3e Étage", "3. Kat Tabelası", "تابلوی طبقه سوم", "Placa 3er Piso", "三楼告示牌", "Табличка 3-го этажа", "3층 안내판", "3階プレート", "Targa 3° Piano", "तीसरी मंजिल पट्टिका", "تیسری منزل تختی", "3.-Stock-Schild", "Placa 3º Andar", "Papan Lantai 3")
        FurnitureKind.RECORD_PLAYER -> pick(lang, "جهاز تشغيل الأسطوانات", "Gramophone Player", "Gramophone", "Gramofon", "گرامافون قدیمی", "Gramófono", "留声机装置", "Граммофон", "축음기 장치", "蓄音機プレーヤー", "Grammofono", "ग्रामोफोन प्लेयर", "گراموفون پلیئر", "Grammophon", "Gramofone", "Pemutar Piringan")
        FurnitureKind.CLUE_PAINTING -> pick(lang, "لوحة جدارية معلّقة", "Wall Painting", "Tableau Mural", "Duvar Tablosu", "تابلوی دیواری", "Cuadro de Pared", "壁画", "Картина на стене", "벽화 액자", "壁の絵画", "Dipinto Murale", "दीवार की पेंटिंग", "دیوار کی تصویر", "Wandgemälde", "Quadro na Parede", "Lukisan Dinding")
        FurnitureKind.LAB_SAFE -> pick(lang, "خزنة معمل العالم", "Lab Iron Safe", "Coffre du Labo", "Lab Kasası", "گاوصندوق آزمایشگاه", "Caja Fuerte Lab", "实验室铁保险箱", "Сейф лаборатории", "실험실 철제 금고", "実験室の金庫", "Cassaforte del Lab", "प्रयोगशाला तिजोरी", "لیب کی تجوری", "Labortresor", "Cofre do Laboratório", "Brankas Lab")
        FurnitureKind.LANTERN_TABLE -> pick(lang, "طاولة استدعاء الفانوس", "Lantern Altar Table", "Table de la Lanterne", "Fener Masası", "میز فانوس", "Mesa de la Linterna", "神灯召唤桌", "Стол фонаря", "랜턴 제단 테이블", "ランタンの台座", "Tavolo della Lanterna", "लालटेन मेज़", "فانوس کی میز", "Laternentisch", "Mesa da Lanterna", "Meja Lentera")
        FurnitureKind.GENIE_NPC -> pick(lang, "مارد الفانوس", "Genie of the Lantern", "Génie de la Lanterne", "Fener Cini", "غول فانوس", "Genio de la Linterna", "神灯精灵", "Джинн Фонаря", "랜턴의 지니", "ランタンの魔人", "Genio della Lanterna", "लालटेन का जिन्न", "فانوس کا جن", "Flaschengeist", "Gênio da Lanterna", "Jin Lentera")
        FurnitureKind.BETA_DOOR_SIGN -> pick(lang, "بوابة إصدار البيتا", "Beta Release Gate", "Porte Version Bêta", "Beta Sürüm Kapısı", "دروازه نسخه بتا", "Puerta Versión Beta", "测试版大门", "Дверь Бета-версии", "베타 버전 문", "ベータ版の扉", "Porta Versione Beta", "बीटा संस्करण द्वार", "بیٹا ورژن دروازہ", "Beta-Version-Tor", "Porta Versão Beta", "Gerbang Versi Beta")
        FurnitureKind.SECURITY_CONSOLE -> pick(lang, "شاشات غرفة المراقبة", "Surveillance Console", "Console de Surveillance", "Güvenlik Konsolu", "پنل مانیتورینگ", "Consola de Vigilancia", "监控控制台", "Пульт наблюдения", "감시 모니터 콘솔", "監視コンソール", "Console Sorveglianza", "निगरानी कंसोल", "نگرانی کنسول", "Überwachungskonsole", "Console de Vigilância", "Konsol Pengawasan")
        FurnitureKind.ELECTRIC_BREAKER_BOX -> pick(lang, "لوحة قواطع الكهرباء", "Breaker Box", "Boîtier Électrique", "Sigorta Panosu", "جعبه فیوز برق", "Caja de Interruptores", "高压配电箱", "Электрощиток", "전력 차단기함", "配電盤ボックス", "Quadro Elettrico", "ब्रेकर बॉक्स", "بجلی بریکر باکس", "Schaltkasten", "Caixa de Disjuntores", "Kotak Pemutus Arus")
        FurnitureKind.GIANT_GENERATOR -> pick(lang, "المولد الضخم الخارجي", "Massive Generator", "Générateur Géant", "Dev Jeneratör", "ژنراتور غول‌پیکر", "Generador Gigante", "巨型发电机", "Огромный генератор", "대형 발전기", "巨大発電機", "Generatore Gigante", "विशाल जनरेटर", "دیوہیکل جنریٹر", "Riesengenerator", "Gerador Gigante", "Generator Raksasa")
        FurnitureKind.FILING_CABINET -> pick(lang, "خزانة ملفات حديدية", "Filing Cabinet", "Classeur Métallique", "Dosya Dolabı", "کمد پرونده فلزی", "Archivador", "档案文件柜", "Картотечный шкаф", "철제 서류함", "ファイリングキャビネット", "Schedario", "फ़ाइल कैबिनेट", "فائل کیبنٹ", "Aktenschrank", "Arquivo de Aço", "Lemari Arsip")
    }

    fun wardrobeName(lang: GameLanguage): String =
        pick(lang, "الخزانة", "Wardrobe", "Armoire", "Gardırop", "کمد لباس", "Armario", "衣柜", "Шкаф", "옷장", "クローゼット", "Armadio", "अलमारी", "الماری", "Kleiderschrank", "Guarda-roupa", "Lemari Pakaian")

    fun roomName(lang: GameLanguage, key: String): String = when (key) {
        "mine_tunnel" -> pick(lang, "نفق المنجم المظلم", "Dark Mine Tunnel", "Tunnel de la Mine", "Karanlık Maden Tüneli", "تونل تاریک معدن", "Túnel de la Mina", "黑暗矿洞", "Тёмная шахта", "어두운 광산 터널", "暗い鉱山トンネル", "Tunnel della Miniera", "अंधेरी खान सुरंग", "تاریک کان سرنگ", "Dunkler Minentunnel", "Túnel da Mina", "Terowongan Tambang")
        "mine_control" -> pick(lang, "غرفة تحكم المنجم", "Mine Control Room", "Salle de Contrôle", "Maden Kontrol Odası", "اتاق کنترل معدن", "Sala de Control", "矿洞控制室", "Диспетчерская шахты", "광산 제어실", "鉱山制御室", "Sala Controllo", "खान नियंत्रण कक्ष", "کان کنٹرول روم", "Minen-Kontrollraum", "Sala de Controle", "Ruang Kontrol Tambang")
        "scientist_lab" -> pick(lang, "معمل العالم المجنون", "Mad Scientist's Lab", "Labo du Savant Fou", "Çılgın Bilim Labı", "آزمایشگاه دانشمند", "Laboratorio Loco", "疯狂实验室", "Лаборатория учёного", "미친 과학자 실험실", "狂気の実験室", "Laboratorio", "पागल वैज्ञानिक की लैब", "سائنسدان کی لیب", "Labor des Forschers", "Laboratório", "Lab Ilmuwan Gila")
        "cell_1" -> pick(lang, "الزنزانة الأولى", "Prison Cell #1", "Cellule n°1", "Hücre #1", "سلول زندان ۱", "Celda #1", "1号牢房", "Камера №1", "1번 감방", "第1独房", "Cella #1", "जेल कोठरी #1", "قیدخانہ سیل 1", "Gefängniszelle 1", "Cela #1", "Sel Penjara #1")
        "cell_2" -> pick(lang, "الزنزانة الثانية", "Prison Cell #2", "Cellule n°2", "Hücre #2", "سلول زندان ۲", "Celda #2", "2号牢房", "Камера №2", "2번 감방", "第2独房", "Cella #2", "जेल कोठरी #2", "قیدخانہ سیل 2", "Gefängniszelle 2", "Cela #2", "Sel Penjara #2")
        "workers_room" -> pick(lang, "غرفة العمال والمعدات", "Workers' Quarters", "Quartier des Ouvriers", "İşçi Odası", "اتاق کارگران", "Cuarto de Obreros", "工人工具室", "Комната рабочих", "일꾼 숙소", "作業員室", "Stanza Operai", "मजदूर कक्ष", "مزدوروں کا کمرہ", "Arbeiterquartier", "Quarto dos Operários", "Ruang Pekerja")
        "secondary_quarters" -> pick(lang, "غرف الخدم", "Servants' Quarters", "Chambres des Serviteurs", "Hizmetçi Odaları", "اتاق خدمتکاران", "Cuarto de Sirvientes", "仆人宿舍", "Комнаты слуг", "하인 숙소", "使用人部屋", "Alloggi Servitori", "नौकरों का कक्ष", "ملازمین کے کمرے", "Dienerquartier", "Quarto dos Servos", "Ruang Pelayan")
        "iron_storage" -> pick(lang, "مخزن القبو الحديدي", "Iron Cellar Storage", "Entrepôt en Fer", "Demir Bodrum Deposu", "انبار آهنی زیرزمین", "Almacén de Hierro", "地下铁储藏室", "Железный склад", "철제 지하 창고", "地下鉄倉庫", "Deposito di Ferro", "लोहे का तहखाना", "آہنی تہہ خانہ", "Eisenspeicher", "Depósito de Ferro", "Gudang Besi")
        "stairs_main" -> pick(lang, "درج الطابق الرئيسي", "Main Floor Stairs", "Escalier Principal", "Ana Kat Merdiveni", "پله طبقه اصلی", "Escaleras Principales", "通往一楼楼梯", "Лестница на 1 этаж", "1층 계단", "1階への階段", "Scale Principali", "मुख्य मंजिल सीढ़ियाँ", "مرکزی منزل سیڑھیاں", "Haupttreppe", "Escada Principal", "Tangga Utama")
        "basement_hall" -> pick(lang, "ممرات الطابق السفلي", "Basement Corridors", "Couloirs du Sous-sol", "Bodrum Koridorları", "راهروهای زیرزمین", "Pasillos del Sótano", "地下室走廊", "Коридоры подвала", "지하실 복도", "地下の廊下", "Corridoi Seminterrato", "तहखाना गलियारा", "تہہ خانہ راہداری", "Kellerkorridor", "Corredor do Porão", "Lorong Bawah Tanah")
        "garden" -> pick(lang, "الحديقة الخلفية الكبيرة", "Moonlit Backyard Garden", "Grand Jardin Lunaire", "Ay Işıklı Arka Bahçe", "باغ پشتی بزرگ", "Jardín Trasero", "月光后花园", "Лунный сад", "달빛 뒷정원", "月夜の裏庭", "Giardino Lunare", "चांदनी पिछला बगीचा", "چاندنی پچھلا باغ", "Mondscheingarten", "Jardim dos Fundos", "Taman Belakang")
        "west_library" -> pick(lang, "المكتبة الغربية الضخمة", "Grand West Library", "Bibliothèque Ouest", "Büyük Batı Kütüphanesi", "کتابخانه بزرگ غربی", "Gran Biblioteca Oeste", "西大图书馆", "Западная библиотека", "서쪽 대도서관", "西大図書館", "Grande Biblioteca Ovest", "पश्चिमी महापुस्तकालय", "مغربی بڑی لائبریری", "Große Westbibliothek", "Biblioteca Oeste", "Perpustakaan Barat")
        "east_library" -> pick(lang, "المكتبة الشرقية الضخمة", "Grand East Library", "Bibliothèque Est", "Büyük Doğu Kütüphanesi", "کتابخانه بزرگ شرقی", "Gran Biblioteca Este", "东大图书馆", "Восточная библиотека", "동쪽 대도서관", "東大図書館", "Grande Biblioteca Est", "पूर्वी महापुस्तकालय", "مشرقی بڑی لائبریری", "Große Ostbibliothek", "Biblioteca Leste", "Perpustakaan Timur")
        "lounge" -> pick(lang, "جلسة الاستراحة", "Sitting Lounge", "Salon de Repos", "Dinlenme Salonu", "سالن نشیمن", "Salón de Descanso", "休息厅", "Гостиная", "휴게실", "ラウンジ", "Salotto", "विश्राम कक्ष", "آرام گاہ", "Aufenthaltsraum", "Sala de Estar", "Ruang Santai")
        "guest_east" -> pick(lang, "غرفة الضيوف الشرقية", "East Guest Room", "Chambre d'Hôtes Est", "Doğu Misafir Odası", "اتاق مهمان شرقی", "Habitación Este", "东客房", "Восточная гостевая", "동쪽 객실", "東客室", "Camera Ospiti Est", "पूर्वी अतिथि कक्ष", "مشرقی مہمان کمرہ", "Ost-Gästezimmer", "Quarto Hóspedes Leste", "Kamar Tamu Timur")
        "main_storage" -> pick(lang, "مخزن الطابق الرئيسي", "Main Floor Storage", "Réserve Principale", "Ana Kat Deposu", "انبار طبقه اصلی", "Almacén Principal", "一楼储藏室", "Главный склад", "1층 창고", "主倉庫", "Deposito Principale", "मुख्य भंडार कक्ष", "مرکزی اسٹور", "Hauptlager", "Depósito Principal", "Gudang Utama")
        "guest_west" -> pick(lang, "غرفة الضيوف الغربية", "West Guest Room", "Chambre d'Hôtes Ouest", "Batı Misafir Odası", "اتاق مهمان غربی", "Habitación Oeste", "西客房", "Западная гостевая", "서쪽 객실", "西客室", "Camera Ospiti Ovest", "पश्चिमी अतिथि कक्ष", "مغربی مہمان کمرہ", "West-Gästezimmer", "Quarto Hóspedes Oeste", "Kamar Tamu Barat")
        "bathroom" -> pick(lang, "الحمام", "Victorian Bathroom", "Salle de Bain", "Banyo", "حمام", "Baño", "浴室", "Ванная комната", "욕실", "浴室", "Bagno", "बाथरूम", "غسل خانہ", "Badezimmer", "Banheiro", "Kamar Mandi")
        "east_office" -> pick(lang, "المكتب الشرقي", "East Office", "Bureau Est", "Doğu Ofisi", "دفتر شرقی", "Oficina Este", "东办公室", "Восточный кабинет", "동쪽 사무실", "東事務室", "Ufficio Est", "पूर्वी कार्यालय", "مشرقی دفتر", "Ostbüro", "Escritório Leste", "Kantor Timur")
        "manager_office" -> pick(lang, "مكتب الإدارة (الخزنة)", "Manager's Office (Safe)", "Bureau Directeur (Coffre)", "Yönetici Ofisi (Kasa)", "دفتر مدیریت (گاوصندوق)", "Oficina Gerente (Caja)", "管理办公室（保险箱）", "Кабинет (Сейф)", "관리실 (금고)", "管理室（金庫）", "Ufficio (Cassaforte)", "प्रबंधक कार्यालय (तिजोरी)", "منیجر دفتر (تجوری)", "Direktorbüro (Tresor)", "Escritório (Cofre)", "Kantor Manajer (Brankas)")
        "stairs_kings" -> pick(lang, "درج طابق الملوك", "Kings' Floor Stairs", "Escalier des Rois", "Krallar Katı Merdiveni", "پله طبقه شاهان", "Escaleras de Reyes", "王者层楼梯", "Лестница королей", "왕의 층 계단", "王の階への階段", "Scale dei Re", "शाही सीढ़ियाँ", "شاہی سیڑھیاں", "Königstreppe", "Escada dos Reis", "Tangga Lantai Raja")
        "main_hall" -> pick(lang, "البهو الرئيسي", "Grand Main Hall", "Grand Hall", "Büyük Ana Salon", "تالار اصلی", "Gran Salón", "主大厅", "Главный зал", "그랜드 메인 홀", "大広間", "Salone Principale", "मुख्य हॉल", "مرکزی ہال", "Große Halle", "Salão Principal", "Aula Utama")
        "dining_west" -> pick(lang, "قاعة الطعام الغربية", "West Dining Hall", "Salle à Manger Ouest", "Batı Yemek Salonu", "سالن غذاخوری غربی", "Comedor Oeste", "西宴会厅", "Западная трапезная", "서쪽 연회장", "西大食堂", "Sala Pranzo Ovest", "पश्चिमी भोज कक्ष", "مغربی طعام خانہ", "West-Speisesaal", "Refeitório Oeste", "Ruang Makan Barat")
        "dining_center" -> pick(lang, "قاعة الطعام الوسطى", "Royal Banquet Hall", "Grande Salle de Banquet", "Kraliyet Yemek Salonu", "تالار ضیافت شاهی", "Gran Comedor Real", "皇家主宴会厅", "Королевская трапезная", "왕실 대연회장", "王室大食堂", "Salone Reale", "शाही भोज कक्ष", "شاہی ضیافت ہال", "Königlicher Speisesaal", "Salão de Banquetes", "Ruang Makan Kerajaan")
        "dining_east" -> pick(lang, "قاعة الطعام الشرقية", "East Dining Hall", "Salle à Manger Est", "Doğu Yemek Salonu", "سالن غذاخوری شرقی", "Comedor Este", "东宴会厅", "Восточная трапезная", "동쪽 연회장", "東大食堂", "Sala Pranzo Est", "पूर्वी भोज कक्ष", "مشرقی طعام خانہ", "Ost-Speisesaal", "Refeitório Leste", "Ruang Makan Timur")
        "royal_kitchen" -> pick(lang, "المطبخ الملكي", "Royal Kitchen", "Cuisine Royale", "Kraliyet Mutfağı", "آشپزخانه شاهی", "Cocina Real", "皇家厨房", "Королевская кухня", "왕실 주방", "王室厨房", "Cucina Reale", "शाही रसोई", "شاہی باورچی خانہ", "Königliche Küche", "Cozinha Real", "Dapur Kerajaan")
        "nosferatu_room" -> pick(lang, "غرفة نوسفراتو", "Nosferatu's Chamber", "Chambre de Nosferatu", "Nosferatu'nun Odası", "اتاق نوسفراتو", "Cámara de Nosferatu", "诺斯费拉图寝宫", "Покои Носферату", "노스페라투의 침실", "ノスフェラトゥの寝室", "Camera di Nosferatu", "नोस्फेरातु का कक्ष", "نوسفراتو کا کمرہ", "Nosferatus Gemach", "Câmara de Nosferatu", "Kamar Nosferatu")
        "assistant_room" -> pick(lang, "غرفة مساعد نوسفراتو", "Assistant's Chamber", "Chambre de l'Assistant", "Yardımcının Odası", "اتاق دستیار", "Cámara del Asistente", "老助手房间", "Комната помощника", "조수의 방", "助手の部屋", "Camera Assistente", "सहायक का कक्ष", "معاون کا کمرہ", "Gehilfenkammer", "Quarto do Assistente", "Kamar Asisten")
        "defense_room" -> pick(lang, "غرفة الدفاع (الخزنة الحمراء)", "Defense Room (Red Safe)", "Salle Défense (Coffre Rouge)", "Savunma Odası (Kırmızı Kasa)", "اتاق دفاع (گاوصندوق قرمز)", "Sala Defensa (Caja Roja)", "防御室（红保险箱）", "Комната защиты (Сейф)", "방어실 (붉은 금고)", "防衛室（赤い金庫）", "Sala Difesa (Rossa)", "रक्षा कक्ष (लाल तिजोरी)", "دفاعی کمرہ (سرخ تجوری)", "Verteidigungsraum (Roter Tresor)", "Sala Defesa (Cofre)", "Ruang Pertahanan")
        "kings_gallery" -> pick(lang, "رواق الملوك الجنوبي", "South Royal Gallery", "Galerie Royale Sud", "Güney Kraliyet Galerisi", "رواق جنوبی شاهان", "Galería Real Sur", "南王者画廊", "Южная галерея", "남쪽 왕실 갤러리", "南王室ギャラリー", "Galleria Reale Sud", "दक्षिणी शाही गैलरी", "جنوبی شاہی گیلری", "Südliche Königsgalerie", "Galeria Real Sul", "Galeri Raja Selatan")
        "alpha2_stairs" -> pick(lang, "درج الطابق الثالث", "Third Floor Stairs", "Escalier 3e Étage", "3. Kat Merdiveni", "پله طبقه سوم", "Escaleras 3er Piso", "三楼楼梯", "Лестница на 3 этаж", "3층 계단", "3階への階段", "Scale 3° Piano", "तीसरी मंजिल सीढ़ियाँ", "تیسری منزل سیڑھیاں", "Treppe 3. Stock", "Escada 3º Andar", "Tangga Lantai 3")
        "third_floor_hall" -> pick(lang, "قاعة الأسطوانات (الطابق الثالث)", "Third Floor Disc Hall", "Salle des Disques (3e)", "Plak Salonu (3. Kat)", "تالار صفحه‌ها (طبقه ۳)", "Sala de Discos (3er Piso)", "三楼唱片厅", "Зал пластинок (3 эт.)", "3층 음반 홀", "3階レコード広間", "Sala Dischi (3°)", "डिस्क कक्ष (3 मंजिल)", "ریکارڈ ہال (تیسری منزل)", "Plattensaal (3. Stock)", "Salão de Discos (3º)", "Aula Piringan (Lantai 3)")
        "lower_genie_corridor" -> pick(lang, "الممر السفلي — قاعة المارد", "Lower Corridor — Genie Chamber", "Couloir Bas — Salle du Génie", "Alt Koridor — Cin Odası", "راهروی زیرین — تالار غول", "Pasillo Bajo — Cámara Genio", "下层密道 — 神灯殿", "Нижний коридор — Зал Джинна", "하층 복도 — 지니의 방", "下層廊下 — 魔人の間", "Corridoio Basso — Genio", "निचला गलियारा — जिन्न कक्ष", "نچلی راہداری — جن کا کمرہ", "Unterer Gang — Geistkammer", "Corredor Baixo — Gênio", "Lorong Bawah — Ruang Jin")
        "yellow_maze" -> pick(lang, "متاهة المصابيح الصفراء", "Yellow Lamp Maze", "Labyrinthe Jaune", "Sarı Lamba Labirenti", "هزارتوی زرد", "Laberinto Amarillo", "黄色明灯迷宫", "Жёлтый лабиринт", "노란 램프 미로", "黄色いランプ迷路", "Labirinto Giallo", "पीली भूलभुलैया", "پیلی بھول بھلیاں", "Gelbes Labyrinth", "Labirinto Amarelo", "Labirin Kuning")
        "dark_forest" -> pick(lang, "الغابة المظلمة (الجزء الثاني)", "The Dark Forest (Part 2)", "La Forêt Sombre (Partie 2)", "Karanlık Orman (Bölüm 2)", "جنگل تاریک (بخش ۲)", "El Bosque Oscuro (Parte 2)", "黑暗森林（第二部）", "Тёмный лес (Часть 2)", "어두운 숲 (파트 2)", "暗黒の森（パート2）", "Foresta Oscura (Parte 2)", "अंधेरा जंगल (भाग 2)", "تاریک جنگل (حصہ 2)", "Dunkler Wald (Teil 2)", "Floresta Sombria (Parte 2)", "Hutan Gelap (Bagian 2)")
        "garden_statues" -> pick(lang, "ساحة تماثيل نوسفراتو (الحديقة)", "Nosferatu Statue Courtyard", "Cour des Statues", "Nosferatu Heykel Bahçesi", "حیاط مجسمه‌های نوسفراتو", "Patio de Estatuas", "诺斯费拉图雕像花园", "Двор статуй Носферату", "노스페라투 석상 정원", "ノスフェラトゥ石像の庭", "Cortile delle Statue", "नोस्फेरातु प्रतिमा उद्यान", "نوسفراتو مجسمہ باغ", "Statuenhof", "Pátio das Estátuas", "Taman Patung Nosferatu")
        "sub_basement_crypt" -> pick(lang, "السرداب تحت السفلي", "Sub-Basement Crypt", "Crypte du Sous-sol", "Alt Mahzen", "سرداب زیرین", "Cripta Subterránea", "底层地下墓室", "Нижний склеп", "지하 납골당", "地下墓地の回廊", "Cripta Sotterranea", "निचला तहखाना", "زیر زمین سرداب", "Tiefe Gruft", "Cripta Subterrânea", "Ruang Bawah Tanah")
        "sub_basement_ossuary" -> pick(lang, "قاعة العظام بالسرداب", "Ossuary Bone Vault", "Ossuaire de la Crypte", "Kemik Mahzeni", "اتاق استخوان‌های سرداب", "Osario Subterráneo", "地穴骨骸殿", "Костница склепа", "유골 보관실", "納骨堂", "Ossario Sotterraneo", "अस्थि कक्ष", "ہڈیوں کا تہہ خانہ", "Beinhaus", "Ossuário da Cripta", "Kubah Tulang")
        "crypt_tomb" -> pick(lang, "ضريح السرداب المغلق", "Sealed Crypt Tomb", "Tombeau Scellé", "Mühürlü Mezar", "آرامگاه مهروموم‌شده", "Tumba Sellada", "封印墓室", "Запечатанная гробница", "봉인된 무덤", "封印された墓所", "Tomba Sigillata", "सीलबंद कब्र", "بند مزار", "Versiegeltes Grab", "Tumba Selada", "Makam Terkunci")
        "interrogation_room" -> pick(lang, "غرفة التحقيق", "Interrogation Room", "Salle d'Interrogatoire", "Sorgu Odası", "اتاق بازجویی", "Sala de Interrogatorio", "审讯室", "Комната допросов", "심문실", "尋問室", "Sala Interrogatori", "पूछताछ कक्ष", "تفتیشی کمرہ", "Verhörraum", "Sala de Interrogatório", "Ruang Interogasi")
        "prison_cell_1" -> pick(lang, "الزنزانة الأولى", "Prison Cell #1", "Cellule n°1", "Hücre #1", "سلول ۱", "Celda #1", "1号牢房", "Камера №1", "1번 감방", "第1独房", "Cella #1", "जेल कोठरी #1", "سیل 1", "Gefängniszelle 1", "Cela #1", "Sel #1")
        "prison_cell_2" -> pick(lang, "الزنزانة الثانية", "Prison Cell #2", "Cellule n°2", "Hücre #2", "سلول ۲", "Celda #2", "2号牢房", "Камера №2", "2번 감방", "第2独房", "Cella #2", "जेल कोठरी #2", "سیل 2", "Gefängniszelle 2", "Cela #2", "Sel #2")
        "stair_d" -> pick(lang, "درج السرداب العميق", "Sub-Basement Stairs", "Escalier de la Crypte", "Mahzen Merdiveni", "پله سرداب", "Escaleras Cripta", "通往地穴楼梯", "Лестница в склеп", "지하 납골당 계단", "地下墓地への階段", "Scale della Cripta", "तहखाना सीढ़ियाँ", "سرداب کی سیڑھیاں", "Grufttreppe", "Escada da Cripta", "Tangga Ruang Bawah")
        "backyard_garden" -> pick(lang, "الحديقة الخلفية وبوابة الجبل", "Backyard & Mountain Gate", "Jardin & Portail Montagne", "Arka Bahçe ve Dağ Kapısı", "باغ پشتی و دروازه کوه", "Jardín Trasero y Portón", "后花园与山门", "Задний двор и врата", "뒷정원 및 산문", "裏庭と山門", "Giardino Posteriore", "पिछला बगीचा", "پچھلا باغ", "Hinterhof & Bergtor", "Jardim dos Fundos", "Taman Belakang")
        "second_garden" -> pick(lang, "الحديقة الثانية (حديقة النافورة)", "Second Fountain Garden", "Second Jardin (Fontaine)", "İkinci Bahçe (Çeşme)", "باغ دوم (حوض فواره)", "Segundo Jardín (Fuente)", "第二花园（喷泉）", "Второй сад с фонтаном", "제2 정원 (분수대)", "第2庭園（噴水）", "Secondo Giardino", "दूसरा उद्यान (फव्वारा)", "دوسرا باغ (فوارہ)", "Zweiter Brunnengarten", "Segundo Jardim", "Taman Kedua (Air Mancur)")
        "generator_room" -> pick(lang, "غرفة المولد الضخم", "Massive Generator Room", "Salle du Générateur", "Dev Jeneratör Odası", "اتاق ژنراتور غول‌پیکر", "Sala del Generador", "巨型发电机房", "Зал генератора", "대형 발전기실", "巨大発電機室", "Sala Generatore", "विशाल जनरेटर कक्ष", "دیوہیکل جنریٹر روم", "Generatorhalle", "Sala do Gerador", "Ruang Generator Raksasa")
        "courtyard" -> pick(lang, "ساحة بيت الضيوف", "Guest House Courtyard", "Cour du Pavillon", "Misafirhane Avlusu", "حیاط مهمانسرا", "Patio del Hostal", "客房院落", "Двор флигеля", "별관 마당", "別館の中庭", "Cortile Dependance", "अतिथि गृह प्रांगण", "مہمان خانے کا صحن", "Gästehaus-Hof", "Pátio da Pousada", "Halaman Rumah Tamu")
        "guesthouse_suite" -> pick(lang, "جناح الضيوف الفاخر (بيتا)", "Luxury Guest Suite (Beta)", "Suite de Luxe (Bêta)", "Lüks Süit (Beta)", "سوئیت مهمان (بتا)", "Suite de Lujo (Beta)", "豪华套房（测试版）", "Люкс-номер (Бета)", "특실 (베타)", "特別スイート（ベータ）", "Suite di Lusso (Beta)", "लक्ज़री सुइट (बीटा)", "شاہی کمرہ (بیٹا)", "Luxus-Suite (Beta)", "Suíte de Luxo (Beta)", "Suite Mewah (Beta)")
        "guesthouse_reception" -> pick(lang, "استقبال بيت الضيوف", "Guest House Reception", "Réception du Pavillon", "Resepsiyon", "پذیرش مهمانسرا", "Recepción del Hostal", "客房前台", "Ресепшн флигеля", "별관 안내 데스크", "別館レセプション", "Reception Dependance", "अतिथि गृह स्वागत कक्ष", "مہمان خانہ استقبالیہ", "Gästehaus-Rezeption", "Recepção da Pousada", "Resepsionis Tamu")
        "guesthouse_workers" -> pick(lang, "غرفة عمال بيت الضيوف", "Guest House Staff Quarters", "Quartier du Personnel", "Çalışan Odası", "اتاق کارگران مهمانسرا", "Cuarto de Empleados", "客房员工宿舍", "Комната работников", "별관 일꾼 숙소", "別館の作業員室", "Alloggio Lavoratori", "कर्मचारी कक्ष", "ملازمین کا کمرہ", "Arbeiterzimmer", "Quarto dos Operários", "Kamar Pekerja Tamu")
        "guesthouse_room_1" -> pick(lang, "غرفة الضيوف #1", "Guest Room #1", "Chambre d'Hôtes #1", "Misafir Odası #1", "اتاق مهمان ۱", "Habitación #1", "1号客房", "Гостевая №1", "1번 객실", "客室 #1", "Camera Ospiti #1", "अतिथि कक्ष #1", "مہمان کمرہ 1", "Gästezimmer #1", "Quarto #1", "Kamar Tamu #1")
        "guesthouse_room_2" -> pick(lang, "غرفة الضيوف #2", "Guest Room #2", "Chambre d'Hôtes #2", "Misafir Odası #2", "اتاق مهمان ۲", "Habitación #2", "2号客房", "Гостевая №2", "2번 객실", "客室 #2", "Camera Ospiti #2", "अतिथि कक्ष #2", "مہمان کمرہ 2", "Gästezimmer #2", "Quarto #2", "Kamar Tamu #2")
        "guesthouse_bathroom" -> pick(lang, "حمام بيت الضيوف", "Guest House Bathroom", "Salle de Bain Pavillon", "Misafirhane Banyosu", "حمام مهمانسرا", "Baño del Hostal", "客房浴室", "Ванная флигеля", "별관 욕실", "別館の浴室", "Bagno Dependance", "अतिथि बाथरूम", "مہمان خانہ غسل خانہ", "Gästehausbad", "Banheiro da Pousada", "Kamar Mandi Tamu")
        "guesthouse_hall" -> pick(lang, "ممر بيت الضيوف", "Guest House Corridor", "Couloir du Pavillon", "Misafirhane Koridoru", "راهروی مهمانسرا", "Pasillo del Hostal", "客房走廊", "Коридор флигеля", "별관 복도", "別館の廊下", "Corridoio Dependance", "अतिथि गृह गलियारा", "مہمان خانہ راہداری", "Gästehausflur", "Corredor da Pousada", "Lorong Rumah Tamu")
        "grand_library" -> pick(lang, "المكتبة الكبرى", "Grand Manor Library", "Grande Bibliothèque", "Büyük Kütüphane", "کتابخانه بزرگ قصر", "Gran Biblioteca", "庄园大图书馆", "Большая библиотека", "저택 대도서관", "大図書館", "Grande Biblioteca", "महापुस्तकालय", "بڑی لائبریری", "Große Bibliothek", "Grande Biblioteca", "Perpustakaan Agung")
        "records_room" -> pick(lang, "غرفة السجلات", "Records Room", "Salle des Archives", "Kayıt Odası", "اتاق اسناد و سوابق", "Sala de Archivos", "档案记录室", "Архив особняка", "기록 보관실", "記録室", "Archivio Storico", "अभिलेख कक्ष", "ریکارڈ کمرہ", "Archivraum", "Sala de Arquivos", "Ruang Arsip")
        "surveillance_room" -> pick(lang, "غرفة المراقبة", "Surveillance Room", "Salle de Surveillance", "Gözetim Odası", "اتاق دوربین‌های مداربسته", "Sala de Vigilancia", "安全监控室", "Пост наблюдения", "보안 감시실", "監視ルーム", "Sala Sorveglianza", "निगरानी कक्ष", "نگرانی کمرہ", "Überwachungsraum", "Sala de Vigilância", "Ruang Pengawasan")
        "east_foyer" -> pick(lang, "الرواق الشرقي للحديقة", "East Garden Foyer", "Foyer Jardin Est", "Doğu Bahçe Holü", "ورودی باغ شرقی", "Vestíbulo Este", "东花园前厅", "Восточное фойе", "동쪽 정원 현관", "東庭園ホール", "Atrio Est", "पूर्वी लॉबी", "مشرقی برآمدہ", "Ostfoyer", "Saguão Leste", "Serambi Timur")
        "sitting_lounge" -> pick(lang, "صالة الاستراحة", "Sitting Lounge", "Salon de Repos", "Dinlenme Salonu", "سالن استراحت", "Salón de Descanso", "休息客厅", "Гостиная", "휴게 라운지", "応接ラウンジ", "Salotto", "बैठक कक्ष", "آرام گاہ", "Salon", "Sala de Estar", "Ruang Tamu")
        "grand_main_hall" -> pick(lang, "البهو الرئيسي للقصر", "Grand Atrium Hall", "Grand Atrium", "Büyük Ana Hol", "تالار بزرگ قصر", "Gran Atrio Principal", "庄园主大厅", "Главный атриум", "그랜드 아트리움", "大アトリウム", "Grande Atrio", "मुख्य अलिंद", "مرکزی ہال", "Großes Atrium", "Grande Átrio", "Aula Utama")
        "west_dining" -> pick(lang, "قاعة الطعام الغربية", "West Dining Hall", "Salle à Manger Ouest", "Batı Yemek Salonu", "سالن غذاخوری غربی", "Comedor Oeste", "西宴会厅", "Западная столовая", "서쪽 연회장", "西食堂", "Sala Pranzo Ovest", "पश्चिमी भोज कक्ष", "مغربی ڈائننگ ہال", "West-Speisesaal", "Refeitório Oeste", "Ruang Makan Barat")
        "royal_dining" -> pick(lang, "قاعة المآدب الملكية", "Royal Banquet Hall", "Salle de Banquet Royale", "Kraliyet Ziyafet Salonu", "تالار ضیافت شاهی", "Comedor Real", "皇家宴会厅", "Королевская столовая", "왕실 연회장", "王室大食堂", "Salone Reale", "शाही भोज कक्ष", "شاہی ضیافت ہال", "Königsspeisesaal", "Salão de Banquetes", "Aula Jamuan Kerajaan")
        "east_dining" -> pick(lang, "قاعة الطعام الشرقية", "East Dining Hall", "Salle à Manger Est", "Doğu Yemek Salonu", "سالن غذاخوری شرقی", "Comedor Este", "东宴会厅", "Восточная столовая", "동쪽 연회장", "東食堂", "Sala Pranzo Est", "पूर्वी भोज कक्ष", "مشرقی ڈائننگ ہال", "Ost-Speisesaal", "Refeitório Leste", "Ruang Makan Timur")
        "nosferatu_chamber" -> pick(lang, "جناح نوسفراتو", "Nosferatu's Chamber", "Chambre de Nosferatu", "Nosferatu'nun Odası", "اتاق نوسفراتو", "Cámara de Nosferatu", "诺斯费拉图寝宫", "Покои Носферату", "노스페라투의 침실", "ノスフェラトゥの寝室", "Camera di Nosferatu", "नोस्फेरातु कक्ष", "نوسفراتو کا کمرہ", "Nosferatus Gemach", "Câmara de Nosferatu", "Kamar Nosferatu")
        "assistant_chamber" -> pick(lang, "غرفة مساعد نوسفراتو", "Assistant's Chamber", "Chambre de l'Assistant", "Yardımcı Odası", "اتاق دستیار", "Cámara del Asistente", "老助手房间", "Комната помощника", "조수의 방", "助手の部屋", "Camera Assistente", "सहायक कक्ष", "معاون کا کمرہ", "Gehilfenkammer", "Quarto Assistente", "Kamar Asisten")
        "kings_promenade" -> pick(lang, "رواق الملوك", "Kings' Promenade", "Promenade des Rois", "Krallar Koridoru", "راهروی شاهان", "Pasillo de Reyes", "王者长廊", "Коридор Королей", "왕의 회랑", "王の回廊", "Galleria dei Re", "शाही गलियारा", "شاہی راہداری", "Königsgang", "Corredor dos Reis", "Lorong Raja")
        "beta_west_wing" -> pick(lang, "الجناح العلوي الغربي (بيتا)", "West Beta Wing", "Aile Bêta Ouest", "Batı Beta Kanadı", "بخش بتای غربی", "Ala Beta Oeste", "西侧测试翼", "Западное Бета-крыло", "서쪽 베타 구역", "西ベータ翼", "Ala Beta Ovest", "पश्चिमी बीटा कक्ष", "مغربی بیٹا حصہ", "West-Beta-Flügel", "Ala Beta Oeste", "Sayap Beta Barat")
        "beta_east_wing" -> pick(lang, "الجناح العلوي الشرقي (بيتا)", "East Beta Wing", "Aile Bêta Est", "Doğu Beta Kanadı", "بخش بتای شرقی", "Ala Beta Este", "东侧测试翼", "Восточное Бета-крыло", "동쪽 베타 구역", "東ベータ翼", "Ala Beta Est", "पूर्वी बीटा कक्ष", "مشرقی بیٹا حصہ", "Ost-Beta-Flügel", "Ala Beta Leste", "Sayap Beta Timur")
        "third_music_hall" -> pick(lang, "معرض الطابق الثالث", "Third Floor Gallery", "Galerie du 3e Étage", "3. Kat Galerisi", "گالری طبقه سوم", "Galería 3er Piso", "三楼展厅", "Галерея 3-го этажа", "3층 갤러리", "3階ギャラリー", "Galleria 3° Piano", "तीसरी मंजिल गैलरी", "تیسری منزل گیلری", "Galerie 3. Stock", "Galeria 3º Andar", "Galeri Lantai 3")
        "front_garden" -> pick(lang, "الحديقة الأمامية", "Front Garden", "Jardin Avant", "Ön Bahçe", "باغ جلویی", "Jardín Delantero", "前院花园", "Передний сад", "앞정원", "前庭", "Giardino Anteriore", "सामने का बगीचा", "سامنے کا باغ", "Vorgarten", "Jardim Frontal", "Taman Depan")
        "annex_garden" -> pick(lang, "حديقة المبنى الخارجي", "Annex Garden", "Jardin de l'Annexe", "Ek Bina Bahçesi", "باغ ساختمان بیرونی", "Jardín del Anexo", "附属花园", "Сад пристройки", "별관 정원", "別棟の庭", "Giardino Dependance", "बाहरी बगीचा", "بیرونی باغ", "Nebengarten", "Jardim do Anexo", "Taman Gedung Luar")
        "annex_worker_1" -> pick(lang, "غرفة العمال #1", "Workers' Room #1", "Salle Ouvriers #1", "İşçi Odası #1", "اتاق کارگران ۱", "Cuarto Obreros #1", "1号工人房", "Комната рабочих 1", "일꾼 방 #1", "作業員室 #1", "Stanza Operai #1", "मजदूर कक्ष #1", "مزدور کمرہ 1", "Arbeiterzimmer 1", "Quarto Operários #1", "Kamar Pekerja #1")
        "annex_worker_2" -> pick(lang, "غرفة العمال #2", "Workers' Room #2", "Salle Ouvriers #2", "İşçi Odası #2", "اتاق کارگران ۲", "Cuarto Obreros #2", "2号工人房", "Комната рабочих 2", "일꾼 방 #2", "作業員室 #2", "Stanza Operai #2", "मजदूर कक्ष #2", "مزدور کمرہ 2", "Arbeiterzimmer 2", "Quarto Operários #2", "Kamar Pekerja #2")
        "annex_guest_1" -> pick(lang, "غرفة الضيوف #1", "Guest Room #1", "Chambre #1", "Misafir Odası #1", "اتاق مهمان ۱", "Habitación #1", "1号客房", "Гостевая #1", "객실 #1", "客室 #1", "Camera Ospiti #1", "अतिथि कक्ष #1", "مہمان کمرہ 1", "Gästezimmer 1", "Quarto #1", "Kamar Tamu #1")
        "annex_guest_2" -> pick(lang, "غرفة الضيوف #2", "Guest Room #2", "Chambre #2", "Misafir Odası #2", "اتاق مهمان ۲", "Habitación #2", "2号客房", "Гостевая #2", "객실 #2", "客室 #2", "Camera Ospiti #2", "अतिथि कक्ष #2", "مہمان کمرہ 2", "Gästezimmer 2", "Quarto #2", "Kamar Tamu #2")
        "annex_locked" -> pick(lang, "غرفة مغلقة", "Locked Room", "Pièce Verrouillée", "Kilitli Oda", "اتاق قفل‌شده", "Cuarto Cerrado", "上锁房间", "Запертая комната", "잠긴 방", "施錠された部屋", "Stanza Chiusa", "बंद कक्ष", "بند کمرہ", "Verschlossener Raum", "Sala Trancada", "Ruang Terkunci")
        "annex_hall" -> pick(lang, "ممر المبنى الخارجي", "Annex Hallway", "Couloir Annexe", "Ek Bina Koridoru", "راهروی بیرونی", "Pasillo Anexo", "附属建筑走廊", "Коридор пристройки", "별관 복도", "別棟の廊下", "Corridoio Dependance", "बाहरी गलियारा", "بیرونی راہداری", "Nebengebäudeflur", "Corredor Anexo", "Lorong Gedung Luar")
        "piano_room" -> pick(lang, "غرفة البيانو", "Piano Room", "Salon du Piano", "Piyano Odası", "اتاق پیانو", "Sala de Piano", "钢琴房", "Комната пианино", "피아노실", "ピアノ室", "Sala Pianoforte", "पियानो कक्ष", "پیانو روم", "Klavierzimmer", "Sala do Piano", "Ruang Piano")
        "start_bedroom" -> pick(lang, "غرفة النوم", "Starting Bedroom", "Chambre de Départ", "Başlangıç Odası", "اتاق خواب شروع", "Dormitorio Inicial", "起始卧室", "Спальня", "시작 침실", "寝室", "Camera Iniziale", "शयनकक्ष", "بیڈروم", "Schlafzimmer", "Quarto Inicial", "Kamar Awal")
        "storage_b" -> pick(lang, "المخزن الصغير B", "Small Storage B", "Petite Réserve B", "Küçük Depo B", "انبار کوچک B", "Almacén B", "B号小储藏室", "Малый склад B", "작은 창고 B", "小倉庫B", "Deposito B", "छोटा स्टोर B", "چھوٹا اسٹور B", "Kleines Lager B", "Depósito B", "Gudang Kecil B")
        "fireplace_room" -> pick(lang, "غرفة المدفأة", "Fireplace Room", "Salon Cheminée", "Şömine Odası", "اتاق شومینه", "Sala Chimenea", "壁炉厅", "Каминный зал", "벽난로실", "暖炉室", "Sala Camino", "चिमनी कक्ष", "آتش دان کمرہ", "Kaminzimmer", "Sala da Lareira", "Ruang Perapian")
        "dining_a" -> pick(lang, "غرفة الطعام A", "Dining Room A", "Salle à Manger A", "Yemek Odası A", "سالن غذاخوری A", "Comedor A", "A餐厅", "Столовая A", "식당 A", "食堂A", "Sala Pranzo A", "भोजन कक्ष A", "ڈائننگ روم A", "Speisesaal A", "Refeitório A", "Ruang Makan A")
        "dining_b" -> pick(lang, "غرفة الطعام B", "Dining Room B", "Salle à Manger B", "Yemek Odası B", "سالن غذاخوری B", "Comedor B", "B餐厅", "Столовая B", "식당 B", "食堂B", "Sala Pranzo B", "भोजन कक्ष B", "ڈائننگ روم B", "Speisesaal B", "Refeitório B", "Ruang Makan B")
        "f2_bedroom_west" -> pick(lang, "غرفة النوم الغربية", "West Bedroom", "Chambre Ouest", "Batı Yatak Odası", "اتاق خواب غربی", "Dormitorio Oeste", "西卧室", "Западная спальня", "서쪽 침실", "西寝室", "Camera Ovest", "पश्चिमी शयनकक्ष", "مغربی بیڈروم", "Westschlafzimmer", "Quarto Oeste", "Kamar Barat")
        "f2_west_study" -> pick(lang, "المكتب الغربي", "West Study", "Bureau Ouest", "Batı Çalışma Odası", "اتاق مطالعه غربی", "Estudio Oeste", "西书房", "Западный кабинет", "서쪽 서재", "西書斎", "Studio Ovest", "पश्चिमी अध्ययन कक्ष", "مغربی اسٹڈی", "Weststudierstube", "Estudo Oeste", "Ruang Belajar Barat")
        "f2_bedroom_east" -> pick(lang, "غرفة النوم الشرقية", "East Bedroom", "Chambre Est", "Doğu Yatak Odası", "اتاق خواب شرقی", "Dormitorio Este", "东卧室", "Восточная спальня", "동쪽 침실", "東寝室", "Camera Est", "पूर्वी शयनकक्ष", "مشرقی بیڈروم", "Ostschlafzimmer", "Quarto Leste", "Kamar Timur")
        "f2_reading_nook" -> pick(lang, "ركن القراءة", "Reading Nook", "Coin Lecture", "Okuma Köşesi", "گوشه مطالعه", "Rincón Lectura", "阅读角", "Уголок чтения", "독서 코너", "読書コーナー", "Angolo Lettura", "वाचन कोना", "مطالعہ گوشہ", "Leseecke", "Canto de Leitura", "Sudut Baca")
        "horse_stable" -> pick(lang, "اصطبل الأحصنة", "Horse Stable", "Écurie", "At Ahırı", "اصطبل اسب‌ها", "Establo", "马厩", "Конюшня", "마구간", "馬小屋", "Scuderia", "अस्तबल", "اصطبل", "Pferdestall", "Estábulo", "Kandang Kuda")
        "storage_main" -> pick(lang, "المخزن", "Storage Room", "Réserve", "Depo", "انبار", "Almacén", "储藏室", "Кладовая", "창고", "倉庫", "Deposito", "भंडार कक्ष", "اسٹور روم", "Lagerraum", "Depósito", "Ruang Gudang")
        "big_closet" -> pick(lang, "خزان كبير", "Big Closet", "Grand Placard", "Büyük Dolap", "انبار بزرگ", "Armario Grande", "大储藏柜", "Большая кладовая", "큰 벽장", "大クローゼット", "Grande Ripostiglio", "बड़ी अलमारी", "بڑی الماری", "Großer Schrank", "Armário Grande", "Lemari Besar")
        "bathroom_f1" -> pick(lang, "الحمام", "Bathroom", "Salle de Bain", "Banyo", "حمام", "Baño", "浴室", "Ванная", "욕실", "浴室", "Bagno", "बाथरूम", "غسل خانہ", "Badezimmer", "Banheiro", "Kamar Mandi")
        "living_room" -> pick(lang, "غرفة الجلوس", "Living Room", "Salon", "Oturma Odası", "اتاق نشیمن", "Sala de Estar", "客厅", "Гостиная", "거실", "居間", "Soggiorno", "बैठक कक्ष", "دیوان خانہ", "Wohnzimmer", "Sala de Estar", "Ruang Tamu")
        "player_bedroom" -> pick(lang, "غرفة نوم اللاعب", "Player's Bedroom", "Chambre du Joueur", "Oyuncu Yatak Odası", "اتاق خواب بازیکن", "Dormitorio del Jugador", "玩家卧室", "Спальня игрока", "플레이어 침실", "プレイヤーの寝室", "Camera del Giocatore", "खिलाड़ी शयनकक्ष", "کھلاڑی کا بیڈروم", "Spieler-Schlafzimmer", "Quarto do Jogador", "Kamar Tidur Pemain")
        "bathroom_f2" -> pick(lang, "الحمام", "Upper Bathroom", "Salle de Bain 2e", "Üst Kat Banyosu", "حمام طبقه دوم", "Baño Superior", "二楼浴室", "Ванная (2 эт.)", "2층 욕실", "2階浴室", "Bagno Superiore", "ऊपरी बाथरूम", "اوپری غسل خانہ", "Oberes Bad", "Banheiro Superior", "Kamar Mandi Atas")
        "hobbies_room" -> pick(lang, "غرفة الهوايات والعمل", "Hobbies & Work Room", "Atelier et Loisirs", "Hobi ve Çalışma Odası", "اتاق سرگرمی و کار", "Taller y Aficiones", "爱好与工作室", "Мастерская", "취미 및 작업실", "趣味・作業室", "Stanza Hobby e Lavoro", "शौक व कार्य कक्ष", "شوق اور ورک روم", "Hobby- & Werkraum", "Oficina e Hobbies", "Ruang Hobi & Kerja")
        "large_storage_f2" -> pick(lang, "غرفة التخزين الكبيرة", "Large Storage Room", "Grande Réserve", "Büyük Depo Odası", "اتاق انبار بزرگ", "Gran Almacén", "大储藏室", "Большая кладовая", "대형 창고", "大倉庫", "Grande Deposito", "बड़ा भंडार कक्ष", "بڑا اسٹور روم", "Großer Lagerraum", "Grande Depósito", "Ruang Gudang Besar")
        else -> pick(lang, "ممرات القصر", "Manor Corridors", "Couloirs du Manoir", "Malikane Koridorları", "راهروهای قصر", "Pasillos de la Mansión", "庄园走廊", "Коридоры особняка", "저택 복도", "屋敷の廊下", "Corridoi del Maniero", "हवेली गलियारा", "حویلی کی راہداری", "Herrenhausflure", "Corredores da Mansão", "Lorong Puri")
    }

    fun beta010Subtitle(lang: GameLanguage): String = pick(
        lang,
        "مع نوسفراتو في القصر",
        "With Nosferatu in the Manor",
        "Avec Nosferatu dans le Manoir",
        "Malikanede Nosferatu ile",
        "با نوسفراتو در عمارت",
        "Con Nosferatu en la Mansión",
        "与诺斯费拉图同在古宅",
        "С Носферату в особняке",
        "저택에서 노스페라투와 함께",
        "館でノスフェラトゥと共に",
        "Con Nosferatu nel Maniero",
        "हवेली में नोस्फेरातु के साथ",
        "حویلی میں نوسفراتو کے ساتھ",
        "Mit Nosferatu im Herrenhaus",
        "Com Nosferatu na Mansão",
        "Bersama Nosferatu di Puri"
    )

    fun surveillanceLiveNote(lang: GameLanguage, puzzle: com.example.game.model.PuzzleProgress): Pair<String, String> {
        val title = furnitureKindName(lang, FurnitureKind.SECURITY_CONSOLE)
        val genState = if (puzzle.fencePowered) "ON" else "OFF"
        val fenceState = when {
            puzzle.fenceOpened -> "OPEN"
            puzzle.fencePowered -> "LOCKED (HANDLE)"
            else -> "NO POWER (FUSE)"
        }
        val safesDone = (if (puzzle.blueSafeOpened) 1 else 0) +
            (if (puzzle.redSafeOpened) 1 else 0) +
            (if (puzzle.greenSafeOpened) 1 else 0)
        val body = when (lang) {
            GameLanguage.AR -> "تقرير المراقبة المباشر:\n• المولد الخارجي: ${if (puzzle.fencePowered) "يعمل" else "متوقف — يحتاج الفيوز"}\n• السياج الكهربائي: ${when { puzzle.fenceOpened -> "مفتوح"; puzzle.fencePowered -> "مكهرب — يحتاج المقبض الميكانيكي"; else -> "بدون طاقة" }}\n• الخزائن المفتوحة: $safesDone / 3\n• البوابة الرئيسية: ${if (puzzle.gateUnlocked) "مفتوحة!" else "مغلقة — تحتاج مفتاح البوابة"}"
            else -> "Live CCTV Status:\n• Generator: $genState\n• Electric Fence: $fenceState\n• Safes Opened: $safesDone / 3\n• Exit Gate: ${if (puzzle.gateUnlocked) "UNLOCKED" else "LOCKED (Gate Key)"}"
        }
        return title to body
    }

    fun noteContent(lang: GameLanguage, furnId: String): Pair<String, String> = when (furnId) {
        "sign_alpha2_blocked" -> pick(lang, "مستقبلاً في Alpha 2", "Coming in Alpha 2", "À venir dans Alpha 2", "Alpha 2'de Gelecek", "در آینده در Alpha 2", "Próximamente en Alpha 2", "Alpha 2 敬请期待", "Скоро в Alpha 2", "Alpha 2 예정", "Alpha 2 で登場予定", "In arrivo in Alpha 2", "Alpha 2 में आ रहा है", "Alpha 2 میں آ رہا ہے", "Bald in Alpha 2", "Em breve no Alpha 2", "Hadir di Alpha 2") to
            pick(
                lang,
                "هذا الطابق العلوي مغلق حالياً في إصدار Alpha 1 وسيتم فتحه في التحديث القادم Alpha 2.",
                "This upper palace wing is sealed in Alpha 1 and will open in the upcoming Alpha 2 release.",
                "Cette aile supérieure est scellée dans Alpha 1 et s'ouvrira dans la mise à jour Alpha 2.",
                "Bu üst kat Alpha 1 sürümünde kapalıdır ve gelecek Alpha 2 güncellemesinde açılacaktır.",
                "این طبقه بالایی در نسخه Alpha 1 بسته است و در نسخه آینده Alpha 2 باز خواهد شد.",
                "Este piso superior está cerrado en Alpha 1 y se abrirá en la actualización Alpha 2.",
                "此顶层区域在 Alpha 1 中暂未开放，将在 Alpha 2 版本中解锁。",
                "Этот верхний этаж закрыт в Alpha 1 и откроется в обновлении Alpha 2.",
                "이 위층은 Alpha 1에서 봉쇄되어 있으며 향후 Alpha 2에서 열립니다.",
                "この上階は Alpha 1 では封鎖されており、次期 Alpha 2 で開放されます。",
                "Questo piano superiore è sigillato in Alpha 1 e aprirà in Alpha 2.",
                "यह ऊपरी मंजिल Alpha 1 में बंद है और आगामी Alpha 2 में खुलेगी।",
                "یہ اوپری منزل Alpha 1 میں بند ہے اور آنے والے Alpha 2 میں کھلے گی۔",
                "Diese obere Etage ist in Alpha 1 versiegelt und öffnet in Alpha 2.",
                "Este andar superior está selado no Alpha 1 e abrirá no Alpha 2.",
                "Lantai atas ini disegel di Alpha 1 dan akan dibuka pada pembaruan Alpha 2."
            )
        "lab_apparatus_1" -> furnitureKindName(lang, FurnitureKind.LAB_APPARATUS) to pick(
            lang,
            "مذكرة العالم المجنون:\n«لا تقترب من تجاربي! مارد المنجم أعمى تماماً، لا يراك لكنه يسمع حتى همس الخطوات — انحنِ داخل المنجم وإلا سيسحقك!»",
            "Mad Scientist's Note:\n\"Stay away from my experiments! The Mine Giant is 100% blind — he cannot see you, but hears every footstep. Crouch inside the mine!\"",
            "Note du Savant Fou :\n« Ne touchez pas à mes expériences ! Le Géant de la Mine est aveugle mais entend le moindre pas — accroupissez-vous ! »",
            "Çılgın Bilim İnsanı Notu:\n\"Deneylerimden uzak dur! Maden Devi tamamen kördür ama en ufak ayak sesini duyar — madende eğilerek yürü!\"",
            "یادداشت دانشمند:\n«به آزمایش‌هایم دست نزن! غول معدن کاملاً نابیناست اما کوچک‌ترین صدای قدم را می‌شنود — خم شوید!»",
            "Nota del Científico:\n«¡No toques mis experimentos! El Gigante de la Mina es ciego pero oye cada paso — ¡agáchate en la mina!»",
            "疯狂科学家笔记：\n「离我的实验远点！矿洞巨人完全失明，但能听见任何脚步声——进矿洞一定要蹲下！」",
            "Записка учёного:\n«Не трогай опыты! Шахтный гигант слеп, но слышит каждый шаг — приседай в шахте!»",
            "미친 과학자의 메모:\n「내 실험에 손대지 마! 광산 거인은 완전히 눈이 멀었지만 모든 발소리를 듣는다 — 광산에서는 웅크려라!」",
            "狂気の科学者のメモ：\n「実験に触れるな！鉱山の巨人は完全に盲目だが足音を聞き分ける。鉱山では必ずしゃがめ！」",
            "Nota dello Scienziato:\n«Giù le mani dai miei esperimenti! Il Gigante della Miniera è cieco ma sente ogni passo — accovacciati!»",
            "वैज्ञानिक का नोट:\n\"मेरे प्रयोगों से दूर रहो! खान का दैत्य पूरी तरह अंधा है, लेकिन हर कदम सुनता है — झुककर चलो!\"",
            "سائنسدان کی تحریر:\n\"میرے تجربات سے دور رہو! کان کا دیو بالکل اندھا ہے لیکن ہر قدم کی آہٹ سنتا ہے — جھک کر چلو!\"",
            "Notiz des Forschers:\n„Finger weg von meinen Experimenten! Der Minenriese ist blind, hört aber jeden Schritt — ducke dich!“",
            "Nota do Cientista:\n\"Fique longe dos meus experimentos! O Gigante da Mina é cego, mas ouve cada passo — agache-se!\"",
            "Catatan Ilmuwan:\n\"Jauhi eksperimenku! Raksasa Tambang buta total tapi mendengar setiap langkah — berjongkoklah di tambang!\""
        )
        "safe_manager_office" -> furnitureKindName(lang, FurnitureKind.SAFE) to pick(
            lang,
            "ورقة الدليل (داخل الخزنة):\n• نهاية الجبل: قص باب الحديقة بالكماشة، ركّب المقبض الميكانيكي، فك السلسلة بمفتاح الطريق وافتح البوابة بمفتاح بوابة الجبل.\n• نهاية المنجم: افتح المنجم من القبو، حرّك العربة، ضع عبوة التفجير على الجدار الحجري وفعّلها بجهاز غرفة التحكم.",
            "Escape Guide (Inside Safe):\n• Mountain Ending: Cut Garden Service Door with Pliers, install Mechanical Handle, unlock chain with Road Key, open Mountain Gate.\n• Mine Ending: Unlock Mine in Basement, move Minecart, place Blast Charge on stone wall, trigger Detonator.",
            "Guide d'évasion (Coffre) :\n• Montagne : Coupez la porte du jardin (Pinces), posez la poignée, ouvrez la chaîne (Clé Route) et le portail.\n• Mine : Ouvrez la mine, déplacez le wagonnet, posez la charge et activez le détonateur.",
            "Kaçış Rehberi (Kasa):\n• Dağ Sonu: Bahçe kapısını Penseyle aç, Mekanik Kolu tak, Yol Anahtarıyla zinciri aç ve Dağ Kapısını aç.\n• Maden Sonu: Madeni aç, vagonu it, patlayıcıyı duvara koy ve fünyeyle patlat.",
            "راهنمای فرار (گاوصندوق):\n• پایان کوه: در باغ را با انبردست باز کنید، دسته را نصب کنید، قفل جاده و دروازه کوه را باز کنید.\n• پایان معدن: معدن را باز کنید، واگن را هل دهید، بسته را بگذارید و چاشنی را فعال کنید.",
            "Guía de Escape (Caja):\n• Montaña: Corta la puerta del jardín (Alicates), instala la manivela, abre la cadena y el portón.\n• Mina: Abre la mina, mueve la vagoneta, coloca la carga y detona el muro.",
            "逃生指南（保险箱内）：\n• 山路结局：用钳子打开花园门，安装机械手柄，用山路钥匙解链并打开山门。\n• 矿洞结局：打开矿洞，推开矿车，放置爆破包并用引爆器炸开石墙。",
            "План побега (Сейф):\n• Гора: Перережь барьер в сад, установи рукоять, сними цепь и открой горные ворота.\n• Шахта: Открой шахту, сдвинь вагонетку, установи заряд и подорви стену.",
            "탈출 안내서 (금고):\n• 산길 엔딩: 펜치로 정원 문을 열고 손잡이 장착, 사슬 해제 후 산문을 여세요.\n• 광산 엔딩: 광산을 열고 수레를 민 뒤 폭파 장치를 설치하고 기폭하세요.",
            "脱出ガイド（金庫内）：\n・山道エンド：ペンチで庭園扉を開け、ハンドル取付・鎖解錠して山門を開く。\n・鉱山エンド：鉱山を開けトロッコを動かし、爆薬を壁に設置して起爆する。",
            "Guida Fuga (Cassaforte):\n• Montagna: Taglia la porta del giardino (Pinze), monta la maniglia, apri catena e cancello.\n• Miniera: Apri la miniera, sposta il carrello, piazza la carica e attiva il detonatore.",
            "बचने की गाइड (तिजोरी):\n• पहाड़ी रास्ता: प्लास से बगीचे का दरवाजा खोलें, हैंडल लगाएं, ताला और गेट खोलें।\n• खान रास्ता: खान खोलें, गाड़ी हटाएं, विस्फोटक लगाएं और डिटोनेटर चलाएं।",
            "فرار کی گائیڈ (تجوری):\n• پہاڑی راستہ: پلاس سے باغ کا دروازہ کھولیں، ہینڈل لگائیں، زنجیر اور گیٹ کھولیں۔\n• کان کا راستہ: کان کھولیں، گاڑی ہٹائیں، چارج لگائیں اور ڈیٹونیٹر چلائیں۔",
            "Fluchtplan (Tresor):\n• Bergende: Gartentür mit Zange öffnen, Griff montieren, Kette und Bergtor öffnen.\n• Minenende: Mine öffnen, Lore bewegen, Ladung anbringen und zünden.",
            "Guia de Fuga (Cofre):\n• Montanha: Corte a porta do jardim (Alicate), instale a alavanca, abra a corrente e o portão.\n• Mina: Abra a mina, mova a vagoneta, coloque a carga e detone.",
            "Panduan Kabur (Brankas):\n• Gunung: Potong pintu taman (Tang), pasang tuas, buka rantai dan gerbang gunung.\n• Tambang: Buka tambang, geser kereta, pasang peledak dan aktifkan detonator."
        )
        "safe_defense_red" -> furnitureKindName(lang, FurnitureKind.RED_SAFE) to pick(
            lang,
            "مسدس التخدير الخشبي:\nيتسع لطلقتين فقط من الإبر الخشبية المخدرة.\n• جميع الشخصيات تسقط بإبرة واحدة.\n• نوسفراتو يراوغ فجأة لليسار عند الإبرة الأولى ويحتاج إبرة ثانية لإسقاطه!",
            "Wooden Tranquilizer Gun:\nHolds 2 wooden tranquilizer darts.\n• All regular characters collapse on 1 dart.\n• Nosferatu dashes sharply LEFT on the 1st dart and collapses on the 2nd!",
            "Pistolet Tranquillisant en Bois :\nContient 2 fléchettes.\n• Tous les ennemis tombent en 1 tir.\n• Nosferatu esquive brusquement à gauche au 1er tir et tombe au 2e !",
            "Ahşap Bayıltıcı Silah:\nSadece 2 ahşap iğne alır.\n• Diğer tüm karakterler 1 atışta düşer.\n• Nosferatu ilk atışta aniden sola kaçar, 2. atışta yere düşer!",
            "تفنگ بیهوشی چوبی:\nظرفیت ۲ سوزن چوبی دارد.\n• همه دشمنان با ۱ تیر می‌افتند.\n• نوسفراتو با تیر اول ناگهان به چپ می‌جهد و با تیر دوم می‌افتد!",
            "Pistola Sedante de Madera:\nCapacidad de 2 dardos.\n• Todos caen con 1 dardo.\n• ¡Nosferatu esquiva a la izquierda con el 1.º y cae con el 2.º!",
            "木刺麻醉枪：\n最多装填2发木制麻醉针。\n• 其他敌人1发即倒。\n• 诺斯费拉图第1发会猛然向左闪避，第2发才会倒地！",
            "Деревянный транквилизатор:\nВмещает 2 дротика.\n• Все враги падают с 1 выстрела.\n• Носферату резко уходит влево от 1-го и падает со 2-го!",
            "나무 마취총:\n나무 마취침 2발 장전.\n• 일반 적은 1발에 쓰러집니다.\n• 노스페라투는 1발째 왼쪽으로 회피하고 2발째 쓰러집니다!",
            "木製麻酔銃：\n装弾数は木製麻酔針2発。\n・通常の敵は1発で気絶。\n・ノスフェラトゥは1発目で左へ回避し、2発目で倒れます！",
            "Pistola Sedativa in Legno:\nContiene 2 dardi.\n• Tutti cadono con 1 dardo.\n• Nosferatu scatta a sinistra al 1° colpo e cade al 2°!",
            "लकड़ी की बेहोशी गन:\nकेवल 2 लकड़ी की सुइयां।\n• बाकी सभी 1 शॉट में गिरते हैं।\n• नोस्फेरातु पहले शॉट पर बाईं ओर हटता है और दूसरे पर गिरता है!",
            "لکڑی کی بے ہوشی گن:\nصرف 2 لکڑی کی سوئیاں۔\n• باقی تمام دشمن 1 گولی سے گرتے ہیں۔\n• نوسفراتو پہلی گولی پر اچانک بائیں طرف جاتا ہے اور دوسری پر گرتا ہے!",
            "Holz-Betäubungspistole:\nFasst 2 Holzpfeile.\n• Alle normalen Gegner fallen nach 1 Treffer.\n• Nosferatu weicht beim 1. nach links aus und fällt beim 2.!",
            "Pistola Tranquilizante:\nComporta 2 dardos.\n• Todos caem com 1 dardo.\n• Nosferatu desvia para a esquerda no 1º e cai no 2º!",
            "Pistol Bius Kayu:\nMuat 2 jarum kayu.\n• Semua musuh biasa jatuh dengan 1 tembakan.\n• Nosferatu menghindar ke kiri pada tembakan ke-1 dan jatuh di ke-2!"
        )
        "note_nosferatu_room" -> pick(lang, "يوميات نوسفراتو", "Nosferatu's Diary", "Journal de Nosferatu", "Nosferatu'nun Günlüğü", "خاطرات نوسفراتو", "Diario de Nosferatu", "诺斯费拉图日记", "Дневник Носферату", "노스페라투의 일기", "ノスフェラトゥの日記", "Diario di Nosferatu", "नोस्फेरातु की डायरी", "نوسفراتو کی ڈائری", "Nosferatus Tagebuch", "Diário de Nosferatu", "Buku Harian Nosferatu") to pick(
            lang,
            "«كل عامل توصيل يدخل قصري يظن أنه سيهرب عبر الجبل أو المنجم... لكن خطواتهم تفضحهم في كل طابق!»",
            "\"Every delivery courier thinks they can flee through the mountain or mine... yet their footsteps betray them on every floor!\"",
            "« Chaque livreur croit fuir par la montagne ou la mine... mais leurs pas les trahissent à chaque étage ! »",
            "\"Her kurye dağdan veya madenden kaçabileceğini sanır... ama ayak sesleri onları her katta ele verir!\"",
            "«هر پیک تصور می‌کند از کوه یا معدن فرار می‌کند... اما صدای قدم‌هایشان آن‌ها را لو می‌دهد!»",
            "«Cada repartidor cree que huirá por la montaña o la mina... ¡pero sus pasos los delatan en cada piso!»",
            "「每个送货员都以为能从山路或矿洞逃走……但他们的脚步声在每一层都会出卖自己！」",
            "«Каждый курьер думает сбежать через горы или шахту... но шаги выдают их на каждом этаже!»",
            "「모든 배달부는 산이나 광산으로 탈출할 수 있다고 믿지... 하지만 발소리가 매 층마다 그들을 배신한다!」",
            "「すべての配達員は山か鉱山から逃げられると思っている……だが足音がどの階でも裏切るのだ！」",
            "«Ogni corriere crede di fuggire dalla montagna o dalla miniera... ma i loro passi li tradiscono su ogni piano!»",
            "\"हर डिलीवरी वाला सोचता है कि वह पहाड़ या खान से भाग जाएगा... पर उनके कदम हर मंजिल पर उन्हें पकड़वा देते हैं!\"",
            "\"ہر ڈلیوری والا سمجھتا ہے کہ وہ پہاڑ یا کان سے بھاگ نکلے گا... مگر ان کے قدم ہر منزل پر راز فاش کر دیتے ہیں!\"",
            "„Jeder Kurier glaubt, über Berg oder Mine zu entkommen... doch ihre Schritte verraten sie auf jeder Etage!“",
            "\"Cada entregador acha que vai fugir pela montanha ou mina... mas seus passos os traem em cada andar!\"",
            "\"Setiap kurir mengira bisa kabur lewat gunung atau tambang... tapi langkah kaki mereka mengkhianati mereka!\""
        )
        "b0_interrog_safe" -> furnitureKindName(lang, FurnitureKind.SAFE) to pick(
            lang,
            "ملف خزنة التحقيق:\n• بوابة طريق الجبل خلف القصر مقطوعة عن الكهرباء وتحتاج تشغيل المولد الضخم في الحديقة الثانية.\n• ستحتاج: مفكاً كهربائياً معزولاً + جالون وقود + صمام الجهد العالي + عجلة التدوير + العتلة الحديدية لخلع حاجز باب الحديقة!",
            "Interrogation Evidence Safe:\n• The Mountain Exit Gate requires power from the Massive Generator in the Second Garden.\n• Gather: Insulated Screwdriver (Breaker Box) + Fuel Can + High-Voltage Fuse + Gate Crank Wheel + Rusted Crowbar for the Backyard Service Door!",
            "Coffre des Preuves :\n• Le portail de montagne exige l'énergie du Générateur Géant dans le second jardin.\n• Trouvez : Tournevis isolé, Carburant, Fusible HT, Volant du portail et Pied-de-biche !",
            "Delil Kasası Notu:\n• Dağ kapısı İkinci Bahçedeki Dev Jeneratörden güç alır.\n• Gerekenler: Yalıtımlı Tornavida, Yakıt Bidonu, Yüksek Voltaj Sigortası, Çark ve Levye!",
            "پرونده گاوصندوق بازجویی:\n• دروازه کوه برای باز شدن به برق ژنراتور غول‌پیکر در باغ دوم نیاز دارد.\n• ابزار لازم: پیچ‌گوشتی عایق، سوخت، فیوز، چرخ‌دنده و دیلم!",
            "Caja de Pruebas:\n• El portón de montaña necesita energía del Generador Gigante en el Segundo Jardín.\n• Reúne: Destornillador aislado, Combustible, Fusible, Volante y Palanca.",
            "证物保险箱档案：\n• 山路逃生门需要第二花园巨型发电机供电。\n• 收集：绝缘螺丝刀（配电箱）+ 燃料桶 + 高压保险丝 + 大门摇柄轮 + 生锈撬棍！",
            "Сейф улик:\n• Горные ворота питаются от Огромного генератора во Втором саду.\n• Найдите: Изолированную отвёртку, Топливо, Предохранитель, Штурвал и Лом!",
            "심문실 증거 금고:\n• 산문 탈출구에는 제2 정원의 대형 발전기 전력이 필요합니다.\n• 절연 드라이버, 연료통, 고전압 퓨즈, 크랭크 휠, 쇠지렛대를 모으세요!",
            "尋問室証拠金庫：\n・山門は第2庭園の巨大発電機からの電力が必要です。\n・絶縁ドライバー・燃料缶・高電圧ヒューズ・クランク輪・バールを集めよ！",
            "Cassaforte Prove:\n• Il cancello richiede energia dal Generatore Gigante nel Secondo Giardino.\n• Trova: Cacciavite isolato, Carburante, Fusibile, Volantino e Piede di porco!",
            "सबूत तिजोरी:\n• पहाड़ी गेट को दूसरे बगीचे के विशाल जनरेटर से बिजली चाहिए।\n• पेचकस, ईंधन, फ्यूज, क्रैंक पहिया और क्रोबार इकट्ठा करें!",
            "ثبوت تجوری:\n• پہاڑی گیٹ کو دوسرے باغ کے دیوہیکل جنریٹر سے بجلی چاہیے۔\n• پیچ کس، ایندھن، فیوز، پہیہ اور لوہے کی سلاخ تلاش کریں!",
            "Beweistresor:\n• Das Bergtor braucht Strom vom Riesengenerator im Zweiten Garten.\n• Finde: Isolierten Schraubendreher, Treibstoff, Sicherung, Handrad & Brechstange!",
            "Cofre de Provas:\n• O portão precisa da energia do Gerador Gigante no Segundo Jardim.\n• Reúna: Chave isolada, Combustível, Fusível, Volante e Pé de cabra!",
            "Brankas Bukti:\n• Gerbang gunung butuh daya dari Generator Raksasa di Taman Kedua.\n• Kumpulkan: Obeng, Bahan Bakar, Sekring, Roda Engkol & Linggis!"
        )
        "b0_interrog_note" -> pick(lang, "محضر التحقيق السري", "Interrogation Report", "Rapport d'Interrogatoire", "Sorgu Raporu", "گزارش بازجویی", "Informe de Interrogatorio", "秘密审讯报告", "Протокол допроса", "비밀 심문 보고서", "極秘尋問記録", "Rapporto Interrogatorio", "गुप्त पूछताछ रिपोर्ट", "خفیہ تفتیشی رپورٹ", "Verhörbericht", "Relatório de Interrogatório", "Laporan Interogasi") to pick(
            lang,
            "«فتحنا غرفة التحقيق أخيراً... تم إخفاء تصريح دخول بيت الضيوف ومفتاح الجبل داخل خزنة الأدلة. تذكّر وجود درج سري يؤدي إلى السرداب تحت السفلي!»",
            "\"The Interrogation Room is open at last... We locked the Guest House Key and Mountain Gate Key inside the Evidence Safe. Remember the hidden staircase down to the Sub-Basement Crypt!\"",
            "« La salle d'interrogatoire est enfin ouverte... La clé du pavillon et celle de la montagne sont dans le coffre. »",
            "\"Sorgu odası sonunda açıldı... Misafirhane ve Dağ Anahtarı delil kasasında saklı.\"",
            "«اتاق بازجویی بالاخره باز شد... کلید مهمانسرا و کلید کوه در گاوصندوق مدارک است.»",
            "\"La sala de interrogatorio está abierta... Guardamos la llave del hostal en la caja de pruebas.\"",
            "「审讯室终于打开了……客房钥匙与山门钥匙锁在证物保险箱里。别忘了通往底层地穴的楼梯！」",
            "«Допросная наконец открыта... Ключи от флигеля и гор спрятаны в сейфе улик.»",
            "「마침내 심문실이 열렸다... 별관 열쇠와 산문 열쇠는 증거 금고 안에 보관되어 있다.」",
            "「ついに尋問室が開いた……別館と山門の鍵は証拠金庫の中だ。地下墓地への階段を忘れるな！」",
            "«Sala interrogatori aperta... Le chiavi della dependance e del cancello sono nella cassaforte.»",
            "\"पूछताछ कक्ष आखिरकार खुल गया... अतिथि गृह और पहाड़ी गेट की चाबी सबूत तिजोरी में हैं।\"",
            "\"تفتیشی کمرہ بالآخر کھل گیا... مہمان خانے اور پہاڑی گیٹ کی چابیاں ثبوت تجوری میں ہیں۔\"",
            "„Der Verhörraum ist offen... Gästehaus- und Bergtorschlüssel liegen im Beweistresor.“",
            "\"A sala de interrogatório abriu... As chaves da pousada e do portão estão no cofre de provas.\"",
            "\"Ruang interogasi akhirnya terbuka... Kunci rumah tamu dan gerbang ada di brankas bukti.\""
        )
        "sb_crypt_note" -> pick(lang, "نقش السرداب العظمي", "Crypt Ossuary Inscription", "Inscription de la Crypte", "Mahzen Yazıtı", "کتیبه سرداب", "Inscripción de la Cripta", "地穴铭文", "Надпись в склепе", "지하 납골당 비문", "地下墓地の碑文", "Iscrizione della Cripta", "तहखाना शिलालेख", "سرداب کا کتبہ", "Gruft-Inschrift", "Inscrição da Cripta", "Prasasti Ruang Bawah") to pick(
            lang,
            "«هنا في السرداب تحت السفلي يرقد هيكل السرداب العظمي حارساً للتوابيت القديمة وبوابة التحديث القادم...»",
            "\"Down here in the Sub-Basement Crypt, the Crypt Skeleton guards the ancient sarcophagi and the sealed Beta Tomb...\"",
            "« Ici dans la crypte profonde, le Squelette garde les sarcophages anciens et la tombe Bêta... »",
            "\"Burada, en alt mahzende Mahzen İskeleti eski lahitleri ve mühürlü Beta mezarını koruyor...\"",
            "«اینجا در سرداب زیرین، اسکلت سرداب از تابوت‌های باستانی و آرامگاه بسته بتا محافظت می‌کند...»",
            "\"Aquí en la cripta subterránea, el Esqueleto vigila los sarcófagos antiguos y la tumba Beta...\"",
            "「在这最底层的地穴中，骨窖骷髅守护着古老石棺与测试版封印之墓……」",
            "«Здесь, в нижнем склепе, скелет стережёт древние саркофаги и запечатанную бета-гробницу...»",
            "「이 최하층 납골당에서 지하 해골이 고대 석관과 봉인된 베타 무덤을 지킨다...」",
            "「ここ地下墓地では、ガイコツが古の石棺と封印されたベータ墓所を守っている……」",
            "«Qui nella cripta profonda, lo Scheletro veglia sui sarcofagi e sulla tomba Beta...»",
            "\"यहाँ नीचे तहखाने में, कंकाल प्राचीन ताबूतों और सीलबंद बीटा मकबरे की रक्षा करता है...\"",
            "\"یہاں زیر زمین سرداب میں ڈھانچہ قدیم تابوتوں اور بند بیٹا مزار کی حفاظت کرتا ہے...\"",
            "„Hier unten in der Tiefgruft bewacht das Gruftskelett die alten Sarkophage und das Beta-Grab...“",
            "\"Aqui na cripta subterrânea, o Esqueleto guarda os sarcófagos antigos e a tumba Beta...\"",
            "\"Di bawah sini di ruang bawah tanah, Kerangka menjaga sarkofagus kuno dan makam Beta...\""
        )
        "f1_lounge_note" -> pick(lang, "دليل بيت الضيوف والحديقة", "Guest House & Garden Guide", "Guide Pavillon et Jardin", "Misafirhane ve Bahçe Rehberi", "راهنمای مهمانسرا و باغ", "Guía del Hostal y Jardín", "客房大楼与花园指南", "Путеводитель по флигелю", "별관 및 정원 안내서", "別館と庭園の案内", "Guida Dependance e Giardino", "अतिथि गृह व उद्यान गाइड", "مہمان خانہ اور باغ کی گائیڈ", "Gästehaus- & Gartenführer", "Guia Pousada e Jardim", "Panduan Rumah Tamu") to pick(
            lang,
            "دليل المناطق الجديدة:\n١) بيت الضيوف المنفصل في الحديقة يحرسه العامل الجديد — لا يغادر المبنى!\n٢) الحديقة الثانية وغرفة المولد يحرسها القزم الأصم في الخارج فقط — لا يسمع الضوضاء إطلاقاً لكنه يرى من بعيد!",
            "New Grounds Guide:\n1) The detached Guest House is patrolled indoors by the Worker — he never steps outside!\n2) The Second Garden & courtyard are patrolled outdoors by the Deaf Dwarf — 100% deaf to sound, yet sharp-eyed!",
            "Guide :\n1) Le Pavillon est gardé à l'intérieur par l'Employé.\n2) Le Second Jardin est gardé dehors par le Nain Sourd (insensible au bruit mais vue perçante !).",
            "Rehber:\n1) Ayrı Misafirhaneyi içeride İşçi korur — dışarı çıkmaz!\n2) İkinci Bahçeyi dışarıda Sağır Cüce korur — hiç duymaz ama çok iyi görür!",
            "راهنمای مناطق جدید:\n۱) داخل مهمانسرا کارگر نگهبانی می‌دهد و بیرون نمی‌آید.\n۲) در باغ دوم کوتوله ناشنوا نگهبانی می‌دهد — اصلاً نمی‌شنود اما دید قوی دارد!",
            "Guía:\n1) El Hostal es vigilado adentro por el Trabajador.\n2) El Segundo Jardín lo patrulla el Enano Sordo: ¡100% sordo, pero con vista aguda!",
            "新区域指南：\n1) 独立客房大楼由新工人巡逻（只在室内）。\n2) 第二花园由失聪矮人巡逻（只在室外，完全听不见任何声音，但视力极佳！）。",
            "Памятка:\n1) Во флигеле патрулирует Работник (только внутри).\n2) Во Втором саду — Глухой карлик (не слышит шум, но зоркий!).",
            "신규 구역 안내:\n1) 별관 내부는 일꾼이 순찰합니다.\n2) 제2 정원은 귀머거리 난쟁이가 순찰합니다 — 소리는 전혀 못 듣지만 시야가 넓습니다!",
            "新エリア案内：\n1) 別館内は作業員が巡回（外へは出ない）。\n2) 第2庭園は耳の聞こえない小人が巡回（音には完全無反応だが視力が鋭い！）。",
            "Guida:\n1) La Dependance è sorvegliata all'interno dal Lavoratore.\n2) Il Secondo Giardino è pattugliato dal Nano Sordo: sordo al 100% ma vista acuta!",
            "नई जगह गाइड:\n1) अलग अतिथि गृह के अंदर कर्मी गश्त करता है।\n2) दूसरे बगीचे में बहरा बौना है — बिल्कुल नहीं सुनता, पर नज़र तेज़ है!",
            "نئے علاقوں کی گائیڈ:\n1) الگ مہمان خانے کے اندر مزدور گشت کرتا ہے۔\n2) دوسرے باغ میں بہرا بونا ہے — آواز نہیں سنتا مگر نظر تیز ہے!",
            "Gebietsführer:\n1) Im Gästehaus patrouilliert der Arbeiter (nur drinnen).\n2) Draußen im Zweiten Garten wacht der Taube Zwerg — 100% taub, aber scharfäugig!",
            "Guia:\n1) A Pousada é vigiada por dentro pelo Trabalhador.\n2) O Segundo Jardim é patrulhado pelo Anão Surdo — 100% surdo, mas de visão aguçada!",
            "Panduan Area Baru:\n1) Rumah Tamu dijaga pekerja di dalam saja.\n2) Taman Kedua dijaga Kurcaci Tuli — 100% tuli tapi bermata tajam!"
        )
        "f1_rec_note" -> pick(lang, "سجل القصر الرسمي", "Official Manor Ledger", "Registre Officiel", "Resmi Malikane Kaydı", "دفتر کل عمارت", "Registro Oficial", "庄园官方档案", "Официальный реестр", "저택 공식 기록부", "屋敷の公式台帳", "Registro Ufficiale", "आधिकारिक हवेली बही", "حویلی کا سرکاری ریکارڈ", "Offizielles Register", "Registro Oficial", "Buku Catatan Resmi") to pick(
            lang,
            "«بعد إغلاق نفق المنجم وغرف المارد لتحديثات البيتا، فُتحت غرفة السجلات وغرفة المراقبة وغرفة التحقيق أمام موظفي القصر فقط.»",
            "\"With the Mine and Genie sectors sealed for upcoming Beta builds, the Records Room, Surveillance Room, and Interrogation Room are now unlocked.\"",
            "« La mine étant scellée pour la Bêta, les Archives, la Surveillance et l'Interrogatoire sont désormais accessibles. »",
            "\"Maden Beta için kapalı olduğundan Kayıt, Gözetim ve Sorgu odaları açılmıştır.\"",
            "«با بسته شدن معدن برای بتا، اتاق اسناد، مراقبت و بازجویی باز شده‌اند.»",
            "\"Con la mina sellada, las salas de Archivos, Vigilancia e Interrogatorio están abiertas.\"",
            "「随着矿洞封存至测试版，档案室、监控室与审讯室现已正式开放。」",
            "«Архив, пост наблюдения и допросная теперь открыты.»",
            "「기록실, 감시실, 심문실이 이제 개방되었습니다.」",
            "「記録室、監視室、尋問室が開放された。」",
            "«Archivio, Sorveglianza e Interrogatorio sono ora accessibili.»",
            "\"अभिलेख कक्ष, निगरानी कक्ष और पूछताछ कक्ष अब खुल गए हैं।\"",
            "\"ریکارڈ کمرہ، نگرانی کمرہ اور تفتیشی کمرہ اب کھول دیے گئے ہیں۔\"",
            "„Archiv-, Überwachungs- und Verhörraum sind nun zugänglich.“",
            "\"As salas de Arquivos, Vigilância e Interrogatório agora estão abertas.\"",
            "\"Ruang Arsip, Pengawasan, dan Interogasi kini telah dibuka.\""
        )
        "f1_surv_console" -> furnitureKindName(lang, FurnitureKind.SECURITY_CONSOLE) to pick(
            lang,
            "تقرير شاشات المراقبة:\n• الكاميرا 1 (البوابة الجبلية): التيار مفصول — شغّل المولد الضخم.\n• الكاميرا 2 (الحديقة الثانية): القزم الأصم يتحرك حول النافورة.\n• الكاميرا 3 (بيت الضيوف): العامل يتفقد الحمامات وغرف النزلاء.",
            "Security Monitor Log:\n• Cam 1 (Mountain Gate): Offline — power up the Massive Generator.\n• Cam 2 (Second Garden): Deaf Dwarf patrolling near the stone fountain.\n• Cam 3 (Guest House): Worker inspecting guest bedrooms & bathrooms.",
            "Caméras de Surveillance :\n• Cam 1 (Portail) : Hors ligne — allumez le Générateur.\n• Cam 2 (Jardin) : Nain Sourd près de la fontaine.\n• Cam 3 (Pavillon) : L'Employé patrouille les chambres.",
            "Güvenlik Kameraları:\n• Kam 1 (Dağ Kapısı): Elektrik yok — Jeneratörü çalıştır.\n• Kam 2 (2. Bahçe): Sağır Cüce çeşme etrafında.\n• Kam 3 (Misafirhane): İşçi odaları kontrol ediyor.",
            "گزارش دوربین‌ها:\n• دوربین ۱ (دروازه): برق قطع است — ژنراتور را روشن کنید.\n• دوربین ۲ (باغ دوم): کوتوله ناشنوا کنار فواره.\n• دوربین ۳ (مهمانسرا): کارگر در حال گشت‌زنی.",
            "Cámaras de Seguridad:\n• Cám 1 (Portón): Sin energía — enciende el Generador.\n• Cám 2 (Segundo Jardín): Enano Sordo en la fuente.\n• Cám 3 (Hostal): Trabajador revisando habitaciones.",
            "监控画面记录：\n• 1号镜头（山门）：断电中 — 请启动巨型发电机。\n• 2号镜头（第二花园）：失聪矮人在喷泉附近巡逻。\n• 3号镜头（客房大楼）：工人正在巡查客房与浴室。",
            "Журнал камер:\n• Камера 1 (Ворота): Обесточены — запустите Генератор.\n• Камера 2 (Второй сад): Глухой карлик у фонтана.\n• Камера 3 (Флигель): Работник обходит комнаты.",
            "보안 모니터 기록:\n• Cam 1 (산문): 전력 차단됨 — 대형 발전기를 가동하세요.\n• Cam 2 (제2 정원): 귀머거리 난쟁이 순찰 중.\n• Cam 3 (별관): 일꾼이 객실과 욕실을 점검 중.",
            "監視モニター記録：\n・カメラ1（山門）：停電中 — 巨大発電機を起動せよ。\n・カメラ2（第2庭園）：小人が噴水付近を巡回中。\n・カメラ3（別館）：作業員が客室と浴室を巡回中。",
            "Log Telecamere:\n• Cam 1 (Cancello): Spento — avvia il Generatore.\n• Cam 2 (Secondo Giardino): Nano Sordo alla fontana.\n• Cam 3 (Dependance): Lavoratore nelle camere.",
            "सुरक्षा कैमरा लॉग:\n• कैम 1 (गेट): बिजली बंद — जनरेटर चालू करें।\n• कैम 2 (दूसरा उद्यान): बहरा बौना फव्वारे के पास।\n• कैम 3 (अतिथि गृह): कर्मी कमरों की जांच में।",
            "سیکیورٹی کیمرہ لاگ:\n• کیم 1 (گیٹ): بجلی بند — جنریٹر چلائیں۔\n• کیم 2 (دوسرا باغ): بہرا بونا فوارے کے پاس۔\n• کیم 3 (مہمان خانہ): مزدور کمروں میں۔",
            "Kamera-Protokoll:\n• Cam 1 (Tor): Stromlos — starte den Generator.\n• Cam 2 (Zweiter Garten): Tauber Zwerg am Brunnen.\n• Cam 3 (Gästehaus): Arbeiter kontrolliert Zimmer.",
            "Registro das Câmeras:\n• Câm 1 (Portão): Sem energia — ligue o Gerador.\n• Câm 2 (Segundo Jardim): Anão Surdo na fonte.\n• Câm 3 (Pousada): Trabalhador nos quartos.",
            "Log Kamera Keamanan:\n• Kam 1 (Gerbang): Mati listrik — nyalakan Generator.\n• Kam 2 (Taman Kedua): Kurcaci Tuli di air mancur.\n• Kam 3 (Rumah Tamu): Pekerja memeriksa kamar."
        )
        "f3_beta_sign_1" -> furnitureKindName(lang, FurnitureKind.BETA_DOOR_SIGN) to betaComingMessage(lang)
        else -> furnitureKindName(lang, FurnitureKind.NOTE_STAND) to pick(
            lang,
            "سجل قصر نوسفراتو (Beta 1):\nتمت إعادة تصميم القصر بالكامل وإضافة بيت الضيوف والحديقة الثانية وغرفة المولد الضخم والسرداب السفلي.\nالهدف: فعّل المولد الضخم في الحديقة الثانية، اخلع باب الخدمة بالعتلة، ركّب عجلة البوابة واهرب عبر طريق الجبل!",
            "Nosferatu Manor Chronicle (Beta 1):\nThe Manor has been redesigned with a detached Guest House, Second Fountain Garden, Massive Generator Room, and Sub-Basement Crypt.\nGoal: Power the Massive Generator, pry the Backyard Service Door with the Rusted Crowbar, fit the Gate Crank Wheel, and escape!",
            "Chronique du Manoir (Bêta 1) :\nAlimentez le Générateur Géant, forcez la porte du jardin au pied-de-biche, posez le volant et fuyez !",
            "Malikane Kaydı (Beta 1):\nDev Jeneratörü çalıştırın, bahçe kapısını levyeyle açın, çarkı takın ve dağ kapısından kaçın!",
            "تاریخچه قصر (بتا ۱):\nژنراتور غول‌پیکر را در باغ دوم روشن کنید، درِ باغ را با دیلم باز کنید، چرخ‌دنده را نصب کنید و فرار کنید!",
            "Crónica de la Mansión (Beta 1):\nEnciende el Generador Gigante, abre la puerta trasera con la palanca, coloca el volante y escapa.",
            "诺斯费拉图庄园日志（Beta 1）：\n启动第二花园的巨型发电机，用撬棍撬开后院服务门，装上大门摇柄轮并逃出生天！",
            "Летопись особняка (Бета 1):\nЗапустите Огромный генератор, взломайте дверь ломом, установите штурвал и сбегите!",
            "저택 기록 (베타 1):\n대형 발전기를 가동하고 쇠지렛대로 뒷문을 연 뒤, 크랭크 휠을 장착해 탈출하세요!",
            "屋敷の記録 (Beta 1)：\n巨大発電機を動かし、バールで裏庭の扉を開け、クランク輪を取り付けて脱出せよ！",
            "Cronaca del Maniero (Beta 1):\nAvvia il Generatore Gigante, forza la porta sul retro con il piede di porco, monta il volantino e fuggi!",
            "हवेली अभिलेख (बीटा 1):\nविशाल जनरेटर चालू करें, क्रोबार से दरवाजा खोलें, क्रैंक पहिया लगाएं और भाग निकलें!",
            "حویلی کا ریکارڈ (بیٹا 1):\nدیوہیکل جنریٹر چلائیں، لوہے کی سلاخ سے دروازہ کھولیں، پہیہ لگائیں اور فرار ہوں!",
            "Anwesen-Chronik (Beta 1):\nStarte den Riesengenerator, heble die Gartentür auf, montiere das Handrad und fliehe!",
            "Crônica da Mansão (Beta 1):\nLigue o Gerador Gigante, force a porta com o pé de cabra, instale o volante e fuja!",
            "Catatan Puri (Beta 1):\nNyalakan Generator Raksasa, congkel pintu taman dengan linggis, pasang roda engkol, dan kaburlah!"
        )
    }

    fun introSubtitle(lang: GameLanguage, stage: Int): String = when (stage) {
        0 -> pick(
            lang,
            "ليلة التوصيل الأخيرة... السيارة تقترب من قصر نوسفراتو المنعزل.",
            "The last delivery of the night... approaching Nosferatu's isolated manor.",
            "La dernière livraison de la nuit... la voiture approche du manoir de Nosferatu.",
            "Gecenin son teslimatı... araba Nosferatu'nun ıssız malikanesine yaklaşıyor.",
            "آخرین تحویل شب... خودرو به عمارت متروک نوسفراتو نزدیک می‌شود.",
            "La última entrega de la noche... el coche se acerca a la mansión de Nosferatu.",
            "今夜最后一单派送……汽车正驶向偏僻的诺斯费拉图庄园。",
            "Последняя доставка этой ночи... машина подъезжает к особняку Носферату.",
            "오늘 밤 마지막 배달... 차가 외딴 노스페라투 저택에 가까워진다.",
            "今夜最後の配達……車が人里離れたノスフェラトゥの館へ近づく。",
            "L'ultima consegna della notte... l'auto si avvicina al maniero di Nosferatu.",
            "रात की आखिरी डिलीवरी... गाड़ी नोस्फेरातु की सुनसान हवेली की ओर बढ़ रही है।",
            "رات کی آخری ڈیلیوری... گاڑی نوسفراتو کی سنسان حویلی کے قریب پہنچ رہی ہے۔",
            "Die letzte Lieferung der Nacht... das Auto nähert sich Nosferatus Anwesen.",
            "A última entrega da noite... o carro se aproxima da mansão de Nosferatu.",
            "Pengantaran terakhir malam ini... mobil mendekati puri terpencil Nosferatu."
        )
        1 -> pick(
            lang,
            "توقفت السيارة أمام القصر. المكان غارق في صمت مريب...",
            "The engine dies outside the manor. A chilling silence surrounds the gate...",
            "La voiture s'arrête devant le manoir. Un silence glacial règne...",
            "Araba malikanenin önünde durdu. Etrafta ürpertici bir sessizlik var...",
            "ماشین جلوی عمارت ایستاد. سکوت سرد و ترسناکی همه‌جا را گرفته...",
            "El coche se detiene frente a la mansión. Un silencio helado lo cubre todo...",
            "汽车停在庄园前，四周笼罩着令人毛骨悚然的死寂……",
            "Машина остановилась у особняка. Вокруг стоит зловещая тишина...",
            "차가 저택 앞에 멈췄다. 소름 끼치는 정적이 감돈다...",
            "館の前で車が止まった。不気味な静寂が辺りを包んでいる……",
            "L'auto si ferma davanti al maniero. Un silenzio gelido avvolge tutto...",
            "गाड़ी हवेली के बाहर रुक गई। चारों ओर भयानक सन्नाटा है...",
            "گاڑی حویلی کے باہر رک گئی۔ ہر طرف خوفناک سناٹا ہے...",
            "Der Wagen hält vor dem Anwesen. Eine eisige Stille liegt über dem Tor...",
            "O carro para diante da mansão. Um silêncio arrepiante toma conta...",
            "Mobil berhenti di depan puri. Kesunyian mencekam menyelimuti gerbang..."
        )
        2 -> pick(
            lang,
            "اقتربت من البوابة الرئيسية لتسليم الطرد والرحيل سريعاً...",
            "Stepping out with the parcel, you walk toward the heavy manor door...",
            "Vous descendez avec le colis et marchez vers la grande porte...",
            "Paketi alıp ağır malikane kapısına doğru yürüyorsun...",
            "با بسته پیاده می‌شوی و به سمت درِ سنگین عمارت قدم برمی‌داری...",
            "Bajas con el paquete y caminas hacia la pesada puerta principal...",
            "你拿着包裹下车，一步步走向沉重的庄园大门……",
            "Взяв посылку, вы выходите и идёте к тяжёлой двери особняка...",
            "소포를 들고 차에서 내려 무거운 저택 대문으로 걸어간다...",
            "荷物を抱えて車を降り、重厚な館の扉へと歩み寄る……",
            "Scendi con il pacco e ti avvii verso il pesante portone del maniero...",
            "पार्सल लेकर आप भारी मुख्य दरवाज़े की ओर बढ़ते हैं...",
            "پارسل لے کر آپ بھاری مرکزی دروازے کی طرف بڑھتے ہیں...",
            "Mit dem Paket gehst du auf das schwere Herrenhaustor zu...",
            "Você desce com o pacote e caminha até a pesada porta principal...",
            "Membawa paket, kamu berjalan menuju pintu utama puri yang berat..."
        )
        3 -> pick(
            lang,
            "طرقت الباب... وانتظرت في الظلام دون أي جواب.",
            "You knock on the oak door... and wait in the cold dark.",
            "Vous frappez à la porte... et attendez dans l'obscurité.",
            "Kapıyı çaldın... soğuk karanlıkta bekliyorsun.",
            "در زدی... و در تاریکی سرد منتظر ماندی.",
            "Llamas a la puerta... y esperas en la fría oscuridad.",
            "你敲响了大门……在冰冷的黑暗中等待回应。",
            "Вы стучите в дверь... и ждёте в холодной темноте.",
            "문을 두드리고... 차가운 어둠 속에서 기다린다.",
            "扉をノックし……冷たい闇の中で返事を待つ。",
            "Bussi al portone... e attendi nel buio gelido.",
            "आप दरवाज़ा खटखटाते हैं... और ठंडे अंधेरे में इंतज़ार करते हैं।",
            "آپ دروازہ کھٹکھٹاتے ہیں... اور سرد اندھیرے میں انتظار کرتے ہیں۔",
            "Du klopfst an die Eichentür... und wartest in der kalten Dunkelheit.",
            "Você bate à porta... e aguarda na escuridão gelada.",
            "Kamu mengetuk pintu kayu... dan menunggu dalam gelap yang dingin."
        )
        4 -> pick(
            lang,
            "فُتح الباب ببطء... فدخلت إلى القاعة المظلمة...",
            "The door creaks open on its own... you step inside the dark hall...",
            "La porte s'ouvre lentement... vous entrez dans le hall obscur...",
            "Kapı ağır ağır açıldı... karanlık salona adım attın...",
            "در به آرامی باز شد... وارد تالار تاریک شدی...",
            "La puerta se abre lentamente... entras en el vestíbulo oscuro...",
            "大门缓缓吱呀打开……你踏入了漆黑的大厅……",
            "Дверь со скрипом открывается... вы входите в тёмный зал...",
            "문이 삐걱거리며 열리고... 어두운 홀 안으로 발을 들인다...",
            "扉が軋んで開き……暗い広間へと足を踏み入れる……",
            "Il portone si apre cigolando... entri nell'atrio oscuro...",
            "दरवाज़ा चरमराकर खुलता है... आप अंधेरे हॉल में कदम रखते हैं...",
            "دروازہ چرچراتے ہوئے کھلتا ہے... آپ تاریک ہال میں قدم رکھتے ہیں...",
            "Die Tür knarrt auf... du trittst in die dunkle Halle...",
            "A porta range ao abrir... você entra no salão escuro...",
            "Pintu berderit terbuka... kamu melangkah ke dalam aula yang gelap..."
        )
        else -> pick(
            lang,
            "لقد كان فخاً! سكان القصر يطبقون عليك من الظلال!",
            "It was a trap! The manor's inhabitants lunge from the shadows!",
            "C'était un piège ! Les habitants du manoir surgissent de l'ombre !",
            "Bu bir tuzaktı! Malikanenin sakinleri gölgelerden üzerine atılıyor!",
            "تله بود! ساکنان عمارت از سایه‌ها به تو حمله می‌کنند!",
            "¡Era una trampa! ¡Los habitantes de la mansión saltan desde las sombras!",
            "这是个陷阱！庄园的居民从阴影中扑了出来！",
            "Это ловушка! Обитатели особняка набрасываются из темноты!",
            "함정이었다! 저택의 주민들이 그림자 속에서 덮쳐온다!",
            "罠だった！館の住人たちが闇から襲いかかる！",
            "Era una trappola! Gli abitanti del maniero balzano dall'ombra!",
            "यह एक जाल था! हवेली के निवासी अंधेरे से झपट पड़ते हैं!",
            "یہ ایک جال تھا! حویلی کے مکین سائے سے جھپٹ پڑتے ہیں!",
            "Eine Falle! Die Bewohner des Anwesens stürzen aus den Schatten!",
            "Era uma armadilha! Os habitantes da mansão avançam das sombras!",
            "Itu jebakan! Penghuni puri menerkammu dari bayangan!"
        )
    }

    fun escapeEndingTitle(lang: GameLanguage, kind: EscapeEndingKind): String = when (kind) {
        EscapeEndingKind.MOUNTAIN -> pick(lang, "نهاية الجبل", "Mountain Ending", "Fin Montagne", "Dağ Sonu", "پایان کوه", "Final Montaña", "山路结局", "Горная концовка", "산길 엔딩", "山道エンド", "Finale Montagna", "पहाड़ी अंत", "پہاڑی اختتام", "Berg-Ende", "Final Montanha", "Akhir Gunung")
        EscapeEndingKind.MINE -> pick(lang, "نهاية المنجم", "Mine Ending", "Fin Mine", "Maden Sonu", "پایان معدن", "Final Mina", "矿洞结局", "Шахтная концовка", "광산 엔딩", "鉱山エンド", "Finale Miniera", "खान अंत", "کان کا اختتام", "Minen-Ende", "Final Mina", "Akhir Tambang")
        EscapeEndingKind.GENIE -> pick(lang, "نهاية مارد الفانوس", "Genie of the Lantern Ending", "Fin du Génie", "Fener Cini Sonu", "پایان غول فانوس", "Final del Genio", "神灯精灵结局", "Концовка Джинна", "랜턴 지니 엔딩", "魔人エンド", "Finale del Genio", "जिन्न का अंत", "فانوس کے جن کا اختتام", "Flaschengeist-Ende", "Final do Gênio", "Akhir Jin Lentera")
    }

    fun escapeRouteMilestones(lang: GameLanguage, kind: EscapeEndingKind, p: PuzzleProgress): List<Pair<String, Boolean>> = when (kind) {
        EscapeEndingKind.MOUNTAIN -> listOf(
            pick(lang, "فتح غرفة السجلات", "Unlock Records Room", "Ouvrir les Archives", "Kayıt Odasını aç", "باز کردن اتاق اسناد", "Abrir Sala de Archivos", "打开档案室", "Открыть архив", "기록실 열기", "記録室を開ける", "Apri Archivio", "अभिलेख कक्ष खोलें", "ریکارڈ کمرہ کھولیں", "Archiv öffnen", "Abrir Arquivos", "Buka Ruang Arsip") to p.recordsUnlocked,
            pick(lang, "فتح غرفة المراقبة", "Unlock Surveillance Room", "Ouvrir la Surveillance", "Gözetim Odasını aç", "باز کردن اتاق مراقبت", "Abrir Sala Vigilancia", "打开监控室", "Открыть пост охраны", "감시실 열기", "監視室を開ける", "Apri Sorveglianza", "निगरानी कक्ष खोलें", "نگرانی کمرہ کھولیں", "Überwachung öffnen", "Abrir Vigilância", "Buka Pengawasan") to p.surveillanceUnlocked,
            pick(lang, "فتح غرفة التحقيق السرية", "Unlock Interrogation Room", "Ouvrir l'Interrogatoire", "Sorgu Odasını aç", "باز کردن اتاق بازجویی", "Abrir Interrogatorio", "打开审讯室", "Открыть допросную", "심문실 열기", "尋問室を開ける", "Apri Interrogatori", "पूछताछ कक्ष खोलें", "تفتیشی کمرہ کھولیں", "Verhörraum öffnen", "Abrir Interrogatório", "Buka Interogasi") to p.interrogationUnlocked,
            pick(lang, "دخول مبنى بيت الضيوف", "Enter Detached Guest House", "Entrer dans le Pavillon", "Misafirhaneye gir", "ورود به مهمانسرا", "Entrar al Hostal", "进入独立客房大楼", "Войти во флигель", "별관 들어가기", "別館に入る", "Entra nella Dependance", "अतिथि गृह में प्रवेश", "مہمان خانے میں داخل ہوں", "Gästehaus betreten", "Entrar na Pousada", "Masuk Rumah Tamu") to p.guestHouseUnlocked,
            pick(lang, "تشغيل المولد الضخم الخارجي", "Power Up Massive Generator", "Alimenter le Générateur", "Dev Jeneratörü çalıştır", "روشن کردن ژنراتور", "Encender el Generador", "启动巨型发电机", "Запустить генератор", "대형 발전기 가동", "巨大発電機を起動", "Avvia il Generatore", "विशाल जनरेटर चलाएं", "دیوہیکل جنریٹر چلائیں", "Riesengenerator starten", "Ligar o Gerador", "Nyalakan Generator") to p.generatorPowered,
            pick(lang, "خلع حاجز الحديقة بالعتلة", "Pry Service Door with Crowbar", "Forcer porte au pied-de-biche", "Kapıyı levyeyle aç", "باز کردن در با دیلم", "Forzar puerta con palanca", "用撬棍撬开服务门", "Взломать дверь ломом", "쇠지렛대로 문 열기", "バールで扉をこじ開ける", "Forza porta col piede di porco", "क्रोबार से दरवाजा खोलें", "لوہے کی سلاخ سے دروازہ کھولیں", "Tür aufhebeln", "Forçar porta", "Congkel pintu taman") to p.gardenServiceCleared,
            pick(lang, "تركيب عجلة تدوير البوابة", "Install Gate Crank Wheel", "Poser le volant du portail", "Kapı çarkını tak", "نصب چرخ‌دنده دروازه", "Instalar volante del portón", "安装大门摇柄轮", "Установить штурвал", "크랭크 휠 장착", "クランク輪を取り付け", "Monta il volantino", "क्रैंक पहिया लगाएं", "گیٹ کا پہیہ لگائیں", "Handrad montieren", "Instalar volante", "Pasang roda engkol") to p.mountainHandleInstalled,
            pick(lang, "فتح بوابة الجبل والهروب", "Open Mountain Gate & Escape", "Ouvrir le portail et fuir", "Dağ kapısını aç ve kaç", "باز کردن دروازه کوه و فرار", "Abrir portón y escapar", "打开山门逃脱", "Открыть ворота и сбежать", "산문 열고 탈출", "山門を開けて脱出", "Apri cancello e fuggi", "पहाड़ी गेट खोलकर भागें", "پہاڑی گیٹ کھول کر فرار ہوں", "Bergtor öffnen & fliehen", "Abrir portão e fugir", "Buka gerbang gunung & kabur") to p.mountainGateUnlocked
        )
        EscapeEndingKind.MINE -> listOf(
            pick(lang, "فتح مخزن القبو الحديدي", "Unlock Iron Storage (Rusty Key)", "Ouvrir entrepôt fer", "Demir depoyu aç", "باز کردن انبار آهنی", "Abrir almacén hierro", "打开地下铁储藏室", "Открыть железный склад", "철제 창고 열기", "鉄倉庫を開ける", "Apri deposito ferro", "लोहे का गोदाम खोलें", "آہنی اسٹور کھولیں", "Eisenspeicher öffnen", "Abrir depósito de ferro", "Buka gudang besi") to p.ironStorageUnlocked,
            pick(lang, "فتح بوابة مدخل المنجم", "Unlock Mine Entrance Gate", "Ouvrir grille de la mine", "Maden kapısını aç", "باز کردن دروازه معدن", "Abrir reja de la mina", "打开矿洞铁门", "Открыть ворота шахты", "광산 입구 열기", "鉱山ゲートを開ける", "Apri cancello miniera", "खान का गेट खोलें", "کان کا گیٹ کھولیں", "Minentor öffnen", "Abrir portão da mina", "Buka gerbang tambang") to p.mineGateUnlocked,
            pick(lang, "تحريك عربة المنجم بهدوء", "Move Minecart quietly", "Déplacer le wagonnet", "Vagonu sessizce it", "هل دادن واگن معدن", "Mover vagoneta", "安静推开矿车", "Сдвинуть вагонетку", "조용히 광산 수레 밀기", "静かにトロッコを動かす", "Sposta carrello", "खान गाड़ी चुपचाप हटाएं", "کان کی گاڑی خاموشی سے ہٹائیں", "Lore leise verschieben", "Mover vagoneta", "Geser kereta tambang") to p.minecartMoved,
            pick(lang, "فتح غرفة تحكم المنجم", "Unlock Mine Control Room", "Ouvrir salle contrôle", "Kontrol odasını aç", "باز کردن اتاق کنترل", "Abrir sala control", "打开矿洞控制室", "Открыть диспетчерскую", "광산 제어실 열기", "鉱山制御室を開ける", "Apri sala controllo", "नियंत्रण कक्ष खोलें", "کنٹرول روم کھولیں", "Kontrollraum öffnen", "Abrir sala controle", "Buka ruang kontrol") to p.mineControlUnlocked,
            pick(lang, "وضع عبوة التفجير على الجدار", "Place Blast Charge on Wall", "Poser la charge explosive", "Patlayıcıyı duvara yerleştir", "قرار دادن بسته انفجاری", "Colocar carga en muro", "在石墙放置爆破包", "Установить заряд на стену", "돌벽에 폭파 장치 설치", "石壁に爆薬を設置", "Piazza carica sul muro", "दीवार पर विस्फोटक लगाएं", "دیوار پر چارج لگائیں", "Sprengladung anbringen", "Colocar carga na parede", "Pasang peledak di dinding") to p.blastChargePlaced,
            pick(lang, "تفعيل العبوة والهروب", "Detonate Wall & Escape", "Détoner et fuir", "Duvarı patlat ve kaç", "انفجار دیوار و فرار", "Detonar y escapar", "引爆石墙逃脱", "Подорвать стену и уйти", "벽 폭파 후 탈출", "壁を爆破して脱出", "Detona e fuggi", "विस्फोट करें और भागें", "دھماکہ کریں اور فرار ہوں", "Sprengen & entkommen", "Detonar e fugir", "Ledakkan & kabur") to p.mineWallBreached
        )
        EscapeEndingKind.GENIE -> listOf(
            pick(lang, "تشغيل الأسطوانات الـ4 بالترتيب (الطابق الثالث)", "Play 4 Discs in order (3rd Floor)", "Jouer les 4 disques (3e étage)", "4 Plağı sırayla çal (3. Kat)", "پخش ۴ صفحه به ترتیب (طبقه ۳)", "Tocar 4 discos en orden", "按顺序播放4张唱片（三楼）", "Включить 4 пластинки по порядку", "4개 음반 순서대로 재생 (3층)", "4枚のレコードを順に再生 (3階)", "Suona i 4 dischi in ordine", "4 डिस्क क्रम से चलाएं", "4 ڈسک ترتیب سے چلائیں", "4 Platten der Reihe nach abspielen", "Tocar os 4 discos em ordem", "Putar 4 piringan berurutan") to p.recordPlayerSolved,
            pick(lang, "فتح خزنة المعمل وأخذ الفانوس القديم", "Open Lab Safe for Ancient Lantern", "Ouvrir coffre labo (Lanterne)", "Lab kasasından Feneri al", "گرفتن فانوس از گاوصندوق آزمایشگاه", "Abrir caja lab por la Linterna", "打开实验室保险箱获得神灯", "Открыть сейф лаб. ради фонаря", "실험실 금고에서 고대 랜턴 획득", "実験室金庫からランタン入手", "Apri cassaforte lab per Lanterna", "लैब तिजोरी से लालटेन लें", "لیب تجوری سے فانوس لیں", "Labortresor für Laterne öffnen", "Abrir cofre lab pela Lanterna", "Buka brankas lab untuk Lentera") to p.labSafeOpened,
            pick(lang, "فتح الممر السفلي السري بالقبو", "Unlock Basement Lower Corridor", "Ouvrir le couloir bas du sous-sol", "Bodrum alt koridorunu aç", "باز کردن راهروی زیرین زیرزمین", "Abrir pasillo bajo del sótano", "打开地下室秘密下层走廊", "Открыть нижний коридор", "지하실 비밀 하층 복도 열기", "地下の秘密下層廊下を開錠", "Apri corridoio basso", "तहखाने का निचला गलियारा खोलें", "تہہ خانے کی نچلی راہداری کھولیں", "Unteren Kellergang öffnen", "Abrir corredor baixo", "Buka lorong bawah") to p.lowerCorridorUnlocked,
            pick(lang, "وضع الفانوس على الطاولة واستدعاء المارد", "Place & rub Lantern to summon Genie", "Poser la lanterne et invoquer le Génie", "Feneri masaya koy ve Cini çağır", "قرار دادن فانوس و احضار غول", "Invocar al Genio de la Linterna", "放置并擦拭神灯召唤灯神", "Поставить фонарь и призвать Джинна", "랜턴을 올려 지니 소환", "ランタンを置いて魔人を召喚", "Evoca il Genio della Lanterna", "लालटेन रखकर जिन्न बुलाएं", "فانوس رکھ کر جن کو بلائیں", "Laterne reiben & Geist rufen", "Invocar o Gênio da Lanterna", "Panggil Jin Lentera") to p.genieSummoned,
            pick(lang, "جمع 8 مصابيح في المتاهة الصفراء (${p.lampsCollected}/8)", "Collect 8 Lamps in Yellow Maze (${p.lampsCollected}/8)", "Collecter 8 lampes (${p.lampsCollected}/8)", "Sarı labirentte 8 lamba topla (${p.lampsCollected}/8)", "جمع‌آوری ۸ چراغ در هزارتوی زرد (${p.lampsCollected}/8)", "Reunir 8 lámparas (${p.lampsCollected}/8)", "在黄色迷宫收集8盏小灯 (${p.lampsCollected}/8)", "Собрать 8 ламп в лабиринте (${p.lampsCollected}/8)", "노란 미로에서 램프 8개 수집 (${p.lampsCollected}/8)", "黄色い迷路でランプ8個回収 (${p.lampsCollected}/8)", "Raccogli 8 lampade (${p.lampsCollected}/8)", "पीली भूलभुलैया में 8 लैम्प चुनें (${p.lampsCollected}/8)", "پیلی بھول بھلیاں میں 8 لیمپ جمع کریں (${p.lampsCollected}/8)", "8 Lampen im Labyrinth sammeln (${p.lampsCollected}/8)", "Coletar 8 lâmpadas (${p.lampsCollected}/8)", "Kumpulkan 8 lampu (${p.lampsCollected}/8)") to (p.lampsCollected >= 8),
            pick(lang, "فتح باب الهروب الثالث بمفتاح المارد", "Unlock Third Escape Door with Genie Key", "Ouvrir la 3e porte avec la clé", "Cin anahtarıyla 3. kapıyı aç", "باز کردن در فرار سوم با کلید غول", "Abrir 3.ª puerta con llave del Genio", "用灯神钥匙打开第三逃生门", "Открыть третью дверь ключом Джинна", "지니 열쇠로 제3 탈출문 열기", "魔人の鍵で第3の扉を開ける", "Apri la 3ª porta col Genio", "जिन्न चाबी से तीसरा द्वार खोलें", "جن چابی سے تیسرا دروازہ کھولیں", "Drittes Tor mit Geist-Schlüssel öffnen", "Abrir 3ª porta com chave do Gênio", "Buka pintu ketiga dengan Kunci Jin") to p.genieDoorUnlocked
        )
    }

    fun formatDuration(lang: GameLanguage, sec: Float): String {
        val s = sec.toInt()
        return when {
            sec >= 115f -> pick(
                lang,
                "دقيقتان", "2 min", "2 min", "2 dk", "۲ دقیقه", "2 min",
                "2分钟", "2 мин", "2분", "2分", "2 min", "2 मिनट",
                "2 منٹ", "2 Min.", "2 min", "2 mnt"
            )
            sec >= 85f -> pick(
                lang,
                "دقيقة ونصف", "1m 30s", "1m 30s", "1 dk 30 sn", "۱ دقیقه و نیم", "1m 30s",
                "1分30秒", "1 мин 30 с", "1분 30초", "1分30秒", "1m 30s", "1 मि 30 से",
                "1 منٹ 30 سیکنڈ", "1 Min. 30 Sek.", "1m 30s", "1m 30d"
            )
            else -> pick(
                lang,
                "$s ثانية", "${s}s", "${s} s", "${s} sn", "$s ثانیه", "${s} s",
                "${s}秒", "${s} с", "${s}초", "${s}秒", "${s} s", "$s सेकंड",
                "$s سیکنڈ", "${s} Sek.", "${s} s", "${s} dtk"
            )
        }
    }

    fun toast(lang: GameLanguage, key: ToastKey, arg1: String = "", arg2: String = ""): String = when (key) {
        ToastKey.NO_FLASHLIGHT -> pick(lang, "لا تملك مصباحاً بعد — ابحث في درج الزنزانة الأولى", "No flashlight yet — search Cell #1 drawer", "Pas de lampe — fouillez la cellule 1", "Fenerin yok — 1. Hücre çekmecesine bak", "چراغ‌قوه ندارید — کشوی سلول ۱ را بگردید", "Sin linterna — busca en el cajón de la Celda 1", "还没有手电筒 — 去1号牢房抽屉寻找", "Нет фонаря — ищите в ящике камеры 1", "손전등 없음 — 1번 감방 서랍을 확인하세요", "懐中電灯がない — 第1独房の引き出しを探せ", "Nessuna torcia — cerca nel cassetto della Cella 1", "टॉर्च नहीं है — कोठरी 1 की दराज देखें", "ٹارچ نہیں ہے — سیل 1 کی دراز دیکھیں", "Keine Lampe — suche in der Schublade von Zelle 1", "Sem lanterna — procure na gaveta da Cela 1", "Belum punya senter — cari di laci Sel 1")
        ToastKey.BATTERY_EMPTY -> pick(lang, "نفدت بطارية المصباح — ابحث عن بطارية", "Flashlight battery empty — find a battery", "Batterie vide — trouvez une pile", "Fener pili bitti — pil ara", "باتری تمام شد — باتری پیدا کنید", "Batería agotada — busca una batería", "手电筒电量耗尽 — 寻找电池", "Батарея села — найдите батарейку", "배터리 방전 — 배터리를 찾으세요", "電池切れ — 電池を探そう", "Batteria scarica — trova una batteria", "बैटरी खत्म — नई बैटरी खोजें", "بیٹری ختم — نئی بیٹری تلاش کریں", "Batterie leer — finde eine Batterie", "Bateria vazia — encontre outra", "Baterai habis — cari baterai")
        ToastKey.FLASHLIGHT_PICKED -> pick(lang, "التقطت المصباح اليدوي!", "Picked up the Flashlight!", "Lampe torche récupérée !", "El Feneri alındı!", "چراغ‌قوه را برداشتید!", "¡Linterna recogida!", "拾取了手电筒！", "Фонарик подобран!", "손전등을 획득했습니다!", "懐中電灯を手に入れた！", "Torcia raccolta!", "टॉर्च मिल गई!", "ٹارچ مل گئی!", "Taschenlampe aufgenommen!", "Lanterna coletada!", "Senter diambil!")
        ToastKey.BATTERY_CHARGED -> pick(lang, "تم شحن بطارية المصباح!", "Flashlight battery recharged!", "Batterie rechargée !", "Fener pili şarj edildi!", "باتری چراغ‌قوه شارژ شد!", "¡Batería recargada!", "手电筒电量已补充！", "Фонарик заряжен!", "손전등 배터리 충전됨!", "懐中電灯を充電した！", "Batteria ricaricata!", "टॉर्च चार्ज हो गई!", "ٹارچ چارج ہو گئی!", "Taschenlampe aufgeladen!", "Bateria recarregada!", "Baterai senter terisi!")
        ToastKey.DART_PICKED -> pick(lang, "التقطت إبرة خشبية مخدرة (الاحتياطي: $arg1)", "Picked up Wooden Dart (Reserve: $arg1)", "Fléchette récupérée (Réserve : $arg1)", "Ahşap İğne alındı (Yedek: $arg1)", "سوزن چوبی برداشته شد (ذخیره: $arg1)", "Dardo recogido (Reserva: $arg1)", "拾取木制麻醉针（备用：$arg1）", "Дротик подобран (Запас: $arg1)", "나무 마취침 획득 (예비: $arg1)", "木製麻酔針を入手 (予備: $arg1)", "Dardo raccolto (Riserva: $arg1)", "लकड़ी की सुई मिली (शेष: $arg1)", "لکڑی کی سوئی ملی (ذخیرہ: $arg1)", "Holzpfeil erhalten (Vorrat: $arg1)", "Dardo coletado (Reserva: $arg1)", "Jarum kayu diambil (Cadangan: $arg1)")
        ToastKey.BAG_FULL -> pick(lang, "الخانات ممتلئة (5/5) — ارمِ أداة أولاً", "Inventory full (5/5) — drop an item first", "Sac plein (5/5) — lâchez un objet", "Çanta dolu (5/5) — önce eşya bırak", "کوله پر است (۵/۵) — یک وسیله بیندازید", "Inventario lleno (5/5) — suelta algo", "背包已满 (5/5) — 先丢弃物品", "Инвентарь полон (5/5) — выбросьте предмет", "가방 가득 참 (5/5) — 아이템을 버리세요", "持ち物がいっぱい (5/5) — 何か捨てて", "Zaino pieno (5/5) — lascia un oggetto", "बैग भरा है (5/5) — पहले कुछ फेंकें", "بیگ بھرا ہے (5/5) — پہلے کوئی چیز پھینکیں", "Inventar voll (5/5) — wirf etwas weg", "Inventário cheio (5/5) — solte um item", "Tas penuh (5/5) — buang barang dulu")
        ToastKey.GUN_PICKED -> pick(lang, "التقطت مسدس التخدير الخشبي! (2/2)", "Picked up Wooden Tranq Gun! (2/2 loaded)", "Pistolet tranquillisant récupéré ! (2/2)", "Ahşap Bayıltıcı Silah alındı! (2/2)", "تفنگ بیهوشی چوبی را برداشتید! (۲/۲)", "¡Pistola sedante recogida! (2/2)", "获得木刺麻醉枪！（已装填 2/2）", "Транквилизатор взят! (2/2)", "나무 마취총 획득! (2/2 장전)", "木製麻酔銃を入手！(2/2 装填済)", "Pistola sedativa raccolta! (2/2)", "लकड़ी की बेहोशी गन मिली! (2/2)", "لکڑی کی بے ہوشی گن ملی! (2/2)", "Betäubungspistole erhalten! (2/2)", "Pistola tranquilizante obtida! (2/2)", "Pistol Bius Kayu didapat! (2/2)")
        ToastKey.ITEM_PICKED -> "${GameStrings.of(lang).pickUpPrefix}: $arg1"
        ToastKey.GUN_FULL -> pick(lang, "المسدس ممتلئ بالفعل (2/2)", "Gun is already fully loaded (2/2)", "Déjà chargé (2/2)", "Silah zaten dolu (2/2)", "تفنگ پر است (۲/۲)", "Ya está cargada (2/2)", "弹匣已满 (2/2)", "Уже заряжено (2/2)", "이미 장전됨 (2/2)", "すでに満タン (2/2)", "Già carica (2/2)", "गन पहले से भरी है (2/2)", "گن پہلے سے بھری ہے (2/2)", "Bereits voll geladen (2/2)", "Já carregada (2/2)", "Sudah penuh (2/2)")
        ToastKey.NO_RESERVE_DARTS -> pick(lang, "لا توجد إبر خشبية احتياطية", "No reserve wooden darts left", "Aucune fléchette en réserve", "Yedek ahşap iğne yok", "سوزن چوبی ذخیره نمانده", "No quedan dardos de reserva", "没有备用麻醉针了", "Нет запасных дротиков", "예비 마취침이 없습니다", "予備の麻酔針がありません", "Nessun dardo di riserva", "कोई अतिरिक्त सुई नहीं बची", "کوئی اضافی سوئی نہیں بچی", "Keine Ersatzpfeile mehr", "Sem dardos reserva", "Tidak ada jarum cadangan")
        ToastKey.GUN_RELOADED -> "${GameStrings.of(lang).reload}: $arg1/2 (+$arg2)"
        ToastKey.OUT_OF_DARTS -> pick(lang, "نفدت الإبر الخشبية! ابحث عنها في القصر", "Out of wooden darts! Search the palace", "Plus de fléchettes ! Fouillez le palais", "Ahşap iğne bitti! Sarayda ara", "سوزن چوبی تمام شد!", "¡Sin dardos! Busca en el palacio", "麻醉针耗尽！在宫殿里寻找", "Дротики кончились! Ищите во дворце", "마취침 소진! 저택을 수색하세요", "麻酔針切れ！館内を探せ", "Dardi finiti! Cerca nel palazzo", "सुइयां खत्म! महल में खोजें", "سوئیاں ختم! محل میں تلاش کریں", "Keine Pfeile! Durchsuche den Palast", "Sem dardos! Procure no palácio", "Jarum habis! Cari di istana")
        ToastKey.ENEMY_TOO_FAR -> pick(lang, "العدو بعيد جداً! اقترب أكثر", "Enemy too far! Get closer", "Ennemi trop loin ! Approchez", "Düşman çok uzak! Yaklaş", "دشمن خیلی دور است! نزدیک‌تر شوید", "¡Enemigo muy lejos! Acércate", "敌人太远！靠近些", "Враг слишком далеко! Подойдите", "적이 너무 멉니다! 가까이 가세요", "敵が遠すぎる！近づけ", "Nemico troppo lontano!", "दुश्मन बहुत दूर है! पास आएं", "دشمن بہت دور ہے! قریب آئیں", "Gegner zu weit weg!", "Inimigo longe demais!", "Musuh terlalu jauh! Mendekatlah")
        ToastKey.AIM_CLOSER -> pick(lang, "وجّه التصويب نحو العدو عن قرب!", "Aim directly at an enemy!", "Visez directement un ennemi !", "Doğrudan düşmana nişan al!", "مستقیم به سمت دشمن نشانه بگیرید!", "¡Apunta directo al enemigo!", "请瞄准敌人射击！", "Цельтесь прямо во врага!", "적을 정확히 조준하세요!", "敵を直接狙え！", "Mira dritto al nemico!", "सीधे दुश्मन पर निशाना लगाएं!", "سیدھے دشمن پر نشانہ لگائیں!", "Ziele direkt auf einen Gegner!", "Mire diretamente no inimigo!", "Bidik langsung ke musuh!")
        ToastKey.NOSFERATU_DASHED -> pick(lang, "انتقل نوسفراتو فجأة لليسار! أطلق الطلقة الثانية!", "Nosferatu dashed LEFT! Fire the 2nd dart!", "Nosferatu a esquivé à GAUCHE ! Tirez encore !", "Nosferatu aniden SOLA kaçtı! 2. atışı yap!", "نوسفراتو ناگهان به چپ جهید! تیر دوم را بزنید!", "¡Nosferatu esquivó a la IZQUIERDA! ¡Dispara otra!", "诺斯费拉图突然向左闪避！快射第二发！", "Носферату ушёл ВЛЕВО! Стреляй второй!", "노스페라투가 왼쪽으로 회피! 두 번째 발사!", "ノスフェラトゥが左へ回避！2発目を撃て！", "Nosferatu scattato a SINISTRA! Spara il 2°!", "नोस्फेरातु बाईं ओर हटा! दूसरा शॉट मारें!", "نوسفراتو بائیں طرف گیا! دوسری گولی چلائیں!", "Nosferatu wich nach LINKS aus! Schieß nochmal!", "Nosferatu desviou à ESQUERDA! Atire o 2º!", "Nosferatu menghindar ke KIRI! Tembak ke-2!")
        ToastKey.ENEMY_TRANQUILIZED -> pick(
            lang,
            "$arg1 — سقط مخدراً ($arg2)",
            "$arg1 — Sedated ($arg2)",
            "$arg1 — Endormi ($arg2)",
            "$arg1 — Bayıldı ($arg2)",
            "$arg1 — بیهوش شد ($arg2)",
            "$arg1 — Sedado ($arg2)",
            "$arg1 — 已麻醉倒地（$arg2）",
            "$arg1 — Усыплён ($arg2)",
            "$arg1 — 마취됨 ($arg2)",
            "$arg1 — 気絶 ($arg2)",
            "$arg1 — Sedato ($arg2)",
            "$arg1 — बेहोश ($arg2)",
            "$arg1 — بے ہوش ($arg2)",
            "$arg1 — Betäubt ($arg2)",
            "$arg1 — Sedado ($arg2)",
            "$arg1 — Pingsan ($arg2)"
        )
        ToastKey.SHOVED_AWAY -> pick(lang, "دفعته بعيداً! اهرب بسرعة!", "Pushed back! Run now!", "Repoussé ! Fuyez vite !", "Onu ittin! Hemen kaç!", "هلش دادی! سریع فرار کن!", "¡Empujado! ¡Corre!", "推开了敌人！快跑！", "Оттолкнул! Беги!", "밀쳐냈다! 빨리 도망쳐!", "押し返した！今すぐ逃げろ！", "Respinto! Corri!", "धक्का दे दिया! जल्दी भागो!", "دھکا دے دیا! جلدی بھاگو!", "Weggestoßen! Lauf!", "Empurrado! Corra!", "Berhasil didorong! Cepat lari!")
        ToastKey.NEED_MECH_HANDLE_FIRST -> pick(lang, "ركّب المقبض الميكانيكي أولاً", "Install the Mechanical Handle first", "Installez d'abord la poignée mécanique", "Önce Mekanik Kolu tak", "ابتدا دسته مکانیکی را نصب کنید", "Instala la manivela primero", "请先安装机械手柄", "Сначала установите рукоять", "먼저 기계 손잡이를 장착하세요", "先に機械ハンドルを取り付けて", "Installa prima la maniglia", "पहले मैकेनिकल हैंडल लगाएं", "پہلے مکینیکل ہینڈل لگائیں", "Zuerst Mechanikgriff anbringen", "Instale a alavanca primeiro", "Pasang Tuas Mekanik dulu")
        ToastKey.NEED_ROAD_KEY_FIRST -> pick(lang, "فك قفل السلسلة بمفتاح الطريق أولاً", "Unlock the road chain with Road Key first", "Déverrouillez d'abord la chaîne", "Önce Yol Anahtarıyla zinciri aç", "ابتدا قفل زنجیر جاده را باز کنید", "Desbloquea la cadena primero", "请先用山路钥匙解开锁链", "Сначала снимите цепь", "먼저 산길 사슬을 여세요", "先に山道の鎖を開けて", "Sblocca prima la catena", "पहले रास्ते की चेन खोलें", "پہلے سڑک کی زنجیر کھولیں", "Zuerst Kette aufschließen", "Abra a corrente primeiro", "Buka rantai jalan dulu")
        ToastKey.NEED_MOUNTAIN_GATE_KEY -> "${GameStrings.of(lang).openPrefix}: ${itemName(lang, ItemId.MOUNTAIN_GATE_KEY)}"
        ToastKey.MOUNTAIN_GATE_OPENED -> pick(lang, "فُتحت بوابة الجبل! اخرج للهروب!", "Mountain Gate unlocked! Run out to escape!", "Portail ouvert ! Fuyez !", "Dağ Kapısı açıldı! Kaç!", "دروازه کوه باز شد! فرار کنید!", "¡Portón abierto! ¡Escapa!", "山门已开！快逃出去！", "Ворота открыты! Бегите!", "산문이 열렸습니다! 탈출하세요!", "山門が開いた！外へ逃げろ！", "Cancello aperto! Fuggi!", "पहाड़ी गेट खुल गया! भागो!", "پہاڑی گیٹ کھل گیا! بھاگو!", "Bergtor offen! Fliehe!", "Portão aberto! Fuja!", "Gerbang Gunung terbuka! Kabur!")
        ToastKey.GARDEN_BARRIER_CUT -> pick(lang, "قصصت الحاجز المعدني بالكماشة!", "Metal barrier cut — Garden is open!", "Barrière coupée — Jardin ouvert !", "Metal engel kesildi — Bahçe açık!", "مانع فلزی بریده شد — باغ باز است!", "¡Barrera cortada! Jardín abierto", "剪断了金属障碍 — 花园已通！", "Барьер перерезан — вход в сад открыт!", "금속 장벽 절단 — 정원 개방!", "金属障壁を切断 — 庭園が開いた！", "Barriera tagliata — Giardino aperto!", "लोहे की बाधा काटी — बगीचा खुला!", "آہنی رکاوٹ کٹ گئی — باغ کھل گیا!", "Barriere zerschnitten — Garten offen!", "Barreira cortada — Jardim aberto!", "Penghalang dipotong — Taman terbuka!")
        ToastKey.NEED_PLIERS -> "${GameStrings.of(lang).cutBarrierPrefix}: ${itemName(lang, ItemId.PLIERS)}"
        ToastKey.DOOR_UNLOCKED -> "${GameStrings.of(lang).openPrefix}: $arg1"
        ToastKey.DOOR_LOCKED_NEED -> "🔒 $arg1"
        ToastKey.SCIENTIST_PROVOKED -> pick(lang, "أغضبت العالم المجنون! لقد لمست أجهزته!", "You provoked the Mad Scientist!", "Vous avez provoqué le Savant Fou !", "Çılgın Bilim İnsanını kızdırdın!", "دانشمند دیوانه را عصبانی کردید!", "¡Enfureciste al Científico Loco!", "你激怒了疯狂科学家！", "Вы разозлили Безумного учёного!", "미친 과학자를 화나게 했습니다!", "狂気の科学者を怒らせた！", "Hai fatto infuriare lo Scienziato!", "आपने पागल वैज्ञानिक को गुस्सा दिला दिया!", "آپ نے پاگل سائنسدان کو غصہ دلا دیا!", "Du hast den Forscher provoziert!", "Você enfureceu o Cientista Louco!", "Kamu memancing amarah Ilmuwan Gila!")
        ToastKey.SAFE_LOCKED_NEED -> "🔒 $arg1"
        ToastKey.RED_SAFE_OPENED -> pick(lang, "فُتحت الخزنة الحمراء! بالداخل مسدس التخدير الخشبي!", "Red Safe opened! Wooden Tranq Gun inside!", "Coffre rouge ouvert ! Pistolet à l'intérieur !", "Kırmızı Kasa açıldı! İçinde Bayıltıcı Silah var!", "گاوصندوق قرمز باز شد! تفنگ بیهوشی داخلش است!", "¡Caja roja abierta! ¡Pistola sedante dentro!", "红色保险箱已打开！里面是木刺麻醉枪！", "Красный сейф открыт! Внутри транквилизатор!", "붉은 금고 개방! 안에 나무 마취총이 있습니다!", "赤い金庫が開いた！中に木製麻酔銃がある！", "Cassaforte rossa aperta! Pistola all'interno!", "लाल तिजोरी खुल गई! अंदर बेहोशी गन है!", "سرخ تجوری کھل گئی! اندر بے ہوشی گن ہے!", "Roter Tresor offen! Betäubungspistole drin!", "Cofre vermelho aberto! Pistola lá dentro!", "Brankas Merah terbuka! Pistol Bius ada di dalam!")
        ToastKey.SAFE_OPENED -> pick(lang, "فُتحت الخزنة الحديدية!", "Iron Safe unlocked!", "Coffre-fort ouvert !", "Demir Kasa açıldı!", "گاوصندوق باز شد!", "¡Caja fuerte abierta!", "保险箱已打开！", "Сейф открыт!", "금고가 열렸습니다!", "金庫が開いた！", "Cassaforte aperta!", "तिजोरी खुल गई!", "تجوری کھل گئی!", "Tresor geöffnet!", "Cofre aberto!", "Brankas terbuka!")
        ToastKey.FOUND_ITEM_INSIDE -> "★ $arg1"
        ToastKey.FURNITURE_EMPTY -> pick(
            lang,
            "$arg1 — فارغ", "$arg1 — Empty", "$arg1 — Vide", "$arg1 — Boş",
            "$arg1 — خالی", "$arg1 — Vacío", "$arg1 — 空的", "$arg1 — Пусто",
            "$arg1 — 비어 있음", "$arg1 — 空", "$arg1 — Vuoto", "$arg1 — खाली",
            "$arg1 — خالی", "$arg1 — Leer", "$arg1 — Vazio", "$arg1 — Kosong"
        )
        ToastKey.HID_INSIDE -> "${GameStrings.of(lang).hideInPrefix} $arg1"
        ToastKey.MECH_ALREADY_INSTALLED -> "${itemName(lang, ItemId.MECHANICAL_HANDLE)} ✓"
        ToastKey.NEED_MECH_HANDLE -> "🔒 ${itemName(lang, ItemId.MECHANICAL_HANDLE)}"
        ToastKey.MECH_INSTALLED -> "${itemName(lang, ItemId.MECHANICAL_HANDLE)} ✓"
        ToastKey.ROAD_ALREADY_OPEN -> "${itemName(lang, ItemId.ROAD_KEY)} ✓"
        ToastKey.NEED_ROAD_KEY -> "🔒 ${itemName(lang, ItemId.ROAD_KEY)}"
        ToastKey.ROAD_UNLOCKED -> "${itemName(lang, ItemId.ROAD_KEY)} ✓"
        ToastKey.NEED_MINECART_HANDLE -> "🔒 ${itemName(lang, ItemId.MINECART_HANDLE)}"
        ToastKey.MINECART_MOVED -> pick(lang, "أزحت عربة المنجم! انحنِ بهدوء — المارد سمع الضجيج!", "Minecart moved! Crouch — the Giant heard it!", "Wagonnet déplacé ! Accroupissez-vous !", "Vagon itildi! Eğil — Dev sesi duydu!", "واگن جابجا شد! خم شوید — غول شنید!", "¡Vagoneta movida! ¡Agáchate!", "矿车已推开！快蹲下——巨人听见了！", "Вагонетка сдвинута! Присядьте!", "수레를 밀었습니다! 웅크리세요!", "トロッコを動かした！しゃがめ！", "Carrello spostato! Accovacciati!", "गाड़ी हट गई! झुक जाओ — दैत्य ने सुन लिया!", "گاڑی ہٹ گئی! جھک جائیں — دیو نے سن لیا!", "Lore bewegt! Duck dich — der Riese hörte es!", "Vagoneta movida! Agache-se!", "Kereta digeser! Jongkok — Raksasa mendengar!")
        ToastKey.NEED_BLAST_CHARGE -> "🔒 ${itemName(lang, ItemId.BLAST_CHARGE)}"
        ToastKey.CHARGE_PLACED -> "${itemName(lang, ItemId.BLAST_CHARGE)} ✓ → ${itemName(lang, ItemId.DETONATOR_TRIGGER)}"
        ToastKey.NEED_DETONATOR -> "🔒 ${itemName(lang, ItemId.DETONATOR_TRIGGER)}"
        ToastKey.MINE_WALL_BREACHED -> pick(lang, "تحطم الجدار الحجري! اهرب خارج المنجم الآن!", "Stone wall breached! Escape the mine now!", "Mur détruit ! Fuyez la mine !", "Taş duvar yıkıldı! Madenden kaç!", "دیوار سنگی فرو ریخت! فرار کنید!", "¡Muro destruido! ¡Escapa ahora!", "石墙已炸开！快逃出矿洞！", "Стена пробита! Бегите из шахты!", "돌벽이 무너졌습니다! 지금 탈출하세요!", "石壁を破壊した！今すぐ脱出せよ！", "Muro sfondato! Fuggi subito!", "पत्थर की दीवार टूट गई! बाहर भागो!", "پتھریلی دیوار ٹوٹ گئی! باہر بھاگو!", "Steinwand gesprengt! Fliehe jetzt!", "Parede destruída! Fuja agora!", "Dinding batu hancur! Kabur sekarang!")
        ToastKey.BAT_AMBUSH -> pick(lang, "سرب خفافيش! صراخها يجذب الأعداء!", "Bat swarm! Their screech alerts enemies!", "Nuée de chauves-souris !", "Yarasa sürüsü! Çığlıkları düşmanları çeker!", "دسته خفاش‌ها! صدایشان دشمنان را جذب می‌کند!", "¡Bandada de murciélagos!", "蝙蝠群！它们的尖叫会引来敌人！", "Стая летучих мышей! Их крик приманит врагов!", "박쥐 떼! 울음소리가 적을 부릅니다!", "コウモリの群れ！鳴き声が敵を呼ぶ！", "Sciame di pipistrelli!", "चमगादड़ों का झुंड! उनकी चीख दुश्मनों को बुलाती है!", "چمگادڑوں کا غول! ان کی چیخ دشمنوں کو بلاتی ہے!", "Fledermäuse! Ihr Kreischen lockt Gegner an!", "Enxame de morcegos!", "Kawanan kelelawar! Teriakan mereka memanggil musuh!")
        ToastKey.NOISE_TRAP_TRIGGERED -> pick(lang, "أصدرت صوتاً على الأرضية! انتبه ممن يسمع!", "Loud floor noise! Hearing enemies alerted!", "Bruit au sol ! Les ennemis à l'écoute arrivent !", "Yerden ses çıktı! Duyan düşmanlar geliyor!", "صدای بلند روی زمین! دشمنان شنیدند!", "¡Ruido en el suelo! ¡Te oyeron!", "踩到声响陷阱！附近敌人听见了！", "Шум на полу! Слышащие враги идут сюда!", "바닥 소음 발생! 소리를 들은 적이 옵니다!", "床から大きな音！敵が聞きつけた！", "Rumore sul pavimento! Ti hanno sentito!", "फर्श पर तेज आवाज! सुनने वाले दुश्मन आ रहे हैं!", "فرش پر تیز آواز! سننے والے دشمن آ رہے ہیں!", "Lauter Boden! Hörende Gegner kommen!", "Barulho no chão! Inimigos ouviram!", "Suara lantai keras! Musuh mendengarmu!")
        ToastKey.BETA_DOOR_SEALED -> betaComingMessage(lang)
        ToastKey.DISC_PLACED -> pick(lang, "تم تشغيل الأسطوانة #$arg1 في الجهاز! ($arg2/4)", "Disc #$arg1 activated! ($arg2/4)", "Disque #$arg1 activé ! ($arg2/4)", "Plak #$arg1 takıldı! ($arg2/4)", "صفحه #$arg1 فعال شد! ($arg2/4)", "¡Disco #$arg1 activado! ($arg2/4)", "正在运行第 #$arg1 张唱片！（$arg2/4）", "Пластинка #$arg1 запущена! ($arg2/4)", "음반 #$arg1 작동 중! ($arg2/4)", "レコード #$arg1 作動中！($arg2/4)", "Disco #$arg1 attivato! ($arg2/4)", "डिस्क #$arg1 सक्रिय! ($arg2/4)", "ڈسک #$arg1 فعال! ($arg2/4)", "Schallplatte #$arg1 läuft! ($arg2/4)", "Disco #$arg1 ativado! ($arg2/4)", "Piringan #$arg1 dipasang! ($arg2/4)")
        ToastKey.DISC_WRONG_ORDER -> pick(lang, "ترتيب خاطئ! تحتاج الأسطوانة #$arg1 أولاً (انظر لوحات الدليل)", "Wrong order! Insert Disc #$arg1 next (check clue signs)", "Mauvais ordre ! Insérez le disque #$arg1 d'abord", "Yanlış sıra! Önce #$arg1 numaralı plağı tak", "ترتیب اشتباه! ابتدا صفحه #$arg1 را بگذارید", "¡Orden incorrecto! Inserta el disco #$arg1 primero", "顺序错误！请先放入第 #$arg1 张唱片", "Неверный порядок! Сначала нужна пластинка #$arg1", "잘못된 순서! #${arg1}번 음반이 먼저입니다", "順番が違います！先に #$arg1 のレコードを入れて", "Ordine errato! Inserisci prima il disco #$arg1", "गलत क्रम! पहले डिस्क #$arg1 डालें", "غلط ترتیب! پہلے ڈسک #$arg1 ڈالیں", "Falsche Reihenfolge! Erst Platte #$arg1 einlegen", "Ordem errada! Insira o disco #$arg1 primeiro", "Urutan salah! Masukkan piringan #$arg1 dulu")
        ToastKey.RECORD_PLAYER_SOLVED -> pick(lang, "اكتملت الأسطوانات الأربع! حصلت على مفتاح خزنة المعمل!", "All 4 discs played in order! Lab Safe Key revealed!", "Les 4 disques sont complets ! Clé du coffre labo révélée !", "4 plak tamamlandı! Lab Kasa Anahtarı açığa çıktı!", "هر ۴ صفحه کامل شد! کلید گاوصندوق آزمایشگاه ظاهر شد!", "¡4 discos completos! ¡Llave de la caja del lab revelada!", "4张唱片顺序全部正确！实验室保险箱钥匙出现！", "Все 4 пластинки сыграны! Ключ от сейфа лаборатории появился!", "4개 음반 완료! 실험실 금고 열쇠가 나타났습니다!", "4枚すべて再生完了！実験室金庫の鍵が出現！", "Tutti e 4 i dischi suonati! Chiave del lab rivelata!", "सभी 4 डिस्क पूरी! लैब तिजोरी की चाबी मिल गई!", "تمام 4 ڈسک مکمل! لیب تجوری کی چابی مل گئی!", "Alle 4 Platten komplett! Labortresor-Schlüssel erschienen!", "Todos os 4 discos tocados! Chave do cofre lab revelada!", "Semua 4 piringan selesai! Kunci Brankas Lab muncul!")
        ToastKey.PAINTING_MOVED -> pick(lang, "أزحت اللوحة وكشفت: $arg1", "Moved painting and uncovered: $arg1", "Tableau déplacé : $arg1 trouvé !", "Tablo kaydırıldı: $arg1 bulundu!", "تابلو کنار رفت: $arg1 پیدا شد!", "¡Cuadro movido: encontraste $arg1!", "移开壁画，发现了：$arg1", "Картина сдвинута: найдено $arg1", "그림을 치워 $arg1 발견!", "絵画を動かして $arg1 を発見！", "Dipinto spostato: trovato $arg1!", "पेंटिंग हटाई और मिला: $arg1", "تصویر ہٹائی اور ملا: $arg1", "Gemälde bewegt: $arg1 entdeckt!", "Quadro movido: $arg1 encontrado!", "Lukisan digeser: menemukan $arg1!")
        ToastKey.LAB_SAFE_OPENED -> pick(lang, "فُتحت خزنة المعمل! بالداخل الفانوس القديم!", "Lab Safe opened! Ancient Lantern inside!", "Coffre du labo ouvert ! Lanterne Ancienne à l'intérieur !", "Lab Kasası açıldı! İçinde Antik Fener var!", "گاوصندوق آزمایشگاه باز شد! فانوس کهن داخلش است!", "¡Caja del lab abierta! ¡Linterna Antigua dentro!", "实验室保险箱已打开！里面是古老神灯！", "Сейф лаборатории открыт! Внутри Древний фонарь!", "실험실 금고 개방! 안에 고대 랜턴이 있습니다!", "実験室の金庫が開いた！中に古のランタンがある！", "Cassaforte lab aperta! Lanterna Antica all'interno!", "लैब तिजोरी खुल गई! अंदर प्राचीन लालटेन है!", "لیب تجوری کھل گئی! اندر قدیم فانوس ہے!", "Labortresor offen! Antike Laterne darin!", "Cofre lab aberto! Lanterna Antiga lá dentro!", "Brankas Lab terbuka! Lentera Kuno di dalam!")
        ToastKey.LANTERN_PLACED -> pick(lang, "وضعت الفانوس القديم على الطاولة — افركه لاستدعاء المارد!", "Placed Ancient Lantern on table — rub it to summon the Genie!", "Lanterne posée — frottez-la pour invoquer le Génie !", "Antik Fener masaya kondu — Cini çağırmak için ov!", "فانوس روی میز قرار گرفت — آن را بمالید تا غول ظاهر شود!", "¡Linterna colocada! Frótala para invocar al Genio.", "古老神灯已放上桌子——擦拭它来召唤灯神！", "Фонарь на столе — потрите его, чтобы призвать Джинна!", "고대 랜턴을 테이블에 놓았습니다 — 문질러 지니를 소환하세요!", "ランタンを台座に置いた——こすって魔人を呼び出せ！", "Lanterna sul tavolo — strofinala per evocare il Genio!", "लालटेन मेज़ पर रखी — जिन्न बुलाने के लिए रगड़ें!", "فانوس میز پر رکھا — جن کو بلانے کے لیے رگڑیں!", "Laterne platziert — reibe sie, um den Geist zu rufen!", "Lanterna na mesa — esfregue para invocar o Gênio!", "Lentera ditaruh — gosok untuk memanggil Jin!")
        ToastKey.GENIE_SUMMONED -> pick(lang, "ظهر مارد الفانوس! تحدث معه وادخل المتاهة الصفراء!", "The Genie of the Lantern appeared! Speak to him & enter the Yellow Maze!", "Le Génie est apparu ! Parlez-lui et entrez dans le Labyrinthe Jaune !", "Fener Cini belirdi! Onunla konuş ve Sarı Labirente gir!", "غول فانوس ظاهر شد! با او صحبت کن و وارد هزارتوی زرد شو!", "¡El Genio apareció! Habla con él y entra al Laberinto Amarillo.", "灯神现身了！与他交谈并进入黄色迷宫！", "Джинн Фонаря явился! Поговорите с ним и войдите в лабиринт!", "랜턴의 지니가 나타났습니다! 말을 걸고 노란 미로로 들어가세요!", "ランタンの魔人が現れた！話しかけて黄色い迷路へ！", "È apparso il Genio! Parlagli ed entra nel Labirinto Giallo!", "जिन्न प्रकट हुआ! उससे बात करें और पीली भूलभुलैया में जाएं!", "فانوس کا جن ظاہر ہوا! اس سے بات کریں اور پیلی بھول بھلیاں میں جائیں!", "Der Flaschengeist erschien! Sprich mit ihm & betritt das Labyrinth!", "O Gênio apareceu! Fale com ele e entre no Labirinto Amarelo!", "Jin Lentera muncul! Bicara padanya & masuki Labirin Kuning!")
        ToastKey.LAMP_COLLECTED -> pick(lang, "جمعت مصباحاً صغيراً! ($arg1 / 8)", "Collected Small Lamp! ($arg1 / 8)", "Petite lampe collectée ! ($arg1 / 8)", "Küçük Lamba toplandı! ($arg1 / 8)", "چراغ کوچک جمع شد! ($arg1 / 8)", "¡Lámpara pequeña recogida! ($arg1 / 8)", "已收集小灯！（$arg1 / 8）", "Маленькая лампа собрана! ($arg1 / 8)", "작은 램프 획득! ($arg1 / 8)", "小さなランプを入手！($arg1 / 8)", "Piccola lampada raccolta! ($arg1 / 8)", "छोटा लैम्प मिला! ($arg1 / 8)", "چھوٹا لیمپ ملا! ($arg1 / 8)", "Kleine Lampe gesammelt! ($arg1 / 8)", "Pequena lâmpada coletada! ($arg1 / 8)", "Lampu Kecil terkumpul! ($arg1 / 8)")
        ToastKey.GENIE_KEY_GIVEN -> pick(lang, "منحك مارد الفانوس مفتاح الهروب الثالث!", "The Genie granted you the Genie Escape Key!", "Le Génie vous a donné la clé d'évasion !", "Cin sana 3. Kaçış Anahtarını verdi!", "غول کلید فرار سوم را به تو داد!", "¡El Genio te entregó la Llave de Escape!", "灯神赠予了你第三逃生门钥匙！", "Джинн вручил вам ключ от третьей двери!", "지니가 제3 탈출 열쇠를 건넸습니다!", "魔人から第3の脱出鍵を受け取った！", "Il Genio ti ha donato la Chiave di Fuga!", "जिन्न ने आपको तीसरा निकास चाबी दी!", "جن نے آپ کو تیسرے فرار کی چابی دی!", "Der Geist gab dir den Fluchtschlüssel!", "O Gênio lhe deu a Chave de Fuga!", "Jin memberimu Kunci Kabur Ketiga!")
        ToastKey.GENIE_DOOR_OPENED -> pick(lang, "فُتح باب الهروب الثالث! اعبره نحو الغابة!", "Third Escape Door opened! Step through to escape!", "3e Porte ouverte ! Fuyez maintenant !", "3. Kaçış Kapısı açıldı! Hemen kaç!", "در فرار سوم باز شد! عبور کن!", "¡3.ª Puerta abierta! ¡Escapa ahora!", "第三逃生门已打开！快冲出去！", "Третья дверь открыта! Бегите!", "제3 탈출문 개방! 지금 탈출하세요!", "第3の脱出扉が開いた！駆け抜けろ！", "Terza porta aperta! Fuggi ora!", "तीसरा द्वार खुल गया! बाहर भागो!", "تیسرا دروازہ کھل گیا! باہر نکلو!", "Drittes Tor offen! Fliehe jetzt!", "3ª porta aberta! Fuja agora!", "Pintu Ketiga terbuka! Kabur sekarang!")
        ToastKey.MAZE_ENTERED -> pick(lang, "دخلت المتاهة الصفراء — احذر العنكبوت واجمع 8 مصابيح!", "Entered the Yellow Maze — avoid the Spider & find 8 lamps!", "Entré dans le Labyrinthe Jaune — évitez l'araignée !", "Sarı Labirente girdin — örümcekten kaç ve 8 lamba bul!", "وارد هزارتوی زرد شدی — از عنکبوت فرار کن!", "¡Entraste al Laberinto Amarillo! Evita a la araña.", "进入黄色迷宫——避开巨型蜘蛛，收集8盏小灯！", "Вы в Жёлтом лабиринте — берегитесь паука!", "노란 미로 진입 — 거미를 피해 램프 8개를 찾으세요!", "黄色い迷路に入った — 巨大グモを避け8個のランプを探せ！", "Nel Labirinto Giallo — evita il ragno!", "पीली भूलभुलैया में प्रवेश — मकड़ी से बचें!", "پیلی بھول بھلیاں میں داخل — مکڑی سے بچیں!", "Im Gelben Labyrinth — meide die Spinne!", "No Labirinto Amarelo — evite a aranha!", "Masuk Labirin Kuning — hindari laba-laba!")
        ToastKey.MAZE_RETURNED -> pick(lang, "عدت إلى قاعة مارد الفانوس!", "Returned to the Genie's Chamber!", "De retour dans la salle du Génie !", "Cin odasına geri döndün!", "به تالار غول برگشتی!", "¡Regresaste a la cámara del Genio!", "返回了神灯精灵大厅！", "Вы вернулись в зал Джинна!", "지니의 방으로 돌아왔습니다!", "魔人の間へ戻った！", "Tornato nella sala del Genio!", "जिन्न के कक्ष में लौट आए!", "جن کے کمرے میں واپس آ گئے!", "Zurück in der Geistkammer!", "Voltou à câmara do Gênio!", "Kembali ke ruang Jin!")
        ToastKey.KNIFE_PICKED -> pick(lang, "التقطت السكين! استخدمها لصد أشباح نوسفراتو الخضراء!", "Picked up the Forest Knife! Slash flying Nosferatu ghosts!", "Couteau récupéré ! Frappez les fantômes verts !", "Bıçak alındı! Uçan Nosferatu hayaletlerine saldır!", "چاقو را برداشتی! ارواح سبز نوسفراتو را بزن!", "¡Cuchillo recogido! Defiéndete de los fantasmas verdes.", "拾取了猎刀！挥刀击退飞行的绿色幽灵！", "Нож подобран! Отбивайтесь от зелёных призраков!", "나이프 획득! 날아오는 초록 유령을 베어내세요!", "ナイフを拾った！飛来する緑の亡霊を斬り払え！", "Coltello raccolto! Colpisci gli spettri verdi!", "चाकू मिल गया! उड़ते हरे प्रेतों पर वार करें!", "چاقو مل گیا! اڑتے سبز بھوتوں پر وار کریں!", "Messer aufgehoben! Wehre die grünen Geister ab!", "Faca coletada! Golpeie os fantasmas verdes!", "Pisau diambil! Tebas hantu hijau yang terbang!")
        ToastKey.GHOST_BANISHED -> pick(lang, "أصبت شبح نوسفراتو وتبدد مؤقتاً! واصل الركض!", "Ghost slashed & banished back into the mist!", "Fantôme repoussé dans la brume !", "Hayalet kesilip sise dağıldı! Koşmaya devam!", "شبح پراکنده شد! به دویدن ادامه بده!", "¡Fantasma disipado en la niebla!", "击中绿色幽灵并将其驱散！继续奔跑！", "Призрак рассеян в тумане! Бегите дальше!", "유령을 베어 안개 속으로 쫓아냈습니다!", "亡霊を斬り霧の中へ追い払った！", "Spettro respinto nella nebbia!", "प्रेत को मारकर धुंध में भगाया! भागते रहें!", "بھوت کو دھند میں بھگا دیا! دوڑتے رہیں!", "Geist vertrieben! Lauf weiter!", "Fantasma banido na névoa! Continue correndo!", "Hantu ditebas ke kabut! Terus berlari!")
        ToastKey.STAIR_DROP_LANDED -> pick(lang, "قفزت بنجاح عبر نقطة النزول إلى درج الطابق الرئيسي!", "Dropped safely down onto the Main Staircase!", "Saut réussi sur l'escalier principal !", "Ana merdivene güvenle atladın!", "با موفقیت روی پله اصلی پریدی!", "¡Descendiste con éxito a la escalera principal!", "成功从下落点跳至主楼梯！", "Удачный прыжок на главную лестницу!", "주 계단으로 안전하게 뛰어내렸습니다!", "落下ポイントから主階段へ着地！", "Disceso sulle scale principali!", "मुख्य सीढ़ी पर सुरक्षित उतर गए!", "مرکزی سیڑھی پر محفوظ اتر گئے!", "Sicher auf der Haupttreppe gelandet!", "Caiu com segurança na escada principal!", "Berhasil turun ke tangga utama!")
        ToastKey.WARDROBE_FOUND -> pick(lang, "لقد رآك تختبئ في الخزانة!", "They saw you hide inside the wardrobe!", "Il vous a vu entrer dans l'armoire !", "Dolaba saklandığını gördü!", "دید که در کمد قایم شدی!", "¡Te vio esconderte en el armario!", "它看见你躲进衣柜了！", "Он видел, как вы спрятались в шкафу!", "옷장에 숨는 것을 들켰습니다!", "クローゼットに隠れるのを見られた！", "Ti ha visto nasconderti nell'armadio!", "उसने तुम्हें अलमारी में छिपते देख लिया!", "اس نے آپ کو الماری میں چھپتے دیکھ لیا!", "Er hat gesehen, wie du dich versteckt hast!", "Ele viu você se esconder no armário!", "Dia melihatmu bersembunyi di lemari!")
        ToastKey.NEED_CROWBAR -> pick(lang, "تحتاج إلى العتلة الحديدية لخلع حاجز باب الحديقة!", "Need the Rusted Crowbar to pry open the Garden Door!", "Il faut le Pied-de-biche pour forcer la porte !", "Bahçe kapısı için Paslı Levye gerekiyor!", "برای باز کردن در باغ به دیلم نیاز دارید!", "¡Necesitas la Palanca Oxidada para abrir!", "需要生锈撬棍来撬开花园服务门！", "Нужен ржавый лом, чтобы взломать дверь!", "정원 문을 열려면 녹슨 쇠지렛대가 필요합니다!", "庭園の扉をこじ開けるにはバールが必要だ！", "Serve il Piede di Porco per forzare la porta!", "बगीचे का दरवाजा खोलने के लिए क्रोबार चाहिए!", "باغ کا دروازہ کھولنے کے لیے لوہے کی سلاخ چاہیے!", "Du brauchst die Brechstange für die Gartentür!", "Precisa do Pé de Cabra para forçar a porta!", "Butuh Linggis Berkarat untuk membuka pintu!")
        ToastKey.NEED_GENERATOR_POWER -> pick(lang, "تيار بوابة الجبل مقطوع! شغّل المولد الضخم في الحديقة الثانية أولاً!", "Mountain Gate has no power! Start the Massive Generator first!", "Portail hors tension ! Allumez le Générateur d'abord !", "Dağ Kapısında elektrik yok! Önce Jeneratörü çalıştır!", "برق دروازه قطع است! ابتدا ژنراتور را روشن کنید!", "¡El portón no tiene energía! Enciende el Generador.", "山门断电了！请先启动第二花园的巨型发电机！", "Ворота обесточены! Сначала запустите Генератор!", "산문에 전력이 없습니다! 먼저 대형 발전기를 켜세요!", "山門に電力が来ていない！先に巨大発電機を起動しろ！", "Cancello senza corrente! Avvia prima il Generatore!", "गेट में बिजली नहीं है! पहले विशाल जनरेटर चलाएं!", "گیٹ میں بجلی نہیں ہے! پہلے جنریٹر چلائیں!", "Kein Strom am Bergtor! Starte zuerst den Generator!", "Portão sem energia! Ligue o Gerador primeiro!", "Gerbang tanpa listrik! Nyalakan Generator dulu!")
        ToastKey.NEED_BREAKER_WIRED -> pick(lang, "أصلح لوحة قواطع الكهرباء بالمفك المعزول أولاً!", "Wire the Electric Breaker Box with the Insulated Screwdriver first!", "Réparez d'abord le boîtier électrique avec le tournevis !", "Önce yalıtımlı tornavidayla sigorta panosunu tamir et!", "ابتدا جعبه فیوز را با پیچ‌گوشتی عایق تعمیر کنید!", "¡Conecta primero la caja eléctrica con el destornillador!", "请先用绝缘螺丝刀修复配电箱！", "Сначала почините электрощиток отвёрткой!", "먼저 절연 드라이버로 차단기함을 수리하세요!", "先に絶縁ドライバーで配電盤を修理しろ！", "Ripara prima il quadro elettrico col cacciavite!", "पहले इंसुलेटेड पेचकस से ब्रेकर बॉक्स ठीक करें!", "پہلے پیچ کس سے بجلی بریکر باکس ٹھیک کریں!", "Repariere zuerst den Schaltkasten!", "Conserte primeiro a caixa de disjuntores!", "Perbaiki kotak pemutus arus dengan obeng dulu!")
        ToastKey.GENERATOR_WIRED -> pick(lang, "تم توصيل لوحة القواطع! الآن زوّد المولد بالوقود وصمام الجهد!", "Breaker Box wired! Now fuel the Generator & insert Fuse!", "Boîtier réparé ! Ajoutez le carburant et le fusible !", "Pano tamir edildi! Yakıt ve sigortayı ekle!", "جعبه فیوز وصل شد! حالا سوخت و فیوز را اضافه کنید!", "¡Caja conectada! Añade combustible y fusible.", "配电箱已修复！请添加燃料和高压保险丝！", "Щиток подключён! Залейте топливо и вставьте предохранитель!", "차단기 배선 완료! 연료와 퓨즈를 넣으세요!", "配電盤を修理した！次は燃料とヒューズだ！", "Quadro riparato! Aggiungi carburante e fusibile!", "ब्रेकर जुड़ गया! अब ईंधन और फ्यूज डालें!", "بریکر جڑ گیا! اب ایندھن اور فیوز لگائیں!", "Schaltkasten verdrahtet! Jetzt Treibstoff & Sicherung!", "Caixa conectada! Adicione combustível e fusível!", "Kotak pemutus terpasang! Isi bahan bakar & sekring!")
        ToastKey.GENERATOR_FUELED -> pick(lang, "تم تعبئة المولد بالوقود! أضف صمام الجهد العالي الآن!", "Generator fueled! Insert the High-Voltage Fuse next!", "Générateur alimenté ! Insérez le fusible haute tension !", "Yakıt dolduruldu! Şimdi yüksek voltaj sigortasını tak!", "سوخت ریخته شد! حالا فیوز ولتاژ بالا را بگذارید!", "¡Generador con combustible! Inserta el fusible.", "燃料已加满！现在放入高压保险丝！", "Топливо залито! Вставьте высоковольтный предохранитель!", "연료 주입 완료! 고전압 퓨즈를 끼우세요!", "燃料を補給した！高電圧ヒューズを差し込め！", "Carburante aggiunto! Inserisci il fusibile!", "ईंधन भर गया! अब हाई-वोल्टेज फ्यूज लगाएं!", "ایندھن بھر گیا! اب ہائی وولٹیج فیوز لگائیں!", "Generator betankt! Jetzt Hochspannungssicherung einsetzen!", "Gerador abastecido! Insira o fusível!", "Generator terisi bahan bakar! Pasang sekring!")
        ToastKey.GENERATOR_POWERED -> pick(lang, "يعمل المولد الضخم بكامل طاقته! بوابة الجبل متصلة بالكهرباء الآن!", "Massive Generator roaring at full power! Mountain Gate is electrified!", "Générateur en marche ! Le portail est alimenté !", "Dev Jeneratör çalışıyor! Dağ Kapısına elektrik geldi!", "ژنراتور روشن شد! برق دروازه کوه وصل شد!", "¡Generador al máximo! ¡Portón alimentado!", "巨型发电机轰鸣启动！山门已通电！", "Генератор запущен! На ворота подано питание!", "대형 발전기 가동! 산문에 전력이 공급되었습니다!", "巨大発電機が全開稼働！山門に通電した！", "Generatore attivo! Il cancello ha corrente!", "विशाल जनरेटर चालू! पहाड़ी गेट में बिजली आ गई!", "جنریٹر چل پڑا! پہاڑی گیٹ میں بجلی آ گئی!", "Riesengenerator läuft! Das Bergtor hat Strom!", "Gerador ligado! O Portão da Montanha tem energia!", "Generator menyala penuh! Gerbang Gunung dialiri listrik!")
    }

    fun dayShortBadge(lang: GameLanguage, day: Int): String {
        val d = day.coerceIn(1, 5)
        return pick(
            lang,
            "اليوم $d/5",
            "Day $d/5",
            "Jour $d/5",
            "Gün $d/5",
            "روز $d/5",
            "Día $d/5",
            "第 $d/5 天",
            "День $d/5",
            "$d/5일차",
            "$d/5日目",
            "Giorno $d/5",
            "दिन $d/5",
            "دن $d/5",
            "Tag $d/5",
            "Dia $d/5",
            "Hari $d/5"
        )
    }

    fun dayHeading(lang: GameLanguage, day: Int): String {
        val d = day.coerceIn(1, 5)
        return if (d >= 5) {
            pick(
                lang,
                "اليوم الأخير — اليوم 5",
                "FINAL DAY — DAY 5",
                "DERNIER JOUR — JOUR 5",
                "SON GÜN — 5. GÜN",
                "روز آخر — روز ۵",
                "ÚLTIMO DÍA — DÍA 5",
                "最后一天 — 第 5 天",
                "ПОСЛЕДНИЙ ДЕНЬ — ДЕНЬ 5",
                "마지막 날 — 5일차",
                "最終日 — 5日目",
                "ULTIMO GIORNO — GIORNO 5",
                "अंतिम दिन — दिन 5",
                "آخری دن — دن 5",
                "LETZTER TAG — TAG 5",
                "ÚLTIMO DIA — DIA 5",
                "HARI TERAKHIR — HARI 5"
            )
        } else {
            pick(
                lang,
                "اليوم $d من 5",
                "DAY $d OF 5",
                "JOUR $d SUR 5",
                "$d. GÜN / 5",
                "روز $d از ۵",
                "DÍA $d DE 5",
                "第 $d 天 / 共 5 天",
                "ДЕНЬ $d ИЗ 5",
                "${d}일차 / 5일",
                "${d}日目 / 5日",
                "GIORNO $d DI 5",
                "दिन $d / 5",
                "دن $d از 5",
                "TAG $d VON 5",
                "DIA $d DE 5",
                "HARI $d DARI 5"
            )
        }
    }

    fun dayTransitionSubtitle(lang: GameLanguage, day: Int, caughtByName: String): String {
        val d = day.coerceIn(1, 5)
        return if (d >= 5) {
            pick(
                lang,
                "أمسك بك $caughtByName وأعادك إلى الزنزانة. هذه فرصتك الأخيرة للهروب من القصر!",
                "Caught by $caughtByName and dragged back to Cell #1. This is your FINAL chance to escape!",
                "Capturé par $caughtByName et ramené en cellule. C'est votre DERNIÈRE chance de fuir !",
                "$caughtByName seni yakalayıp hücreye geri attı. Kaçmak için SON şansın!",
                "$caughtByName شما را گرفت و به سلول برگرداند. این آخرین شانس فرار شماست!",
                "$caughtByName te atrapó y te devolvió a la celda. ¡Es tu ÚLTIMA oportunidad!",
                "你被 $caughtByName 抓住并拖回牢房。这是你逃离宫殿的最后机会！",
                "$caughtByName поймал вас и бросил обратно в камеру. Это ваш ПОСЛЕДНИЙ шанс!",
                "${caughtByName}에게 붙잡혀 감방으로 끌려왔습니다. 탈출할 마지막 기회입니다!",
                "$caughtByName に捕まり独房へ戻された。脱出できる最後のチャンスだ！",
                "$caughtByName ti ha catturato e riportato in cella. È la tua ULTIMA possibilità!",
                "$caughtByName ने आपको पकड़कर कोठरी में डाल दिया। भागने का यह आखिरी मौका है!",
                "$caughtByName نے آپ کو پکڑ کر سیل میں ڈال دیا۔ یہ فرار کا آخری موقع ہے!",
                "$caughtByName hat dich erwischt und zurück in die Zelle gebracht. Deine LETZTE Chance!",
                "$caughtByName capturou você e o levou de volta à cela. É sua ÚLTIMA chance!",
                "$caughtByName menangkapmu dan menyeretmu kembali ke sel. Ini kesempatan TERAKHIRMU!"
            )
        } else {
            val remaining = 5 - d + 1
            pick(
                lang,
                "أمسك بك $caughtByName وأعادك إلى الزنزانة — أقفالك وأدواتك محفوظة ($remaining أيام متبقية).",
                "Caught by $caughtByName and dragged back to Cell #1 — your progress stays intact ($remaining days left).",
                "Capturé par $caughtByName — vos portes ouvertes et objets restent sauvegardés ($remaining jours restants).",
                "$caughtByName seni yakaladı — açtığın kapılar ve ilerlemen korundu ($remaining gün kaldı).",
                "$caughtByName شما را گرفت — پیشرفت و قفل‌های بازشده حفظ شدند ($remaining روز باقی‌مانده).",
                "$caughtByName te atrapó — tus puertas abiertas y progreso siguen intactos ($remaining días restantes).",
                "你被 $caughtByName 抓回牢房 — 已解锁的门和道具进度均已保留（剩余 $remaining 天）。",
                "$caughtByName поймал вас — открытые двери и прогресс сохранены (осталось дней: $remaining).",
                "${caughtByName}에게 잡혀 감방으로 돌아왔습니다 — 진행 상황은 유지됩니다 (남은 일수: $remaining).",
                "$caughtByName に捕まったが、開けた扉と進行状況は維持される（残り $remaining 日）。",
                "$caughtByName ti ha catturato — porte aperte e progressi sono salvi ($remaining giorni rimasti).",
                "$caughtByName ने आपको पकड़ा — आपकी प्रगति सुरक्षित है ($remaining दिन शेष)।",
                "$caughtByName نے آپ کو پکڑا — آپ کی پیش رفت محفوظ ہے ($remaining دن باقی)۔",
                "$caughtByName hat dich erwischt — dein Fortschritt bleibt erhalten ($remaining Tage übrig).",
                "$caughtByName pegou você — seu progresso continua salvo ($remaining dias restantes).",
                "$caughtByName menangkapmu — progres dan pintu terbukamu tetap tersimpan ($remaining hari tersisa)."
            )
        }
    }

    fun dayContinueHint(lang: GameLanguage): String = pick(
        lang,
        "اضغط للاستيقاظ والمتابعة",
        "Tap to Wake Up",
        "Touchez pour vous réveiller",
        "Uyanmak için dokun",
        "برای بیدار شدن لمس کنید",
        "Toca para despertar",
        "点击醒来继续",
        "Нажмите, чтобы проснуться",
        "터치하여 깨어나기",
        "タップして目を覚ます",
        "Tocca per svegliarti",
        "जागने के लिए टैप करें",
        "جاگنے کے لیے ٹیپ کریں",
        "Tippen zum Aufwachen",
        "Toque para acordar",
        "Ketuk untuk bangun"
    )

    fun needItemMessage(lang: GameLanguage, itemName: String): String = pick(
        lang,
        "أحتاج إلى $itemName",
        "I need $itemName",
        "J'ai besoin de : $itemName",
        "$itemName gerekiyor",
        "به $itemName نیاز دارم",
        "Necesito $itemName",
        "我需要 $itemName",
        "Мне нужен: $itemName",
        "$itemName 필요함",
        "$itemName が必要だ",
        "Ho bisogno di $itemName",
        "मुझे $itemName चाहिए",
        "مجھے $itemName چاہیے",
        "Ich brauche $itemName",
        "Preciso de $itemName",
        "Saya butuh $itemName"
    )

    fun initialSetupTitle(lang: GameLanguage): String = pick(
        lang,
        "الإعداد الأولي",
        "Initial Setup",
        "Configuration initiale",
        "İlk Kurulum",
        "تنظیمات اولیه",
        "Configuración inicial",
        "初始设置",
        "Первоначальная настройка",
        "초기 설정",
        "初期設定",
        "Configurazione iniziale",
        "प्रारंभिक सेटअप",
        "ابتدائی سیٹ اپ",
        "Ersteinrichtung",
        "Configuração inicial",
        "Pengaturan Awal"
    )

    fun initialSetupSubtitle(lang: GameLanguage): String = pick(
        lang,
        "اختر لغة اللعبة والموسيقى (القائمة والمطاردة) قبل البدء — تُحفظ تلقائياً.",
        "Choose your language and horror music (Main Menu & Chase) before playing — saved automatically.",
        "Choisissez la langue et la musique (Menu et Poursuite) avant de commencer — sauvegardé automatiquement.",
        "Başlamadan önce dil ve korku müziğini (Ana Menü ve Kovalamaca) seç — otomatik kaydedilir.",
        "پیش از شروع زبان و موسیقی (منوی اصلی و تعقیب) را انتخاب کنید — خودکار ذخیره می‌شود.",
        "Elige tu idioma y la música (Menú y Persecución) antes de empezar — se guarda automáticamente.",
        "开始前请选择语言和恐怖音乐（主菜单与追逐）——将自动保存。",
        "Выберите язык и музыку ужасов (меню и погоня) перед началом — настройки сохранятся.",
        "시작하기 전에 언어와 공포 음악(메인 메뉴 및 추격전)을 선택하세요 — 자동 저장됩니다.",
        "開始前に言語とホラー音楽（メニュー・追跡）を選んでください — 自動保存されます。",
        "Scegli lingua e musica horror (Menu e Inseguimento) prima di iniziare — salvato automaticamente.",
        "शुरू करने से पहले भाषा और हॉरर संगीत (मुख्य मेनू और पीछा) चुनें — अपने आप सहेजा जाएगा।",
        "شروع کرنے سے پہلے زبان اور خوفناک موسیقی (مین مینو اور تعاقب) منتخب کریں — خودکار محفوظ ہوگا۔",
        "Wähle Sprache und Horror-Musik (Hauptmenü & Verfolgung) — wird automatisch gespeichert.",
        "Escolha o idioma e a música de terror (Menu e Perseguição) — salvo automaticamente.",
        "Pilih bahasa dan musik horor (Menu Utama & Pengejaran) — tersimpan otomatis."
    )

    fun musicSettingLabel(lang: GameLanguage): String = pick(
        lang,
        "الموسيقى",
        "Music",
        "Musique",
        "Müzik",
        "موسیقی",
        "Música",
        "音乐",
        "Музыка",
        "음악",
        "音楽",
        "Musica",
        "संगीत",
        "موسیقی",
        "Musik",
        "Música",
        "Musik"
    )

    fun musicOnLabel(lang: GameLanguage): String = pick(
        lang,
        "تشغيل الموسيقى",
        "Music On",
        "Musique activée",
        "Müzik Açık",
        "موسیقی روشن",
        "Música activada",
        "开启音乐",
        "Музыка вкл.",
        "음악 켜기",
        "音楽オン",
        "Musica attiva",
        "संगीत चालू",
        "موسیقی آن",
        "Musik an",
        "Música ligada",
        "Musik Aktif"
    )

    fun musicOffLabel(lang: GameLanguage): String = pick(
        lang,
        "إيقاف الموسيقى",
        "Music Off",
        "Musique désactivée",
        "Müzik Kapalı",
        "موسیقی خاموش",
        "Música desactivada",
        "关闭音乐",
        "Музыка выкл.",
        "음악 끄기",
        "音楽オフ",
        "Musica spenta",
        "संगीत बंद",
        "موسیقی بند",
        "Musik aus",
        "Música desligada",
        "Musik Mati"
    )

    fun musicSfxPreservedHint(lang: GameLanguage): String = pick(
        lang,
        "لا يؤثر على أصوات الخطوات والأبواب والشخصيات والمؤثرات.",
        "Does not mute footsteps, doors, voices, or sound effects.",
        "N'affecte pas les pas, les portes, les voix ni les effets sonores.",
        "Adım, kapı, karakter sesleri ve efektleri etkilemez.",
        "بر صدای قدم‌ها، درها، شخصیت‌ها و جلوه‌های صوتی تأثیری ندارد.",
        "No silencia pasos, puertas, voces ni efectos de sonido.",
        "不会影响脚步声、开关门、角色声音和音效。",
        "Не отключает шаги, двери, голоса и звуковые эффекты.",
        "발소리, 문 소리, 캐릭터 음성 및 효과음에는 영향을 주지 않습니다.",
        "足音、ドア、キャラクターの声や効果音には影響しません。",
        "Non disattiva passi, porte, voci ed effetti sonori.",
        "कदमों, दरवाज़ों, आवाज़ों और ध्वनि प्रभावों को प्रभावित नहीं करता।",
        "قدموں، دروازوں، آوازوں اور صوتی اثرات کو متاثر نہیں کرتا۔",
        "Beeinflusst keine Schritte, Türen, Stimmen oder Soundeffekte.",
        "Não silencia passos, portas, vozes nem efeitos sonoros.",
        "Tidak mematikan langkah kaki, pintu, suara karakter, atau efek suara."
    )

    fun confirmAndContinue(lang: GameLanguage): String = pick(
        lang,
        "تأكيد والمتابعة",
        "Confirm & Continue",
        "Confirmer et continuer",
        "Onayla ve Devam Et",
        "تأیید و ادامه",
        "Confirmar y continuar",
        "确认并继续",
        "Подтвердить и продолжить",
        "확인 및 계속",
        "確定して続行",
        "Conferma e continua",
        "पुष्टि करें और आगे बढ़ें",
        "تصدیق کریں اور جاری رکھیں",
        "Bestätigen & Weiter",
        "Confirmar e continuar",
        "Konfirmasi & Lanjutkan"
    )

    fun deathCutsceneSubtitle(lang: GameLanguage, kind: DeathCutsceneKind, stage: Int): String = when (kind) {
        DeathCutsceneKind.BOMB_EXECUTION -> if (stage == 0) {
            pick(
                lang,
                "لقد انتهت أيامك الخمسة... العبوة الموقوتة تشتعل بجانبك!",
                "Your five days are over... a ticking explosive charge burns beside you!",
                "Vos cinq jours sont écoulés... la charge explosive grésille près de vous !",
                "Beş günün doldu... yanındaki patlayıcı fitili yanıyor!",
                "پنج روزت تمام شد... بمب ساعتی کنارت در حال شمارش معکوس است!",
                "Tus cinco días terminaron... ¡la carga explosiva arde junto a ti!",
                "五天已过……你身旁的定时炸弹正在嘶嘶作响！",
                "Ваши пять дней истекли... рядом с вами шипит взрывчатка!",
                "닷새가 끝났다... 네 옆에서 폭탄 도화선이 타들어간다!",
                "5日間が終わった……隣で爆弾の導火線が燃えている！",
                "I tuoi cinque giorni sono finiti... la carica esplosiva ticchetta accanto a te!",
                "तुम्हारे पाँच दिन खत्म हुए... तुम्हारे पास बम की बत्ती जल रही है!",
                "آپ کے پانچ دن ختم ہوئے... آپ کے پاس بم کی بتی جل رہی ہے!",
                "Deine fünf Tage sind um... neben dir brennt die Sprengladung!",
                "Seus cinco dias acabaram... a carga explosiva queima ao seu lado!",
                "Lima harimu berakhir... bom waktu menyala di sebelahmu!"
            )
        } else {
            pick(
                lang,
                "لا مفر من الانفجار...",
                "There is no escaping the blast...",
                "Impossible d'échapper à l'explosion...",
                "Patlamadan kaçış yok...",
                "راهی برای فرار از انفجار نیست...",
                "No hay escapatoria de la explosión...",
                "无处可逃……",
                "От взрыва не скрыться...",
                "폭발을 피할 수 없다...",
                "爆発からは逃げられない……",
                "Non c'è scampo dall'esplosione...",
                "धमाके से बचने का कोई रास्ता नहीं...",
                "دھماکے سے بچنے کا کوئی راستہ نہیں...",
                "Es gibt kein Entkommen vor der Explosion...",
                "Não há como escapar da explosão...",
                "Tidak ada jalan lari dari ledakan..."
            )
        }
        DeathCutsceneKind.GIANT_SWALLOW -> if (stage == 0) {
            pick(
                lang,
                "مارد المنجم يرفعك بقبضته العملاقة نحو فمه المفتوح...",
                "The Mine Giant hoists you toward its cavernous roaring maw...",
                "Le Géant de la mine vous soulève vers sa gueule béante...",
                "Maden Devi seni dev pençesiyle ağzına doğru kaldırıyor...",
                "غول معدن تو را با پنجه‌اش به سوی دهان گشوده‌اش بالا می‌برد...",
                "El Gigante de la mina te levanta hacia sus fauces abiertas...",
                "矿洞巨人把你高高举向它张开的巨口……",
                "Гигант шахты поднимает вас к своей распахнутой пасти...",
                "광산 거인이 거대한 손으로 너를 입 쪽으로 들어 올린다...",
                "鉱山の巨人が巨大な手で君を口元へと持ち上げる……",
                "Il Gigante della miniera ti solleva verso le sue fauci...",
                "खान का दैत्य तुम्हें अपने विशाल जबड़े की ओर उठा रहा है...",
                "کان کا دیو آپ کو اپنے خوفناک جبڑے کی طرف اٹھا رہا ہے...",
                "Der Minenriese hebt dich zu seinem aufgerissenen Maul...",
                "O Gigante da Mina ergue você em direção à sua boca escancarada...",
                "Raksasa Tambang mengangkatmu menuju mulutnya yang menganga..."
            )
        } else {
            pick(
                lang,
                "الظلام يبتلعك في أعماق المنجم...",
                "Darkness swallows you whole in the depths of the mine...",
                "Les ténèbres vous engloutissent au fond de la mine...",
                "Karanlık seni madenin derinliklerinde yutuyor...",
                "تاریکی تو را در اعماق معدن می‌بلعد...",
                "La oscuridad te devora en lo profundo de la mina...",
                "矿洞深处的黑暗将你吞噬……",
                "Тьма поглощает вас в глубинах шахты...",
                "광산 깊은 어둠이 너를 삼켜버린다...",
                "鉱山の深い闇が君を飲み込む……",
                "L'oscurità ti inghiotte nelle profondità della miniera...",
                "खान की गहराइयों में अंधेरा तुम्हें निगल जाता है...",
                "کان کی گہرائیوں میں اندھیرا آپ کو نگل جاتا ہے...",
                "Die Dunkelheit verschlingt dich in den Tiefen der Mine...",
                "A escuridão engole você nas profundezas da mina...",
                "Kegelapan menelanmu di kedalaman tambang..."
            )
        }
        DeathCutsceneKind.COOK_FEAST -> if (stage == 0) {
            pick(
                lang,
                "الطباخ السمين يقيّدك على طاولة المطبخ الملكي... الساطور يرتفع!",
                "The Fat Cook pins you onto the Royal Kitchen table... the cleaver rises!",
                "Le Gros Cuisinier vous plaque sur la table... le hachoir se lève !",
                "Şişman Aşçı seni mutfak masasına bağladı... satır havaya kalkıyor!",
                "آشپز چاق تو را روی میز آشپزخانه بسته است... ساطور بالا می‌رود!",
                "El Cocinero Gordo te ata a la mesa de la cocina... ¡el cuchillo se alza!",
                "胖厨师把你按在皇家厨房的案板上……菜刀高高举起！",
                "Толстый повар прижимает вас к кухонному столу... тесак занесён!",
                "뚱뚱한 요리사가 너를 주방 식탁 위에 묶었다... 식칼이 올라간다!",
                "太った料理人が君を厨房の台に押さえつける……包丁が振り上げられる！",
                "Il Cuoco Grasso ti blocca sul tavolo della cucina... la mannaia si alza!",
                "मोटा रसोइया तुम्हें रसोई की मेज़ पर जकड़ता है... छुरा ऊपर उठता है!",
                "موٹا باورچی آپ کو باورچی خانے کی میز پر جکڑتا ہے... چاقو بلند ہوتا ہے!",
                "Der Fette Koch fesselt dich am Küchentisch... das Hackbeil hebt sich!",
                "O Cozinheiro Gordo prende você na mesa da cozinha... o cutelo sobe!",
                "Koki Gemuk mengikatmu di meja dapur kerajaan... golok terangkat!"
            )
        } else {
            pick(
                lang,
                "أصبحت وجبة الليلة في مطبخ نوسفراتو...",
                "Tonight's banquet in Nosferatu's kitchen is served...",
                "Le festin de ce soir est servi dans la cuisine de Nosferatu...",
                "Nosferatu'nun mutfağında bu gecenin ziyafeti hazır...",
                "ضیافت امشب در آشپزخانه نوسفراتو آماده است...",
                "El banquete de esta noche está servido en la cocina de Nosferatu...",
                "诺斯费拉图厨房今晚的盛宴开席了……",
                "Сегодняшний пир на кухне Носферату подан...",
                "노스페라투 주방의 오늘 밤 만찬이 준비되었다...",
                "ノスフェラトゥの厨房で今夜の晩餐が始まる……",
                "Il banchetto di stasera nella cucina di Nosferatu è servito...",
                "नोस्फेरातु की रसोई में आज रात की दावत तैयार है...",
                "نوسفراتو کے باورچی خانے میں آج رات کی دعوت تیار ہے...",
                "Das heutige Festmahl in Nosferatus Küche ist angerichtet...",
                "O banquete desta noite na cozinha de Nosferatu está servido...",
                "Jamuan malam ini di dapur Nosferatu telah siap..."
            )
        }
    }

    // ==================== ALPHA 2 LOCALIZATION HELPERS ====================

    fun betaComingMessage(lang: GameLanguage): String = pick(
        lang,
        "قادمة في إصدارات البيتا",
        "Coming in Beta versions",
        "À venir dans les versions Bêta",
        "Beta sürümlerinde gelecek",
        "در نسخه‌های بتا خواهد آمد",
        "Próximamente en versiones Beta",
        "将在 Beta 测试版中开放",
        "Будет доступно в бета-версиях",
        "베타 버전에서 공개 예정",
        "ベータ版で登場予定",
        "In arrivo nelle versioni Beta",
        "बीटा संस्करणों में आ रहा है",
        "بیٹا ورژنز میں آ رہا ہے",
        "Kommt in Beta-Versionen",
        "Em breve nas versões Beta",
        "Hadir di versi Beta"
    )

    fun musicVolumeLabel(lang: GameLanguage): String = pick(
        lang,
        "صوت الموسيقى", "Music Volume", "Volume Musique", "Müzik Sesi",
        "صدای موسیقی", "Volumen Música", "音乐音量", "Громкость музыки",
        "음악 볼륨", "音楽音量", "Volume Musica", "संगीत वॉल्यूम",
        "موسیقی کی آواز", "Musiklautstärke", "Volume Música", "Volume Musik"
    )

    fun sfxVolumeLabel(lang: GameLanguage): String = pick(
        lang,
        "صوت المؤثرات", "SFX Volume", "Volume Effets", "Efekt Sesi",
        "صدای افکت‌ها", "Volumen Efectos", "音效音量", "Громкость эффектов",
        "효과음 볼륨", "効果音音量", "Volume Effetti", "ध्वनि प्रभाव",
        "اثرات کی آواز", "Effektlautstärke", "Volume de Efeitos", "Volume Efek"
    )

    fun cuteSpiderLabel(lang: GameLanguage): String = pick(
        lang,
        "وضع العنكبوت اللطيف", "Cute Spider Mode", "Mode Araignée Mignonne", "Sevimli Örümcek Modu",
        "حالت عنکبوت بامزه", "Modo Araña Tierna", "可爱蜘蛛模式", "Милый паук",
        "귀여운 거미 모드", "かわいいクモモード", "Modalità Ragno Carino", "क्यूट मकड़ी मोड",
        "پیاری مکڑی موڈ", "Niedliche Spinne", "Modo Aranha Fofa", "Mode Laba-laba Lucu"
    )

    fun cuteSpiderHint(lang: GameLanguage): String = pick(
        lang,
        "يغيّر مظهر عنكبوت المتاهة فقط دون تقليل الصعوبة.",
        "Changes the Maze Spider's look only — difficulty stays identical.",
        "Change seulement l'apparence de l'araignée — difficulté inchangée.",
        "Yalnızca örümceğin görünümünü değiştirir — zorluk aynı kalır.",
        "فقط ظاهر عنکبوت را تغییر می‌دهد — سختی ثابت می‌ماند.",
        "Solo cambia el aspecto de la araña — la dificultad no cambia.",
        "仅改变迷宫蜘蛛外观，难度保持不变。",
        "Меняет только внешний вид паука — сложность прежняя.",
        "미로 거미의 외형만 변경하며 난이도는 동일합니다.",
        "迷路のクモの見た目だけ変更（難易度は同じ）。",
        "Cambia solo l'aspetto del ragno — difficoltà invariata.",
        "केवल मकड़ी का रूप बदलता है — कठिनाई वही रहती है।",
        "صرف مکڑی کی شکل بدلتا ہے — مشکل وہی رہتی ہے۔",
        "Ändert nur das Aussehen der Spinne — Schwierigkeit bleibt gleich.",
        "Muda apenas o visual da aranha — dificuldade inalterada.",
        "Hanya mengubah tampilan laba-laba — kesulitan tetap sama."
    )

    fun part2Title(lang: GameLanguage): String = pick(
        lang,
        "الجزء الثاني: الغابة المظلمة",
        "PART 2: THE DARK FOREST",
        "PARTIE 2 : LA FORÊT SOMBRE",
        "BÖLÜM 2: KARANLIK ORMAN",
        "بخش ۲: جنگل تاریک",
        "PARTE 2: EL BOSQUE OSCURO",
        "第二部：黑暗森林",
        "ЧАСТЬ 2: ТЁМНЫЙ ЛЕС",
        "파트 2: 어두운 숲",
        "パート2：暗黒の森",
        "PARTE 2: LA FORESTA OSCURA",
        "भाग 2: अंधेरा जंगल",
        "حصہ 2: تاریک جنگل",
        "TEIL 2: DER DUNKLE WALD",
        "PARTE 2: A FLORESTA SOMBRIA",
        "BAGIAN 2: HUTAN GELAP"
    )

    fun part2IntroSubtitle(lang: GameLanguage): String = pick(
        lang,
        "هربت من القصر... لكن أشباح نوسفراتو الخضراء تحلق بين أشجار الغابة! التقط السكين من الأرض وابقَ حياً حتى البوابة!",
        "You escaped the manor... yet glowing green ghosts of Nosferatu soar among the trees! Grab the knife on the ground and reach the sanctuary gate!",
        "Vous avez fui le manoir... mais les fantômes verts de Nosferatu rôdent ! Prenez le couteau au sol et survivez jusqu'à la sortie !",
        "Malikaneden kaçtın... ama Nosferatu'nun yeşil hayaletleri ormanda uçuyor! Yerden bıçağı al ve çıkışa ulaş!",
        "از عمارت فرار کردی... اما ارواح سبز نوسفراتو میان درختان پرواز می‌کنند! چاقو را از زمین بردار و به دروازه برس!",
        "Escapaste de la mansión... ¡pero fantasmas verdes de Nosferatu vuelan entre los árboles! Toma el cuchillo del suelo y llega a la salida.",
        "你逃出了庄园……但泛着绿光的诺斯费拉图幽灵正在林间飞舞！捡起地上的猎刀，杀出重围到达出口！",
        "Вы сбежали из особняка... но зелёные призраки Носферату кружат в лесу! Подберите нож с земли и доберитесь до выхода!",
        "저택에서 탈출했지만... 숲속에 초록빛 노스페라투 유령들이 날아다닙니다! 땅의 나이프를 주워 출구까지 살아남으세요!",
        "館から脱出したが……緑に光るノスフェラトゥの亡霊が森を舞う！地面のナイフを拾い脱出ゲートを目指せ！",
        "Sei fuggito dal maniero... ma gli spettri verdi di Nosferatu volano nel bosco! Prendi il coltello da terra e raggiungi l'uscita!",
        "आप हवेली से भाग निकले... पर हरे प्रेत जंगल में उड़ रहे हैं! ज़मीन से चाकू उठाएं और निकास द्वार तक पहुँचें!",
        "آپ حویلی سے نکل آئے... مگر سبز بھوت جنگل میں اڑ رہے ہیں! زمین سے چاقو اٹھائیں اور باہر نکلنے کے گیٹ تک پہنچیں!",
        "Du bist entkommen... doch grün leuchtende Nosferatu-Geister schweben im Wald! Nimm das Messer vom Boden und erreiche das Tor!",
        "Você escapou da mansão... mas fantasmas verdes de Nosferatu voam pela floresta! Pegue a faca no chão e chegue à saída!",
        "Kamu lolos dari puri... namun hantu hijau Nosferatu melayang di hutan! Ambil pisau di tanah dan capai gerbang keluar!"
    )

    fun healthLabel(lang: GameLanguage): String = pick(
        lang,
        "الصحة", "HEALTH", "SANTÉ", "SAĞLIK",
        "سلامتی", "SALUD", "生命值", "ЗДОРОВЬЕ",
        "체력", "体力", "SALUTE", "स्वास्थ्य",
        "صحت", "LEBEN", "SAÚDE", "DARAH"
    )

    fun slashLabel(lang: GameLanguage): String = pick(
        lang,
        "طعن بالسكين", "SLASH", "FRAPPER", "SALDIR",
        "ضربه چاقو", "ATACAR", "挥刀", "УДАР",
        "베기", "斬る", "COLPISCI", "वार करें",
        "وار کریں", "SCHLAG", "GOLPEAR", "TEBAS"
    )

    fun lampsCounterLabel(lang: GameLanguage, collected: Int): String = pick(
        lang,
        "المصابيح: $collected / 8",
        "Lamps: $collected / 8",
        "Lampes : $collected / 8",
        "Lambalar: $collected / 8",
        "چراغ‌ها: $collected / 8",
        "Lámparas: $collected / 8",
        "小灯：$collected / 8",
        "Лампы: $collected / 8",
        "램프: $collected / 8",
        "ランプ: $collected / 8",
        "Lampade: $collected / 8",
        "लैम्प: $collected / 8",
        "لیمپ: $collected / 8",
        "Lampen: $collected / 8",
        "Lâmpadas: $collected / 8",
        "Lampu: $collected / 8"
    )

    fun genieDialogue(lang: GameLanguage, lampsCollected: Int, rewardClaimed: Boolean): String = when {
        rewardClaimed -> pick(
            lang,
            "مارد الفانوس: «مفتاح الهروب الثالث معك الآن يا صديقي! افتح الباب بجواري وانطلق نحو الحرية!»",
            "Genie: \"You have my Escape Key, friend! Unlock the Third Escape Door beside me and flee!\"",
            "Génie : « Vous avez la clé ! Ouvrez la troisième porte à côté de moi et fuyez ! »",
            "Cin: \"Kaçış anahtarı sende dostum! Yanımdaki 3. kapıyı aç ve özgürlüğe koş!\"",
            "غول فانوس: «کلید فرار دست توست دوست من! درِ کنار مرا باز کن و بگریز!»",
            "Genio: «¡Ya tienes mi llave! ¡Abre la tercera puerta a mi lado y escapa!»",
            "灯神：「朋友，你已经拿到了逃生钥匙！快打开我身旁的第三扇逃生门吧！」",
            "Джинн: «Ключ у тебя, друг! Открой третью дверь рядом со мной и беги!»",
            "지니: \"탈출 열쇠를 가졌군! 내 옆의 제3 탈출문을 열고 자유를 향해 달려가게!\"",
            "魔人：「鍵は渡したぞ、友よ！私の隣の第3の扉を開けて脱出するのだ！」",
            "Genio: «Hai la chiave, amico! Apri la terza porta accanto a me e fuggi!»",
            "जिन्न: \"तुम्हारे पास मेरी चाबी है मित्र! मेरे पास वाला तीसरा द्वार खोलो और भाग जाओ!\"",
            "جن: \"تمہارے پاس میری چابی ہے دوست! میرے ساتھ والا تیسرا دروازہ کھولو اور بھاگ جاؤ!\"",
            "Geist: „Du hast den Schlüssel, Freund! Öffne das dritte Tor neben mir und fliehe!“",
            "Gênio: \"Você já tem minha chave, amigo! Abra a terceira porta ao meu lado e fuja!\"",
            "Jin: \"Kau sudah punya kunciku, kawan! Buka pintu ketiga di sebelahku dan larilah!\""
        )
        lampsCollected >= 8 -> pick(
            lang,
            "مارد الفانوس: «أحسنت يا شجاع! جمعت المصابيح الـ8 كلها — خذ مفتاح الهروب الثالث مني الآن!»",
            "Genie: \"Well done, brave soul! You brought all 8 lamps — take my Genie Escape Key!\"",
            "Génie : « Bravo ! Vous avez les 8 lampes — prenez ma clé d'évasion ! »",
            "Cin: \"Aferin cesur yolcu! 8 lambanın hepsini getirdin — işte kaçış anahtarın!\"",
            "غول فانوس: «آفرین! هر ۸ چراغ را آوردی — کلید فرار سوم را بگیر!»",
            "Genio: «¡Excelente! Trajiste las 8 lámparas — ¡toma mi llave de escape!»",
            "灯神：「干得好，勇士！8盏小灯已集齐——收下我的逃生钥匙吧！」",
            "Джинн: «Молодец! Все 8 ламп собраны — держи ключ от третьей двери!»",
            "지니: \"훌륭하군! 8개의 램프를 모두 모았으니 내 탈출 열쇠를 받게!\"",
            "魔人：「見事だ！8つのランプを集めたな——さあ、脱出の鍵を受け取れ！」",
            "Genio: «Ben fatto! Hai tutte le 8 lampade — prendi la chiave di fuga!»",
            "जिन्न: \"शाबाश! तुमने सभी 8 लैम्प इकट्ठा कर लिए — लो मेरी निकास चाबी!\"",
            "جن: \"شاباش! تم نے تمام 8 لیمپ جمع کر لیے — یہ لو میری فرار کی چابی!\"",
            "Geist: „Hervorragend! Alle 8 Lampen sind da — nimm meinen Fluchtschlüssel!“",
            "Gênio: \"Muito bem! Você trouxe todas as 8 lâmpadas — pegue a chave de fuga!\"",
            "Jin: \"Bagus sekali! Semua 8 lampu terkumpul — ambil kunci kabur dariku!\""
        )
        else -> pick(
            lang,
            "مارد الفانوس: «مرحباً أيها الزائر! لست عدواً لك. فتحت لك بوابة المتاهة الصفراء — أحضر لي 8 مصابيح صغيرة واحذر العنكبوت الضخم!» ($lampsCollected/8)",
            "Genie: \"Greetings, traveler! I am your friend. I opened the Yellow Maze portal — bring me 8 small lamps and beware the Giant Spider!\" ($lampsCollected/8)",
            "Génie : « Salut voyageur ! Je suis ton allié. Entre dans le Labyrinthe Jaune et rapporte 8 petites lampes ! » ($lampsCollected/8)",
            "Cin: \"Selam yolcu! Ben dostunum. Sarı Labirenti açtım — dev örümcekten kaçarak 8 küçük lamba getir!\" ($lampsCollected/8)",
            "غول فانوس: «سلام مسافر! من دوست تو هستم. دروازه هزارتوی زرد باز شد — ۸ چراغ کوچک بیاور و مراقب عنکبوت باش!» ($lampsCollected/8)",
            "Genio: «¡Saludos! Soy tu aliado. Abrí el Laberinto Amarillo: tráeme 8 lámparas pequeñas y evita a la araña gigante.» ($lampsCollected/8)",
            "灯神：「你好旅人！我是你的朋友。我已开启黄色迷宫之门——带回8盏小灯，小心巨型蜘蛛！」($lampsCollected/8)",
            "Джинн: «Приветствую, путник! Я друг. Я открыл Жёлтый лабиринт — принеси 8 ламп и остерегайся паука!» ($lampsCollected/8)",
            "지니: \"반갑네! 난 자네 편이야. 노란 미로를 열었으니 거대 거미를 피해 작은 램프 8개를 가져오게!\" ($lampsCollected/8)",
            "魔人：「ようこそ旅人よ！私は味方だ。黄色い迷路を開いたぞ。巨大グモを避け8つの小さなランプを集めてくれ！」($lampsCollected/8)",
            "Genio: «Salute viaggiatore! Sono tuo amico. Ho aperto il Labirinto Giallo: portami 8 lampade e evita il ragno!» ($lampsCollected/8)",
            "जिन्न: \"नमस्ते यात्री! मैं तुम्हारा मित्र हूँ। पीली भूलभुलैया खुल गई है — 8 छोटे लैम्प लाओ और मकड़ी से बचो!\" ($lampsCollected/8)",
            "جن: \"خوش آمدید! میں تمہارا دوست ہوں۔ پیلی بھول بھلیاں کھل گئی ہے — 8 چھوٹے لیمپ لاؤ اور مکڑی سے بچو!\" ($lampsCollected/8)",
            "Geist: „Willkommen! Ich bin dein Freund. Hol mir 8 kleine Lampen aus dem Gelben Labyrinth und meide die Spinne!“ ($lampsCollected/8)",
            "Gênio: \"Olá viajante! Sou seu amigo. Abri o Labirinto Amarelo — traga 8 lâmpadas pequenas e fuja da aranha!\" ($lampsCollected/8)",
            "Jin: \"Salam pengelana! Aku temanmu. Masuki Labirin Kuning dan bawa 8 lampu kecil, waspadai laba-laba raksasa!\" ($lampsCollected/8)"
        )
    }

    fun part2GameOverTitle(lang: GameLanguage): String = pick(
        lang,
        "سقطت في الغابة المظلمة!",
        "Fallen in the Dark Forest!",
        "Tombé dans la Forêt Sombre !",
        "Karanlık Ormanda Yenildin!",
        "در جنگل تاریک از پا درآمدی!",
        "¡Caíste en el Bosque Oscuro!",
        "倒在了黑暗森林中！",
        "Вы пали в Тёмном лесу!",
        "어두운 숲에서 쓰러졌습니다!",
        "暗黒の森で力尽きた！",
        "Caduto nella Foresta Oscura!",
        "अंधेरे जंगल में हार गए!",
        "تاریک جنگل میں گر گئے!",
        "Im Dunklen Wald gefallen!",
        "Caiu na Floresta Sombria!",
        "Tumbang di Hutan Gelap!"
    )

    fun genieEscapeDesc(lang: GameLanguage): String = pick(
        lang,
        "حرّرت مارد الفانوس وجمعت المصابيح الـ8 وفتحت باب الهروب الثالث!",
        "You solved the gramophone discs, aided the Genie of the Lantern, and unlocked the Third Escape Door!",
        "Vous avez aidé le Génie de la Lanterne et ouvert la troisième porte d'évasion !",
        "Fener Cinine yardım edip 3. kaçış kapısını açtın!",
        "به غول فانوس کمک کردی و در فرار سوم را گشودی!",
        "¡Ayudaste al Genio de la Linterna y abriste la tercera puerta de escape!",
        "你解开了唱片谜题，帮助神灯精灵打开了第三扇逃生门！",
        "Вы помогли Джинну Фонаря и открыли третью дверь побега!",
        "음반 퍼즐을 풀고 랜턴의 지니를 도와 제3 탈출문을 열었습니다!",
        "レコードの謎を解き、魔人の助けで第3の扉を開いた！",
        "Hai aiutato il Genio della Lanterna e aperto la terza porta di fuga!",
        "आपने जिन्न की मदद की और तीसरा निकास द्वार खोल दिया!",
        "آپ نے فانوس کے جن کی مدد کی اور تیسرا فرار دروازہ کھول دیا!",
        "Du hast dem Flaschengeist geholfen und das dritte Fluchttor geöffnet!",
        "Você ajudou o Gênio da Lanterna e abriu a terceira porta de fuga!",
        "Kamu membantu Jin Lentera dan membuka pintu kabur ketiga!"
    )

    fun part2VictoryDesc(lang: GameLanguage): String = pick(
        lang,
        "نجوت من قصر نوسفراتو وهزمت أشباح الغابة الخضراء لتصل إلى طريق النجاة الكامل!",
        "You survived Nosferatu's Manor AND outlasted the flying green ghosts of the Dark Forest!",
        "Vous avez survécu au manoir de Nosferatu ET aux fantômes verts de la Forêt Sombre !",
        "Nosferatu Malikanesinden kurtuldun VE Karanlık Ormanın yeşil hayaletlerini atlattın!",
        "هم از قصر نوسفراتو گریختی و هم از ارواح سبز جنگل تاریک جان سالم به در بردی!",
        "¡Sobreviviste a la Mansión de Nosferatu y venciste a los fantasmas verdes del Bosque Oscuro!",
        "你不仅逃出了诺斯费拉图庄园，还从黑暗森林的绿色幽灵手中成功生还！",
        "Вы сбежали из особняка Носферату и одолели зелёных призраков Тёмного леса!",
        "노스페라투 저택에서 탈출하고 어두운 숲의 초록 유령들까지 이겨냈습니다!",
        "ノスフェラトゥの館を脱出し、暗黒の森の緑の亡霊たちも生き延びた！",
        "Sei sopravvissuto al maniero di Nosferatu e agli spettri verdi della Foresta Oscura!",
        "आप नोस्फेरातु की हवेली और अंधेरे जंगल के हरे प्रेतों दोनों से बच निकले!",
        "آپ نوسفراتو کی حویلی اور تاریک جنگل کے سبز بھوتوں دونوں سے بچ نکلے!",
        "Du hast Nosferatus Anwesen UND die grünen Geister des Dunklen Waldes überlebt!",
        "Você sobreviveu à Mansão de Nosferatu e aos fantasmas verdes da Floresta Sombria!",
        "Kamu selamat dari Puri Nosferatu DAN lolos dari hantu hijau Hutan Gelap!"
    )

    fun lobbyDifficultyLabel(lang: GameLanguage): String = pick(
        lang,
        "مستوى الصعوبة :", "Difficulty :", "Difficulté :", "Zorluk :",
        "درجه سختی :", "Dificultad :", "难度 :", "Сложность :",
        "난이도 :", "難易度 :", "Difficoltà :", "कठिनाई :",
        "مشکل :", "Schwierigkeit :", "Dificuldade :", "Kesulitan :"
    )

    fun enemiesLabel(lang: GameLanguage): String = pick(
        lang,
        "الأعداء :", "Enemies :", "Ennemis :", "Düşmanlar :",
        "دشمنان :", "Enemigos :", "敌人 :", "Враги :",
        "적 :", "敵 :", "Nemici :", "दुश्मन :",
        "دشمن :", "Gegner :", "Inimigos :", "Musuh :"
    )

    fun lobbyEnemyNosferatu(lang: GameLanguage): String = pick(
        lang,
        "نوسفراتو", "Nosferatu", "Nosferatu", "Nosferatu",
        "نوسفراتو", "Nosferatu", "诺斯费拉图", "Носферату",
        "노스페라투", "ノスフェラトゥ", "Nosferatu", "नोस्फेरातु",
        "نوسفراتو", "Nosferatu", "Nosferatu", "Nosferatu"
    )

    fun lobbyEnemySkeleton(lang: GameLanguage): String = pick(
        lang,
        "الهيكل", "Skeleton", "Squelette", "İskelet",
        "اسکلت", "Esqueleto", "骷髅", "Скелет",
        "해골", "ガイコツ", "Scheletro", "कंकाल",
        "ڈھانچہ", "Skelett", "Esqueleto", "Kerangka"
    )

    fun lobbyEnemyWorker(lang: GameLanguage): String = pick(
        lang,
        "الحارس العامل", "Worker Guard", "Garde Ouvrier", "İşçi Muhafız",
        "نگهبان کارگر", "Guardia Obrero", "工人守卫", "Охранник",
        "일꾼 경비", "作業員警備", "Guardia Operaio", "कर्मी रक्षक",
        "مزدور محافظ", "Arbeiterwache", "Guarda Operário", "Penjaga Pekerja"
    )

    fun musicLabel(lang: GameLanguage): String = pick(
        lang,
        "موسيقى :", "Music :", "Musique :", "Müzik :",
        "موسیقی :", "Música :", "音乐 :", "Музыка :",
        "음악 :", "音楽 :", "Musica :", "संगीत :",
        "موسیقی :", "Musik :", "Música :", "Musik :"
    )

    fun lobbyVolumeLabel(lang: GameLanguage): String = pick(
        lang,
        "مستوى الصوت :", "Volume :", "Volume :", "Ses Seviyesi :",
        "میزان صدا :", "Volumen :", "音量 :", "Громкость :",
        "음량 :", "音量 :", "Volume :", "ध्वनि स्तर :",
        "آواز کی سطح :", "Lautstärke :", "Volume :", "Volume :"
    )

    fun lobbySensitivityLabel(lang: GameLanguage): String = pick(
        lang,
        "مستوى الحساسية للكاميرا :", "Camera Sensitivity :", "Sensibilité Caméra :", "Kamera Hassasiyeti :",
        "حساسیت دوربین :", "Sensibilidad :", "镜头灵敏度 :", "Чувств. камеры :",
        "카메라 감도 :", "カメラ感度 :", "Sensibilità :", "कैमरा संवेदनशीलता :",
        "کیمرہ حساسیت :", "Kamerasensitivität :", "Sensibilidade :", "Sensitivitas Kamera :"
    )

    fun lobbyBrightnessLabel(lang: GameLanguage): String = pick(
        lang,
        "مستوى السطوع :", "Brightness :", "Luminosité :", "Parlaklık :",
        "روشنایی :", "Brillo :", "亮度 :", "Яркость :",
        "밝기 :", "明るさ :", "Luminosità :", "चमक :",
        "چمک :", "Helligkeit :", "Brilho :", "Kecerahan :"
    )

    fun resolutionLabel(lang: GameLanguage): String = pick(
        lang,
        "الدقة :", "Resolution :", "Résolution :", "Çözünürlük :",
        "وضوح :", "Resolución :", "分辨率 :", "Разрешение :",
        "해상도 :", "解像度 :", "Risoluzione :", "रिज़ॉल्यूशन :",
        "ریزولوشن :", "Auflösung :", "Resolução :", "Resolusi :"
    )

    fun shaderLabel(lang: GameLanguage): String = pick(
        lang,
        "الشادر :", "Shader :", "Shader :", "Gölgelendirici :",
        "شیدر :", "Shader :", "着色器 :", "Шейдеры :",
        "셰이더 :", "シェーダー :", "Shader :", "शेडर :",
        "شیڈر :", "Shader :", "Shader :", "Shader :"
    )

    fun shaderOptionLabel(lang: GameLanguage, quality: Int): String = when (quality.coerceIn(0, 3)) {
        0 -> pick(lang, "بدون شادر", "No Shader", "Sans shader", "Shader Yok", "بدون شیدر", "Sin shader", "无着色器", "Без шейд.", "셰이더 끔", "シェーダー無", "No shader", "शेडर नहीं", "بغیر شیڈر", "Ohne Shader", "Sem shader", "Tanpa shader")
        1 -> pick(lang, "منخفض", "Low", "Bas", "Düşük", "کم", "Bajo", "低", "Низкие", "낮음", "低", "Basso", "निम्न", "کم", "Niedrig", "Baixo", "Rendah")
        2 -> pick(lang, "متوسط", "Medium", "Moyen", "Orta", "متوسط", "Medio", "中", "Средние", "중간", "中", "Medio", "मध्यम", "درمیانہ", "Mittel", "Médio", "Sedang")
        else -> pick(lang, "عالي", "High", "Élevé", "Yüksek", "بالا", "Alto", "高", "Высокие", "높음", "高", "Alto", "उच्च", "اعلیٰ", "Hoch", "Alto", "Tinggi")
    }

    fun fpsLabel(lang: GameLanguage): String = pick(
        lang,
        "كم فريم :", "Frame Rate :", "Images/s :", "FPS :",
        "نرخ فریم :", "FPS :", "帧率 :", "Частота кадров :",
        "프레임 :", "フレーム :", "FPS :", "फ्रेम दर :",
        "فریم ریٹ :", "Framerate :", "FPS :", "FPS :"
    )

    fun distanceCullingLabel(lang: GameLanguage): String = pick(
        lang,
        "تقليل الكائنات البعيدة :", "Distance Culling :", "Distance d'affichage :", "Uzak Nesne Kısma :",
        "کاهش اشیاء دور :", "Recorte de distancia :", "远景剔除 :", "Дальность прорисовки :",
        "원거리 컬링 :", "遠距離カリング :", "Distanza rendering :", "दूरी कटौती :",
        "دور اشیاء کمی :", "Sichtweite :", "Corte de distância :", "Jarak Render :"
    )

    fun distanceCullingOptionLabel(lang: GameLanguage, meters: Int): String = if (meters <= 0) {
        pick(
            lang,
            "إيقاف", "Off", "Désactivé", "Kapalı",
            "خاموش", "Desactivado", "关闭", "Выкл.",
            "끄기", "オフ", "Disattivato", "बंद",
            "بند", "Aus", "Desligado", "Mati"
        )
    } else {
        pick(
            lang,
            "${meters} م", "${meters}m", "${meters} m", "${meters}m",
            "${meters} متر", "${meters} m", "${meters}米", "${meters} м",
            "${meters}m", "${meters}m", "${meters} m", "${meters} मी",
            "${meters} میٹر", "${meters} m", "${meters} m", "${meters} m"
        )
    }
}

