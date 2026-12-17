package com.nosferato.desktop;

import java.util.EnumMap;
import java.util.Map;

/**
 * Complete 16-language localization catalog for the Desktop (Windows / Linux / macOS) export.
 * Strictly compliant with Shia-halal ambient horror audio naming (no entertainment music).
 */
public final class DesktopLocalization {

    public enum Language {
        AR("AR", "العربية", true),
        EN("EN", "English", false),
        FR("FR", "Français", false),
        ES("ES", "Español", false),
        DE("DE", "Deutsch", false),
        IT("IT", "Italiano", false),
        PT("PT", "Português", false),
        RU("RU", "Русский", false),
        TR("TR", "Türkçe", false),
        FA("FA", "فارسی", true),
        UR("UR", "اردو", true),
        JA("JA", "日本語", false),
        KO("KO", "한국어", false),
        ZH("ZH", "中文", false),
        HI("HI", "हिन्दी", false),
        ID("ID", "Bahasa Indonesia", false);

        public final String code;
        public final String displayName;
        public final boolean rtl;

        Language(String code, String displayName, boolean rtl) {
            this.code = code;
            this.displayName = displayName;
            this.rtl = rtl;
        }
    }

    public enum Difficulty {
        EASY("EASY"),
        NORMAL("NORMAL"),
        HARD("HARD"),
        IMPOSSIBLE("IMPOSSIBLE");

        public final String key;
        Difficulty(String key) { this.key = key; }
    }

    public record Bundle(
            String gameTitle,
            String subtitle,
            String setupTitle,
            String setupSubtitle,
            String audioLabel,
            String audioOn,
            String audioOff,
            String sfxPreservedHint,
            String confirmContinue,
            String play,
            String settings,
            String quit,
            String startGame,
            String back,
            String resume,
            String restart,
            String pauseTitle,
            String gameOverTitle,
            String victoryTitle,
            String tryAgain,
            String controlsHint,
            String dayLabel,
            String crouchLabel,
            String flashlightLabel,
            String interactLabel,
            String dropLabel,
            String fireLabel,
            String lockedLabel,
            String pickedUpLabel,
            String escapeMountain,
            String escapeMine,
            String caughtByLabel,
            String introLine1,
            String introLine2,
            String introLine3,
            String floorBasement,
            String floorMain,
            String floorKings,
            String floorThird
    ) {}

    private static final Map<Language, Bundle> BUNDLES = new EnumMap<>(Language.class);

