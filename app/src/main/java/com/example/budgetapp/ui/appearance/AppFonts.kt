package com.example.budgetapp.ui.appearance

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.util.Log
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.coroutines.coroutineContext
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * The app font choices behind 外观与主题 → 自定义字体.
 *
 * [DOWNLOADED_SERIF] is not bundled: Dream Han Serif Full VF is one ~60 MB variable font, so it is
 * downloaded once into the app's own storage the first time the option is selected. [CUSTOM]
 * copies the file the user picked into the app's storage as well, so a document-provider URI that
 * expires or a file the user later deletes cannot break the UI.
 *
 * The family is cached because Compose would otherwise re-read the 60 MB font file whenever the
 * activity recomposes; the cache key includes the file's length and timestamp so a finished
 * download or an imported file is picked up immediately.
 */
object AppFonts {
    /** Keep the system font. */
    const val FOLLOW_SYSTEM = 0
    /** Dream Han Serif Full VF, downloaded on first use. Value 1 is kept for stored choices. */
    const val DOWNLOADED_SERIF = 1
    /** A font file the user picked and copied into the app. */
    const val CUSTOM = 2

    /** The slider's stock value and the midpoint of the supported range. */
    const val DEFAULT_WEIGHT = 400
    const val MIN_WEIGHT = 100
    const val MAX_WEIGHT = 900

    /** Keeps a stored weight inside the supported range; any integer is a valid weight. */
    fun normalizeWeight(weight: Int): Int = weight.coerceIn(MIN_WEIGHT, MAX_WEIGHT)

    /** The whole app: every Miuix text style gets the family. */
    const val SCOPE_ALL = 0
    /** Only title/headline styles get the family. */
    const val SCOPE_TITLE = 1
    /** Only body/main/paragraph/button styles get the family. */
    const val SCOPE_BODY = 2

    /** The single downloaded font file and the space it takes. */
    const val SERIF_FILE_NAME = "dream-han-serif-vf.ttf"
    const val SERIF_DOWNLOAD_MB = 60
    private const val SERIF_BYTES = 62_516_540L

    internal const val GiteeSerifUrl =
        "https://gitee.com/kelsuita/dream-han-serif-vf/releases/download/v1.1.0/v1.1.0_DreamHanSerifFullVF.ttf"
    internal const val GitHubSerifUrl =
        "https://github.com/kelsuita/dream-han-serif-vf/releases/download/v1.1.0/DreamHanSerifFullVF.ttf"

    internal fun serifUrls(languageTag: String = Locale.getDefault().toLanguageTag()): List<String> =
        if (languageTag.startsWith("zh", ignoreCase = true)) {
            listOf(GiteeSerifUrl, GitHubSerifUrl)
        } else {
            listOf(GitHubSerifUrl, GiteeSerifUrl)
        }

    // A user-picked font may be a small Latin face, so the custom import accepts much smaller files;
    // the downloaded serif is checked against its exact release length instead.
    private const val MIN_CUSTOM_BYTES = 16L * 1024
    private const val MAX_CUSTOM_BYTES = 128L * 1024 * 1024

    /** The Noto files older builds downloaded; kept only so they can be cleaned up. */
    private val LegacyNotoFiles = listOf(
        "NotoSerifSC-Regular.otf",
        "NotoSerifSC-Medium.otf",
        "NotoSerifSC-Bold.otf",
        "NotoSerifSC-Black.otf",
    )

    fun directory(context: Context): File = File(context.filesDir, "fonts").apply { mkdirs() }

    internal const val CUSTOM_FILE_NAME = "custom-font"

    /**
     * Drops half-written downloads. A file is only renamed into place once the whole download
     * checked out, so a part file is always a leftover from a run that died, never something to
     * resume.
     */
    fun clearPartials(context: Context) {
        directory(context).listFiles { file -> file.name.endsWith(".part") }?.forEach { it.delete() }
    }

    fun clearSerifPartial(context: Context) {
        val target = serifFile(context)
        File(target.parentFile, target.name + ".part").delete()
    }

    fun customFile(context: Context): File = File(directory(context), CUSTOM_FILE_NAME)

