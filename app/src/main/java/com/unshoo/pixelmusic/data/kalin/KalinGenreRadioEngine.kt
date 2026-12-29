package com.unshoo.pixelmusic.data.kalin

import com.unshoo.pixelmusic.data.model.Song
import java.text.Normalizer
import java.util.Locale
import kotlin.random.Random

/**
 * Broad musical affinity families used to keep search-initiated autoplay / radio sessions
 * anchored to the genre and mood of the song the user searched for (e.g., playing Los Temerarios
 * stays in grupera / balada romántica / regional clásico instead of drifting to unrelated genres).
 */
enum class KalinGenreFamily(
    val displayLabelEs: String,
    val fallbackSearchQueries: List<String>
) {
    GRUPERA_ROMANTICA(
        displayLabelEs = "Grupera y Balada Romántica",
        fallbackSearchQueries = listOf(
            "música grupera romántica clásicos",
            "baladas románticas del recuerdo en español",
            "los temerarios los bukis bronco mix"
        )
    ),
    CUMBIA_TROPICAL(
        displayLabelEs = "Cumbia y Tropical",
        fallbackSearchQueries = listOf(
            "cumbia clásica éxitos mix",
            "salsa y cumbia romántica clásicos"
        )
    ),
    CORRIDOS_MODERNO(
        displayLabelEs = "Regional Mexicano Actual",
        fallbackSearchQueries = listOf(
            "regional mexicano éxitos mix",
            "corridos tumbados éxitos"
        )
    ),
    URBANO_REGGAETON(
        displayLabelEs = "Urbano y Reggaetón",
        fallbackSearchQueries = listOf(
            "reggaetón éxitos mix",
            "música urbana latina hits"
        )
    ),
    POP_LATINO(
        displayLabelEs = "Pop Latino",
        fallbackSearchQueries = listOf(
            "pop latino éxitos mix",
            "baladas pop en español hits"
        )
    ),
    ROCK_ESPANOL(
        displayLabelEs = "Rock en Español",
        fallbackSearchQueries = listOf(
            "rock en español clásicos mix",
            "rock latino éxitos"
        )
    ),
    ENGLISH_POP(
        displayLabelEs = "Pop",
        fallbackSearchQueries = listOf(
            "pop hits playlist mix",
            "classic pop songs mix"
        )
    ),
    HIPHOP_RAP(
        displayLabelEs = "Hip-Hop y Rap",
        fallbackSearchQueries = listOf(
            "hip hop rap hits mix"
        )
    ),
    ROCK_ALT_METAL(
        displayLabelEs = "Rock y Metal",
        fallbackSearchQueries = listOf(
            "rock classics mix",
            "alternative rock hits mix"
        )
    ),
    ELECTRONIC_EDM(
        displayLabelEs = "Electrónica",
        fallbackSearchQueries = listOf(
            "electronic dance music mix"
        )
    ),
    RNB_SOUL(
        displayLabelEs = "R&B y Soul",
        fallbackSearchQueries = listOf(
            "rnb soul chill mix"
        )
    ),
    WORSHIP_GOSPEL(
        displayLabelEs = "Adoración y Gospel",
        fallbackSearchQueries = listOf(
            "música cristiana adoración mix"
        )
    ),
    CLASSICAL_INSTRUMENTAL(
        displayLabelEs = "Clásica e Instrumental",
        fallbackSearchQueries = listOf(
            "classical instrumental music mix"
        )
    ),
    JAZZ_BLUES(
        displayLabelEs = "Jazz y Blues",
        fallbackSearchQueries = listOf(
            "smooth jazz blues classics mix"
        )
    ),
    K_POP(
        displayLabelEs = "K-Pop",
        fallbackSearchQueries = listOf(
            "kpop hits mix"
        )
    ),
    UNKNOWN(
        displayLabelEs = "Mismo estilo",
        fallbackSearchQueries = emptyList()
    )
}

/**
 * Immutable anchor created whenever the user searches for and plays a song.
 * All subsequent autoplay suggestions stay anchored to this original seed until the user
 * searches/picks another song or starts a different playlist/album context.
 */
data class SearchGenreAnchor(
    val sessionToken: Long,
    val seedSong: Song,
    val searchQuery: String,
    val family: KalinGenreFamily,
    val rawGenreHint: String?,
    val artistNormalized: String,
    val seedVideoId: String?,
    val isYouTubeSeed: Boolean
) {
    val queueLabel: String
        get() {
            val cleanArtist = seedSong.displayArtist
                .takeIf { it.isNotBlank() && !it.equals("YouTube Music", ignoreCase = true) && !it.equals("Unknown Artist", ignoreCase = true) }
            return when {
                family != KalinGenreFamily.UNKNOWN && cleanArtist != null ->
                    "Radio · $cleanArtist"
                family != KalinGenreFamily.UNKNOWN ->
                    "Radio · ${family.displayLabelEs}"
                cleanArtist != null ->
                    "Radio · $cleanArtist"
                searchQuery.isNotBlank() ->
                    "Radio · ${searchQuery.trim()}"
                else -> "Radio similar"
            }
        }
}

