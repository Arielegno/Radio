package com.hilo.lector.text

/**
 * Convierte texto con líneas partidas (PDF, fotos, texto copiado) en párrafos
 * que se leen de corrido. Los títulos se marcan con "# " al inicio.
 */
object TextTools {
    private val TERM = Regex("[.!?…:»\"”)\\]]$")
    private val WS = com.hilo.lector.text.WS_RX
    private val TRAIL_WS = Regex("[ \\t]+\\n")
    private val TWO_LETTERS = Regex("\\p{L}{2}")
    private val JUNK = Regex("^[^\\p{L}]{0,6}$")
    private val LOWER_START = Regex("^[a-záéíóúñü]")
    private val HYPHEN_END = Regex("\\p{L}-$")
    private val LOWER_ANY_START = Regex("^\\p{Ll}")
    private val NEW_PARA_START = Regex("^[\\p{Lu}¿¡\"“«—–\\-]")
    private val HEADING_MD = Regex("^#+\\s*")
    private val HYPHEN_BREAK = Regex("\\p{L}-\\n\\p{Ll}")
    private val BLANK_LINES = Regex("\\n\\s*\\n")
    private val DIGITS = Regex("\\d+")

    fun cleanRaw(t: String): String = t
        .replace("\r", "")
        .replace("­", "")
        .replace("ﬁ", "fi")
        .replace("ﬂ", "fl")
        .replace("\u000c", "\n\n")
        .replace(TRAIL_WS, "\n")

    /** Une líneas cortadas y palabras partidas con guion ("socio-" + "logía"). */
    fun reflow(raw: String): List<String> {
        val all = cleanRaw(raw).split("\n").map { it.replace(WS, " ").trim() }
        // Quita números de página y restos sueltos
        val lines = all.filter { x ->
            x.isEmpty() || x.startsWith("# ") || TWO_LETTERS.containsMatchIn(x) || !JUNK.matches(x)
        }
        val lens = lines.filter { it.length > 20 }.map { it.length }.sorted()
        val med = if (lens.isNotEmpty()) lens[(lens.size * 0.6).toInt().coerceAtMost(lens.size - 1)] else 60

        val out = mutableListOf<String>()
        val cur = StringBuilder()
        fun flush() {
            val s = cur.toString().trim()
            if (s.isNotEmpty()) out.add(s)
            cur.setLength(0)
        }

        for (i in lines.indices) {
            val ln = lines[i]
            if (ln.startsWith("# ")) { flush(); out.add(ln); continue }
            if (ln.isEmpty()) {
                // Línea en blanco: corta el párrafo salvo que la frase continúe (cambio de página)
                var nx = ""
                for (j in i + 1 until lines.size) if (lines[j].isNotEmpty()) { nx = lines[j]; break }
                if (cur.isNotEmpty() && !TERM.containsMatchIn(cur) && LOWER_START.containsMatchIn(nx)) continue
                flush(); continue
            }
            if (cur.isNotEmpty()) {
                if (HYPHEN_END.containsMatchIn(cur) && LOWER_ANY_START.containsMatchIn(ln)) {
                    cur.setLength(cur.length - 1)
                    cur.append(ln)
                } else {
                    cur.append(' ').append(ln)
                }
            } else {
                cur.append(ln)
            }
            val nx = lines.getOrElse(i + 1) { "" }
            if (TERM.containsMatchIn(ln) && ln.length < med * 0.8 &&
                (nx.isEmpty() || NEW_PARA_START.containsMatchIn(nx))
            ) flush()
        }
        flush()
        return out
    }

    /** Párrafos separados por línea en blanco (o por salto simple si no hay). */
    fun textToParas(t: String): List<String> {
        val c = t.replace("\r", "")
        var ps = c.split(BLANK_LINES)
        if (ps.size < 3) ps = c.split("\n")
        return ps.map { it.replace(WS, " ").trim() }
            .filter { it.isNotEmpty() }
            .map { if (it.startsWith("#")) it.replace(HEADING_MD, "# ") else it }
    }