    fun serifFile(context: Context): File = File(directory(context), SERIF_FILE_NAME)

    fun serifDownloaded(context: Context): Boolean = isUsableSerif(serifFile(context))

    /** Data the next serif download will use. */
    fun serifDownloadMb(context: Context): Int = if (serifDownloaded(context)) 0 else SERIF_DOWNLOAD_MB

    private fun isUsableSerif(file: File): Boolean = file.isFile && file.length() == SERIF_BYTES

    private fun isUsableCustom(file: File): Boolean = file.isFile && file.length() >= MIN_CUSTOM_BYTES

    /**
     * The published Full VF carries a long `loca` table while `head.indexToLocFormat` still says
     * short. FreeType follows the flag and finds no outlines, so Android paints every glyph as
     * tofu. The table data itself is intact: flipping the flag is enough. Repair files already on
     * disk as well as new downloads; a future, correctly flagged asset makes this a no-op.
     */
    fun repairSerif(context: Context) {
        val file = serifFile(context)
        if (!isUsableSerif(file)) return
        runCatching {
            if (repairLocaFormat(file)) {
                Log.i("AppFonts", "repaired serif loca format")
                invalidateFamilyCache()
            }
        }.onFailure { error ->
            Log.w("AppFonts", "cannot repair serif headers", error)
        }
    }

    /** Returns true when a short `loca` flag was corrected to match a long table. */
    internal fun repairLocaFormat(file: File): Boolean {
        if (!file.isFile || file.length() < 12) return false
        RandomAccessFile(file, "rw").use { font ->
            val magic = font.readInt()
            if (magic != 0x00010000 && magic != 0x4F54544F && magic != 0x74727565) return false
            val tableCount = font.readUnsignedShort()
            if (tableCount == 0) return false
            font.seek(12)
            var headOffset = -1L
            var headLength = 0L
            var maxpOffset = -1L
            var maxpLength = 0L
            var locaLength = -1L
            repeat(tableCount) {
                val tag = font.readInt()
                font.readInt()
                val offset = font.readInt().toLong() and 0xFFFF_FFFFL
                val length = font.readInt().toLong() and 0xFFFF_FFFFL
                when (tag) {
                    0x68656164 -> { headOffset = offset; headLength = length } // head
                    0x6D617870 -> { maxpOffset = offset; maxpLength = length } // maxp
                    0x6C6F6361 -> locaLength = length // loca
                }
            }
            val size = file.length()
            if (headOffset < 0 || maxpOffset < 0 || locaLength < 0) return false
            if (headLength < 54 || maxpLength < 6) return false
            if (headOffset + headLength > size || maxpOffset + maxpLength > size) return false
            font.seek(headOffset + 50)
            val locaFormat = font.readUnsignedShort()
            font.seek(maxpOffset + 4)
            val glyphCount = font.readUnsignedShort()
            if (locaFormat != 0 || locaLength != (glyphCount + 1L) * 4L) return false
            font.seek(headOffset + 50)
            font.writeShort(1)
            return true
        }
    }

    /** Frees the four static Noto files that earlier builds used. */
    fun cleanupLegacyNoto(context: Context) {
        LegacyNotoFiles.forEach { name ->
            val file = File(directory(context), name)
            file.delete()
            File(file.parentFile, file.name + ".part").delete()
        }
    }

    /** The weights the UI asks for; a variable custom font is instantiated once per entry. */
    private val UiWeights = listOf(
        FontWeight.Normal,
        FontWeight.Medium,
        FontWeight.Bold,
        FontWeight.Black,
    )

    /** A named instance of a variable font: its `wght` coordinate and the font's own name. */
    data class WeightInstance(val weight: Int, val name: String?)

    private data class RawWeightInstance(val weight: Int, val nameId: Int)
    private data class NameRecord(val platform: Int, val language: Int, val text: String)
    private data class WeightInfo(
        val range: IntRange?,
        val instances: List<RawWeightInstance>,
        val names: Map<Int, List<NameRecord>>,
    )

