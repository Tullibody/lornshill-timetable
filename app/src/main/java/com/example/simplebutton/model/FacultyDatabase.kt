package com.example.simplebutton.model

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.abs

data class Faculty(
    val id: String,
    val name: String,
    val emoji: String,
    val subjects: List<String>,
    val teachers: List<String>,
    val defaultRooms: List<String>
)

object FacultyDatabase {

    private const val PREFS_NAME = "lornshill_faculty_prefs"
    private const val KEY_CUSTOM_JSON = "custom_faculties_json"
    private const val KEY_IS_CUSTOM = "is_custom_faculty_loaded"
    private const val KEY_SYNC_SOURCE = "faculty_sync_source"
    private const val KEY_LAST_SYNC_TIME = "faculty_last_sync_time"
    private const val KEY_CONFIGURED_URL = "configured_sheet_url"
    private const val KEY_AUTO_SYNC = "auto_sync_on_launch"

    // Canonical Lornshill Academy Teacher Lists (synchronized with lornshill.com yourTimetableData.ts)
    val ARTS_TEACHERS = listOf("Mrs Hilson", "Mrs Watson", "Miss Bennett", "Mrs Milne", "M Taylor", "Miss Henry")
    val DT_TEACHERS = listOf("Mr Imlay", "Mr Mercer", "Mr Steel", "Mr Watson", "Mrs Kilanowska")
    val DIGITAL_TEACHERS = listOf("Mrs Ferguson", "Ms McCulloch", "Miss Francis", "Miss MacDonald", "Miss Smith", "Mr Steel")
    val LANGUAGES_TEACHERS = listOf("Mr Ryder", "Mrs Roy", "Miss Risk", "Miss Tait", "Mrs McGrouther", "Miss Keir", "Mrs Macartney", "Mr Lam", "Mrs Cruickshanks")
    val MATHS_TEACHERS = listOf("Mr Blackhall", "Mr Edgar", "Mrs Young", "Miss Wright", "C Sinclair", "Mrs Savage", "Mrs Warnock", "Mrs Rosbotham", "Mr Mearns")
    val PE_TEACHERS = listOf("Mr Green", "Mr Harvey", "Mr Hillis", "Mr Manuel", "Miss Clear", "Miss Arbuckle", "Miss Gray")
    val SCIENCE_TEACHERS = listOf("Mr Munro-Faure", "Mr Thomas", "Mrs Imrie-Paterson", "Mrs Whitecross", "Mr McInnes", "Miss Labus", "Miss Richards")
    val SOCIAL_TEACHERS = listOf("Mrs Lawrence", "Mrs O'Donnell", "Mr Ross", "Mr Simpson", "Mr Scruton", "Miss McLean", "Mrs Sandison", "Mrs Nicol", "Mrs Gillon", "Mrs Anestikova")
    val OTHER_TEACHERS = listOf("Miss Dodds", "Mrs Dixon", "Mr Rennie", "Mrs Meiklejohn", "Guidance")

    private fun buildJuniorFaculties(stagePrefix: String, artsSubjects: List<String>): List<Faculty> = listOf(
        Faculty(
            id = "${stagePrefix}_expressive_arts",
            name = "Expressive Arts",
            emoji = "🎨",
            subjects = artsSubjects,
            teachers = ARTS_TEACHERS,
            defaultRooms = listOf("Art Studio 1", "Music Room 1", "Drama Studio")
        ),
        Faculty(
            id = "${stagePrefix}_design_technology",
            name = "Design & Technology",
            emoji = "🛠️",
            subjects = listOf("Design & Technology"),
            teachers = DT_TEACHERS,
            defaultRooms = listOf("Tech Workshop 1", "Tech Workshop 2", "IT Suite 1")
        ),
        Faculty(
            id = "${stagePrefix}_enterprise_digital",
            name = "Enterprise / Digital Technologies",
            emoji = "💻",
            subjects = listOf("Digital Technologies", "Home Economics"),
            teachers = DIGITAL_TEACHERS,
            defaultRooms = listOf("IT Suite 1", "HE Kitchen 1", "Tech Workshop 1")
        ),
        Faculty(
            id = "${stagePrefix}_languages",
            name = "Languages",
            emoji = "🗣️",
            subjects = listOf("English", "French"),
            teachers = LANGUAGES_TEACHERS,
            defaultRooms = listOf("Room 3", "Room 4", "Room 5", "Room 15", "Room 16")
        ),
        Faculty(
            id = "${stagePrefix}_maths",
            name = "Mathematics & Numeracy",
            emoji = "📐",
            subjects = listOf("Mathematics"),
            teachers = MATHS_TEACHERS,
            defaultRooms = listOf("Room 10", "Room 11", "Room 12", "Room 13")
        ),
        Faculty(
            id = "${stagePrefix}_pe",
            name = "P.E",
            emoji = "👟",
            subjects = listOf("P.E"),
            teachers = PE_TEACHERS,
            defaultRooms = listOf("Games Hall", "Small Gym", "Astro Turf")
        ),
        Faculty(
            id = "${stagePrefix}_science",
            name = "Sciences",
            emoji = "🔬",
            subjects = listOf("Science"),
            teachers = SCIENCE_TEACHERS,
            defaultRooms = listOf("Lab 1", "Lab 2", "Lab 3", "Lab 4")
        ),
        Faculty(
            id = "${stagePrefix}_social_subjects",
            name = "Social Subjects",
            emoji = "🌍",
            subjects = listOf("Social Subjects"),
            teachers = SOCIAL_TEACHERS,
            defaultRooms = listOf("Room 8", "Room 14", "Room 18", "Room 19")
        ),
        Faculty(
            id = "${stagePrefix}_other",
            name = "Other",
            emoji = "🤝",
            subjects = listOf("PSE"),
            teachers = OTHER_TEACHERS,
            defaultRooms = listOf("Guidance Base", "Study Hub")
        ),
        Faculty(
            id = "${stagePrefix}_misc",
            name = "Misc",
            emoji = "☕",
            subjects = listOf("Cafe"),
            teachers = emptyList(),
            defaultRooms = listOf("Cafe", "Community Hub", "Dining Hall")
        )
    )