    static {
        BUNDLES.put(Language.AR, new Bundle(
                "نوسفيراتو: التوصيلة الأخيرة",
                "الإصدار التجريبي ألفا 2 — نسخة الحاسوب",
                "الإعداد الأولي",
                "اختر لغتك وأجواء الصوت المرعبة قبل بدء التوصيل",
                "أجواء الصوت المرعبة (رياح ورعد)",
                "تشغيل الأجواء",
                "كتم الأجواء",
                "المؤثرات الصوتية والخطوات والأبواب تبقى فعّالة دائماً",
                "تأكيد والمتابعة",
                "العب",
                "الإعدادات",
                "خروج",
                "ابدأ اللعب",
                "رجوع",
                "استئناف",
                "إعادة اللعب",
                "إيقاف مؤقت",
                "انتهت اللعبة — تم الإمساك بك",
                "لقد نجوت وهربت من قصر نوسفيراتو!",
                "حاول مجدداً",
                "WASD: تحرك | الماوس/Q-E: التفت | C: انحناء | F: كشاف | E: تفاعل | G: رمي | R: مسدس",
                "اليوم",
                "انحناء",
                "كشاف",
                "تفاعل",
                "رمي",
                "إطلاق",
                "مغلق — تحتاج مفتاحاً",
                "تم التقاط",
                "بوابة الجبل — الهروب الأول",
                "نفق المنجم — الهروب الثاني",
                "أمسك بك:",
                "تقود سيارتك في ليلة عاصفة نحو قصر نوسفيراتو المعزول لتسليم طرد غامض...",
                "تطرق الباب الخشبي الثقيل فيُفتح ببطء من تلقاء نفسه...",
                "انغلق الباب خلفك! ابحث عن المفاتيح والمخرج واهرب خلال 5 أيام.",
                "القبو والمنجم",
                "الطابق الرئيسي",
                "طابق الملوك",
                "الطابق الثالث"
        ));

        BUNDLES.put(Language.EN, new Bundle(
                "NOSFERATO: LAST DELIVERY",
                "ALPHA 2 — DESKTOP EDITION",
                "Initial Setup",
                "Choose your language and horror wind ambiance before entering the manor",
                "Horror Ambient Soundscape (Wind & Thunder)",
                "Ambiance On",
                "Ambiance Muted",
                "Footsteps, doors, warnings, and horror sound effects always stay active",
                "Confirm & Continue",
                "Play",
                "Settings",
                "Quit",
                "Start Delivery",
                "Back",
                "Resume",
                "Restart",
                "Paused",
                "Game Over — Captured",
                "You Survived & Escaped Nosferato Manor!",
                "Try Again",
                "WASD: Move | Mouse/Q-E: Look | C: Crouch | F: Flashlight | E: Interact | G: Drop | R: Fire",
                "Day",
                "Crouch",
                "Light",
                "Interact",
                "Drop",
                "Fire",
                "Locked — Need Key",
                "Picked up",
                "Mountain Gate — Ending 1",
                "Mine Canyon — Ending 2",
                "Caught by:",
                "You drive through a stormy night toward isolated Nosferato Manor for one last delivery...",
                "You knock on the heavy oak door; it creaks open into pitch darkness...",
                "The door slams shut! Find the keys and escape within 5 days.",
                "Basement & Mine",
                "Main Floor",
                "Kings' Floor",
                "Third Floor"
        ));

        BUNDLES.put(Language.FR, new Bundle(
                "NOSFERATO : DERNIÈRE LIVRAISON",
                "ALPHA 2 — ÉDITION BUREAU",
                "Configuration initiale",
                "Choisissez votre langue et l'ambiance sonore avant d'entrer",
                "Ambiance d'horreur (Vent et tonnerre)",
                "Ambiance activée",
                "Ambiance coupée",
                "Les pas, portes et effets sonores restent toujours actifs",
                "Confirmer et continuer",
                "Jouer",
                "Paramètres",
                "Quitter",
                "Commencer",
                "Retour",
                "Reprendre",
                "Recommencer",
                "Pause",
                "Fin de partie — Capturé",
                "Vous avez survécu au manoir Nosferato !",
                "Réessayer",
                "WASD: Bouger | Souris/Q-E: Regarder | C: Accroupir | F: Lampe | E: Action | G: Jeter | R: Tirer",
                "Jour",
                "Accroupir",
                "Lampe",
                "Action",
                "Jeter",
                "Tirer",
                "Verrouillé — Clé requise",
                "Récupéré",
                "Porte de la montagne — Fin 1",
                "Canyon de la mine — Fin 2",
                "Attrapé par :",
                "Vous roulez dans la tempête vers le manoir isolé de Nosferato...",
                "Vous frappez à la porte massive ; elle s'ouvre dans l'ombre...",
                "La porte claque ! Trouvez les clés et fuyez en 5 jours.",
                "Sous-sol et Mine",
                "Rez-de-chaussée",
                "Étage des Rois",
                "Troisième étage"
        ));

        BUNDLES.put(Language.ES, new Bundle(
                "NOSFERATO: ÚLTIMA ENTREGA",
                "ALPHA 2 — EDICIÓN ESCRITORIO",
                "Configuración inicial",
                "Elige tu idioma y el sonido ambiental de terror antes de entrar",
                "Ambiente de terror (Viento y truenos)",
                "Ambiente activado",
                "Ambiente silenciado",
                "Los pasos, puertas y efectos sonoros permanecen siempre activos",
                "Confirmar y continuar",
                "Jugar",
                "Ajustes",
                "Salir",
                "Comenzar",
                "Volver",
                "Reanudar",
                "Reiniciar",
                "Pausa",
                "Fin del juego — Capturado",
                "¡Escapaste de la mansión Nosferato!",
                "Intentar de nuevo",
                "WASD: Mover | Ratón/Q-E: Mirar | C: Agachar | F: Linterna | E: Usar | G: Soltar | R: Disparar",
                "Día",
                "Agachar",
                "Luz",
                "Usar",
                "Soltar",
                "Disparar",
                "Cerrado — Falta llave",
                "Recogido",
                "Puerta de la montaña — Final 1",
                "Cañón de la mina — Final 2",
                "Atrapado por:",
                "Conduces bajo la tormenta hacia la aislada mansión Nosferato...",
                "Llamas a la puerta de roble; se abre lentamente en la oscuridad...",
                "¡La puerta se cerró! Encuentra las llaves y escapa en 5 días.",
                "Sótano y Mina",
                "Planta Principal",
                "Planta de los Reyes",
                "Tercer Piso"
        ));

        BUNDLES.put(Language.DE, new Bundle(
                "NOSFERATO: LETZTE LIEFERUNG",
                "ALPHA 2 — DESKTOP-VERSION",
                "Ersteinrichtung",
                "Wähle Sprache und Horror-Klangkulisse vor Spielbeginn",
                "Horror-Klangkulisse (Wind & Donner)",
                "Kulisse an",
                "Kulisse aus",
                "Schritte, Türen und Soundeffekte bleiben immer aktiv",
                "Bestätigen & Weiter",
                "Spielen",
                "Einstellungen",
                "Beenden",
                "Spiel starten",
                "Zurück",
                "Fortsetzen",
                "Neu starten",
                "Pausiert",
                "Spiel vorbei — Gefangen",
                "Du bist aus Schloss Nosferato entkommen!",
                "Erneut versuchen",
                "WASD: Bewegen | Maus/Q-E: Schauen | C: Ducken | F: Lampe | E: Interaktion | G: Werfen | R: Schießen",
                "Tag",
                "Ducken",
                "Licht",
                "Nutzen",
                "Werfen",
                "Schuss",
                "Verschlossen — Schlüssel nötig",
                "Aufgehoben",
                "Bergtor — Ende 1",
                "Minenschlucht — Ende 2",
                "Gefangen von:",
                "Du fährst durch die Sturmnacht zum einsamen Herrenhaus Nosferato...",
                "Du klopfst an die schwere Tür; sie öffnet sich in die Finsternis...",
                "Die Tür fällt zu! Finde die Schlüssel und entkomme in 5 Tagen.",
                "Keller & Mine",
                "Erdgeschoss",
                "Königsetage",
                "Drittes Geschoss"
        ));

        BUNDLES.put(Language.IT, new Bundle(
                "NOSFERATO: ULTIMA CONSEGNA",
                "ALPHA 2 — EDIZIONE DESKTOP",
                "Configurazione iniziale",
                "Scegli la lingua e l'atmosfera sonora prima di iniziare",
                "Suoni ambientali (Vento e tuoni)",
                "Atmosfera attiva",
                "Atmosfera muta",
                "Passi, porte ed effetti sonori restano sempre attivi",
                "Conferma e continua",
                "Gioca",
                "Impostazioni",
                "Esci",
                "Inizia",
                "Indietro",
                "Riprendi",
                "Ricomincia",
                "Pausa",
                "Fine partita — Catturato",
                "Sei fuggito dal maniero Nosferato!",
                "Riprova",
                "WASD: Muovi | Mouse/Q-E: Guarda | C: Accovacciati | F: Torcia | E: Interagisci | G: Lascia | R: Spara",
                "Giorno",
                "Abbassa",
                "Torcia",
                "Usa",
                "Lascia",
                "Spara",
                "Chiuso — Serve chiave",
                "Preso",
                "Cancello di montagna — Finale 1",
                "Canyon della miniera — Finale 2",
                "Catturato da:",
                "Guidi nella tempesta verso l'isolato maniero Nosferato...",
                "Bussi alla porta di quercia; si apre lentamente nel buio...",
                "La porta si chiude! Trova le chiavi e fuggi entro 5 giorni.",
                "Seminterrato e Miniera",
                "Piano Principale",
                "Piano dei Re",
                "Terzo Piano"
        ));

        BUNDLES.put(Language.PT, new Bundle(
                "NOSFERATO: ÚLTIMA ENTREGA",
                "ALPHA 2 — EDIÇÃO DESKTOP",
                "Configuração inicial",
                "Escolha o idioma e a ambientação sonora antes de entrar",
                "Som ambiente (Vento e trovões)",
                "Ambiente ligado",
                "Ambiente mudo",
                "Passos, portas e efeitos sonoros permanecem sempre ativos",
                "Confirmar e continuar",
                "Jogar",
                "Configurações",
                "Sair",
                "Começar",
                "Voltar",
                "Continuar",
                "Reiniciar",
                "Pausado",
                "Fim de jogo — Capturado",
                "Você escapou da mansão Nosferato!",
                "Tentar novamente",
                "WASD: Mover | Mouse/Q-E: Olhar | C: Agachar | F: Lanterna | E: Interagir | G: Largar | R: Atirar",
                "Dia",
                "Agachar",
                "Luz",
                "Usar",
                "Largar",
                "Atirar",
                "Trancado — Precisa de chave",
                "Coletado",
                "Portão da Montanha — Final 1",
                "Desfiladeiro da Mina — Final 2",
                "Capturado por:",
                "Você dirige pela tempestade até a isolada mansão Nosferato...",
                "Você bate na porta pesada; ela se abre na escuridão...",
                "A porta bateu! Encontre as chaves e escape em 5 dias.",
                "Porão e Mina",
                "Andar Principal",
                "Andar dos Reis",
                "Terceiro Andar"
        ));

        BUNDLES.put(Language.RU, new Bundle(
                "NOSFERATO: ПОСЛЕДНЯЯ ДОСТАВКА",
                "АЛЬФА 2 — ВЕРСИЯ ДЛЯ ПК",
                "Начальная настройка",
                "Выберите язык и атмосферный звук перед входом",
                "Атмосфера ужаса (Ветер и гром)",
                "Атмосфера вкл.",
                "Атмосфера выкл.",
                "Шаги, двери и звуковые эффекты всегда остаются включёнными",
                "Подтвердить и продолжить",
                "Играть",
                "Настройки",
                "Выход",
                "Начать",
                "Назад",
                "Продолжить",
                "Заново",
                "Пауза",
                "Игра окончена — Вы пойманы",
                "Вы сбежали из поместья Носферату!",
                "Попробовать снова",
                "WASD: Ходить | Мышь/Q-E: Обзор | C: Присесть | F: Фонарь | E: Действие | G: Бросить | R: Выстрел",
                "День",
                "Присед",
                "Фонарь",
                "Взять",
                "Бросить",
                "Выстрел",
                "Заперто — Нужен ключ",
                "Подобрано",
                "Горные ворота — Финал 1",
                "Каньон шахты — Финал 2",
                "Поймал:",
                "Вы едете сквозь бурю к уединённому поместью Носферату...",
                "Вы стучите в тяжёлую дверь; она открывается во тьму...",
                "Дверь захлопнулась! Найдите ключи и сбегите за 5 дней.",
                "Подвал и Шахта",
                "Главный этаж",
                "Этаж Королей",
                "Третий этаж"
        ));

        BUNDLES.put(Language.TR, new Bundle(
                "NOSFERATO: SON TESLİMAT",
                "ALFA 2 — MASAÜSTÜ SÜRÜMÜ",
                "İlk Kurulum",
                "Başlamadan önce dilinizi ve korku ses ortamını seçin",
                "Korku Ortam Sesi (Rüzgar ve Gökgürültüsü)",
                "Ortam Açık",
                "Ortam Sessiz",
                "Adımlar, kapılar ve efekt sesleri her zaman açık kalır",
                "Onayla ve Devam Et",
                "Oyna",
                "Ayarlar",
                "Çıkış",
                "Başla",
                "Geri",
                "Devam Et",
                "Yeniden Başla",
                "Duraklatıldı",
                "Oyun Bitti — Yakalandın",
                "Nosferato Malikânesinden Kaçtın!",
                "Tekrar Dene",
                "WASD: Hareket | Fare/Q-E: Bak | C: Eğil | F: Fener | E: Etkileşim | G: Bırak | R: Ateş",
                "Gün",
                "Eğil",
                "Fener",
                "Kullan",
                "At",
                "Ateş",
                "Kilitli — Anahtar Gerekli",
                "Alındı",
                "Dağ Kapısı — Son 1",
                "Maden Vadisi — Son 2",
                "Yakalayan:",
                "Fırtınalı gecede ıssız Nosferato Malikânesine doğru sürüyorsun...",
                "Ağır meşe kapıyı çalıyorsun; karanlığa doğru aralanıyor...",
                "Kapı kilitlendi! Anahtarları bul ve 5 günde kaç.",
                "Bodrum ve Maden",
                "Ana Kat",
                "Krallar Katı",
                "Üçüncü Kat"
        ));

        BUNDLES.put(Language.FA, new Bundle(
                "نوسفراتو: آخرین تحویل",
                "آلفا ۲ — نسخه دسکتاپ",
                "تنظیمات اولیه",
                "زبان و فضای صدای ترسناک را پیش از ورود انتخاب کنید",
                "فضای صوتی ترسناک (باد و رعد)",
                "فضاسازی روشن",
                "فضاسازی خاموش",
                "صدای قدم‌ها، درها و افکت‌های ترسناک همیشه فعال می‌ماند",
                "تایید و ادامه",
                "بازی",
                "تنظیمات",
                "خروج",
                "شروع",
                "بازگشت",
                "ادامه",
                "شروع مجدد",
                "توقف",
                "بازی تمام شد — گرفتار شدید",
                "از عمارت نوسفراتو فرار کردید!",
                "تلاش مجدد",
                "WASD: حرکت | ماوس/Q-E: نگاه | C: خم شدن | F: چراغ | E: تعامل | G: پرتاب | R: شلیک",
                "روز",
                "خم شدن",
                "چراغ",
                "تعامل",
                "پرتاب",
                "شلیک",
                "قفل است — کلید لازم است",
                "برداشته شد",
                "دروازه کوهستان — پایان ۱",
                "دره معدن — پایان ۲",
                "گرفتار شده توسط:",
                "در شبی طوفانی به سوی عمارت دورافتاده نوسفراتو می‌رانید...",
                "به در چوبی می‌کوبید؛ در به آرامی به سوی تاریکی باز می‌شود...",
                "در بسته شد! کلیدها را پیدا کنید و طی ۵ روز فرار کنید.",
                "زیرزمین و معدن",
                "طبقه اصلی",
                "طبقه پادشاهان",
                "طبقه سوم"
        ));

        BUNDLES.put(Language.UR, new Bundle(
                "نوسفراتو: آخری ترسیل",
                "الفا 2 — ڈیسک ٹاپ ایڈیشن",
                "ابتدائی ترتیب",
                "شروع کرنے سے پہلے اپنی زبان اور خوفناک ماحول منتخب کریں",
                "خوفناک ماحول کی آواز (ہوا اور گرج)",
                "ماحول آن",
                "ماحول بند",
                "قدموں، دروازوں اور خوفناک آوازوں کے اثرات ہمیشہ جاری رہتے ہیں",
                "تصدیق کریں اور جاری رکھیں",
                "کھیلیں",
                "ترتیبات",
                "باہر نکلیں",
                "شروع کریں",
                "واپس",
                "جاری رکھیں",
                "دوبارہ شروع کریں",
                "وقفہ",
                "کھیل ختم — پکڑے گئے",
                "آپ نوسفراتو حویلی سے بچ نکلے!",
                "دوبارہ کوشش کریں",
                "WASD: حرکت | ماؤس/Q-E: دیکھیں | C: جھکیں | F: ٹارچ | E: استعمال | G: پھینکیں | R: فائر",
                "دن",
                "جھکیں",
                "ٹارچ",
                "استعمال",
                "پھینکیں",
                "فائر",
                "بند ہے — چابی درکار ہے",
                "اٹھا لیا",
                "پہاڑی دروازہ — اختتام 1",
                "کان کی وادی — اختتام 2",
                "پکڑا گیا:",
                "طوفانی رات میں آپ ویران نوسفراتو حویلی کی طرف جا رہے ہیں...",
                "آپ بھاری دروازے پر دستک دیتے ہیں اور وہ اندھیرے میں کھل جاتا ہے...",
                "دروازہ بند ہو گیا! چابیاں تلاش کریں اور 5 دن میں فرار ہوں۔",
                "تہہ خانہ اور کان",
                "مرکزی منزل",
                "بادشاہوں کی منزل",
                "تیسری منزل"
        ));

        BUNDLES.put(Language.JA, new Bundle(
                "ノスフェラトゥ：最後の配達",
                "ALPHA 2 — デスクトップ版",
                "初期設定",
                "館に入る前に言語と環境音を選択してください",
                "ホラー環境音（風と雷）",
                "環境音オン",
                "環境音ミュート",
                "足音・ドア・効果音は常に有効です",
                "確認して続行",
                "プレイ",
                "設定",
                "終了",
                "開始",
                "戻る",
                "再開",
                "やり直す",
                "一時停止",
                "ゲームオーバー — 捕まった",
                "ノスフェラトゥの館から脱出成功！",
                "再挑戦",
                "WASD: 移動 | マウス/Q-E: 視点 | C: しゃがむ | F: ライト | E: 調べる | G: 捨てる | R: 撃つ",
                "日目",
                "しゃがむ",
                "ライト",
                "調べる",
                "捨てる",
                "撃つ",
                "施錠中 — 鍵が必要",
                "入手:",
                "山の門 — エンディング1",
                "鉱山渓谷 — エンディング2",
                "捕獲:",
                "嵐の夜、孤立したノスフェラトゥの館へ最後の配達に向かう…",
                "重い扉を叩くと、漆黒の闇へ静かに開いた…",
                "扉が閉ざされた！鍵を見つけて5日以内に脱出しろ。",
                "地下と鉱山",
                "1階",
                "王の階",
                "3階"
        ));

        BUNDLES.put(Language.KO, new Bundle(
                "노스페라투: 마지막 배달",
                "알파 2 — 데스크톱 에디션",
                "초기 설정",
                "입장 전 언어와 공포 환경음을 선택하세요",
                "공포 환경음 (바람과 천둥)",
                "환경음 켜기",
                "환경음 음소거",
                "발소리, 문, 효과음은 항상 유지됩니다",
                "확인 및 계속",
                "플레이",
                "설정",
                "종료",
                "시작",
                "뒤로",
                "계속하기",
                "다시 시작",
                "일시정지",
                "게임 오버 — 붙잡힘",
                "노스페라투 저택에서 탈출했습니다!",
                "다시 시도",
                "WASD: 이동 | 마우스/Q-E: 시점 | C: 웅크리기 | F: 손전등 | E: 상호작용 | G: 버리기 | R: 발사",
                "일차",
                "웅크리기",
                "손전등",
                "사용",
                "버리기",
                "발사",
                "잠김 — 열쇠 필요",
                "획득:",
                "산악 정문 — 엔딩 1",
                "광산 협곡 — 엔딩 2",
                "붙잡힌 적:",
                "폭풍 치는 밤, 외딴 노스페라투 저택으로 마지막 배달을 갑니다...",
                "무거운 문을 두드리자 어둠 속으로 천천히 열립니다...",
                "문이 닫혔습니다! 열쇠를 찾아 5일 안에 탈출하세요.",
                "지하실 및 광산",
                "본관 1층",
                "왕의 층",
                "3층"
        ));

        BUNDLES.put(Language.ZH, new Bundle(
                "诺斯费拉图：最后递送",
                "ALPHA 2 — 桌面版",
                "初始设置",
                "进入庄园前请选择语言与恐怖环境音效",
                "恐怖环境音（风声与雷鸣）",
                "开启环境音",
                "静音环境音",
                "脚步声、开关门与恐惧音效始终保持开启",
                "确认并继续",
                "开始游玩",
                "设置",
                "退出",
                "开始行动",
                "返回",
                "继续",
                "重新开始",
                "已暂停",
                "游戏结束 — 已被捕获",
                "你成功逃离了诺斯费拉图庄园！",
                "再试一次",
                "WASD: 移动 | 鼠标/Q-E: 视角 | C: 蹲下 | F: 手电 | E: 互动 | G: 丢弃 | R: 射击",
                "天",
                "蹲下",
                "手电",
                "互动",
                "丢弃",
                "射击",
                "已上锁 — 需要钥匙",
                "已拾取",
                "山谷大门 — 结局1",
                "矿洞峡谷 — 结局2",
                "捕获者：",
                "暴风雨夜，你驱车前往偏僻的诺斯费拉图庄园递送神秘包裹…",
                "你敲响沉重的橡木门，大门悄然向黑暗敞开…",
                "大门紧锁！寻找钥匙并在5天内逃离。",
                "地下室与矿洞",
                "主楼层",
                "王者楼层",
                "三楼"
        ));

        BUNDLES.put(Language.HI, new Bundle(
                "नोस्फेरातु: अंतिम डिलीवरी",
                "अल्फा 2 — डेस्कटॉप संस्करण",
                "प्रारंभिक सेटअप",
                "प्रवेश से पहले भाषा और डरावनी परिवेश ध्वनि चुनें",
                "डरावनी परिवेश ध्वनि (हवा और गड़गड़ाहट)",
                "परिवेश चालू",
                "परिवेश बंद",
                "कदम, दरवाज़े और ध्वनि प्रभाव हमेशा सक्रिय रहते हैं",
                "पुष्टि करें और आगे बढ़ें",
                "खेलें",
                "सेटिंग्स",
                "बाहर निकलें",
                "शुरू करें",
                "वापस",
                "जारी रखें",
                "पुनः आरंभ करें",
                "रुका हुआ",
                "खेल समाप्त — पकड़े गए",
                "आप नोस्फेरातु हवेली से बच निकले!",
                "पुनः प्रयास करें",
                "WASD: चलें | माउस/Q-E: देखें | C: झुकें | F: टॉर्च | E: उपयोग | G: फेंकें | R: गोली",
                "दिन",
                "झुकें",
                "टॉर्च",
                "उपयोग",
                "फेंकें",
                "गोली",
                "बंद — चाबी चाहिए",
                "उठाया:",
                "पर्वत द्वार — अंत 1",
                "खदान घाटी — अंत 2",
                "पकड़ा:",
                "तूफानी रात में आप सुनसान नोस्फेरातु हवेली की ओर जा रहे हैं...",
                "आप भारी दरवाज़ा खटखटाते हैं और वह अंधेरे में खुल जाता है...",
                "दरवाज़ा बंद हो गया! चाबियाँ खोजें और 5 दिनों में भागें।",
                "तहखाना और खदान",
                "मुख्य तल",
                "राजाओं का तल",
                "तीसरा तल"
        ));

        BUNDLES.put(Language.ID, new Bundle(
                "NOSFERATO: PENGIRIMAN TERAKHIR",
                "ALPHA 2 — EDISI DESKTOP",
                "Pengaturan Awal",
                "Pilih bahasa dan suasana suara horor sebelum masuk",
                "Suasana Horor (Angin & Guntur)",
                "Suasana Aktif",
                "Suasana Bisu",
                "Langkah kaki, pintu, dan efek suara tetap aktif selalu",
                "Konfirmasi & Lanjutkan",
                "Main",
                "Pengaturan",
                "Keluar",
                "Mulai",
                "Kembali",
                "Lanjut",
                "Ulangi",
                "Jeda",
                "Permainan Berakhir — Tertangkap",
                "Kamu Selamat dari Kastil Nosferato!",
                "Coba Lagi",
                "WASD: Gerak | Mouse/Q-E: Lihat | C: Jongkok | F: Senter | E: Aksi | G: Buang | R: Tembak",
                "Hari",
                "Jongkok",
                "Senter",
                "Aksi",
                "Buang",
                "Tembak",
                "Terkunci — Butuh Kunci",
                "Diambil:",
                "Gerbang Gunung — Akhir 1",
                "Ngarai Tambang — Akhir 2",
                "Ditangkap oleh:",
                "Kau menyetir di malam badai menuju Kastil Nosferato yang terpencil...",
                "Kau mengetuk pintu ek berat; pintu terbuka perlahan ke kegelapan...",
                "Pintu tertutup rapat! Temukan kunci dan kabur dalam 5 hari.",
                "Ruang Bawah & Tambang",
                "Lantai Utama",
                "Lantai Raja",
                "Lantai Tiga"
        ));
    }