    /** ¿Parece texto con líneas de ancho fijo (copiado de un PDF)? */
    fun isWrapped(t: String): Boolean {
        val ls = cleanRaw(t).split("\n").map { it.trim() }.filter { it.isNotEmpty() }
        if (ls.size < 4) return false
        val lens = ls.map { it.length }.sorted()
        val med = lens[lens.size / 2]
        if (med > 140) return false
        val near = ls.count { it.length >= med * 0.7 && it.length <= med * 1.25 }
        val blanks = BLANK_LINES.findAll(t).count()
        return near.toFloat() / ls.size > 0.55f && blanks < ls.size * 0.5f
    }

    fun smartParas(t: String): List<String> =
        if (isWrapped(t) || HYPHEN_BREAK.containsMatchIn(t)) reflow(t) else textToParas(t)

    /** Quita encabezados o pies que se repiten en muchas páginas (título del libro, capítulo). */
    fun stripRepeats(pages: List<String>): List<String> {
        if (pages.size < 3) return pages
        fun norm(x: String) = x.lowercase().replace(DIGITS, "").replace(WS, " ").trim()
        fun edges(t: String): Pair<List<String>, Set<Int>> {
            val ls = t.split("\n")
            val ix = ls.indices.filter { ls[it].isNotBlank() }
            return ls to (ix.take(2) + ix.takeLast(2)).toSet()
        }
        val count = HashMap<String, Int>()
        for (p in pages) {
            val (ls, ix) = edges(p)
            ix.map { norm(ls[it]) }.filter { it.length > 2 }.toSet().forEach { count[it] = (count[it] ?: 0) + 1 }
        }
        val minHits = maxOf(3, (pages.size * 0.3f).toInt())
        val rep = count.filterValues { it >= minHits }.keys
        if (rep.isEmpty()) return pages
        return pages.map { p ->
            val (ls, ix) = edges(p)
            val kill = ix.filter { norm(ls[it]) in rep }.toSet()
            ls.filterIndexed { i, _ -> i !in kill }.joinToString("\n")
        }
    }

    // ---------- letras separadas ----------

    /**
     * Une las palabras de una línea de PDF. Algunos escaneos traen la capa de texto con espacios dentro
     * de las palabras («d e l sistem a económ ico»): ahí los huecos chicos son dentro de la palabra
     * y los grandes, entre palabras.
     */
    fun joinLine(parts: List<String>, gaps: List<Float>, h: Float): String {
        if (parts.size < 6 || gaps.size != parts.size - 1) return parts.joinToString(" ")
        // Pedazos de 1 o 2 letras que no son palabras («d», «l», «m», «ra»): en un texto normal casi no hay
        val frags = parts.count { p -> p.count { it.isLetter() } in 1..2 && p.lowercase().trim { !it.isLetter() } !in SHORT_OK }
        if (frags < parts.size * 0.2f) return parts.joinToString(" ")
        val g = gaps.filter { it > -h }.sorted()
        if (g.size < 4) return parts.joinToString(" ")
        // El salto más grande entre huecos ordenados separa «dentro de la palabra» de «entre palabras»
        var cut = -1f; var best = 0f
        for (i in 0 until g.size - 1) {
            val jump = g[i + 1] - g[i]
            if (jump > best) { best = jump; cut = (g[i] + g[i + 1]) / 2f }
        }
        if (best < h * 0.08f) return parts.joinToString(" ")
        val sb = StringBuilder(parts[0])
        for (i in 1 until parts.size) {
            if (gaps[i - 1] > cut) sb.append(' ')
            sb.append(parts[i])
        }
        return sb.toString()
    }

    /** Palabras cortas de verdad (no pedazos de palabra). */
    private val SHORT_OK = ("a e o u y de la el en un se lo su no es al le me mi te tu ya si sí ni yo él tú va ve da dé ha he os ir fe " +
        "las los del una con por que qué sus les mas más muy hay son fue era sin ser dos uno han sea así vez tan ese esa eso hoy ley fin luz paz red mal ver dar " +
        "the of to in is it on at as by an or be we he").split(' ').toHashSet()
    private val TOKEN = Regex("\\S+")
    private val EDGE_PUNCT = Regex("^([¿¡(«“\"']*)(.*?)([.,;:!?)»”\"'…]*)$")