    // S1 Stage Faculty & Subject Catalog
    val s1Faculties: List<Faculty> = buildJuniorFaculties("s1", listOf("Art", "Creative", "Music"))

    // S2 Stage Faculty & Subject Catalog
    val s2Faculties: List<Faculty> = buildJuniorFaculties("s2", listOf("Art", "Music"))

    // S3+ Stage Faculty & Subject Catalog
    val s3PlusFaculties: List<Faculty> = listOf(
        Faculty(
            id = "s3_design_technology",
            name = "Design & Technology",
            emoji = "🛠️",
            subjects = listOf(
                "Design & Manufacture",
                "Engineering Science",
                "Graphic Communication",
                "Jewellery Making",
                "Practical Woodworking"
            ),
            teachers = DT_TEACHERS,
            defaultRooms = listOf("Tech Workshop 1", "Tech Workshop 2", "IT Suite 1", "Graphic Studio")
        ),
        Faculty(
            id = "s3_enterprise_digital",
            name = "Enterprise / Digital Technologies",
            emoji = "💼",
            subjects = listOf(
                "Administration & IT",
                "Business Management",
                "Computing Science",
                "Cyber Security",
                "Practical Cookery"
            ),
            teachers = DIGITAL_TEACHERS,
            defaultRooms = listOf("IT Suite 1", "IT Suite 2", "HE Kitchen 1", "Tech Workshop 1")
        ),
        Faculty(
            id = "s3_pe",
            name = "P.E",
            emoji = "👟",
            subjects = listOf(
                "Core P.E",
                "Dance Leadership",
                "PE Aesthetics",
                "PE Games",
                "Sport & Fitness",
                "Team Sports"
            ),
            teachers = PE_TEACHERS,
            defaultRooms = listOf("Games Hall", "Small Gym", "Astro Turf")
        ),
        Faculty(
            id = "s3_languages",
            name = "Languages",
            emoji = "🗣️",
            subjects = listOf(
                "English",
                "French",
                "Languages for Life, Learning & Work",
                "Spanish"
            ),
            teachers = LANGUAGES_TEACHERS,
            defaultRooms = listOf("Room 3", "Room 4", "Room 5", "Room 15", "Room 16", "Room 17")
        ),
        Faculty(
            id = "s3_maths",
            name = "Mathematics & Numeracy",
            emoji = "📐",
            subjects = listOf("Mathematics"),
            teachers = MATHS_TEACHERS,
            defaultRooms = listOf("Room 10", "Room 11", "Room 12", "Room 13")
        ),
        Faculty(
            id = "s3_sciences",
            name = "Sciences",
            emoji = "🔬",
            subjects = listOf(
                "Biology",
                "Chemistry",
                "Health Sector",
                "Lab Skills",
                "Physics"
            ),
            teachers = SCIENCE_TEACHERS,
            defaultRooms = listOf("Lab 1", "Lab 2", "Lab 3", "Lab 4")
        ),
        Faculty(
            id = "s3_social_subjects",
            name = "Social Subjects",
            emoji = "🌍",
            subjects = listOf(
                "Criminology",
                "Geography",
                "History",
                "Modern Studies",
                "RME",
                "Travel & Tourism"
            ),
            teachers = SOCIAL_TEACHERS,
            defaultRooms = listOf("Room 8", "Room 14", "Room 18", "Room 19")
        ),
        Faculty(
            id = "s3_expressive_arts",
            name = "Expressive Arts",
            emoji = "🎨",
            subjects = listOf(
                "Art & Design",
                "Creative Industries",
                "Media",
                "Music",
                "Music Technology",
                "Photography"
            ),
            teachers = ARTS_TEACHERS,
            defaultRooms = listOf("Art Studio 1", "Art Studio 3", "Music Room 1", "Drama Studio")
        ),
        Faculty(
            id = "s3_other",
            name = "Other",
            emoji = "🤝",
            subjects = listOf(
                "Personal Development Award",
                "PSE"
            ),
            teachers = OTHER_TEACHERS,
            defaultRooms = listOf("Guidance Base", "Study Hub")
        ),
        Faculty(
            id = "s3_misc",
            name = "Misc",
            emoji = "☕",
            subjects = listOf("Cafe"),
            teachers = emptyList(),
            defaultRooms = listOf("Cafe", "Community Hub", "Dining Hall")
        )
    )

