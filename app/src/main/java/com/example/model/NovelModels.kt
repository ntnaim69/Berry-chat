package com.example.model

import androidx.compose.ui.graphics.Color
import com.google.firebase.Timestamp

data class NovelChapter(
    val index: Int = 0,
    val title: String = "",
    val body: String = "",
)

data class NovelItem(
    val id: String = "",
    val title: String = "",
    val author: String = "",
    val authorUid: String = "",
    val genre: String = "Drama",
    val language: String = "Bangla",
    val summary: String = "",
    val coverPreset: String = "STARLIGHT",
    val chapters: List<NovelChapter> = emptyList(),
    val isBuiltIn: Boolean = false,
    val createdAt: Timestamp? = null,
)

enum class NovelReaderTheme(
    val label: String,
    val bg: Color,
    val surface: Color,
    val ink: Color,
    val mutedInk: Color,
) {
    NIGHT(
        label = "Night",
        bg = Color(0xFF070E1E),
        surface = Color(0xFF101C36),
        ink = Color(0xFFEAF0FF),
        mutedInk = Color(0xFF93A7CE),
    ),
    SEPIA(
        label = "Sepia",
        bg = Color(0xFFF6ECD9),
        surface = Color(0xFFECE0C8),
        ink = Color(0xFF3A2D1F),
        mutedInk = Color(0xFF75604A),
    ),
    LIGHT(
        label = "Light",
        bg = Color(0xFFFFFFFF),
        surface = Color(0xFFF2F5FA),
        ink = Color(0xFF141B2D),
        mutedInk = Color(0xFF5D6A85),
    ),
}

val NOVEL_COVER_PRESETS: List<Pair<String, List<Color>>> = listOf(
    "STARLIGHT" to listOf(Color(0xFF1E3A8A), Color(0xFF4C1D95), Color(0xFF0F172A)),
    "SAKURA" to listOf(Color(0xFFBE185D), Color(0xFF7E22CE), Color(0xFF1F1133)),
    "OCEAN" to listOf(Color(0xFF0E7490), Color(0xFF1D4ED8), Color(0xFF0A192F)),
    "SUNSET" to listOf(Color(0xFFEA580C), Color(0xFFB91C1C), Color(0xFF2B0E24)),
    "EMERALD" to listOf(Color(0xFF047857), Color(0xFF0F766E), Color(0xFF061E1E)),
)

fun novelCoverColors(preset: String): List<Color> =
    NOVEL_COVER_PRESETS.firstOrNull { it.first == preset }?.second
        ?: NOVEL_COVER_PRESETS.first().second