    /**
     * Capa de texto de un escaneo con espacios dentro de las palabras («p a ra», «sistem a», «económ ico»).
     * Se unen los pedazos cuando juntos forman una palabra que el mismo libro trae entera en otras partes.
     * Solo se aplica si el texto tiene muchos pedazos sueltos.
     */
    fun fixSpaced(paras: List<String>): List<String> {
        val counts = HashMap<String, Int>()
        var tokens = 0; var frags = 0
        for (p in paras) for (m in TOKEN.findAll(p)) {
            val w = m.value.trim { !it.isLetter() }.lowercase()
            if (w.isEmpty() || !w.all { it.isLetter() }) continue
            tokens++
            counts[w] = (counts[w] ?: 0) + 1
            if (w.length <= 2 && w !in SHORT_OK) frags++
        }
        if (tokens < 500 || frags < tokens * 0.015f) return paras
        fun c(w: String) = counts[w] ?: 0
        return paras.map { p ->
            if (p.startsWith("# ")) return@map "# " + fixLine(p.substring(2), counts, ::c)
            fixLine(p, counts, ::c)
        }
    }

    /**
     * Elige cómo unir los pedazos de una línea con un modelo simple de palabras: cada palabra «cuesta»
     * menos cuanto más aparece en el libro. «sistem a» → «sistema» (aparece entero), pero
     * «d e crecimiento» → «de crecimiento» y no «decrecimiento» (que casi no aparece).
     */
    private fun fixLine(p: String, counts: Map<String, Int>, c: (String) -> Int): String {
        val toks = p.split(' ').filter { it.isNotEmpty() }
        if (toks.size < 2) return p
        val total = counts.values.sum().toDouble().coerceAtLeast(1.0)
        fun cost(core: String): Double = -Math.log((c(core.lowercase()) + 0.05) / total)
        val parts = toks.map { EDGE_PUNCT.matchEntire(it) }
        val n = toks.size
        val best = DoubleArray(n + 1) { Double.MAX_VALUE }
        val back = IntArray(n + 1)
        best[0] = 0.0
        for (i in 1..n) {
            for (k in 1..minOf(5, i)) {
                val from = i - k
                if (best[from] == Double.MAX_VALUE) continue
                val c0 = if (k == 1) {
                    val core = parts[from]?.groupValues?.get(2).orEmpty()
                    if (core.isNotEmpty() && core.all { it.isLetter() }) cost(core) else 0.0
                } else {
                    val ps = parts.subList(from, i)
                    if (ps.any { it == null }) continue
                    val cores = ps.map { it!!.groupValues[2] }
                    if (cores.any { w -> w.isEmpty() || !w.all { it.isLetter() } }) continue
                    // Solo la primera pieza puede abrir signos y solo la última cerrarlos
                    if (ps.dropLast(1).any { it!!.groupValues[3].isNotEmpty() } || ps.drop(1).any { it!!.groupValues[1].isNotEmpty() }) continue
                    // Una mayúscula en medio no es parte de la palabra («la Unión»)
                    if (cores.drop(1).any { it.first().isUpperCase() }) continue
                    // Si todos los pedazos son palabras de verdad («y de las»), no se unen
                    if (cores.all { it.lowercase() in SHORT_OK }) continue
                    val m = cores.joinToString("")
                    if (c(m.lowercase()) < 2) continue
                    // Unir tiene un costo: solo gana si la palabra entera es bastante más común que los pedazos
                    cost(m) + (k - 1) * 2.5
                }
                val v = best[from] + c0
                if (v < best[i]) { best[i] = v; back[i] = k }
            }
        }
        val out = ArrayList<String>()
        var i = n
        while (i > 0) {
            val k = back[i].coerceAtLeast(1)
            val ps = parts.subList(i - k, i)
            out.add(
                if (k == 1) toks[i - 1]
                else ps.first()!!.groupValues[1] + ps.joinToString("") { it!!.groupValues[2] } + ps.last()!!.groupValues[3]
            )
            i -= k
        }
        out.reverse()
        return out.joinToString(" ")
    }

    // ---------- títulos de las páginas de un PDF ----------

    /** Una línea de una página de PDF con su posición vertical (de 0 a 1). */
    class PageLine(val text: String, val top: Float, val bottom: Float)

    private val NOT_HEADING_CHARS = Regex("[=<>|{}\\[\\]]")
    private val LETTER = Regex("\\p{L}")