object KalinGenreRadioEngine {

    private const val MIN_TRACK_DURATION_MS = 45_000L
    private const val MAX_TRACK_DURATION_MS = 11 * 60_000L // Skip long compilation mixes

    private val diacriticsRegex = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val noiseTokensRegex = Regex("[^a-z0-9\\s]+")
    private val parentheticalNoiseRegex = Regex(
        "\\b(official|video|audio|lyrics?|letra|hd|4k|remastered|remaster|ft|feat|featuring|con|en vivo|live|version|ver|topic|vevo|music|hq|full|album|single|edit|radio|explicit|clean|prod|visualizer|mv)\\b"
    )
    private val multiSpaceRegex = Regex("\\s+")

    private val nonSongNoiseKeywords = listOf(
        "podcast", "entrevista", "interview", "reaction", "reaccion", "reaccionando",
        "tutorial", "documental", "documentary", "full album", "disco completo",
        "megamix", "1 hora", "2 horas", "3 horas", "1 hour", "2 hours",
        "mix 2024", "mix 2025", "mix 2026", "enganchados", "playlist",
        "karaoke", "instrumental cover", "tutorial guitarra", "como tocar"
    )

    private val artistFamilies: Map<KalinGenreFamily, List<String>> = mapOf(
        KalinGenreFamily.GRUPERA_ROMANTICA to listOf(
            "los temerarios", "temerarios", "los bukis", "bukis", "marco antonio solis",
            "bronco", "los acosta", "grupo bryndis", "bryndis", "los yonics", "yonics",
            "los freddys", "los terricolas", "los angeles negros", "los caminantes",
            "los mismos", "liberacion", "industria del amor", "grupo yndio", "los rehenes",
            "grupo limite", "limite", "alicia villarreal", "ana barbara", "pepe aguilar",
            "vicente fernandez", "alejandro fernandez", "joan sebastian", "antonio aguilar",
            "juan gabriel", "jose jose", "camilo sesto", "rocio durcal", "leo dan",
            "roberto carlos", "dyango", "emanuel", "emmanuel", "mijares", "luis miguel",
            "cristian castro", "marco antonio muniz", "napoleon", "ana gabriel", "amanda miguel",
            "diego verdaguer", "marisela", "daniela romo", "lupita dalessio", "yuri",
            "pimpinela", "ricardo montaner", "jose luis perales", "franco de vita",
            "chayanne", "selena", "la mafia", "intocable", "los tigres del norte",
            "tigres del norte", "los tucanes de tijuana", "ramon ayala", "conjunto primavera",
            "banda machos", "banda el recodo", "la arrolladora", "banda ms", "duelo",
            "pesado", "k paz de la sierra",
            "los socios del ritmo", "rigo tovar", "grupo pegasso", "pegasso", "grupo mojado",
            "grupo mandingo", "viento y sol", "grupo brindis", "los brios", "grupo samuray",
            "los babylon", "los humildes", "los muecas", "los pasteles verdes",
            "grupo miramar", "los solitarios", "los apson", "los freddy s", "sandro",
            "raphael", "julio iglesias", "sin bandera", "camila", "reik", "leonardo favio",
            "armando manzanero", "ricardo arjona", "el buki", "adolfo angel", "gustavo angel"
        ),
        KalinGenreFamily.CUMBIA_TROPICAL to listOf(
            "los angeles azules", "angeles azules", "grupo canaveral", "sonora dinamita",
            "sonora santanera", "grupo niche", "marc anthony", "romeo santos", "aventura",
            "prince royce", "juan luis guerra", "carlos vives", "elvis crespo",
            "gilberto santa rosa", "hector lavoe", "willie colon", "frankie ruiz",
            "eddie santiago", "jerry rivera", "victor manuelle", "joe arroyo",
            "celia cruz", "grupo kien", "los askis", "super lamas", "aaron y su grupo ilusion",
            "rayito colombiano", "los karis", "grupo soy", "grupo cumbia", "chico che",
            "margarita la diosa de la cumbia", "americo", "rafael orozco", "binomio de oro",
            "diomedes diaz", "silvestre dangond", "eddy herrera", "olga tanon"
        ),
        KalinGenreFamily.CORRIDOS_MODERNO to listOf(
            "peso pluma", "natanael cano", "junior h", "fuerza regida", "gabito ballesteros",
            "eslabon armado", "carin leon", "christian nodal", "luis r conriquez", "grupo firme",
            "tito double p", "neton vega", "oscar maydon", "chino pacas", "marca registrada",
            "marca mp", "herencia de patrones", "el de la guitarra", "danny lux",
            "ivan cornejo", "xavi", "jasiel nunez", "victor mendivil", "grupo frontera"
        ),
        KalinGenreFamily.URBANO_REGGAETON to listOf(
            "bad bunny", "karol g", "feid", "ferxxo", "rauw alejandro", "j balvin",
            "maluma", "daddy yankee", "don omar", "ozuna", "anuel", "anuel aa",
            "myke towers", "nicky jam", "farruko", "arcangel", "mora", "bizarrap", "bzrp",
            "quevedo", "eladio carrion", "wisin", "yandel", "tito el bambino", "plan b",
            "chencho corleone", "sech", "tainy", "jhayco", "jhay cortez", "alvaro diaz",
            "young miko", "tokischa", "becky g", "natti natasha", "manuel turizo",
            "maria becerra", "emilia", "de la ghetto", "cosculluela", "zion", "lennox",
            "tego calderon", "hector el father", "ivy queen", "calle 13", "residente",
            "ryan castro", "blessd", "cris mj", "floyymenor", "saiko", "dei v", "omar courtz",
            "kidd voodoo", "darell", "bryant myers", "noriel", "danny ocean", "beele"
        ),
        KalinGenreFamily.POP_LATINO to listOf(
            "shakira", "ricky martin", "enrique iglesias", "mana", "morat", "sebastian yatra",
            "aitana", "tini", "danna paola", "belinda", "alejandro sanz", "fonseca",
            "jesse & joy", "jesse y joy", "ha ash", "ha*ash", "yuridia", "gloria trevi",
            "natalia lafourcade", "mon laferte", "julieta venegas", "carlos rivera",
            "kany garcia", "pablo alboran", "melendi", "juanes", "camilo", "evaluna",
            "thalia", "paulina rubio", "fey", "kabah", "ov7", "bacilos", "elefante",
            "la quinta estacion", "rio roma", "kudai", "belanova", "zoe"
        ),
        KalinGenreFamily.ROCK_ESPANOL to listOf(
            "soda stereo", "gustavo cerati", "heroes del silencio", "enanitos verdes",
            "caifanes", "jaguares", "cafe tacvba", "molotov", "el tri", "mago de oz",
            "rata blanca", "fito paez", "andres calamaro", "jarabe de palo",
            "la oreja de van gogh", "amaral", "hombres g", "vilma palma", "babasonicos",
            "los fabulosos cadillacs", "autenticos decadentes", "bersuit", "patricio rey",
            "charly garcia", "spinetta", "cuarteto de nos", "bunbury", "la ley",
            "los prisioneros", "panteon rococo", "maldita vecindad", "division minuscula",
            "pxndx", "panda", "porter", "siddhartha", "enjambre", "inspector", "haragan"
        ),
        KalinGenreFamily.ENGLISH_POP to listOf(
            "taylor swift", "dua lipa", "bruno mars", "adele", "ed sheeran", "ariana grande",
            "justin bieber", "the weeknd", "weeknd", "katy perry", "lady gaga", "rihanna",
            "billie eilish", "olivia rodrigo", "sabrina carpenter", "harry styles",
            "charlie puth", "shawn mendes", "miley cyrus", "selena gomez", "sam smith",
            "maroon 5", "coldplay", "imagine dragons", "onerepublic", "michael jackson",
            "whitney houston", "celine dion", "madonna", "elton john", "george michael",
            "backstreet boys", "nsync", "britney spears", "beyonce"
        ),
        KalinGenreFamily.HIPHOP_RAP to listOf(
            "drake", "kendrick lamar", "eminem", "kanye west", "ye", "travis scott",
            "j cole", "future", "21 savage", "metro boomin", "lil wayne", "snoop dogg",
            "50 cent", "tupac", "2pac", "biggie", "notorious", "nas", "jay z", "nicki minaj",
            "cardi b", "megan thee stallion", "post malone", "juice wrld", "xxxtentacion",
            "playboi carti", "tyler the creator", "asap rocky", "kid cudi", "lil uzi vert"
        ),
        KalinGenreFamily.ROCK_ALT_METAL to listOf(
            "metallica", "iron maiden", "queen", "ac dc", "acdc", "led zeppelin",
            "pink floyd", "guns n roses", "nirvana", "linkin park", "green day",
            "foo fighters", "red hot chili peppers", "system of a down", "slipknot",
            "avenged sevenfold", "black sabbath", "megadeth", "bon jovi", "aerosmith",
            "scorpions", "def leppard", "journey", "evanescence", "paramore",
            "my chemical romance", "arctic monkeys", "radiohead", "muse", "oasis",
            "blur", "the beatles", "beatles", "rolling stones", "u2", "the cure",
            "depeche mode", "pearl jam", "soundgarden", "alice in chains", "blink 182",
            "rammstein", "tool", "pantera", "slayer", "judas priest"
        ),
        KalinGenreFamily.ELECTRONIC_EDM to listOf(
            "david guetta", "calvin harris", "martin garrix", "avicii", "tiesto",
            "marshmello", "skrillex", "deadmau5", "daft punk", "alan walker",
            "kygo", "diplo", "major lazer", "zedd", "armin van buuren", "steve aoki",
            "fisher", "fred again", "illenium", "swedish house mafia", "alesso", "dj snake"
        ),
        KalinGenreFamily.RNB_SOUL to listOf(
            "frank ocean", "sza", "daniel caesar", "usher", "alicia keys", "john legend",
            "h e r", "brent faiyaz", "summer walker", "giveon", "miguel", "bryson tiller",
            "khalid", "stevie wonder", "marvin gaye", "lauryn hill", "erykah badu"
        ),
        KalinGenreFamily.WORSHIP_GOSPEL to listOf(
            "hillsong", "elevation worship", "bethel music", "marcos witt", "jesus adrian romero",
            "miel san marcos", "christine d clario", "marcela gandara", "danilo montero",
            "alex campos", "barak", "redimi2", "evan craft", "chris tomlin", "lauren daigle"
        ),
        KalinGenreFamily.CLASSICAL_INSTRUMENTAL to listOf(
            "mozart", "beethoven", "chopin", "bach", "vivaldi", "tchaikovsky", "debussy",
            "ludovico einaudi", "yiruma", "hans zimmer", "max richter", "ennio morricone"
        ),
        KalinGenreFamily.JAZZ_BLUES to listOf(
            "miles davis", "john coltrane", "louis armstrong", "ella fitzgerald",
            "frank sinatra", "nat king cole", "nina simone", "billie holiday", "chet baker",
            "b b king", "bb king", "eric clapton", "norah jones"
        ),
        KalinGenreFamily.K_POP to listOf(
            "bts", "blackpink", "stray kids", "twice", "newjeans", "seventeen", "exo",
            "jung kook", "jungkook", "jimin", "aespa", "ive", "le sserafim", "enhypen"
        )
    )