    val ALL_TEACHERS: List<String> = (
        ARTS_TEACHERS +
            DT_TEACHERS +
            DIGITAL_TEACHERS +
            LANGUAGES_TEACHERS +
            MATHS_TEACHERS +
            PE_TEACHERS +
            SCIENCE_TEACHERS +
            SOCIAL_TEACHERS +
            OTHER_TEACHERS +
            s3PlusFaculties.flatMap { it.teachers }
        ).filter { it.isNotBlank() && it != "Pastoral Care" && it != "T Roy" }
        .distinct()
        .sorted()

    private val SUBJECT_ALIASES: Map<String, String> = mapOf(
        "personal and social education" to "PSE",
        "personal & social education" to "PSE",
        "personal education" to "PSE",
        "social education" to "PSE",
        "p.s.e" to "PSE",
        "p.s.e." to "PSE",
        "pse" to "PSE",
        "pastoral care" to "PSE",
        "pastoral" to "PSE",
        "english & literacy" to "English",
        "english" to "English",
        "social subs" to "Social Subjects",
        "social sub" to "Social Subjects",
        "design & tech" to "Design & Technology",
        "design and tech" to "Design & Technology",
        "design and technology" to "Design & Technology",
        "digital tech" to "Digital Technologies",
        "digital technology" to "Digital Technologies",
        "home ech" to "Home Economics",
        "home ech." to "Home Economics",
        "home ec" to "Home Economics",
        "home economics" to "Home Economics",
        "maths" to "Mathematics",
        "math" to "Mathematics",
        "pe" to "P.E",
        "p.e" to "P.E",
        "p.e." to "P.E",
        "physical education" to "P.E",
        "physical ed" to "P.E",
        "phys ed" to "P.E",
        "phys. ed." to "P.E",
        "physed" to "P.E",
        "laboratory science" to "Lab Skills",
        "labrotory science" to "Lab Skills",
        "laboratory" to "Lab Skills",
        "labrotory" to "Lab Skills",
        "lab science" to "Lab Skills",
        "laboratory skills" to "Lab Skills",
        "labrotory skills" to "Lab Skills",
        "lab skills" to "Lab Skills",
        "religious, moral and philosophical studies" to "RME",
        "religious moral and philosophical studies" to "RME",
        "religious and moral education" to "RME",
        "religious education" to "RME",
        "religious" to "RME",
        "religion" to "RME",
        "philosophy" to "RME",
        "philosophical" to "RME",
        "moral" to "RME",
        "rmps" to "RME",
        "r.m.p.s" to "RME",
        "r.m.p.s." to "RME",
        "rme" to "RME",
        "r.m.e" to "RME",
        "r.m.e." to "RME",
        "re" to "RME",
        "r.e" to "RME",
        "r.e." to "RME"
    )

    val COMMON_ALIASES: Map<String, List<String>> = mapOf(
        "pe" to listOf("p.e", "core p.e", "pe aesthetics", "pe games"),
        "p.e" to listOf("p.e", "core p.e", "pe aesthetics", "pe games"),
        "p.e." to listOf("p.e", "core p.e", "pe aesthetics", "pe games"),
        "physical" to listOf("p.e", "core p.e"),
        "physical education" to listOf("p.e", "core p.e"),
        "phys ed" to listOf("p.e", "core p.e"),
        "phys. ed." to listOf("p.e", "core p.e"),
        "physed" to listOf("p.e", "core p.e"),
        "phys" to listOf("physics", "p.e", "core p.e", "science"),
        "physics" to listOf("physics", "science"),
        "dt" to listOf("design & technology", "design & manufacture", "digital technologies"),
        "d&t" to listOf("design & technology", "design & manufacture"),
        "d & t" to listOf("design & technology", "design & manufacture"),
        "rmps" to listOf("rme"),
        "r.m.p.s" to listOf("rme"),
        "r.m.p.s." to listOf("rme"),
        "rme" to listOf("rme"),
        "r.m.e" to listOf("rme"),
        "r.m.e." to listOf("rme"),
        "re" to listOf("rme"),
        "r.e" to listOf("rme"),
        "r.e." to listOf("rme"),
        "religious" to listOf("rme"),
        "religion" to listOf("rme"),
        "philosophy" to listOf("rme"),
        "philosophical" to listOf("rme"),
        "moral" to listOf("rme"),
        "religious education" to listOf("rme"),
        "religious and moral education" to listOf("rme"),
        "religious, moral and philosophical studies" to listOf("rme"),
        "religious moral and philosophical studies" to listOf("rme"),
        "lab" to listOf("lab skills", "science"),
        "lab skills" to listOf("lab skills"),
        "laboratory" to listOf("lab skills", "science"),
        "labrotory" to listOf("lab skills", "science"),
        "lab science" to listOf("lab skills", "science"),
        "laboratory science" to listOf("lab skills", "science"),
        "labrotory science" to listOf("lab skills", "science"),
        "laboratory skills" to listOf("lab skills"),
        "labrotory skills" to listOf("lab skills"),
        "maths" to listOf("mathematics"),
        "math" to listOf("mathematics"),
        "he" to listOf("home economics", "practical cookery"),
        "h.e" to listOf("home economics", "practical cookery"),
        "h.e." to listOf("home economics", "practical cookery"),
        "cs" to listOf("computing science", "digital technologies"),
        "comp" to listOf("computing science", "digital technologies"),
        "computing" to listOf("computing science", "digital technologies"),
        "it" to listOf("administration & it", "digital technologies"),
        "admin" to listOf("administration & it"),
        "business" to listOf("business management", "digital technologies"),
        "cook" to listOf("practical cookery", "home economics"),
        "cookery" to listOf("practical cookery", "home economics"),
        "wood" to listOf("practical woodworking", "design & technology"),
        "woodwork" to listOf("practical woodworking"),
        "woodworking" to listOf("practical woodworking"),
        "graphics" to listOf("graphic communication"),
        "graphic" to listOf("graphic communication"),
        "pse" to listOf("pse"),
        "p.s.e" to listOf("pse"),
        "p.s.e." to listOf("pse"),
        "bio" to listOf("biology", "science"),
        "chem" to listOf("chemistry", "science"),
        "geog" to listOf("geography", "social subjects"),
        "hist" to listOf("history", "social subjects"),
        "mod" to listOf("modern studies", "social subjects"),
        "french" to listOf("french"),
        "fre" to listOf("french"),
        "spanish" to listOf("spanish"),
        "span" to listOf("spanish"),
        "english" to listOf("english"),
        "eng" to listOf("english"),
        "art" to listOf("art", "art & design"),
        "music" to listOf("music", "music technology")
    )