    /** ¿Puede ser un título? Descarta restos de OCR («eS O >. Xx»), números sueltos y oraciones. */
    private fun headingOk(g: String, next: String?): Boolean {
        val letters = LETTER.findAll(g).count()
        if (letters < 4 || letters < g.count { !it.isWhitespace() } * 0.6) return false
        if (NOT_HEADING_CHARS.containsMatchIn(g)) return false
        val toks = g.split(WS).filter { it.isNotEmpty() }
        if (toks.none { t -> t.count { it.isLetter() } >= 4 }) return false
        if (toks.sumOf { it.length }.toFloat() / toks.size < 2.6f) return false
        if (g.length > 130) return false                                   // varias líneas grandes: es texto, no un título
        if (LOWER_ANY_START.containsMatchIn(g)) return false              // sigue una oración de la página anterior
        if (g.endsWith("-")) return false                                   // la primera línea de un párrafo, cortada
        if (g.endsWith(".") && toks.size >= 5) return false                   // una oración destacada, no un título
        // «Las lecturas concretas son aquellas que» + «se hacen…»: es el comienzo del párrafo en letra grande
        if (next != null && LOWER_START.containsMatchIn(next) && !TERM.containsMatchIn(g) && toks.size >= 4) return false
        return true
    }

    /**
     * Texto de una página: marca como título («# ») lo que tiene letra bastante más grande que el resto,
     * une los títulos de varias líneas y descarta el texto vertical que el PDF entrega partido en pedacitos.
     */
    fun pageText(lines: List<PageLine>): String {
        var ls = lines.filter { it.text.isNotBlank() }
        // Texto girado: decenas de «líneas» de 1 a 4 letras («Se», «mu», «est», «ra t»…)
        val tiny = ls.count { it.text.trim().length <= 4 }
        if (tiny >= 8 && tiny >= ls.size * 0.25f) ls = ls.filter { it.text.trim().length > 4 }
        val hs = ls.map { it.bottom - it.top }.sorted()
        val med = if (hs.isEmpty()) 0f else hs[hs.size / 2]
        fun big(l: PageLine) = ls.size > 3 && med > 0f && (l.bottom - l.top) > med * 1.35f && l.text.length < 90
        val out = ArrayList<String>()
        var i = 0
        while (i < ls.size) {
            if (!big(ls[i])) { out.add(ls[i].text); i++; continue }
            // Un título de varias líneas: líneas grandes seguidas y pegadas
            var j = i + 1
            val sb = StringBuilder(ls[i].text.trim())
            while (j < ls.size && big(ls[j]) && ls[j].top - ls[j - 1].bottom < (ls[j - 1].bottom - ls[j - 1].top) * 0.9f && sb.length < 160) {
                val t = ls[j].text.trim()
                if (HYPHEN_END.containsMatchIn(sb) && LOWER_ANY_START.containsMatchIn(t)) { sb.setLength(sb.length - 1); sb.append(t) } else sb.append(' ').append(t)
                j++
            }
            val g = sb.toString()
            if (headingOk(g, ls.getOrNull(j)?.text?.trim())) out.add("# $g") else for (k in i until j) out.add(ls[k].text)
            i = j
        }
        return out.joinToString("\n")
    }

    // ---------- párrafos de EPUB, MOBI, Word… ----------

    private val BOILER = Regex("Internet Archive|hocr-to-epub|produced in EPUB format|Z-Library|z-lib\\.", RegexOption.IGNORE_CASE)
    private val SENT_END = Regex("(?<=[.!?…])[»”\"')\\]]*\\s+(?=[\\p{Lu}¿¡«“\"(\\d—–-])")