    /**
     * Reads the `wght` axis, named instances and their `name` strings straight out of the file.
     *
     * `android.graphics.fonts.Font.getAxes()` reports an empty array for variable files on some
     * ROMs (it did on the PLZ110), so the platform probe cannot be used here. Reading `fvar` also
     * gives us the font's own instance names, which are much more useful than a generic 100-step
     * label: a font can call 450 "Demibold" and 520 "Semibold" while having no 500 at all.
     */
    private fun readWeightInfo(file: File): WeightInfo? = runCatching {
        RandomAccessFile(file, "r").use { raf ->
            fun u16(at: Long): Int {
                raf.seek(at)
                return (raf.read() shl 8) or raf.read()
            }
            fun u32(at: Long): Long {
                raf.seek(at)
                return (u16(at).toLong() shl 16) or u16(at + 2).toLong()
            }
            // OpenType Fixed is signed 16.16; the old unsigned read would turn a negative axis
            // coordinate into a huge positive float.
            fun fixed(at: Long): Float = u32(at).toInt() / 65536f
            fun tag(at: Long): String {
                raf.seek(at)
                return ByteArray(4).also { raf.readFully(it) }.toString(Charsets.US_ASCII)
            }
            if (raf.length() < 12) return@use null
            val tableCount = u16(4)
            var fvar = -1L
            var name = -1L
            for (i in 0 until tableCount) {
                val entry = 12L + i * 16
                when (tag(entry)) {
                    "fvar" -> fvar = u32(entry + 8)
                    "name" -> name = u32(entry + 8)
                }
            }
            if (fvar < 0) return@use WeightInfo(null, emptyList(), emptyMap())
            // fvar header: version(4) axesArrayOffset(2) countSizePairs(2) axisCount(2) axisSize(2)
            // instanceCount(2) instanceSize(2).
            val axesOffset = u16(fvar + 4).toLong()
            val axisCount = u16(fvar + 8)
            val axisSize = u16(fvar + 10)
            var wghtIndex = -1
            var wghtMin = 0f
            var wghtMax = 0f
            for (i in 0 until axisCount) {
                // Axis record: tag(4) min(4) default(4) max(4) flags(2) nameId(2), values 16.16 fixed.
                val axis = fvar + axesOffset + i.toLong() * axisSize
                if (tag(axis) != "wght") continue
                wghtIndex = i
                wghtMin = fixed(axis + 4)
                wghtMax = fixed(axis + 12)
            }
            if (wghtIndex < 0) return@use WeightInfo(null, emptyList(), emptyMap())
            val range = continuousWeightRange(wghtMin, wghtMax)
            val instanceCount = u16(fvar + 12)
            val instanceSize = u16(fvar + 14)
            val instancesStart = fvar + axesOffset + axisCount.toLong() * axisSize
            val instances = mutableListOf<RawWeightInstance>()
            if (instanceCount > 0 && instanceSize >= 4 + axisCount * 4) {
                for (i in 0 until instanceCount) {
                    // Instance record: subfamilyNameID(2) flags(2) coordinates(axisCount * 4).
                    val instance = instancesStart + i.toLong() * instanceSize
                    val weight = fixed(instance + 4 + wghtIndex * 4L).roundToInt()
                    instances += RawWeightInstance(weight, u16(instance))
                }
            }
            WeightInfo(range, instances, readNameRecords(raf, name, instances.mapTo(mutableSetOf()) { it.nameId }))
        }
    }.getOrNull()