    private val TEACHER_ALIASES: Map<String, String> = mapOf(
        "l whitecross" to "Mrs Whitecross",
        "l. whitecross" to "Mrs Whitecross",
        "mrs. whitecross" to "Mrs Whitecross",
        "t roy" to "Mrs Roy",
        "t. roy" to "Mrs Roy",
        "mrs. roy" to "Mrs Roy",
        "pastoral care" to "Guidance",
        "pastoral" to "Guidance",
        "d ryder" to "Mr Ryder",
        "d. ryder" to "Mr Ryder",
        "mr. ryder" to "Mr Ryder",
        "p kilanowksa" to "Mrs Kilanowska",
        "p. kilanowksa" to "Mrs Kilanowska",
        "p kilanowska" to "Mrs Kilanowska",
        "p. kilanowska" to "Mrs Kilanowska",
        "mrs. kilanowska" to "Mrs Kilanowska",
        "a mercer" to "Mr Mercer",
        "a. mercer" to "Mr Mercer",
        "mr. mercer" to "Mr Mercer",
        "s steel" to "Mr Steel",
        "s. steel" to "Mr Steel",
        "mr. steel" to "Mr Steel",
        "mr. watson" to "Mr Watson",
        "c watson" to "Mrs Watson",
        "c. watson" to "Mrs Watson",
        "mrs. watson" to "Mrs Watson",
        "l imlay" to "Mr Imlay",
        "l. imlay" to "Mr Imlay",
        "mr. imlay" to "Mr Imlay",
        "c hilson" to "Mrs Hilson",
        "c. hilson" to "Mrs Hilson",
        "mrs. hilson" to "Mrs Hilson",
        "a risk" to "Miss Risk",
        "a. risk" to "Miss Risk",
        "miss. risk" to "Miss Risk",
        "n tait" to "Miss Tait",
        "n. tait" to "Miss Tait",
        "miss. tait" to "Miss Tait",
        "g blackhall" to "Mr Blackhall",
        "g. blackhall" to "Mr Blackhall",
        "mr. blackhall" to "Mr Blackhall",
        "g edgar" to "Mr Edgar",
        "g. edgar" to "Mr Edgar",
        "mr. edgar" to "Mr Edgar",
        "g young" to "Mrs Young",
        "g. young" to "Mrs Young",
        "mrs. young" to "Mrs Young",
        "p manuel" to "Mr Manuel",
        "p. manuel" to "Mr Manuel",
        "mr. manuel" to "Mr Manuel",
        "s harvey" to "Mr Harvey",
        "s. harvey" to "Mr Harvey",
        "mr. harvey" to "Mr Harvey",
        "s hillis" to "Mr Hillis",
        "s. hillis" to "Mr Hillis",
        "mr. hillis" to "Mr Hillis",
        "m green" to "Mr Green",
        "m. green" to "Mr Green",
        "mr. green" to "Mr Green",
        "s imrie-paterson" to "Mrs Imrie-Paterson",
        "s. imrie-paterson" to "Mrs Imrie-Paterson",
        "s imrie paterson" to "Mrs Imrie-Paterson",
        "mrs. imrie-paterson" to "Mrs Imrie-Paterson",
        "mrs imrie paterson" to "Mrs Imrie-Paterson",
        "z thomas" to "Mr Thomas",
        "z. thomas" to "Mr Thomas",
        "mr. thomas" to "Mr Thomas",
        "g munro-faure" to "Mr Munro-Faure",
        "g. munro-faure" to "Mr Munro-Faure",
        "g munro faure" to "Mr Munro-Faure",
        "mr. munro-faure" to "Mr Munro-Faure",
        "g lawrence" to "Mrs Lawrence",
        "g. lawrence" to "Mrs Lawrence",
        "mrs. lawrence" to "Mrs Lawrence",
        "g o'donnell" to "Mrs O'Donnell",
        "g. o'donnell" to "Mrs O'Donnell",
        "g odonnell" to "Mrs O'Donnell",
        "mrs. o'donnell" to "Mrs O'Donnell",
        "mrs odonnell" to "Mrs O'Donnell",
        "c simpson" to "Mr Simpson",
        "c. simpson" to "Mr Simpson",
        "mr. simpson" to "Mr Simpson",
        "d ross" to "Mr Ross",
        "d. ross" to "Mr Ross",
        "mr. ross" to "Mr Ross",
        "mrs. ferguson" to "Mrs Ferguson",
        "ms. mcculloch" to "Ms McCulloch",
        "miss. francis" to "Miss Francis",
        "miss. macdonald" to "Miss MacDonald",
        "miss macdonald" to "Miss MacDonald",
        "miss. smith" to "Miss Smith",
        "miss. clear" to "Miss Clear",
        "miss. dodds" to "Miss Dodds",
        "mrs. dixon" to "Mrs Dixon",
        "mr. rennie" to "Mr Rennie",
        "k meiklejohn" to "Mrs Meiklejohn",
        "k. meiklejohn" to "Mrs Meiklejohn",
        "mrs. meiklejohn" to "Mrs Meiklejohn",
        "c bennett" to "Miss Bennett",
        "c. bennett" to "Miss Bennett",
        "miss. bennett" to "Miss Bennett",
        "miss bennet" to "Miss Bennett",
        "miss. bennet" to "Miss Bennett",
        "m lam" to "Mr Lam",
        "m. lam" to "Mr Lam",
        "mr. lam" to "Mr Lam",
        "g nisbet" to "Mrs Savage",
        "g. nisbet" to "Mrs Savage",
        "mrs. savage" to "Mrs Savage",
        "j warnock" to "Mrs Warnock",
        "j. warnock" to "Mrs Warnock",
        "mrs. warnock" to "Mrs Warnock",
        "l rosbotham" to "Mrs Rosbotham",
        "l. rosbotham" to "Mrs Rosbotham",
        "mrs. rosbotham" to "Mrs Rosbotham",
        "r mearns" to "Mr Mearns",
        "r. mearns" to "Mr Mearns",
        "mr. mearns" to "Mr Mearns",
        "p gillon" to "Mrs Gillon",
        "p. gillon" to "Mrs Gillon",
        "mrs. gillon" to "Mrs Gillon",
        "c milne" to "Mrs Milne",
        "c. milne" to "Mrs Milne",
        "mrs. milne" to "Mrs Milne",
        "miss milne" to "Mrs Milne",
        "r henry" to "Miss Henry",
        "r. henry" to "Miss Henry",
        "miss. henry" to "Miss Henry",
        "d mcgrouther" to "Mrs McGrouther",
        "d. mcgrouther" to "Mrs McGrouther",
        "mrs. mcgrouther" to "Mrs McGrouther",
        "e keir" to "Miss Keir",
        "e. keir" to "Miss Keir",
        "miss. keir" to "Miss Keir",
        "h macartney" to "Mrs Macartney",
        "h. macartney" to "Mrs Macartney",
        "mrs. macartney" to "Mrs Macartney",
        "n cruickshanks" to "Mrs Cruickshanks",
        "n. cruickshanks" to "Mrs Cruickshanks",
        "mrs. cruickshanks" to "Mrs Cruickshanks",
        "a wright" to "Miss Wright",
        "a. wright" to "Miss Wright",
        "miss. wright" to "Miss Wright",
        "c arbuckle" to "Miss Arbuckle",
        "c. arbuckle" to "Miss Arbuckle",
        "miss. arbuckle" to "Miss Arbuckle",
        "miss. gray" to "Miss Gray",
        "c mcinnes" to "Mr McInnes",
        "c. mcinnes" to "Mr McInnes",
        "mr. mcinnes" to "Mr McInnes",
        "l labus" to "Miss Labus",
        "l. labus" to "Miss Labus",
        "miss. labus" to "Miss Labus",
        "r richards" to "Miss Richards",
        "r. richards" to "Miss Richards",
        "miss. richards" to "Miss Richards",
        "d scruton" to "Mr Scruton",
        "d. scruton" to "Mr Scruton",
        "mr. scruton" to "Mr Scruton",
        "f mclean" to "Miss McLean",
        "f. mclean" to "Miss McLean",
        "miss. mclean" to "Miss McLean",
        "j sandison" to "Mrs Sandison",
        "j. sandison" to "Mrs Sandison",
        "mrs. sandison" to "Mrs Sandison",
        "l nicol" to "Mrs Nicol",
        "l. nicol" to "Mrs Nicol",
        "mrs. nicol" to "Mrs Nicol",
        "s anestikova" to "Mrs Anestikova",
        "s. anestikova" to "Mrs Anestikova",
        "mrs. anestikova" to "Mrs Anestikova"
    )