    private val genreKeywords: Map<KalinGenreFamily, List<String>> = mapOf(
        KalinGenreFamily.GRUPERA_ROMANTICA to listOf(
            "grupera", "grupero", "balada", "baladas", "romantica", "romanticas", "bolero",
            "ranchera", "rancheras", "mariachi", "nortena", "norteno", "banda", "tejano",
            "tex mex", "viejitas pero bonitas", "del recuerdo", "musica romantica",
            "regional clasico", "oro grupero", "musica mexicana", "chicano"
        ),
        KalinGenreFamily.CUMBIA_TROPICAL to listOf(
            "cumbia", "cumbias", "salsa", "bachata", "merengue", "tropical", "vallenato",
            "sonidera", "chicha"
        ),
        KalinGenreFamily.CORRIDOS_MODERNO to listOf(
            "corrido", "corridos", "tumbado", "tumbados", "belico", "belicos", "sierreno"
        ),
        KalinGenreFamily.URBANO_REGGAETON to listOf(
            "reggaeton", "regueton", "urbano", "perreo", "dembow", "trap latino", "neoperreo"
        ),
        KalinGenreFamily.POP_LATINO to listOf(
            "pop latino", "latin pop", "cantautor", "pop en espanol"
        ),
        KalinGenreFamily.ROCK_ESPANOL to listOf(
            "rock en espanol", "rock latino", "rock nacional", "ska latino"
        ),
        KalinGenreFamily.ENGLISH_POP to listOf(
            "synthpop", "electropop", "pop", "indie pop", "teen pop"
        ),
        KalinGenreFamily.HIPHOP_RAP to listOf(
            "hip hop", "hiphop", "rap", "trap", "boom bap", "drill", "freestyle"
        ),
        KalinGenreFamily.ROCK_ALT_METAL to listOf(
            "rock", "metal", "punk", "grunge", "hardcore", "heavy metal", "alt rock", "alternative"
        ),
        KalinGenreFamily.ELECTRONIC_EDM to listOf(
            "edm", "electronic", "electronica", "techno", "house", "trance", "dubstep", "synthwave"
        ),
        KalinGenreFamily.RNB_SOUL to listOf(
            "r&b", "rnb", "soul", "neo soul", "motown", "funk"
        ),
        KalinGenreFamily.WORSHIP_GOSPEL to listOf(
            "worship", "gospel", "cristiana", "alabanza", "adoracion", "praise"
        ),
        KalinGenreFamily.CLASSICAL_INSTRUMENTAL to listOf(
            "classical", "clasica", "symphony", "sinfonia", "sonata", "orchestra", "piano solo",
            "instrumental", "soundtrack", "ost"
        ),
        KalinGenreFamily.JAZZ_BLUES to listOf(
            "jazz", "blues", "bossa nova", "swing", "smooth jazz"
        ),
        KalinGenreFamily.K_POP to listOf(
            "kpop", "k-pop", "k pop", "korean pop"
        )
    )