    /**
     * Reads only the `name` records the fvar instances refer to. Platform 0/3 strings are UTF-16BE;
     * Macintosh strings are single-byte (the instance labels we care about are ASCII anyway).
     */
    private fun readNameRecords(
        raf: RandomAccessFile,
        table: Long,
        ids: Set<Int>,
    ): Map<Int, List<NameRecord>> = runCatching {
        if (table < 0 || ids.isEmpty()) return@runCatching emptyMap()
        fun u16(at: Long): Int {
            raf.seek(at)
            return (raf.read() shl 8) or raf.read()
        }
        val count = u16(table + 2)
        val storage = table + u16(table + 4)
        val names = mutableMapOf<Int, MutableList<NameRecord>>()
        for (i in 0 until count) {
            val record = table + 6 + i * 12L
            val platform = u16(record)
            val language = u16(record + 4)
            val nameId = u16(record + 6)
            if (nameId !in ids) continue
            val length = u16(record + 8)
            val offset = u16(record + 10)
            if (length <= 0) continue
            val bytes = ByteArray(length)
            raf.seek(storage + offset)
            raf.readFully(bytes)
            val text = when (platform) {
                0, 3 -> bytes.toString(Charsets.UTF_16BE)
                1 -> bytes.toString(Charsets.ISO_8859_1)
                else -> null
            }?.trim('\u0000', ' ', '\n', '\r')
            if (!text.isNullOrEmpty()) {
                names.getOrPut(nameId) { mutableListOf() } += NameRecord(platform, language, text)
            }
        }
        names
    }.getOrDefault(emptyMap())

    /**
     * Picks the app language's name when the font has one, then English, then any other record.
     * Platform 3 (Windows) is preferred over platform 0 (Unicode) and platform 1 (Macintosh).
     */
    private fun selectName(records: List<NameRecord>, pack: String): String? {
        if (records.isEmpty()) return null
        val language = pack.lowercase(Locale.ROOT)
        return records.minByOrNull { nameScore(it, language) }?.text
    }

    private fun nameScore(record: NameRecord, pack: String): Int {
        val mac = record.platform == 1
        val (exact, generic) = when {
            pack.startsWith("zh-cn") || pack.startsWith("zh-hans") ->
                if (mac) 33 to 33 else 0x0804 to 0x0004
            pack.startsWith("zh-tw") || pack.startsWith("zh-hk") || pack.startsWith("zh-hant") ->
                if (mac) 19 to 19 else 0x0404 to 0x0004
            pack.startsWith("ja") -> if (mac) 11 to 11 else 0x0411 to 0x0011
            else -> if (mac) 0 to 0 else 0x0409 to 0x0009
        }
        val english = if (mac) 0 else 0x0409
        val languageScore = when (record.language) {
            exact -> 0
            generic -> 1
            english -> 2
            else -> 3
        }
        val platformScore = when (record.platform) {
            3 -> 0
            0 -> 2
            1 -> 4
            else -> 6
        }
        return languageScore * 10 + platformScore
    }

    /**
     * The weight a UI slot asks for after [baseWeight] shifts the whole ladder. 400 stays the
     * regular slot, so a lower base lightens body text while titles remain heavier.
     *
     * [availableMax] is the font's top `wght`. A narrow variable font (many stop at 700) would
     * otherwise pin the title at its maximum for every slider value above 300, so the black slot's
     * extra step shrinks to fit the range. At 400 the resulting target still equals the font's
     * previous top weight, so the default look does not change.
     */
    private fun shiftedWeight(
        weight: Int,
        baseWeight: Int,
        availableMax: Int = MAX_WEIGHT,
        scale: Float = 1f,
    ): Int {
        val offset = if (weight == FontWeight.Black.weight) {
            (availableMax - DEFAULT_WEIGHT).coerceIn(300, 500)
        } else {
            weight - DEFAULT_WEIGHT
        }
        return (baseWeight + (offset * scale).roundToInt()).coerceIn(MIN_WEIGHT, MAX_WEIGHT)
    }

    /**
     * Below 400 the whole ladder contracts toward the chosen base: titles stay heavier than body
     * text but actually follow the slider, instead of sitting on the font's top weight for every
     * value. At 400 and above the stock offsets stay untouched.
     */
    private fun ladderScale(baseWeight: Int): Float =
        if (baseWeight < DEFAULT_WEIGHT) baseWeight.toFloat() / DEFAULT_WEIGHT else 1f

    /** The range the downloaded serif declares; used until its header can be read. */
    val SERIF_WEIGHT_RANGE = 250..900