    fun normalizeSubjectName(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val key = trimmed.lowercase()
        return SUBJECT_ALIASES[key] ?: trimmed
    }

    fun normalizeTeacherName(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val lower = trimmed.lowercase()
        TEACHER_ALIASES[lower]?.let { return it }
        ALL_TEACHERS.firstOrNull { it.lowercase() == lower }?.let { return it }
        return trimmed
    }

    /**
     * Ranks how well a subject matches a search query (1000 = exact, 950.. = alias,
     * 900.. = acronym, 700.. = prefix, 500.. = word prefix, 300 = substring, 100 = faculty, 0 = no match).
     */
    fun scoreSubject(subject: String, facultyName: String, rawQuery: String): Int {
        val q = rawQuery.trim().lowercase()
        if (q.isEmpty()) return 0
        val cleanRegex = Regex("[^a-z0-9]")
        val splitRegex = Regex("[\\s&,/+-]+")
        val qClean = q.replace(cleanRegex, "")

        val s = subject.lowercase()
        val sClean = s.replace(cleanRegex, "")
        val f = facultyName.lowercase()

        // 1. Exact match
        if (s == q || (qClean.isNotEmpty() && sClean == qClean)) return 1000

        // 2. Known alias match
        val aliasList = COMMON_ALIASES[q] ?: qClean.takeIf { it.isNotEmpty() }?.let { COMMON_ALIASES[it] }
        if (aliasList != null) {
            val aliasIdx = aliasList.indexOfFirst { a -> s == a || sClean == a.replace(cleanRegex, "") }
            if (aliasIdx != -1) {
                return 950 - aliasIdx * 10 - abs(s.length - q.length)
            }
        }

        // 3. Acronym match (e.g. "GC" -> Graphic Communication, "RME" -> RME)
        val acronym = s
            .split(splitRegex)
            .filter { it.isNotEmpty() }
            .joinToString("") { it.substring(0, 1) }
        if (qClean.isNotEmpty() && acronym.startsWith(qClean)) {
            return 900 - (acronym.length - qClean.length)
        }

        // 4. Starts-with subject name
        if (s.startsWith(q) || (qClean.isNotEmpty() && sClean.startsWith(qClean))) {
            return 700 - (s.length - q.length)
        }

        // 5. Word starts-with query
        val words = s.split(splitRegex)
        if (words.any { w -> w.startsWith(q) || (qClean.isNotEmpty() && w.replace(cleanRegex, "").startsWith(qClean)) }) {
            return 500 - (s.length - q.length)
        }

        // 6. Substring in subject
        if (s.contains(q) || (qClean.isNotEmpty() && sClean.contains(qClean))) {
            return 300
        }

        // 7. Faculty name match
        if (f.contains(q)) {
            return 100
        }

        return 0
    }