    public static Bundle of(Language lang) {
        return BUNDLES.getOrDefault(lang, BUNDLES.get(Language.EN));
    }

    public static String difficultyLabel(Language lang, Difficulty d) {
        return switch (lang) {
            case AR -> switch (d) {
                case EASY -> "سهل";
                case NORMAL -> "عادي";
                case HARD -> "صعب";
                case IMPOSSIBLE -> "مستحيل";
            };
            case FR -> switch (d) {
                case EASY -> "Facile";
                case NORMAL -> "Normal";
                case HARD -> "Difficile";
                case IMPOSSIBLE -> "Impossible";
            };
            case ES -> switch (d) {
                case EASY -> "Fácil";
                case NORMAL -> "Normal";
                case HARD -> "Difícil";
                case IMPOSSIBLE -> "Imposible";
            };
            case DE -> switch (d) {
                case EASY -> "Leicht";
                case NORMAL -> "Normal";
                case HARD -> "Schwer";
                case IMPOSSIBLE -> "Unmöglich";
            };
            case RU -> switch (d) {
                case EASY -> "Лёгкий";
                case NORMAL -> "Нормальный";
                case HARD -> "Сложный";
                case IMPOSSIBLE -> "Невозможный";
            };
            case FA -> switch (d) {
                case EASY -> "آسان";
                case NORMAL -> "عادی";
                case HARD -> "سخت";
                case IMPOSSIBLE -> "غیرممکن";
            };
            case UR -> switch (d) {
                case EASY -> "آسان";
                case NORMAL -> "عام";
                case HARD -> "مشکل";
                case IMPOSSIBLE -> "ناممکن";
            };
            default -> switch (d) {
                case EASY -> "Easy";
                case NORMAL -> "Normal";
                case HARD -> "Hard";
                case IMPOSSIBLE -> "Impossible";
            };
        };
    }

    public static String enemyName(Language lang, String enemyId) {
        if (lang == Language.AR) {
            return switch (enemyId) {
                case "NOSFERATU" -> "نوسفيراتو";
                case "ASSISTANT" -> "المساعد العجوز";
                case "COOK" -> "الطباخ البدين";
                case "SCIENTIST" -> "العالم المجنون";
                case "GIANT" -> "المارد الحجري";
                case "SKELETON" -> "الهيكل العظمي";
                default -> "العنكبوت";
            };
        }
        return switch (enemyId) {
            case "NOSFERATU" -> "Nosferatu";
            case "ASSISTANT" -> "Old Assistant";
            case "COOK" -> "Fat Cook";
            case "SCIENTIST" -> "Mad Scientist";
            case "GIANT" -> "Mine Giant";
            case "SKELETON" -> "Skeleton Guard";
            default -> "Maze Spider";
        };
    }

    private DesktopLocalization() {}
}