    private val compatibleFamilies: Map<KalinGenreFamily, Set<KalinGenreFamily>> = mapOf(
        KalinGenreFamily.GRUPERA_ROMANTICA to setOf(KalinGenreFamily.GRUPERA_ROMANTICA, KalinGenreFamily.POP_LATINO, KalinGenreFamily.CUMBIA_TROPICAL),
        KalinGenreFamily.CUMBIA_TROPICAL to setOf(KalinGenreFamily.CUMBIA_TROPICAL, KalinGenreFamily.GRUPERA_ROMANTICA, KalinGenreFamily.POP_LATINO),
        KalinGenreFamily.CORRIDOS_MODERNO to setOf(KalinGenreFamily.CORRIDOS_MODERNO, KalinGenreFamily.GRUPERA_ROMANTICA),
        KalinGenreFamily.URBANO_REGGAETON to setOf(KalinGenreFamily.URBANO_REGGAETON, KalinGenreFamily.HIPHOP_RAP, KalinGenreFamily.POP_LATINO),
        KalinGenreFamily.POP_LATINO to setOf(KalinGenreFamily.POP_LATINO, KalinGenreFamily.GRUPERA_ROMANTICA, KalinGenreFamily.ROCK_ESPANOL, KalinGenreFamily.CUMBIA_TROPICAL),
        KalinGenreFamily.ROCK_ESPANOL to setOf(KalinGenreFamily.ROCK_ESPANOL, KalinGenreFamily.ROCK_ALT_METAL, KalinGenreFamily.POP_LATINO),
        KalinGenreFamily.ENGLISH_POP to setOf(KalinGenreFamily.ENGLISH_POP, KalinGenreFamily.RNB_SOUL, KalinGenreFamily.ELECTRONIC_EDM),
        KalinGenreFamily.HIPHOP_RAP to setOf(KalinGenreFamily.HIPHOP_RAP, KalinGenreFamily.URBANO_REGGAETON, KalinGenreFamily.RNB_SOUL),
        KalinGenreFamily.ROCK_ALT_METAL to setOf(KalinGenreFamily.ROCK_ALT_METAL, KalinGenreFamily.ROCK_ESPANOL),
        KalinGenreFamily.ELECTRONIC_EDM to setOf(KalinGenreFamily.ELECTRONIC_EDM, KalinGenreFamily.ENGLISH_POP),
        KalinGenreFamily.RNB_SOUL to setOf(KalinGenreFamily.RNB_SOUL, KalinGenreFamily.ENGLISH_POP, KalinGenreFamily.HIPHOP_RAP, KalinGenreFamily.JAZZ_BLUES),
        KalinGenreFamily.WORSHIP_GOSPEL to setOf(KalinGenreFamily.WORSHIP_GOSPEL),
        KalinGenreFamily.CLASSICAL_INSTRUMENTAL to setOf(KalinGenreFamily.CLASSICAL_INSTRUMENTAL, KalinGenreFamily.JAZZ_BLUES),
        KalinGenreFamily.JAZZ_BLUES to setOf(KalinGenreFamily.JAZZ_BLUES, KalinGenreFamily.RNB_SOUL, KalinGenreFamily.CLASSICAL_INSTRUMENTAL),
        KalinGenreFamily.K_POP to setOf(KalinGenreFamily.K_POP, KalinGenreFamily.ENGLISH_POP)
    )