val BUILT_IN_NOVELS: List<NovelItem> = listOf(
    NovelItem(
        id = "builtin_nokkhotrer_chithi",
        title = "নক্ষত্রের চিঠি",
        author = "My Chat Originals",
        genre = "Romance",
        language = "Bangla",
        summary = "বর্ষার এক রাতে পুরোনো ছাদে পাওয়া একটি ডায়েরি আর অজানা নক্ষত্রের চিঠি দুজন মানুষের জীবন বদলে দেয়।",
        coverPreset = "STARLIGHT",
        isBuiltIn = true,
        chapters = listOf(
            NovelChapter(
                index = 0,
                title = "অধ্যায় ১: বৃষ্টির রাত ও পুরোনো ছাদ",
                body = "ঢাকার আকাশে সেদিন অঝোর বৃষ্টি নামছিল। পুরোনো তিনতলা বাড়ির ছাদের চিলেকোঠার পাশে দাঁড়িয়ে আরিফ দেখছিল শহরের বাতিগুলো জলের পর্দায় ঝাপসা হয়ে যাচ্ছে।\n\nহঠাৎ সিঁড়ির কোণে রাখা একটা ভেজা নীল খাম চোখে পড়ল। খামের ওপর খুব সুন্দর হাতের লেখায় লেখা ছিল—\"যে রাতে আকাশে তারা দেখা যাবে না, সেদিন এই চিঠি খুলে পড়ো।\"\n\nবুকপকেটে হাত রেখে আরিফ একটু হাসল। আজ সত্যিই আকাশে একটাও তারা নেই। খামটা খুলে ভেতর থেকে বের করল হালকা ল্যাভেন্ডার রঙের একটি ভাঁজ করা কাগজ। সেখানে লেখা ছিল: \"অচেনা বন্ধু, কখনো কি মনে হয়েছে কিছু মানুষ শুধু আমাদের অপেক্ষা করার জন্যই শহরের অন্য প্রান্তে জেগে থাকে?\"\n\nসেই রাত থেকেই আরিফের প্রতিদিনের অপেক্ষা শুরু হলো—পরের চিঠিটা কবে আসবে, আর কে এই নীরব লেখক?",
            ),
            NovelChapter(
                index = 1,
                title = "অধ্যায় ২: চায়ের কাপ ও দ্বিতীয় চিঠি",
                body = "এক সপ্তাহ পরে আবার বৃষ্টি এলো। এবার চিঠিটা পাওয়া গেল পাড়ার ছোট্ট লাইব্রেরির একটা পুরোনো কবিতার বইয়ের ভেতরে। বইটা আরিফেরই প্রিয় ছিল।\n\nকাগজে লেখা ছিল মাত্র কয়েকটি লাইন—\"যদি কখনো সন্ধ্যায় ঝিলপাড়ে হাঁটো, লাল ছাতা আর হাতে গরম কফির কাপ নিয়ে একজন মেয়েকে দেখবে। হয়তো সেও জানে না যে তার লেখা চিঠিগুলো কেউ সত্যিই পড়ছে।\"\n\nআরিফ দ্রুত সাইকেলটা বের করল। বৃষ্টির ফোঁটা চশমায় জমছে, তবু তার চোখ খুঁজছে শুধু সেই লাল ছাতাটা। ঝিলপাড়ের বেঞ্চে পৌঁছে সে থমকে দাঁড়াল—শান্ত জলের দিকে তাকিয়ে একজন মেয়ে সত্যিই বসে আছে, হাতে ধোঁয়া ওঠা কাগজের কাপ।\n\nকাছে গিয়ে আরিফ আস্তে বলল, \"নক্ষত্রের চিঠিগুলো কি তোমার লেখা?\"\n\nমেয়েটা চমকে তাকাল, তারপর তার ঠোঁটে এক চিলতে লাজুক হাসি ফুটে উঠল।",
            ),
            NovelChapter(
                index = 2,
                title = "অধ্যায় ৩: মেঘের ওপারে আলো",
                body = "মেয়েটির নাম ছিল নীলা। সে ছবি আঁকত আর বৃষ্টির রাতে নিজের না-বলা কথাগুলো চিঠিতে লিখে রাখত, কখনো ভাবেনি সেগুলো কারো হাতে পৌঁছাবে।\n\nদুজন একসাথে হাঁটতে হাঁটতে বৃষ্টি থেমে গেল। মেঘের ফাঁক দিয়ে ভেসে উঠল একফালি রূপালি চাঁদ আর অসংখ্য ঝলমলে তারা। নীলা আকাশের দিকে তাকিয়ে বলল, \"আজ কিন্তু তারা উঠেছে!\"\n\nআরিফ নীল খামটা আবার তার হাতে তুলে দিয়ে বলল, \"হয়তো চিঠি লেখার রাত শেষ হয়েছে, কিন্তু আমাদের গল্পটা তো আজ থেকেই শুরু হলো।\"\n\nসেদিন রাতে দুজন মিলে ছাদের কোণে বসে প্রথমবারের মতো তারা গুনল—আর কোনো অচেনা ঠিকানা নয়, তাদের কথাগুলো এখন থেকে সরাসরি একে অপরের কাছেই পৌঁছাত।",
            ),
        ),
    ),
    NovelItem(
        id = "builtin_rater_shesh_train",
        title = "রাতের শেষ ট্রেন",
        author = "My Chat Originals",
        genre = "Mystery",
        language = "Bangla",
        summary = "রাত বারোটা দশের শেষ ট্রেনে এক রহস্যময় যাত্রী ফেলে যায় একটি বন্ধ পকেট ঘড়ি ও একটি ঠিকানাবিহীন চাবি।",
        coverPreset = "OCEAN",
        isBuiltIn = true,
        chapters = listOf(
            NovelChapter(
                index = 0,
                title = "অধ্যায় ১: প্ল্যাটফর্ম নম্বর চার",
                body = "কুয়াশায় ঢাকা কমলাপুর স্টেশন তখন প্রায় ফাঁকা। শেষ ট্রেনের হুইসেল বাজতেই তানভীর জানালার পাশের সিটে বসে নোটবুক খুলল। উল্টোদিকের সিটে কালো কোট পরা এক বৃদ্ধ চুপচাপ বসে আছেন, হাতে পুরোনো পিতলের একটি পকেট ঘড়ি।\n\nট্রেন ছাড়ার দশ মিনিট পর যখন টিকেট চেকার এলেন, তখন বৃদ্ধ আর সেখানে নেই—কিন্তু তার সিটের ওপর পড়ে আছে সেই ঘড়ি আর একটা ছোট্ট চাবি।\n\nতানভীর ঘড়িটা তুলে দেখল, সেটি ঠিক বারোটা দশেই থেমে আছে। ঘড়ির ঢাকনা খুলতেই ভেতরে ছোট অক্ষরে খোদাই করা ছিল একটি লাইন: \"নদীপাড়ের লাইটহাউসের নিচে সত্য লুকানো আছে।\"",
            ),
            NovelChapter(
                index = 1,
                title = "অধ্যায় ২: লাইটহাউসের দরজা",
                body = "পরদিন ভোরের আলো ফুটতেই তানভীর পৌঁছাল পুরোনো নদীপাড়ের সেই পরিত্যক্ত লাইটহাউসে। লতা-পাতায় ঢাকা লোহার দরজায় একটা মরিচা ধরা তালা। কাঁপতে কাঁপতে চাবিটা ঢোকাতেই এক ক্লিকে তালা খুলে গেল।\n\nভেতরের গোল সিঁড়ি বেয়ে ওপরে উঠতেই চোখে পড়ল পুরোনো কাঠের টেবিলের ওপর সাজানো একগাদা মানচিত্র ও একটি হলুদ হয়ে যাওয়া ফটোগ্রাফ। ছবিতে সেই কালো কোট পরা বৃদ্ধের পাশে দাঁড়িয়ে আছে তানভীরের হারিয়ে যাওয়া দাদু!\n\nমানচিত্রের নিচে একটা চিঠি রাখা ছিল—যেখানে লেখা, কেন বিশ বছর আগে দাদু শহর ছেড়ে চলে গিয়েছিলেন এবং কীভাবে তিনি একটি চুরি হওয়া ঐতিহ্যবাহী পুঁথি রক্ষা করেছিলেন।",
            ),
            NovelChapter(
                index = 2,
                title = "অধ্যায় ৩: ভোরের প্রথম আলো",
                body = "পুঁথিটা ছিল কাঠের সিন্দুকের ভেতর অক্ষত অবস্থায়। তানভীর ধীরে ধীরে সিন্দুকটা নিয়ে শহরের জাদুঘরে জমা দিল। পরের দিন সকালের খবরের কাগজে সেই হারানো ঐতিহ্য ফিরে পাওয়ার খবর ছাপা হলো।\n\nসন্ধ্যায় আবার স্টেশনে গিয়ে তানভীর দেখল—দূরে প্ল্যাটফর্মের ল্যাম্পপোস্টের নিচে কালো কোট পরা সেই বৃদ্ধ দাঁড়িয়ে আছেন। তিনি শুধু মাথা নেড়ে একটু হাসলেন, তারপর কুয়াশার ভেতর মিলিয়ে গেলেন।\n\nতানভীর তার পকেট ঘড়িটা হাতে নিয়ে দেখল, আশ্চর্যভাবে ঘড়ির কাঁটাটা আবার টিক-টিক করে চলতে শুরু করেছে।",
            ),
        ),
    ),
    NovelItem(
        id = "builtin_lanterns_kyoto",
        title = "Lanterns Over Kyoto",
        author = "My Chat Originals",
        genre = "Anime",
        language = "English",
        summary = "During the autumn lantern festival, two high-school musicians discover a melody that links their present to a forgotten shrine.",
        coverPreset = "SAKURA",
        isBuiltIn = true,
        chapters = listOf(
            NovelChapter(
                index = 0,
                title = "Chapter 1: Paper Glow",
                body = "Crimson maple leaves drifted lazily down the stone steps of the hillside shrine as hundreds of paper lanterns flickered to life. Kenji adjusted his guitar case, listening to the distant chime of festival bells.\n\nNear the torii gate, a girl with a silver hairpin was playing a gentle violin phrase—only six notes, repeated softly, as if she were calling someone home. Kenji realized with a jolt that he knew the very next bar of that tune.\n\nWithout thinking, he hummed the harmony. She froze, lowered her bow, and stared straight at him beneath the warm orange glow.",
            ),
            NovelChapter(
                index = 1,
                title = "Chapter 2: The Half-Written Song",
                body = "Her name was Aoi, and the melody belonged to an unfinished cassette tape she had found in her grandmother's attic. The label read simply: \"For the night the river burns with gold.\"\n\nSitting along the wooden veranda overlooking the Kamo River, they matched her violin notes with Kenji's guitar chords. Paper boats bearing tiny candles floated past them like falling stars.\n\nBy midnight, the missing bridge appeared almost effortlessly—as if the song had just been waiting for two hearts to finish it together.",
            ),
            NovelChapter(
                index = 2,
                title = "Chapter 3: Encore Under the Stars",
                body = "On the final night of the festival, they stood at the quiet edge of the shrine courtyard and played the completed piece from start to finish. Nearby travelers slowed their steps, holding their breath as music drifted between the cedars.\n\nWhen the final harmonic faded into the cool night air, applause rippled softly through the crowd. Aoi smiled and slipped the cassette ribbon into her sketchbook.\n\n\"Same time next autumn?\" she asked.\n\n\"Every autumn,\" Kenji promised, watching a single lantern rise slowly toward the moon.",
            ),
        ),
    ),
    NovelItem(
        id = "builtin_crimson_tide",
        title = "Echoes of the Crimson Tide",
        author = "My Chat Originals",
        genre = "Fantasy",
        language = "English",
        summary = "A young cartographer sails beyond the mapped reefs to awaken a sleeping island before the winter storm erases it forever.",
        coverPreset = "SUNSET",
        isBuiltIn = true,
        chapters = listOf(
            NovelChapter(
                index = 0,
                title = "Chapter 1: The Glass Compass",
                body = "Every compass in Harborfall pointed north—except the cracked glass dial hung around Mira's neck. Whenever the tide turned crimson at dusk, its silver needle spun west toward the Uncharted Sea.\n\nOld sailors warned her that beyond the Black Reef there was only fog and silence. Yet when Mira unrolled the torn parchment beneath her desk lamp, faint golden ink glowed along a forgotten coastline.\n\nBefore dawn, she untied her skiff, raised the patched sail, and steered directly into the glowing mist.",
            ),
            NovelChapter(
                index = 1,
                title = "Chapter 2: The Singing Reef",
                body = "Three nights out, the wind died completely, leaving the ocean like polished obsidian beneath twin crescent moons. Then came the hum—a low, crystalline resonance vibrating right through the hull.\n\nLantern-fish darted below the surface, illuminating an archway of white coral rising straight out of the waves. Inside the lagoon stood an island terraced with silver waterfalls and silent glass towers.\n\nAt the island's center pulsed a great amber crystal, dimmed by frost and salt, waiting for a traveler brave enough to restore its beat.",
            ),
            NovelChapter(
                index = 2,
                title = "Chapter 3: Dawn on the New Chart",
                body = "Mira pressed her glass compass against the amber stone. Light surged up every tower in a wave of violet and gold, pushing back the howling storm clouds along the horizon.\n\nAs warm sunrise broke over the tranquil lagoon, Mira dipped her quill into fresh ink and drew the island carefully onto her parchment—no longer a rumor, no longer lost.\n\nWith full sails and a steady tailwind, she turned back toward Harborfall carrying the first true map of the Crimson Sea.",
            ),
        ),
    ),
)