    /**
     * Turns a font's raw `wght` range into the integers the slider may show, or null when the
     * range cannot offer even one step. Bounds are rounded inward so the slider never claims a
     * weight the font cannot draw.
     */
    internal fun continuousWeightRange(min: Float, max: Float): IntRange? {
        if (!min.isFinite() || !max.isFinite()) return null
        val start = ceil(min).toInt().coerceIn(MIN_WEIGHT, MAX_WEIGHT)
        val end = floor(max).toInt().coerceIn(MIN_WEIGHT, MAX_WEIGHT)
        return if (start < end) start..end else null
    }

    // Both caches below are read during composition (main) and invalidated from download/import
    // coroutines (IO); every access goes through this lock so no thread sees a torn cache entry.
    private val CacheLock = Any()

    private val _revision = MutableStateFlow(0)
    /** Bumped whenever font files change so Compose can reload the cached family. */
    val revision: StateFlow<Int> = _revision.asStateFlow()
    private fun invalidateFamilyCache() {
        synchronized(CacheLock) {
            cachedChoice = -1
            cachedInfoFile = null
            cachedInfoStamp = Long.MIN_VALUE
            cachedInfo = null
        }
        _revision.value += 1
    }

    private var cachedInfoFile: File? = null
    private var cachedInfoStamp = Long.MIN_VALUE
    private var cachedInfo: WeightInfo? = null

    private fun weightInfo(file: File): WeightInfo? = synchronized(CacheLock) {
        // The slider writes on every step while dragging; read the font header only when the file
        // itself changes instead of on each prefs write.
        val stamp = file.length() xor file.lastModified()
        if (file == cachedInfoFile && stamp == cachedInfoStamp) return@synchronized cachedInfo
        val info = readWeightInfo(file)
        cachedInfoFile = file
        cachedInfoStamp = stamp
        cachedInfo = info
        info
    }

    /** The slider range a custom file can actually draw, or null when it has a single face. */
    fun customWeightRange(file: File): IntRange? = weightInfo(file)?.range

    /**
     * The font's own named instances that fall inside the slider range, ordered by weight. The
     * names are localised to the app language when the font carries that translation.
     */
    fun customWeightInstances(file: File): List<WeightInstance> {
        val info = weightInfo(file) ?: return emptyList()
        val range = info.range ?: return emptyList()
        val pack = Locale.getDefault().toLanguageTag().ifEmpty { "en" }
        return info.instances
            .filter { it.weight in range }
            .sortedBy { it.weight }
            .map { WeightInstance(it.weight, info.names[it.nameId]?.let { names -> selectName(names, pack) }) }
            .distinctBy { it.weight }
    }

    /**
     * The label of the named instance at or below [weight]. This follows the font's own ladder:
     * 437 in a font whose faces are 380 Medium and 450 Demibold reads "Medium", and 460 reads
     * "Demibold". Below the first instance the first name is used; above the last, the last one.
     */
    fun weightInstanceName(instances: List<WeightInstance>, weight: Int): String? {
        if (instances.isEmpty()) return null
        val ordered = instances.sortedBy { it.weight }
        val chosen = ordered.lastOrNull { it.weight <= weight && !it.name.isNullOrBlank() }
            ?: ordered.firstOrNull { !it.name.isNullOrBlank() }
            ?: ordered.lastOrNull { it.weight <= weight }
            ?: ordered.first()
        return chosen.name
    }

    /** The slider range for [choice], or null when the slider should stay disabled. */
    fun weightRange(context: Context, choice: Int): IntRange? = when (choice) {
        DOWNLOADED_SERIF -> if (serifDownloaded(context)) {
            customWeightRange(serifFile(context)) ?: SERIF_WEIGHT_RANGE
        } else {
            null
        }
        CUSTOM -> customWeightRange(customFile(context))
        else -> null
    }

    /**
     * The standard 100-step name closest to [weight], used only for the right-hand label.
     */
    fun nearestStandardWeight(choice: Int, weight: Int): Int {
        val clamped = weight.coerceIn(MIN_WEIGHT, MAX_WEIGHT)
        return ((clamped + 50) / 100 * 100).coerceIn(MIN_WEIGHT, MAX_WEIGHT)
    }