    private val clashingFamilies: Map<KalinGenreFamily, Set<KalinGenreFamily>> = mapOf(
        KalinGenreFamily.GRUPERA_ROMANTICA to setOf(
            KalinGenreFamily.URBANO_REGGAETON, KalinGenreFamily.HIPHOP_RAP, KalinGenreFamily.ELECTRONIC_EDM,
            KalinGenreFamily.K_POP, KalinGenreFamily.CORRIDOS_MODERNO, KalinGenreFamily.ROCK_ALT_METAL
        ),
        KalinGenreFamily.CUMBIA_TROPICAL to setOf(
            KalinGenreFamily.HIPHOP_RAP, KalinGenreFamily.ROCK_ALT_METAL, KalinGenreFamily.CLASSICAL_INSTRUMENTAL,
            KalinGenreFamily.K_POP
        ),
        KalinGenreFamily.CORRIDOS_MODERNO to setOf(
            KalinGenreFamily.CLASSICAL_INSTRUMENTAL, KalinGenreFamily.K_POP, KalinGenreFamily.ELECTRONIC_EDM,
            KalinGenreFamily.WORSHIP_GOSPEL
        ),
        KalinGenreFamily.URBANO_REGGAETON to setOf(
            KalinGenreFamily.GRUPERA_ROMANTICA, KalinGenreFamily.CLASSICAL_INSTRUMENTAL,
            KalinGenreFamily.WORSHIP_GOSPEL, KalinGenreFamily.JAZZ_BLUES, KalinGenreFamily.ROCK_ALT_METAL
        ),
        KalinGenreFamily.POP_LATINO to setOf(
            KalinGenreFamily.HIPHOP_RAP, KalinGenreFamily.ROCK_ALT_METAL, KalinGenreFamily.CLASSICAL_INSTRUMENTAL
        ),
        KalinGenreFamily.ROCK_ESPANOL to setOf(
            KalinGenreFamily.URBANO_REGGAETON, KalinGenreFamily.CORRIDOS_MODERNO, KalinGenreFamily.K_POP
        ),
        KalinGenreFamily.ROCK_ALT_METAL to setOf(
            KalinGenreFamily.URBANO_REGGAETON, KalinGenreFamily.GRUPERA_ROMANTICA, KalinGenreFamily.CUMBIA_TROPICAL,
            KalinGenreFamily.CORRIDOS_MODERNO, KalinGenreFamily.K_POP
        ),
        KalinGenreFamily.HIPHOP_RAP to setOf(
            KalinGenreFamily.GRUPERA_ROMANTICA, KalinGenreFamily.CLASSICAL_INSTRUMENTAL, KalinGenreFamily.WORSHIP_GOSPEL
        ),
        KalinGenreFamily.WORSHIP_GOSPEL to setOf(
            KalinGenreFamily.URBANO_REGGAETON, KalinGenreFamily.HIPHOP_RAP, KalinGenreFamily.CORRIDOS_MODERNO,
            KalinGenreFamily.ELECTRONIC_EDM, KalinGenreFamily.ROCK_ALT_METAL
        ),
        KalinGenreFamily.CLASSICAL_INSTRUMENTAL to setOf(
            KalinGenreFamily.URBANO_REGGAETON, KalinGenreFamily.HIPHOP_RAP, KalinGenreFamily.CORRIDOS_MODERNO,
            KalinGenreFamily.ELECTRONIC_EDM, KalinGenreFamily.ROCK_ALT_METAL, KalinGenreFamily.GRUPERA_ROMANTICA
        ),
        KalinGenreFamily.K_POP to setOf(
            KalinGenreFamily.GRUPERA_ROMANTICA, KalinGenreFamily.CORRIDOS_MODERNO, KalinGenreFamily.CUMBIA_TROPICAL
        )
    )