    /**
     * Arregla los párrafos de un libro digital mal armado (muchos salen de escanear el libro):
     * une los párrafos cortados al cambiar de página, parte los párrafos de una página entera
     * y, si el libro no marca sus capítulos, los busca con el índice.
     */
    fun tidy(paras: List<String>): List<String> {
        if (paras.isEmpty()) return paras
        // Avisos del que digitalizó el libro, al principio
        var ps = paras.filterIndexed { i, p -> !(i < 10 && p.length < 600 && BOILER.containsMatchIn(p)) }
        // Párrafo cortado: no termina la frase y el siguiente sigue en minúscula
        val merged = ArrayList<String>(ps.size)
        for (p in ps) {
            val last = merged.lastOrNull()
            if (last != null && !last.startsWith("# ") && !p.startsWith("# ") && !TERM.containsMatchIn(last) && LOWER_ANY_START.containsMatchIn(p) && last.length + p.length < 6000) {
                merged[merged.size - 1] = if (HYPHEN_END.containsMatchIn(last)) last.dropLast(1) + p else "$last $p"
            } else merged.add(p)
        }
        // Un párrafo de 3.000 letras cansa y estorba al análisis: se parte entre oraciones
        ps = merged.flatMap { p -> if (p.length <= 1800 || p.startsWith("# ")) listOf(p) else splitLong(p) }
        return tocHeadings(ps)
    }

    private fun splitLong(p: String): List<String> {
        val sents = p.split(SENT_END)
        if (sents.size < 3) return listOf(p)
        val out = ArrayList<String>()
        val cur = StringBuilder()
        for (s in sents) {
            if (cur.length > 700) { out.add(cur.toString().trim()); cur.setLength(0) }
            if (cur.isNotEmpty()) cur.append(' ')
            cur.append(s)
        }
        if (cur.isNotBlank()) {
            if (cur.length < 200 && out.isNotEmpty()) out[out.size - 1] = out.last() + " " + cur.toString().trim() else out.add(cur.toString().trim())
        }
        return out
    }

    private val TOC_LINE = Regex("^(.{3,90}?)[\\s.·…_]*\\s(\\d{1,4})$")
    private val TOC_PREFIX = Regex("^(?:[•·▪●\\-–—*]\\s*)?(?:(?:cap[ií]tulo|parte|secci[oó]n|chapter|part)\\s+)?(?:(?-i:[IVXLC]{1,6})|\\d{1,3})?[.)\\-–:]?\\s+", RegexOption.IGNORE_CASE)

    /** El título sin numeración ni viñeta, para comparar el índice con el texto. */
    fun titleKey(t: String): String {
        var x = t.trim().removePrefix("# ")
        x = TOC_PREFIX.replaceFirst(x, "")
        return Analyzer.plain(x.lowercase()).filter { it.isLetterOrDigit() || it == ' ' }.replace(WS, " ").trim()
    }

    /** Si el libro casi no marca títulos pero trae un índice con páginas, marca como título lo que coincide con el índice. */
    fun tocHeadings(paras: List<String>): List<String> {
        val heads = paras.count { it.startsWith("# ") }
        if (heads >= maxOf(4, paras.size / 150)) return paras
        val scan = minOf(paras.size, 400)
        val tocIdx = (0 until scan).filter { i -> paras[i].length < 110 && TOC_LINE.matches(paras[i].trim()) }
        if (tocIdx.size < 4) return paras
        // Las líneas del índice tienen que estar juntas (no números sueltos repartidos por el texto)
        val first = tocIdx.first()
        val block = tocIdx.takeWhile { it - first < tocIdx.size * 3 + 10 }
        if (block.size < 4) return paras
        val keys = block.mapNotNull { TOC_LINE.find(paras[it].trim())?.groupValues?.get(1)?.let(::titleKey) }.filter { it.length >= 4 }.toHashSet()
        val end = block.last()
        val used = HashSet<String>()
        var marked = 0
        val out = paras.mapIndexed { i, p ->
            if (i <= end || p.length > 120 || p.startsWith("# ") || TOC_LINE.matches(p.trim())) return@mapIndexed p
            val k = titleKey(p)
            if (k in keys && used.add(k)) { marked++; "# " + p.trim().trimStart('•', '·', '▪', '●', ' ') } else p
        }
        return if (marked >= 3) out else paras
    }

    fun firstWords(t: String, n: Int = 6): String {
        val w = t.split(WS).filter { it.isNotEmpty() }
        return w.take(n).joinToString(" ") + if (w.size > n) "…" else ""
    }

    fun words(paras: List<String>): List<String> =
        paras.flatMap { p -> (if (p.startsWith("# ")) p.substring(2) else p).split(WS).filter { it.isNotEmpty() } }
}