    /**
     * True when [file] has no usable `wght` ladder, so the weight slider has nothing to move and is
     * disabled instead of pretending to change the outline.
     */
    fun isSingleWeight(file: File): Boolean = customWeightRange(file) == null

    /**
     * True when [file] cannot draw one of [UiWeights] after the chosen [baseWeight] shift: a static
     * file only has its default face, and a variable one may stop short. The UI then synthesises the
     * missing weights, which is what the notice warns about.
     */
    fun lacksUiWeights(file: File, baseWeight: Int = DEFAULT_WEIGHT): Boolean {
        val range = customWeightRange(file) ?: return true
        val clampedBase = baseWeight.coerceIn(range)
        val availableMax = range.last
        return UiWeights.any {
            shiftedWeight(it.weight, clampedBase, availableMax, ladderScale(clampedBase)) !in range
        }
    }

    /** Removes the downloaded serif file so the option offers a fresh download again. */
    fun deleteSerif(context: Context) {
        val file = serifFile(context)
        file.delete()
        File(file.parentFile, file.name + ".part").delete()
        invalidateFamilyCache()
    }

    /**
     * A variable font gets one instance per UI weight, shifted by [baseWeight], so bold text stays
     * bold while the whole ladder moves. A static file only has one face, so it becomes the base.
     */
    private fun customFamily(file: File, baseWeight: Int): FontFamily {
        val range = customWeightRange(file)
        if (range != null) {
            return FontFamily(
                UiWeights.map { weight ->
                    val target = shiftedWeight(
                        weight.weight, baseWeight, range.last, ladderScale(baseWeight),
                    ).coerceIn(range.first, range.last)
                    Font(
                        file,
                        weight = weight,
                        variationSettings = FontVariation.Settings(FontVariation.weight(target)),
                    )
                },
            )
        }
        return FontFamily(Font(file, weight = FontWeight(baseWeight.coerceIn(MIN_WEIGHT, MAX_WEIGHT))))
    }

    private var cachedChoice = -1
    private var cachedWeight = DEFAULT_WEIGHT
    private var cachedStamp = Long.MIN_VALUE
    private var cachedFamily: FontFamily? = null

    /**
     * The family for [choice], or null when the system font should stay in use (including a choice
     * whose files are missing, so a wiped storage falls back instead of rendering tofu).
     */
    fun load(context: Context, choice: Int, baseWeight: Int = DEFAULT_WEIGHT): FontFamily? {
        // Clamp onto the chosen font's real ladder: a narrow variable font must not be handed a
        // weight it cannot draw.
        val weight = when (choice) {
            DOWNLOADED_SERIF -> baseWeight.coerceIn(SERIF_WEIGHT_RANGE)
            CUSTOM -> customWeightRange(customFile(context))?.let { baseWeight.coerceIn(it) }
                ?: DEFAULT_WEIGHT
            else -> baseWeight.coerceIn(MIN_WEIGHT, MAX_WEIGHT)
        }
        val files = when (choice) {
            DOWNLOADED_SERIF -> listOf(serifFile(context))
            CUSTOM -> listOf(customFile(context))
            else -> return null
        }
        val stamp = files.fold(0L) { acc, file -> (acc * 31 + file.length()) xor file.lastModified() }
        synchronized(CacheLock) {
            if (choice == cachedChoice && weight == cachedWeight && stamp == cachedStamp) return cachedFamily
            val family = runCatching {
                when (choice) {
                    DOWNLOADED_SERIF ->
                        if (isUsableSerif(files[0])) customFamily(files[0], weight) else null
                    else -> if (!isUsableCustom(files[0])) null else customFamily(files[0], weight)
                }
            }.getOrNull()
            cachedChoice = choice
            cachedWeight = weight
            cachedStamp = stamp
            cachedFamily = family
            return family
        }
    }