    fun createAnchor(
        sessionToken: Long,
        seedSong: Song,
        searchQuery: String,
        seedVideoId: String?
    ): SearchGenreAnchor {
        val rawGenre = seedSong.genre
            ?.trim()
            ?.takeIf {
                it.isNotBlank() &&
                    !it.equals("Streaming", ignoreCase = true) &&
                    !it.equals("Unknown", ignoreCase = true) &&
                    !it.equals("Unknown Genre", ignoreCase = true) &&
                    !it.equals("Desconocido", ignoreCase = true)
            }
        val family = classifyFamily(seedSong, searchQuery)
        val artistNorm = normalizeText(seedSong.displayArtist)
            .takeIf { it != "youtube music" && it != "unknown artist" }
            .orEmpty()

        return SearchGenreAnchor(
            sessionToken = sessionToken,
            seedSong = seedSong,
            searchQuery = searchQuery.trim(),
            family = family,
            rawGenreHint = rawGenre,
            artistNormalized = artistNorm,
            seedVideoId = seedVideoId,
            isYouTubeSeed = seedVideoId != null || seedSong.contentUriString.startsWith("http")
        )
    }

    fun classifyFamily(song: Song, extraContext: String = ""): KalinGenreFamily {
        val artistNorm = normalizeText(song.displayArtist)
        val titleNorm = normalizeText(song.title)
        val genreNorm = normalizeText(song.genre.orEmpty())
        val extraNorm = normalizeText(extraContext)

        // 1. Check explicit non-generic genre tag first
        if (genreNorm.isNotBlank() && genreNorm != "streaming" && genreNorm != "unknown") {
            matchKeywords(genreNorm)?.let { return it }
        }

        // 2. Check known iconic artist names (check CORRIDOS_MODERNO before GRUPERA_ROMANTICA for Grupo Frontera / modern artists)
        val artistCombined = "$artistNorm $titleNorm"
        matchArtistInPriorityOrder(artistCombined)?.let { return it }

        // 3. Check extra search context for artist match (e.g., user searched "Los Temerarios" and tapped a lyric upload)
        if (extraNorm.isNotBlank()) {
            matchArtistInPriorityOrder(extraNorm)?.let { return it }
        }

        // 4. Check keywords in title or search query
        matchKeywords("$titleNorm $extraNorm")?.let { return it }

        return KalinGenreFamily.UNKNOWN
    }

    private fun matchArtistInPriorityOrder(text: String): KalinGenreFamily? {
        if (text.isBlank()) return null
        val orderedFamilies = listOf(
            KalinGenreFamily.CORRIDOS_MODERNO,
            KalinGenreFamily.URBANO_REGGAETON,
            KalinGenreFamily.GRUPERA_ROMANTICA,
            KalinGenreFamily.CUMBIA_TROPICAL,
            KalinGenreFamily.ROCK_ESPANOL,
            KalinGenreFamily.POP_LATINO,
            KalinGenreFamily.K_POP,
            KalinGenreFamily.WORSHIP_GOSPEL,
            KalinGenreFamily.CLASSICAL_INSTRUMENTAL,
            KalinGenreFamily.JAZZ_BLUES,
            KalinGenreFamily.HIPHOP_RAP,
            KalinGenreFamily.ROCK_ALT_METAL,
            KalinGenreFamily.ELECTRONIC_EDM,
            KalinGenreFamily.RNB_SOUL,
            KalinGenreFamily.ENGLISH_POP
        )
        for (family in orderedFamilies) {
            val artists = artistFamilies[family].orEmpty()
            for (artist in artists) {
                if (containsWholePhrase(text, artist)) {
                    return family
                }
            }
        }
        return null
    }