    // Observable active faculties list
    val faculties = mutableStateListOf<Faculty>().apply {
        addAll(s1Faculties)
    }

    // Metadata observables for UI status
    val isCustomLoaded = mutableStateOf(false)
    val syncSource = mutableStateOf("Lornshill Google Sheet")
    val lastSyncTime = mutableStateOf<String?>("Live Official Sheet")
    val configuredSheetUrl = mutableStateOf(GoogleSheetsFacultyReader.DEFAULT_GOOGLE_SHEET_URL)
    val autoSyncOnLaunch = mutableStateOf(true)

    val totalTeachersCount: Int
        get() = faculties.sumOf { it.teachers.size }

    /**
     * Initializes the FacultyDatabase from SharedPreferences on app launch.
     */
    fun init(context: Context?) {
        if (context == null) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        configuredSheetUrl.value = prefs.getString(KEY_CONFIGURED_URL, GoogleSheetsFacultyReader.DEFAULT_GOOGLE_SHEET_URL)
            ?: GoogleSheetsFacultyReader.DEFAULT_GOOGLE_SHEET_URL
        autoSyncOnLaunch.value = prefs.getBoolean(KEY_AUTO_SYNC, true)

        val customJson = prefs.getString(KEY_CUSTOM_JSON, null)
        val isCustom = prefs.getBoolean(KEY_IS_CUSTOM, false)

        if (isCustom && !customJson.isNullOrBlank()) {
            try {
                val parsedList = deserializeFaculties(customJson)
                if (parsedList.isNotEmpty()) {
                    faculties.clear()
                    faculties.addAll(parsedList)
                    isCustomLoaded.value = true
                    syncSource.value = prefs.getString(KEY_SYNC_SOURCE, "Lornshill Google Sheet") ?: "Lornshill Google Sheet"
                    lastSyncTime.value = prefs.getString(KEY_LAST_SYNC_TIME, null)
                    return
                }
            } catch (_: Exception) {
                // Fallback to defaults if corrupted
            }
        }

        // Default state using the Lornshill Academy records
        faculties.clear()
        faculties.addAll(defaultFaculties)
        isCustomLoaded.value = false
        syncSource.value = "Lornshill Google Sheet"
        lastSyncTime.value = "Built-in Records"
    }