    /**
     * Downloads the serif variable font, reporting 0..1 on the main thread. Simplified Chinese
     * starts from Gitee and falls back to GitHub; other languages start from GitHub and fall back
     * to Gitee.
     */
    suspend fun downloadSerif(context: Context, onProgress: (Float) -> Unit) {
        withContext(Dispatchers.IO) {
            val target = serifFile(context)
            if (isUsableSerif(target)) return@withContext
            val urls = serifUrls()
            val report: suspend (Float) -> Unit = { value ->
                // Report on the main thread; the callback writes Compose state.
                withContext(Dispatchers.Main) { onProgress(value) }
            }
            var lastPercent = -1
            downloadFile(
                urls = urls,
                target = target,
                onAttempt = {
                    lastPercent = -1
                    report(0f)
                },
            ) { fraction ->
                val percent = (fraction * 100).toInt()
                if (percent != lastPercent) {
                    lastPercent = percent
                    report(fraction)
                }
            }
            // The cache must not keep serving an older family after the new file lands.
            invalidateFamilyCache()
        }
    }

    /**
     * Copies [uri] into the app's storage, replacing the previous custom font only once the new
     * file is a readable font. Throws [FontTooLarge] when the source is unreasonably big.
     */
    suspend fun importCustom(context: Context, uri: Uri) {
        withContext(Dispatchers.IO) {
            val temp = File(directory(context), "custom-font.part")
            temp.delete()
            try {
                val input = context.contentResolver.openInputStream(uri)
                    ?: throw IOException("no stream for $uri")
                input.use { source ->
                    temp.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var written = 0L
                        while (true) {
                            ensureActive()
                            val read = source.read(buffer)
                            if (read < 0) break
                            written += read
                            if (written > MAX_CUSTOM_BYTES) throw FontTooLarge()
                            output.write(buffer, 0, read)
                        }
                    }
                }
                if (temp.length() < MIN_CUSTOM_BYTES) throw IOException("font file too small")
                // Parsing here keeps a non-font file from replacing a working one.
                Typeface.createFromFile(temp)
                if (!temp.renameTo(customFile(context))) throw IOException("cannot store font")
                invalidateFamilyCache()
            } finally {
                temp.delete()
            }
        }
    }

    class FontTooLarge : IOException("font file too large")

    private suspend fun downloadFile(
        urls: List<String>,
        target: File,
        onAttempt: suspend () -> Unit,
        onProgress: suspend (Float) -> Unit,
    ) {
        val temp = File(target.parentFile, target.name + ".part")
        var last: IOException? = null
        for (url in urls) {
            try {
                temp.delete()
                onAttempt()
                val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 20_000
                    readTimeout = 60_000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "Tally")
                }
                try {
                    if (connection.responseCode !in 200..299) throw IOException("HTTP ${connection.responseCode}")
                    val total = connection.contentLengthLong
                    connection.inputStream.use { input ->
                        temp.outputStream().use { output ->
                            val buffer = ByteArray(64 * 1024)
                            var written = 0L
                            while (true) {
                                coroutineContext.ensureActive()
                                val read = input.read(buffer)
                                if (read < 0) break
                                output.write(buffer, 0, read)
                                written += read
                                if (total > 0) onProgress((written.toFloat() / total).coerceIn(0f, 1f))
                            }
                            if (written != SERIF_BYTES) throw IOException("short font file")
                            if (total > 0 && written < total) throw IOException("truncated font file")
                        }
                    }
                } finally {
                    connection.disconnect()
                }
                // The release asset is published with a mismatched loca flag; fix it before the
                // typeface is built so the first launch after downloading is not all tofu.
                repairLocaFormat(temp)
                Typeface.createFromFile(temp)
                if (!temp.renameTo(target)) throw IOException("cannot store font")
                return
            } catch (cancelled: CancellationException) {
                temp.delete()
                throw cancelled
            } catch (error: IOException) {
                Log.w("AppFonts", "serif download failed via $url", error)
                last = error
                temp.delete()
            } catch (error: RuntimeException) {
                // Typeface.createFromFile throws unchecked exceptions for non-font payloads, which
                // is what an intercepting page (a captive portal, for example) returns.
                Log.w("AppFonts", "serif payload invalid via $url", error)
                last = IOException("invalid font file", error)
                temp.delete()
            }
        }
        throw last ?: IOException("download failed")
    }
}
