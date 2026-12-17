import Foundation

enum GameLanguage: String, CaseIterable, Identifiable {
    case ar = "AR", en = "EN", fr = "FR", es = "ES"
    case de = "DE", it = "IT", pt = "PT", ru = "RU"
    case tr = "TR", fa = "FA", ur = "UR", ja = "JA"
    case ko = "KO", zh = "ZH", hi = "HI", id = "ID"

    var id: String { rawValue }

    var displayName: String {
        switch self {
        case .ar: return "العربية"
        case .en: return "English"
        case .fr: return "Français"
        case .es: return "Español"
        case .de: return "Deutsch"
        case .it: return "Italiano"
        case .pt: return "Português"
        case .ru: return "Русский"
        case .tr: return "Türkçe"
        case .fa: return "فارسی"
        case .ur: return "اردو"
        case .ja: return "日本語"
        case .ko: return "한국어"
        case .zh: return "中文"
        case .hi: return "हिन्दी"
        case .id: return "Bahasa Indonesia"
        }
    }

    var isRTL: Bool {
        self == .ar || self == .fa || self == .ur
    }
}

struct LocalizedBundle {
    let title: String
    let subtitle: String
    let setupTitle: String
    let setupSubtitle: String
    let audioLabel: String
    let audioOn: String
    let audioOff: String
    let sfxHint: String
    let confirmContinue: String
    let play: String
    let settings: String
    let start: String
    let back: String
    let resume: String
    let pause: String
    let gameOver: String
    let victory: String
    let tryAgain: String
    let dayLabel: String
    let crouch: String
    let light: String
    let interact: String
    let drop: String
    let fire: String
    let skip: String
    let intro1: String
    let intro2: String
    let intro3: String
}