    /**
     * Updates and saves the configured Google Sheet URL.
     */
    fun updateConfiguredSheetUrl(context: Context?, url: String) {
        val trimmed = url.trim()
        configuredSheetUrl.value = trimmed
        if (context != null) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit().putString(KEY_CONFIGURED_URL, trimmed).apply()
        }
    }

    /**
     * Updates and saves the auto-sync preference.
     */
    fun setAutoSyncEnabled(context: Context?, enabled: Boolean) {
        autoSyncOnLaunch.value = enabled
        if (context != null) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit().putBoolean(KEY_AUTO_SYNC, enabled).apply()
        }
    }

    /**
     * Fetches and syncs from the currently configured Google Sheet URL.
     */
    suspend fun syncFromConfiguredSheet(context: Context?): SheetSyncResult {
        val result = GoogleSheetsFacultyReader.fetchAndParse(configuredSheetUrl.value)
        if (result is SheetSyncResult.Success) {
            applyCustomFaculties(context, result.faculties, "Lornshill Google Sheet")
        }
        return result
    }

    /**
     * Quietly syncs from the configured Google Sheet in the background on app startup.
     */
    suspend fun autoSyncIfConfigured(context: Context?) {
        if (!autoSyncOnLaunch.value) return
        try {
            syncFromConfiguredSheet(context)
        } catch (_: Exception) {
            // Silently retain cached roster on offline startup
        }
    }

    /**
     * Applies and persists custom faculties parsed from Google Sheets or CSV.
     */
    fun applyCustomFaculties(context: Context?, newFaculties: List<Faculty>, source: String) {
        if (newFaculties.isEmpty()) return

        faculties.clear()
        faculties.addAll(newFaculties)

        val timeStr = LocalDateTime.now().format(DateTimeFormatter.ofPattern("d MMM, HH:mm"))
        isCustomLoaded.value = true
        syncSource.value = source
        lastSyncTime.value = timeStr

        if (context != null) {
            val jsonStr = serializeFaculties(newFaculties)
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit()
                .putString(KEY_CUSTOM_JSON, jsonStr)
                .putBoolean(KEY_IS_CUSTOM, true)
                .putString(KEY_SYNC_SOURCE, source)
                .putString(KEY_LAST_SYNC_TIME, timeStr)
                .apply()
        }
    }

    val defaultFaculties: List<Faculty>
        get() = s1Faculties

    /**
     * Maps year strings like "S1", "S2", "S3", "S4", "S5", "S6" into "S1", "S2", or "S3+".
     */
    fun getStageCategory(yearGroup: String): String {
        return when (yearGroup.trim().uppercase()) {
            "S1" -> "S1"
            "S2" -> "S2"
            else -> "S3+"
        }
    }

    /**
     * Returns strictly the faculties and subject offerings configured for the specified year group.
     */
    fun getFacultiesForStage(yearGroup: String): List<Faculty> {
        return when (getStageCategory(yearGroup)) {
            "S1" -> s1Faculties
            "S2" -> s2Faculties
            else -> s3PlusFaculties
        }
    }

    /**
     * Clears custom roster and reverts back to Lornshill Academy defaults.
     */
    fun resetToDefaults(context: Context?) {
        faculties.clear()
        faculties.addAll(s1Faculties)
        isCustomLoaded.value = false
        syncSource.value = "Lornshill Google Sheet"
        lastSyncTime.value = "Default Roster"
        configuredSheetUrl.value = GoogleSheetsFacultyReader.DEFAULT_GOOGLE_SHEET_URL

        if (context != null) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit()
                .remove(KEY_CUSTOM_JSON)
                .putBoolean(KEY_IS_CUSTOM, false)
                .remove(KEY_SYNC_SOURCE)
                .remove(KEY_LAST_SYNC_TIME)
                .remove(KEY_CONFIGURED_URL)
                .apply()
        }
    }

    fun getAllSubjects(): List<String> {
        return faculties.flatMap { it.subjects }.distinct().sorted()
    }

    fun getAllTeachers(): List<String> {
        return (faculties.flatMap { it.teachers } + ALL_TEACHERS).distinct().sorted()
    }

    fun getFacultyForSubject(subjectName: String, stageYear: String? = null): Faculty? {
        val canonical = normalizeSubjectName(subjectName)
        val clean = canonical.trim().lowercase()
        if (clean.isBlank()) return null

        val stageList = if (!stageYear.isNullOrBlank()) getFacultiesForStage(stageYear) else emptyList()
        val exactStage = stageList.firstOrNull { fac ->
            fac.subjects.any { it.equals(canonical, ignoreCase = true) } || fac.name.equals(canonical, ignoreCase = true)
        }
        if (exactStage != null) return exactStage

        val partialStage = stageList.firstOrNull { fac ->
            fac.subjects.any { clean.contains(it.lowercase()) || it.lowercase().contains(clean) }
        }
        if (partialStage != null) return partialStage

        val activeExact = faculties.firstOrNull { fac ->
            fac.subjects.any { it.equals(canonical, ignoreCase = true) } || fac.name.equals(canonical, ignoreCase = true)
        }
        if (activeExact != null) return activeExact

        val allCatalog = s3PlusFaculties + s1Faculties + s2Faculties
        val exactCatalog = allCatalog.firstOrNull { fac ->
            fac.subjects.any { it.equals(canonical, ignoreCase = true) } || fac.name.equals(canonical, ignoreCase = true)
        }
        if (exactCatalog != null) return exactCatalog

        val partialCatalog = allCatalog.firstOrNull { fac ->
            fac.subjects.any { clean.contains(it.lowercase()) || it.lowercase().contains(clean) }
        }
        if (partialCatalog != null) return partialCatalog

        // Heuristic keyword matching for custom or abbreviated names
        return when {
            clean.contains("cafe") || clean.contains("coffee") || clean.contains("misc") ->
                s1Faculties.find { it.id == "s1_misc" }
            clean.contains("math") || clean.contains("numeracy") || clean.contains("calc") ->
                s1Faculties.find { it.id == "s1_maths" }
            clean.contains("art") || clean.contains("music") || clean.contains("drama") || clean.contains("photo") || clean.contains("creative") || clean.contains("media") ->
                s1Faculties.find { it.id == "s1_expressive_arts" }
            clean.contains("sci") || clean.contains("bio") || clean.contains("chem") || clean.contains("phys") || clean.contains("lab") || clean.contains("health") ->
                s1Faculties.find { it.id == "s1_science" }
            clean.contains("p.e") || clean == "pe" || clean.contains("sport") || clean.contains("gym") || clean.contains("fitness") || clean.contains("dance") ->
                s1Faculties.find { it.id == "s1_pe" }
            clean.contains("eng") || clean.contains("lit") || clean.contains("french") || clean.contains("spanish") || clean.contains("german") || clean.contains("lang") ->
                s1Faculties.find { it.id == "s1_languages" }
            clean.contains("tech") || clean.contains("wood") || clean.contains("design") || clean.contains("manufacture") || clean.contains("graphic") || clean.contains("jewel") ->
                s1Faculties.find { it.id == "s1_design_technology" }
            clean.contains("comput") || clean.contains("cyber") || clean.contains("digital") || clean.contains("business") || clean.contains("cook") || clean.contains("food") || clean.contains("enterprise") || clean.contains("admin") || clean.contains("home ec") ->
                s3PlusFaculties.find { it.id == "s3_enterprise_digital" } ?: s1Faculties.find { it.id == "s1_enterprise_digital" }
            clean == "rme" || clean.contains("geog") || clean.contains("hist") || clean.contains("modern") || clean.contains("rmps") || clean.contains("social") || clean.contains("crimin") || clean.contains("relig") || clean.contains("tourism") ->
                s1Faculties.find { it.id == "s1_social_subjects" }
            clean.contains("pse") || clean.contains("guidance") || clean.contains("pastoral") || clean.contains("personal") ->
                s1Faculties.find { it.id == "s1_other" }
            else -> null
        }
    }

    /**
     * Returns the department emoji corresponding to a subject.
     */
    fun getDepartmentEmojiForSubject(subjectName: String, stageYear: String? = null): String {
        return getFacultyForSubject(subjectName, stageYear)?.emoji ?: "📖"
    }

    fun getTeachersForSubject(subjectName: String, stageYear: String? = null): List<String> {
        val faculty = getFacultyForSubject(subjectName, stageYear)
        return faculty?.teachers ?: emptyList()
    }

    fun suggestRoomForSubject(subjectName: String, stageYear: String? = null): String {
        val faculty = getFacultyForSubject(subjectName, stageYear)
        return faculty?.defaultRooms?.firstOrNull() ?: "Room 1"
    }

    private fun serializeFaculties(list: List<Faculty>): String {
        val array = JSONArray()
        for (fac in list) {
            val obj = JSONObject().apply {
                put("id", fac.id)
                put("name", fac.name)
                put("emoji", fac.emoji)

                val subs = JSONArray()
                fac.subjects.forEach { subs.put(it) }
                put("subjects", subs)

                val teachers = JSONArray()
                fac.teachers.forEach { teachers.put(it) }
                put("teachers", teachers)

                val rooms = JSONArray()
                fac.defaultRooms.forEach { rooms.put(it) }
                put("defaultRooms", rooms)
            }
            array.put(obj)
        }
        return array.toString()
    }

    private fun deserializeFaculties(jsonStr: String): List<Faculty> {
        val list = mutableListOf<Faculty>()
        val array = JSONArray(jsonStr)
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            val id = obj.optString("id", "fac_$i")
            val name = obj.optString("name", "Faculty")
            val emoji = obj.optString("emoji", "🏛️")

            val subjects = mutableListOf<String>()
            val subsArr = obj.optJSONArray("subjects")
            if (subsArr != null) {
                for (j in 0 until subsArr.length()) {
                    subjects.add(subsArr.getString(j))
                }
            }

            val teachers = mutableListOf<String>()
            val teachArr = obj.optJSONArray("teachers")
            if (teachArr != null) {
                for (j in 0 until teachArr.length()) {
                    teachers.add(teachArr.getString(j))
                }
            }

            val rooms = mutableListOf<String>()
            val roomArr = obj.optJSONArray("defaultRooms")
            if (roomArr != null) {
                for (j in 0 until roomArr.length()) {
                    rooms.add(roomArr.getString(j))
                }
            }

            list.add(
                Faculty(
                    id = id,
                    name = name,
                    emoji = emoji,
                    subjects = subjects,
                    teachers = teachers,
                    defaultRooms = rooms
                )
            )
        }
        return list
    }
}