    private fun matchKeywords(text: String): KalinGenreFamily? {
        if (text.isBlank()) return null
        for ((family, keywords) in genreKeywords) {
            for (keyword in keywords) {
                if (containsWholePhrase(text, keyword)) {
                    return family
                }
            }
        }
        return null
    }

    private fun containsWholePhrase(haystack: String, phrase: String): Boolean {
        if (haystack.length < phrase.length) return false
        var idx = haystack.indexOf(phrase)
        while (idx >= 0) {
            val leftOk = idx == 0 || !haystack[idx - 1].isLetterOrDigit()
            val end = idx + phrase.length
            val rightOk = end == haystack.length || !haystack[end].isLetterOrDigit()
            if (leftOk && rightOk) return true
            idx = haystack.indexOf(phrase, idx + 1)
        }
        return false
    }

    fun normalizeText(raw: String): String {
        if (raw.isBlank()) return ""
        val decomposed = Normalizer.normalize(raw.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        val noAccents = diacriticsRegex.replace(decomposed, "")
        return multiSpaceRegex.replace(noiseTokensRegex.replace(noAccents, " "), " ").trim()
    }

    fun normalizeTitleForDedup(title: String): String {
        val cleaned = normalizeText(title)
        val stripped = parentheticalNoiseRegex.replace(cleaned, " ")
        return multiSpaceRegex.replace(stripped, " ").trim()
    }

    fun isPlayableLength(song: Song): Boolean {
        val dur = song.duration
        if (dur <= 0L) return true // Unknown duration allowed
        return dur in MIN_TRACK_DURATION_MS..MAX_TRACK_DURATION_MS
    }

    fun isNoiseVideo(song: Song, seedTitleNormalized: String): Boolean {
        val combined = "${normalizeText(song.title)} ${normalizeText(song.displayArtist)}"
        if (combined.isBlank()) return true
        return nonSongNoiseKeywords.any { kw ->
            containsWholePhrase(combined, kw) && !containsWholePhrase(seedTitleNormalized, kw)
        }
    }

    /**
     * Strictly rejects candidates that clash with the anchored genre family (e.g., rejects Bad Bunny
     * / reggaeton / trap when anchored to Los Temerarios / Grupera Romántica).
     */
    fun isCompatible(
        anchor: SearchGenreAnchor,
        candidate: Song,
        fromSameArtistSearch: Boolean = false
    ): Boolean {
        if (!isPlayableLength(candidate)) return false
        val seedTitleNorm = normalizeText(anchor.seedSong.title)
        if (isNoiseVideo(candidate, seedTitleNorm)) return false

        val candidateArtistNorm = normalizeText(candidate.displayArtist)
        val candidateTitleNorm = normalizeText(candidate.title)
        val isSameArtist = anchor.artistNormalized.isNotBlank() && (
            containsWholePhrase(candidateArtistNorm, anchor.artistNormalized) ||
                containsWholePhrase(candidateTitleNorm, anchor.artistNormalized)
            )
        if (isSameArtist) return true

        val candidateFamily = classifyFamily(candidate)
        if (anchor.family != KalinGenreFamily.UNKNOWN) {
            val clashes = clashingFamilies[anchor.family].orEmpty()
            if (candidateFamily in clashes) {
                return false
            }
            if (candidateFamily != KalinGenreFamily.UNKNOWN) {
                val allowed = compatibleFamilies[anchor.family].orEmpty()
                return candidateFamily in allowed
            }
            // Unknown candidate family: allow if it came directly from YouTube Watch-Next / targeted same-genre search
            return true
        }

        // Anchor family is UNKNOWN: rely on explicit raw genre tag match when both songs have one
        val anchorGenre = anchor.rawGenreHint?.let(::normalizeText).orEmpty()
        val candidateGenre = candidate.genre
            ?.takeIf { !it.equals("Streaming", ignoreCase = true) && !it.equals("Unknown", ignoreCase = true) }
            ?.let(::normalizeText)
            .orEmpty()
        if (anchorGenre.isNotBlank() && candidateGenre.isNotBlank()) {
            return candidateGenre == anchorGenre ||
                candidateGenre.contains(anchorGenre) ||
                anchorGenre.contains(candidateGenre)
        }

        return fromSameArtistSearch || true
    }

    /**
     * Filters, deduplicates, scores, and softly diversifies candidate songs against [anchor].
     */
    fun filterAndRank(
        anchor: SearchGenreAnchor,
        candidates: List<Song>,
        excludedIds: Set<String>,
        excludedNormalizedTitles: Set<String>,
        maxCount: Int,
        seedArtistCap: Int = 4,
        sourcePriorityBonus: Int = 0
    ): List<Song> {
        if (candidates.isEmpty() || maxCount <= 0) return emptyList()
        val seenIds = excludedIds.toMutableSet()
        val seenTitles = excludedNormalizedTitles.toMutableSet()

        val scored = mutableListOf<Pair<Song, Int>>()
        for (song in candidates) {
            if (song.id in seenIds) continue
            val normTitle = normalizeTitleForDedup(song.title)
            if (normTitle.isNotBlank() && normTitle in seenTitles) continue
            if (!isCompatible(anchor, song)) continue

            seenIds += song.id
            if (normTitle.isNotBlank()) seenTitles += normTitle

            val score = computeAffinityScore(anchor, song) + sourcePriorityBonus + Random.nextInt(0, 6)
            scored += song to score
        }

        val sorted = scored.sortedByDescending { it.second }.map { it.first }
        // Light diversity guard: cap consecutive same-artist tracks so radio feels rich & natural
        val result = ArrayList<Song>(maxCount)
        val overflow = mutableListOf<Song>()
        var seedArtistCount = 0
        for (song in sorted) {
            if (result.size >= maxCount) break
            val isSeedArtist = isSameArtist(anchor, song)
            if (isSeedArtist && seedArtistCount >= seedArtistCap) {
                overflow += song
                continue
            }
            result += song
            if (isSeedArtist) seedArtistCount++
        }
        for (song in overflow) {
            if (result.size >= maxCount) break
            result += song
        }
        return result
    }

    fun isSameArtist(anchor: SearchGenreAnchor, candidate: Song): Boolean {
        if (anchor.artistNormalized.isBlank()) return false
        val artistNorm = normalizeText(candidate.displayArtist)
        val titleNorm = normalizeText(candidate.title)
        return containsWholePhrase(artistNorm, anchor.artistNormalized) ||
            containsWholePhrase(titleNorm, anchor.artistNormalized)
    }

    private fun computeAffinityScore(anchor: SearchGenreAnchor, candidate: Song): Int {
        var score = 0
        val candidateFamily = classifyFamily(candidate)
        val sameArtist = isSameArtist(anchor, candidate)

        if (sameArtist) score += 38
        if (anchor.family != KalinGenreFamily.UNKNOWN) {
            when {
                candidateFamily == anchor.family -> score += 50
                candidateFamily in compatibleFamilies[anchor.family].orEmpty() -> score += 26
                candidateFamily == KalinGenreFamily.UNKNOWN -> score += 14 // Usually Watch-Next related from YouTube
            }
        }
        val anchorGenre = anchor.rawGenreHint?.let(::normalizeText).orEmpty()
        val candidateGenre = candidate.genre?.let(::normalizeText).orEmpty()
        if (anchorGenre.isNotBlank() && candidateGenre.isNotBlank() && candidateGenre == anchorGenre) {
            score += 40
        }
        if (candidate.album.equals("YouTube Music", ignoreCase = true)) {
            score += 8
        }
        if (candidate.duration in 150_000L..340_000L) {
            score += 4
        }
        return score
    }

    /**
     * Generates targeted rotating YouTube Music search queries anchored strictly to the original
     * searched artist & genre family so infinite autoplay stays cohesive forever.
     */
    fun buildAnchoredQueries(anchor: SearchGenreAnchor, rotationIndex: Int): List<String> {
        val queries = mutableListOf<String>()
        val artist = anchor.seedSong.displayArtist
            .takeIf {
                it.isNotBlank() &&
                    !it.equals("YouTube Music", ignoreCase = true) &&
                    !it.equals("Unknown Artist", ignoreCase = true)
            }
        val familyFallbacks = anchor.family.fallbackSearchQueries

        when (rotationIndex % 3) {
            0 -> {
                if (artist != null) {
                    queries += "$artist canciones similares"
                    queries += "$artist exitos"
                }
                if (anchor.family != KalinGenreFamily.UNKNOWN) {
                    queries += "${anchor.family.displayLabelEs} exitos"
                } else if (anchor.rawGenreHint != null) {
                    queries += "${anchor.rawGenreHint} musica"
                }
            }
            1 -> {
                if (anchor.family != KalinGenreFamily.UNKNOWN && familyFallbacks.isNotEmpty()) {
                    queries += familyFallbacks[rotationIndex % familyFallbacks.size]
                }
                if (artist != null) {
                    queries += "$artist mix"
                } else if (anchor.rawGenreHint != null) {
                    queries += "${anchor.rawGenreHint} mix"
                }
            }
            else -> {
                if (artist != null && anchor.family != KalinGenreFamily.UNKNOWN) {
                    queries += "artistas parecidos a $artist ${anchor.family.displayLabelEs}"
                }
                if (familyFallbacks.isNotEmpty()) {
                    queries += familyFallbacks[(rotationIndex + 1) % familyFallbacks.size]
                }
                if (artist != null) {
                    queries += "$artist"
                }
            }
        }
        if (queries.isEmpty() && anchor.searchQuery.isNotBlank()) {
            queries += "${anchor.searchQuery} similares"
        }
        return queries.distinct().take(2)
    }
}