enum LocalizationManager {
    static func bundle(for lang: GameLanguage) -> LocalizedBundle {
        switch lang {
        case .ar:
            return LocalizedBundle(
                title: "نوسفيراتو: التوصيلة الأخيرة",
                subtitle: "ألفا 2 — نسخة iOS",
                setupTitle: "الإعداد الأولي",
                setupSubtitle: "اختر لغتك وأجواء الصوت المرعبة قبل الدخول إلى القصر",
                audioLabel: "أجواء الصوت المرعبة (رياح ورعد)",
                audioOn: "تشغيل الأجواء",
                audioOff: "كتم الأجواء",
                sfxHint: "المؤثرات الصوتية والخطوات والأبواب تبقى فعّالة دائماً",
                confirmContinue: "تأكيد والمتابعة",
                play: "العب",
                settings: "الإعدادات",
                start: "ابدأ اللعب",
                back: "رجوع",
                resume: "استئناف",
                pause: "إيقاف مؤقت",
                gameOver: "انتهت اللعبة — تم الإمساك بك",
                victory: "لقد نجوت وهربت من قصر نوسفيراتو!",
                tryAgain: "حاول مجدداً",
                dayLabel: "اليوم",
                crouch: "انحناء",
                light: "كشاف",
                interact: "تفاعل",
                drop: "رمي",
                fire: "إطلاق",
                skip: "تخطي",
                intro1: "تقود سيارتك في ليلة عاصفة نحو قصر نوسفيراتو لتسليم طلب غامض...",
                intro2: "تطرق الباب الخشبي الثقيل فيُفتح ببطء نحو الظلام...",
                intro3: "انغلق الباب خلفك! اهرب من القصر خلال 5 أيام."
            )
        case .fr:
            return LocalizedBundle(
                title: "NOSFERATO : DERNIÈRE LIVRAISON", subtitle: "ALPHA 2 — iOS",
                setupTitle: "Configuration initiale", setupSubtitle: "Choisissez votre langue et l'ambiance sonore",
                audioLabel: "Ambiance d'horreur (Vent et tonnerre)", audioOn: "Ambiance activée", audioOff: "Ambiance coupée",
                sfxHint: "Les pas, portes et effets sonores restent toujours actifs", confirmContinue: "Confirmer et continuer",
                play: "Jouer", settings: "Paramètres", start: "Commencer", back: "Retour", resume: "Reprendre",
                pause: "Pause", gameOver: "Fin de partie", victory: "Vous avez survécu !", tryAgain: "Réessayer",
                dayLabel: "Jour", crouch: "Accroupir", light: "Lampe", interact: "Action", drop: "Jeter", fire: "Tirer", skip: "Passer",
                intro1: "Vous roulez dans la tempête vers le manoir Nosferato...",
                intro2: "La porte de chêne grince dans l'obscurité...",
                intro3: "La porte claque ! Survivez et fuyez en 5 jours."
            )
        case .es:
            return LocalizedBundle(
                title: "NOSFERATO: ÚLTIMA ENTREGA", subtitle: "ALPHA 2 — iOS",
                setupTitle: "Configuración inicial", setupSubtitle: "Elige tu idioma y el sonido ambiental",
                audioLabel: "Ambiente de terror (Viento y truenos)", audioOn: "Ambiente activado", audioOff: "Ambiente silenciado",
                sfxHint: "Pasos, puertas y efectos siguen siempre activos", confirmContinue: "Confirmar y continuar",
                play: "Jugar", settings: "Ajustes", start: "Comenzar", back: "Volver", resume: "Reanudar",
                pause: "Pausa", gameOver: "Fin del juego", victory: "¡Escapaste de la mansión!", tryAgain: "Reintentar",
                dayLabel: "Día", crouch: "Agachar", light: "Linterna", interact: "Usar", drop: "Soltar", fire: "Disparar", skip: "Saltar",
                intro1: "Conduces bajo la tormenta hacia la mansión Nosferato...",
                intro2: "La puerta cruje lentamente hacia la oscuridad...",
                intro3: "¡La puerta se cerró! Escapa en 5 días."
            )
        case .de:
            return LocalizedBundle(
                title: "NOSFERATO: LETZTE LIEFERUNG", subtitle: "ALPHA 2 — iOS",
                setupTitle: "Ersteinrichtung", setupSubtitle: "Wähle Sprache und Horror-Klangkulisse",
                audioLabel: "Horror-Klangkulisse (Wind & Donner)", audioOn: "Kulisse an", audioOff: "Kulisse aus",
                sfxHint: "Schritte, Türen und Soundeffekte bleiben aktiv", confirmContinue: "Bestätigen & Weiter",
                play: "Spielen", settings: "Einstellungen", start: "Starten", back: "Zurück", resume: "Fortsetzen",
                pause: "Pause", gameOver: "Gefangen", victory: "Entkommen!", tryAgain: "Neu starten",
                dayLabel: "Tag", crouch: "Ducken", light: "Licht", interact: "Nutzen", drop: "Werfen", fire: "Schuss", skip: "Überspringen",
                intro1: "Du fährst durch die Sturmnacht zum Herrenhaus Nosferato...",
                intro2: "Die schwere Tür öffnet sich in die Finsternis...",
                intro3: "Die Tür fällt zu! Entkomme innerhalb von 5 Tagen."
            )
        case .it:
            return LocalizedBundle(
                title: "NOSFERATO: ULTIMA CONSEGNA", subtitle: "ALPHA 2 — iOS",
                setupTitle: "Configurazione iniziale", setupSubtitle: "Scegli lingua e suoni ambientali",
                audioLabel: "Suoni ambientali (Vento e tuoni)", audioOn: "Atmosfera attiva", audioOff: "Atmosfera muta",
                sfxHint: "Passi, porte ed effetti restano attivi", confirmContinue: "Conferma e continua",
                play: "Gioca", settings: "Impostazioni", start: "Inizia", back: "Indietro", resume: "Riprendi",
                pause: "Pausa", gameOver: "Catturato", victory: "Sei fuggito!", tryAgain: "Riprova",
                dayLabel: "Giorno", crouch: "Accovacciati", light: "Torcia", interact: "Usa", drop: "Lascia", fire: "Spara", skip: "Salta",
                intro1: "Guidi nella tempesta verso il maniero Nosferato...",
                intro2: "La porta cigola nell'oscurità...",
                intro3: "La porta si chiude! Fuggi entro 5 giorni."
            )
        case .pt:
            return LocalizedBundle(
                title: "NOSFERATO: ÚLTIMA ENTREGA", subtitle: "ALPHA 2 — iOS",
                setupTitle: "Configuração inicial", setupSubtitle: "Escolha idioma e som ambiente",
                audioLabel: "Som ambiente (Vento e trovões)", audioOn: "Ambiente ligado", audioOff: "Ambiente mudo",
                sfxHint: "Passos, portas e efeitos permanecem ativos", confirmContinue: "Confirmar",
                play: "Jogar", settings: "Configurações", start: "Começar", back: "Voltar", resume: "Continuar",
                pause: "Pausa", gameOver: "Capturado", victory: "Você escapou!", tryAgain: "Tentar de novo",
                dayLabel: "Dia", crouch: "Agachar", light: "Luz", interact: "Usar", drop: "Largar", fire: "Atirar", skip: "Pular",
                intro1: "Você dirige na tempestade até a mansão Nosferato...",
                intro2: "A porta pesada range para a escuridão...",
                intro3: "A porta bateu! Escape em 5 dias."
            )
        case .ru:
            return LocalizedBundle(
                title: "NOSFERATO: ПОСЛЕДНЯЯ ДОСТАВКА", subtitle: "АЛЬФА 2 — iOS",
                setupTitle: "Начальная настройка", setupSubtitle: "Выберите язык и атмосферный звук",
                audioLabel: "Атмосфера ужаса (Ветер и гром)", audioOn: "Вкл.", audioOff: "Выкл.",
                sfxHint: "Шаги, двери и эффекты всегда включены", confirmContinue: "Подтвердить",
                play: "Играть", settings: "Настройки", start: "Начать", back: "Назад", resume: "Продолжить",
                pause: "Пауза", gameOver: "Вы пойманы", victory: "Вы сбежали!", tryAgain: "Снова",
                dayLabel: "День", crouch: "Присед", light: "Фонарь", interact: "Взять", drop: "Бросить", fire: "Выстрел", skip: "Пропуск",
                intro1: "Вы едете сквозь бурю к поместью Носферату...",
                intro2: "Тяжёлая дверь медленно открывается во тьму...",
                intro3: "Дверь захлопнулась! Сбегите за 5 дней."
            )
        case .tr:
            return LocalizedBundle(
                title: "NOSFERATO: SON TESLİMAT", subtitle: "ALFA 2 — iOS",
                setupTitle: "İlk Kurulum", setupSubtitle: "Dilinizi ve korku ses ortamını seçin",
                audioLabel: "Korku Ortam Sesi", audioOn: "Açık", audioOff: "Sessiz",
                sfxHint: "Adımlar, kapılar ve efekt sesleri hep açık kalır", confirmContinue: "Onayla",
                play: "Oyna", settings: "Ayarlar", start: "Başla", back: "Geri", resume: "Devam",
                pause: "Duraklat", gameOver: "Yakalandın", victory: "Kaçtın!", tryAgain: "Tekrar",
                dayLabel: "Gün", crouch: "Eğil", light: "Fener", interact: "Kullan", drop: "At", fire: "Ateş", skip: "Geç",
                intro1: "Fırtınada Nosferato Malikânesine gidiyorsun...",
                intro2: "Ağır kapı karanlığa doğru aralanıyor...",
                intro3: "Kapı kilitlendi! 5 günde kaç."
            )
        case .fa:
            return LocalizedBundle(
                title: "نوسفراتو: آخرین تحویل", subtitle: "آلفا ۲ — iOS",
                setupTitle: "تنظیمات اولیه", setupSubtitle: "زبان و فضای صوتی را انتخاب کنید",
                audioLabel: "فضای صوتی ترسناک (باد و رعد)", audioOn: "روشن", audioOff: "خاموش",
                sfxHint: "صدای قدم‌ها، درها و افکت‌ها همیشه فعال است", confirmContinue: "تایید و ادامه",
                play: "بازی", settings: "تنظیمات", start: "شروع", back: "بازگشت", resume: "ادامه",
                pause: "توقف", gameOver: "گرفتار شدید", victory: "فرار کردید!", tryAgain: "تلاش مجدد",
                dayLabel: "روز", crouch: "خم شدن", light: "چراغ", interact: "تعامل", drop: "پرتاب", fire: "شلیک", skip: "رد کردن",
                intro1: "در شبی طوفانی به عمارت نوسفراتو می‌رانید...",
                intro2: "در چوبی به آرامی به تاریکی باز می‌شود...",
                intro3: "در قفل شد! طی ۵ روز فرار کنید."
            )
        case .ur:
            return LocalizedBundle(
                title: "نوسفراتو: آخری ترسیل", subtitle: "الفا 2 — iOS",
                setupTitle: "ابتدائی ترتیب", setupSubtitle: "زبان اور خوفناک ماحول منتخب کریں",
                audioLabel: "خوفناک ماحول (ہوا اور گرج)", audioOn: "آن", audioOff: "بند",
                sfxHint: "قدموں اور دروازوں کی آوازیں ہمیشہ جاری رہتی ہیں", confirmContinue: "تصدیق کریں",
                play: "کھیلیں", settings: "ترتیبات", start: "شروع", back: "واپس", resume: "جاری رکھیں",
                pause: "وقفہ", gameOver: "پکڑے گئے", victory: "آپ بچ نکلے!", tryAgain: "دوبارہ",
                dayLabel: "دن", crouch: "جھکیں", light: "ٹارچ", interact: "استعمال", drop: "پھینکیں", fire: "فائر", skip: "چھوڑیں",
                intro1: "طوفانی رات میں آپ نوسفراتو حویلی جا رہے ہیں...",
                intro2: "بھاری دروازہ اندھیرے میں کھلتا ہے...",
                intro3: "دروازہ بند ہو گیا! 5 دن میں فرار ہوں۔"
            )
        case .ja:
            return LocalizedBundle(
                title: "ノスフェラトゥ：最後の配達", subtitle: "ALPHA 2 — iOS",
                setupTitle: "初期設定", setupSubtitle: "言語と環境音を選択してください",
                audioLabel: "ホラー環境音（風と雷）", audioOn: "オン", audioOff: "ミュート",
                sfxHint: "足音やドアの効果音は常に有効です", confirmContinue: "確認して続行",
                play: "プレイ", settings: "設定", start: "開始", back: "戻る", resume: "再開",
                pause: "一時停止", gameOver: "捕まった", victory: "脱出成功！", tryAgain: "再挑戦",
                dayLabel: "日目", crouch: "しゃがむ", light: "ライト", interact: "調べる", drop: "捨てる", fire: "撃つ", skip: "スキップ",
                intro1: "嵐の夜、ノスフェラトゥの館へ向かう…",
                intro2: "重い扉が闇へとゆっくり開く…",
                intro3: "扉が閉まった！5日以内に脱出しろ。"
            )
        case .ko:
            return LocalizedBundle(
                title: "노스페라투: 마지막 배달", subtitle: "알파 2 — iOS",
                setupTitle: "초기 설정", setupSubtitle: "언어와 공포 환경음을 선택하세요",
                audioLabel: "공포 환경음 (바람과 천둥)", audioOn: "켜기", audioOff: "음소거",
                sfxHint: "발소리와 문 효과음은 항상 유지됩니다", confirmContinue: "확인",
                play: "플레이", settings: "설정", start: "시작", back: "뒤로", resume: "계속",
                pause: "일시정지", gameOver: "붙잡힘", victory: "탈출 성공!", tryAgain: "다시 시도",
                dayLabel: "일차", crouch: "웅크리기", light: "손전등", interact: "사용", drop: "버리기", fire: "발사", skip: "건너뛰기",
                intro1: "폭풍 밤 노스페라투 저택으로 향합니다...",
                intro2: "무거운 문이 어둠 속으로 열립니다...",
                intro3: "문이 잠겼습니다! 5일 안에 탈출하세요."
            )
        case .zh:
            return LocalizedBundle(
                title: "诺斯费拉图：最后递送", subtitle: "ALPHA 2 — iOS",
                setupTitle: "初始设置", setupSubtitle: "选择语言和恐怖环境音",
                audioLabel: "恐怖环境音（风声与雷鸣）", audioOn: "开启", audioOff: "静音",
                sfxHint: "脚步声与开关门音效始终保持开启", confirmContinue: "确认并继续",
                play: "游玩", settings: "设置", start: "开始", back: "返回", resume: "继续",
                pause: "暂停", gameOver: "已被捕获", victory: "成功逃离！", tryAgain: "重试",
                dayLabel: "天", crouch: "蹲下", light: "手电", interact: "互动", drop: "丢弃", fire: "射击", skip: "跳过",
                intro1: "暴风雨夜驱车前往诺斯费拉图庄园…",
                intro2: "沉重木门缓缓向黑暗敞开…",
                intro3: "大门紧锁！在5天内逃离。"
            )
        case .hi:
            return LocalizedBundle(
                title: "नोस्फेरातु: अंतिम डिलीवरी", subtitle: "अल्फा 2 — iOS",
                setupTitle: "प्रारंभिक सेटअप", setupSubtitle: "भाषा और परिवेश ध्वनि चुनें",
                audioLabel: "डरावनी परिवेश ध्वनि", audioOn: "चालू", audioOff: "बंद",
                sfxHint: "कदम और दरवाज़ों की आवाज़ हमेशा सक्रिय रहती है", confirmContinue: "पुष्टि करें",
                play: "खेलें", settings: "सेटिंग्स", start: "शुरू", back: "वापस", resume: "जारी रखें",
                pause: "रुका हुआ", gameOver: "पकड़े गए", victory: "आप बच निकले!", tryAgain: "पुनः प्रयास",
                dayLabel: "दिन", crouch: "झुकें", light: "टॉर्च", interact: "उपयोग", drop: "फेंकें", fire: "गोली", skip: "छोड़ें",
                intro1: "तूफानी रात में नोस्फेरातु हवेली जा रहे हैं...",
                intro2: "भारी दरवाज़ा अंधेरे में खुलता है...",
                intro3: "दरवाज़ा बंद हो गया! 5 दिन में भागें।"
            )
        case .id:
            return LocalizedBundle(
                title: "NOSFERATO: PENGIRIMAN TERAKHIR", subtitle: "ALPHA 2 — iOS",
                setupTitle: "Pengaturan Awal", setupSubtitle: "Pilih bahasa dan suasana suara horor",
                audioLabel: "Suasana Horor (Angin & Guntur)", audioOn: "Aktif", audioOff: "Bisu",
                sfxHint: "Langkah kaki dan pintu selalu tetap aktif", confirmContinue: "Konfirmasi",
                play: "Main", settings: "Pengaturan", start: "Mulai", back: "Kembali", resume: "Lanjut",
                pause: "Jeda", gameOver: "Tertangkap", victory: "Selamat!", tryAgain: "Coba Lagi",
                dayLabel: "Hari", crouch: "Jongkok", light: "Senter", interact: "Aksi", drop: "Buang", fire: "Tembak", skip: "Lewati",
                intro1: "Menyetir di malam badai menuju Kastil Nosferato...",
                intro2: "Pintu ek berat terbuka ke kegelapan...",
                intro3: "Pintu terkunci! Kabur dalam 5 hari."
            )
        default:
            return LocalizedBundle(
                title: "NOSFERATO: LAST DELIVERY", subtitle: "ALPHA 2 — iOS EDITION",
                setupTitle: "Initial Setup", setupSubtitle: "Choose your language and horror wind ambiance",
                audioLabel: "Horror Ambient Soundscape (Wind & Thunder)", audioOn: "Ambiance On", audioOff: "Ambiance Muted",
                sfxHint: "Footsteps, doors, and horror SFX always remain active", confirmContinue: "Confirm & Continue",
                play: "Play", settings: "Settings", start: "Start Delivery", back: "Back", resume: "Resume",
                pause: "Paused", gameOver: "Game Over — Captured", victory: "You Escaped Nosferato Manor!", tryAgain: "Try Again",
                dayLabel: "Day", crouch: "Crouch", light: "Light", interact: "Interact", drop: "Drop", fire: "Fire", skip: "Skip",
                intro1: "You drive through a stormy night toward isolated Nosferato Manor...",
                intro2: "You knock on the oak door; it creaks open into pitch darkness...",
                intro3: "The door slams shut! Find keys and escape within 5 days."
            )
        }
    }
}
