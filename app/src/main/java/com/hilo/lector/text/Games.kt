package com.hilo.lector.text

import kotlin.random.Random

/*
 * Juegos con tu propio texto.
 *
 * Por qué así y no «gimnasia cerebral»: los juegos de entrenamiento genérico (memoria de trabajo, reacción)
 * mejoran en el propio juego pero casi no pasan a leer mejor (Melby-Lervåg y Hulme 2016; Simons y otros 2016;
 * en TDAH, Schultz y otros 2025). Lo que sí ayuda a comprender y retener es practicar CON el material:
 *  - recordar sin mirar (práctica de recuperación: la técnica con más respaldo, Dunlosky y otros 2013; Adesope y otros 2017),
 *  - reconstruir cómo se organiza el texto (instrucción en estructura textual: efecto grande en comprensión, g ≈ 0,96 en
 *    estudiantes con dificultades),
 *  - buscar qué une dos ideas (como un mapa conceptual: mejora la retención, Nesbit y Adesope 2006),
 *  - explicar por qué (interrogación elaborativa y autoexplicación).
 * Para TDAH: rondas cortas, respuesta inmediata, puntos y niveles que se ajustan solos (en un ensayo de 2025 con niños
 * con TDAH, la misma práctica con esos elementos mejoró atención y lectura más que sin ellos).
 *
 * Todo sale del texto, sin inventar: cada reactivo guarda el párrafo de donde salió para volver a leerlo.
 */

/** Opción múltiple (o respuesta escrita en el nivel 3 de «La palabra que falta»). */
data class GChoice(
    val prompt: String,
    val options: List<String>,
    val answer: Int,
    val source: String,       // la oración original, completa
    val para: Int,
    val note: String = "",     // qué une, qué cambió… (se muestra al responder)
)

/** Ordenar: las piezas en su orden correcto (las fechas, si es una línea de tiempo). */
data class GOrder(val pieces: List<String>, val labels: List<String>, val para: Int)

/** Unir parejas: left[i] va con right[i]. */
data class GPairs(val left: List<String>, val right: List<String>, val paras: List<Int>)

/** Verdadero o falso: si es falso, qué palabra se cambió por cuál. */
data class GTrueFalse(val statement: String, val isTrue: Boolean, val original: String, val para: Int, val swapped: Pair<String, String>? = null)

/** Un juego del apartado. */
data class GameInfo(val key: String, val emoji: String, val title: String, val what: String, val why: String, val skill: String)

object Games {
    val ALL = listOf(
        GameInfo(
            "palabra", "🧩", "La palabra que falta", "Completa la idea con el concepto que falta.",
            "Recordar sin mirar es lo que más fija lo leído: cada vez que lo sacas de la memoria, el recuerdo se hace más fuerte.",
            "Retención",
        ),
        GameInfo(
            "orden", "🪜", "Ordena las ideas", "Las oraciones de un párrafo están mezcladas: ponlas en orden.",
            "Reconstruir el orden te obliga a ver cómo se encadena el texto: qué es idea principal, qué es causa, qué es ejemplo.",
            "Comprensión",
        ),
        GameInfo(
            "puente", "🌉", "Puentes entre ideas", "Elige la oración del texto que une dos conceptos.",
            "Buscar qué une dos ideas arma conexiones nuevas entre ellas, como cuando haces un mapa conceptual.",
            "Conexiones",
        ),
        GameInfo(
            "parejas", "🔗", "Concepto y definición", "Une cada concepto con lo que significa en tu texto.",
            "Relacionar el término con su definición, sin tenerla a la vista, es práctica de recuperación con el vocabulario clave.",
            "Retención",
        ),
        GameInfo(
            "vf", "⚡", "¿Verdadero o falso?", "Decide rápido si la frase dice lo mismo que el texto.",
            "Detectar el cambio de una palabra entrena la lectura atenta y frena la respuesta impulsiva: primero miras, después decides.",
            "Atención",
        ),
        GameInfo(
            "causa", "➡️", "Causa y efecto", "Une cada causa con lo que provoca.",
            "Entender qué produce qué es entender el texto. Las causas y efectos son una de las estructuras que más ayudan a comprender.",
            "Comprensión",
        ),
        GameInfo(
            "autor", "🗣️", "¿Quién lo dijo?", "Adivina qué autor está detrás de cada idea.",
            "Atar cada idea a su autor evita el error más común en los exámenes de teoría: mezclar quién dijo qué.",
            "Conexiones",
        ),
        GameInfo(
            "fechas", "⏳", "Ordena en el tiempo", "Pon los hechos del texto en orden cronológico.",
            "Ordenar en el tiempo arma el hilo de la historia: qué vino antes y qué fue respuesta a qué.",
            "Comprensión",
        ),
    )

    fun info(key: String) = ALL.first { it.key == key }

    /** Cuántos reactivos se pueden armar de cada juego con este texto (0 = no alcanza). */
    fun available(a: Analysis): Map<String, Int> = mapOf(
        "palabra" to clozePool(a).size,
        "orden" to orderPool(a, 3).size,
        "puente" to bridgePool(a).size,
        "parejas" to pairSource(a).size,
        "vf" to clozePool(a).size,
        "causa" to causePool(a).size,
        "autor" to authorPool(a).size,
        "fechas" to a.timeline.filter { it.para >= 0 }.distinctBy { it.year }.distinctBy { it.text }.size,
    )

    /** El mínimo para que el juego tenga sentido. */
    fun minimum(key: String) = when (key) {
        "orden" -> 1          // cada reactivo es un párrafo entero
        "puente" -> 2
        "fechas" -> 4
        else -> 3
    }

    // ---------- niveles ----------

    /** Sube con 80 % o más de aciertos; baja con menos de 50 %. Entre 1 y 3. */
    fun nextLevel(level: Int, correct: Int, total: Int): Int {
        if (total <= 0) return level
        val p = correct.toDouble() / total
        return when {
            p >= 0.8 -> (level + 1).coerceAtMost(3)
            p < 0.5 -> (level - 1).coerceAtLeast(1)
            else -> level
        }
    }

    // ---------- piezas comunes ----------

    private val SPACE = Regex("\\s+")
    private val YEARS = Regex("(?<!\\d)(1[0-9]{3}|20[0-9]{2})(?!\\d)")
    private val SIGNALS = Regex(
        "(?i)\\b(primero|en primer lugar|luego|después|finalmente|por último|además|sin embargo|no obstante|por lo tanto|por eso|en cambio|así|es decir|por ejemplo|en consecuencia|mientras que|por otra parte|de este modo)\\b"
    )

    /** Oraciones que sirven para jugar: ni muy cortas ni muy largas, que empiezan como oración. */
    internal fun good(s: Sent): Boolean {
        val t = s.text.trim()
        if (t.length !in 45..300) return false
        if (SPACE.findAll(t).count() < 6) return false
        val f = t.first()
        if (!(f.isUpperCase() || f == '¿' || f == '¡' || f == '«' || f == '"' || f == '“')) return false
        if (t.contains("http") || t.count { it.isDigit() } > 12) return false
        return true
    }

    internal fun wordRx(w: String) = Regex("(?<![\\p{L}\\p{N}])" + Regex.escape(w) + "(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE)

    /** Dónde aparece la palabra (o su plural) en la oración. */
    internal fun findWord(text: String, label: String): IntRange? {
        for (form in listOf(label, label + "s", label + "es")) wordRx(form).find(text)?.let { return it.range }
        return null
    }

    /** Conceptos que valen la pena: los más repetidos, de una palabra y de 4 letras o más. */
    private fun concepts(a: Analysis): List<Term> = a.terms.filter {
        !it.phrase && it.label.length >= 4 && !it.label.contains(' ') && it.label.any { c -> c.isLetter() } &&
            !(it.label.length > 1 && it.label.all { c -> !c.isLetter() || c.isUpperCase() })   // «ARTÍCULO», «TÍTULO»: encabezados
    }.take(160)

    /** Género que pide el artículo de antes («del» → masculino, «la» → femenino); 0 si no hay pista. */
    private fun genderBefore(text: String, range: IntRange): Int {
        val before = text.substring(0, range.first).trimEnd().substringAfterLast(' ').lowercase()
        return when (before) {
            "el", "del", "al", "un", "este", "ese", "aquel", "los", "unos", "estos", "esos", "nuestro", "dicho" -> 1
            "la", "una", "esta", "esa", "aquella", "las", "unas", "estas", "esas", "nuestra", "dicha" -> 2
            else -> 0
        }
    }

    /** Género probable de un sustantivo por su terminación. */
    private fun genderOf(w: String): Int {
        val l = w.lowercase().removeSuffix("es").removeSuffix("s")
        return when {
            Regex("(ción|sión|dad|tad|tud|umbre|ez|ie|isis)$").containsMatchIn(w.lowercase()) -> 2
            l in setOf("día", "dia", "mapa", "planeta", "idioma", "sistema", "tema", "problema", "programa", "clima") -> 1
            l.endsWith("a") && !l.endsWith("ma") -> 2
            l.endsWith("o") || l.endsWith("or") || l.endsWith("aje") || l.endsWith("ismo") -> 1
            else -> 0
        }
    }

    /** Plural o singular igual que la palabra del texto, para que la forma no delate la respuesta. */
    private fun likeForm(word: String, model: String): String {
        val mPl = model.endsWith("s", true)
        val wPl = word.endsWith("s", true)
        val w = when {
            mPl && !wPl -> when {
                word.endsWith("ión") -> word.dropLast(3) + "iones"
                word.last().lowercaseChar() in "aeiouáéíóú" -> word + "s"
                else -> word + "es"
            }
            !mPl && wPl -> if (word.endsWith("es") && word.length > 4 && word[word.length - 3].lowercaseChar() !in "aeiouáéíóú") word.dropLast(2) else word.dropLast(1)
            else -> word
        }
        return if (model.first().isUpperCase()) w.replaceFirstChar { it.uppercase() } else w
    }

    private fun clip(t: String, max: Int = 230): String = if (t.length <= max) t else t.take(max).substringBeforeLast(' ') + "…"

    // ---------- La palabra que falta ----------

    private data class ClozeSeed(val s: Sent, val term: Term, val range: IntRange)

    private fun clozePool(a: Analysis): List<ClozeSeed> {
        val cs = concepts(a)
        val byKey = cs.associateBy { it.key }
        val out = ArrayList<ClozeSeed>()
        val perTerm = HashMap<String, Int>()
        for (s in a.sentences) {
            if (!good(s)) continue
            val t = s.keys.mapNotNull { byKey[it] }.maxByOrNull { it.count } ?: continue
            if ((perTerm[t.key] ?: 0) >= 3) continue
            val r = findWord(s.text, t.label) ?: continue
            out.add(ClozeSeed(s, t, r)); perTerm[t.key] = (perTerm[t.key] ?: 0) + 1
            if (out.size >= 400) break
        }
        return out
    }

    /** Tipo de palabra por su terminación, para que el cambio no se note por la gramática. */
    private fun kind(w: String): Int {
        val l = w.lowercase()
        return when {
            w.first().isUpperCase() -> 9   // nombre propio
            l.endsWith("ción") || l.endsWith("sión") -> 1
            l.endsWith("dad") || l.endsWith("tad") -> 2
            l.endsWith("ismo") -> 3
            l.endsWith("ista") || l.endsWith("istas") -> 4
            Regex("(al|ales|ico|ica|icos|icas|ivo|iva|ivos|ivas|oso|osa|ble|bles)$").containsMatchIn(l) -> 5
            // Verbos (infinitivo, futuro, gerundio…) y participios: no se mezclan con sustantivos
            Regex("(ar|er|ir|rá|rán|ría|rían|ando|iendo|aba|aban|ía|ían)$").containsMatchIn(l) -> 6
            Regex("(ado|ada|ados|adas|ido|ida|idos|idas)$").containsMatchIn(l) -> 7
            else -> 0
        }
    }

    /**
     * Conceptos que pueden reemplazar a otro sin que la gramática lo delate, de mejor a peor:
     * mismo tipo de palabra y mismo género; mismo tipo; y si faltan, sustantivos comunes cualesquiera.
     * Nunca un nombre propio por una palabra común (ni al revés) ni un adjetivo por un sustantivo.
     */
    private fun sameKind(a: Analysis, right: Term, sentence: String, range: IntRange? = null): List<Term> {
        val k = kind(right.label)
        val g = range?.let { genderBefore(sentence, it) }?.takeIf { it != 0 } ?: genderOf(right.label)
        val cs = concepts(a).filter {
            it.key != right.key && findWord(sentence, it.label) == null && Analyzer.plain(it.label.lowercase()) != Analyzer.plain(right.label.lowercase())
        }
        val tier1 = cs.filter { kind(it.label) == k && (k == 9 || g == 0 || genderOf(it.label) == g) }
        if (k == 9 || tier1.size >= 3) return tier1
        val tier2 = cs.filter { kind(it.label) == k && it !in tier1 && (g == 0 || genderOf(it.label) == 0) }
        if (tier1.size + tier2.size >= 3 || k == 5 || k == 6) return tier1 + tier2
        val tier3 = cs.filter { kind(it.label) in setOf(0, 1, 2, 3) && it !in tier1 && it !in tier2 && genderOf(it.label) != 0 && (g == 0 || genderOf(it.label) == g) }
        return tier1 + tier2 + tier3
    }

    /** Distractores parecidos: conceptos del mismo texto y del mismo tipo de palabra, que no estén en la oración. */
    private fun distractors(a: Analysis, right: Term, sentence: String, range: IntRange, k: Int, rnd: Random): List<String> {
        // Se respeta el orden de calidad (los del mismo tipo primero) y se mezcla dentro de lo mejor
        val near = sameKind(a, right, sentence, range)
        return near.take(maxOf(k * 2, 4)).shuffled(rnd).take(k).map { it.label }
    }

    fun cloze(a: Analysis, rnd: Random, n: Int, options: Int): List<GChoice> =
        clozePool(a).shuffled(rnd).distinctBy { it.term.key }.asSequence().mapNotNull { c ->
            val surface = c.s.text.substring(c.range)
            val wrong = distractors(a, c.term, c.s.text, c.range, options - 1, rnd).map { likeForm(it, surface) }
            val right = surface
            val opts = (wrong + right).distinctBy { it.lowercase() }.shuffled(rnd)
            if (opts.size < 3) return@mapNotNull null
            GChoice(
                prompt = c.s.text.replaceRange(c.range, "_____"),
                options = opts, answer = opts.indexOf(right), source = c.s.text, para = c.s.para,
                note = "«${c.term.label}» aparece ${c.term.count} veces en el texto.",
            )
        }.take(n).toList()

    /** Respuesta escrita: sin tildes ni mayúsculas, y se perdona una letra en palabras de 5 o más. */
    fun typedOk(typed: String, right: String): Boolean {
        val a = Analyzer.plain(typed.trim().lowercase())
        val b = Analyzer.plain(right.trim().lowercase())
        if (a == b) return true
        if (b.length >= 5 && lev(a, b) <= 1) return true
        // El singular también vale («sociedad» por «sociedades»)
        return b.length > 5 && (b == a + "s" || b == a + "es")
    }

    private fun lev(x: String, y: String): Int {
        if (kotlin.math.abs(x.length - y.length) > 2) return 3
        val d = IntArray(y.length + 1) { it }
        for (i in 1..x.length) {
            var prev = d[0]; d[0] = i
            for (j in 1..y.length) {
                val t = d[j]
                d[j] = minOf(d[j] + 1, d[j - 1] + 1, prev + if (x[i - 1] == y[j - 1]) 0 else 1)
                prev = t
            }
        }
        return d[y.length]
    }

    // ---------- Ordena las ideas ----------

    private fun orderPool(a: Analysis, size: Int): List<List<Sent>> {
        val out = ArrayList<List<Sent>>()
        val byPara = a.sentences.groupBy { it.para }
        for ((_, ss) in byPara) {
            val ok = ss.filter { it.text.length in 25..320 }
            if (ok.size < size || ok.size != ss.size) continue
            // Las ventanas con palabras de enlace («sin embargo», «por lo tanto») son las más jugables
            // Solo párrafos con hilo: alguna oración (después de la primera) retoma a la anterior
            // («Este», «Por eso», «Sin embargo»…). Si no, ordenar oraciones sueltas sería adivinar.
            val windows = (0..ok.size - size).map { ok.subList(it, it + size) }.filter { w -> w.drop(1).any { s -> cohesive(s.text) } }
            out.add(windows.maxByOrNull { w -> w.sumOf { s -> SIGNALS.findAll(s.text).count() } } ?: continue)
        }
        return out
    }

    fun order(a: Analysis, rnd: Random, n: Int, size: Int): List<GOrder> {
        val pool = orderPool(a, size).ifEmpty { orderPool(a, 3) }
        return pool.shuffled(rnd).take(n).map { w -> GOrder(w.map { clip(it.text, 300) }, emptyList(), w.first().para) }
    }

    private val COHESION = Regex(
        "^(?:[«\"“]?)(este|esta|estos|estas|esto|ese|esa|esos|esas|eso|dicho|dicha|dichos|dichas|ello|su|sus|tal|tales|también|además|asimismo|así|pero|aunque|sin embargo|no obstante|por eso|por ello|por lo tanto|en cambio|es decir|de este modo|para ello|por su parte|en este sentido|en consecuencia|por otro lado|por otra parte|finalmente|luego|después|entonces)\\b",
        RegexOption.IGNORE_CASE,
    )

    /** La oración retoma lo anterior (empieza con «Este», «Por eso»… o trae una palabra de enlace). */
    internal fun cohesive(t: String) = COHESION.containsMatchIn(t.trim()) || SIGNALS.containsMatchIn(t)

    /** Palabras de enlace de una oración (se resaltan al corregir: son las pistas del orden). */
    fun signals(t: String): List<IntRange> = SIGNALS.findAll(t).map { it.range }.toList()

    /** Cuántas piezas quedaron bien (por pares seguidos en el orden correcto), de 0 a 1. */
    fun orderScore(answer: List<Int>): Double {
        if (answer.size < 2) return 1.0
        var ok = 0
        for (i in 0 until answer.size - 1) if (answer[i + 1] == answer[i] + 1) ok++
        return ok.toDouble() / (answer.size - 1)
    }

    // ---------- Puentes entre ideas ----------

    private data class BridgeSeed(val a: Term, val b: Term, val both: List<Sent>, val onlyA: List<Sent>, val onlyB: List<Sent>)

    private fun bridgePool(an: Analysis): List<BridgeSeed> {
        val out = ArrayList<BridgeSeed>()
        val goodS = an.sentences.filter { good(it) }
        for (e in an.edges.sortedByDescending { it.w }.take(60)) {
            val ta = an.mapTerms.getOrNull(e.a) ?: continue
            val tb = an.mapTerms.getOrNull(e.b) ?: continue
            val both = goodS.filter { ta.key in it.keys && tb.key in it.keys }
            if (both.isEmpty()) continue
            val onlyA = goodS.filter { ta.key in it.keys && tb.key !in it.keys }
            val onlyB = goodS.filter { tb.key in it.keys && ta.key !in it.keys }
            if (onlyA.size + onlyB.size < 2) continue
            out.add(BridgeSeed(ta, tb, both, onlyA, onlyB))
        }
        return out
    }

    fun bridge(an: Analysis, rnd: Random, n: Int, options: Int): List<GChoice> {
        val goodS = an.sentences.filter { good(it) }
        return bridgePool(an).shuffled(rnd).take(n).map { b ->
            val right = b.both.random(rnd)
            val wrong = ArrayList<Sent>()
            b.onlyA.shuffled(rnd).firstOrNull()?.let { wrong.add(it) }
            b.onlyB.shuffled(rnd).firstOrNull()?.let { wrong.add(it) }
            (b.onlyA + b.onlyB).shuffled(rnd).forEach { if (wrong.size < options - 1 && it !in wrong) wrong.add(it) }
            goodS.shuffled(rnd).forEach { if (wrong.size < options - 1 && it != right && it !in wrong && b.a.key !in it.keys) wrong.add(it) }
            val all = (wrong.take(options - 1) + right).shuffled(rnd)
            GChoice(
                prompt = "¿Qué oración une «${b.a.label}» con «${b.b.label}»?",
                options = all.map { clip(it.text) }, answer = all.indexOf(right), source = right.text, para = right.para,
                note = "Las otras hablan de uno solo de los dos conceptos.",
            )
        }
    }

    // ---------- Concepto y definición ----------

    private fun pairPool(a: Analysis): List<Pair<String, Gloss>> =
        a.glossary.filter { it.definition.length in 25..260 && it.term.length in 3..40 }
            .distinctBy { Analyzer.plain(it.term.lowercase()) }
            .map { g ->
                // La definición no puede traer el término (sería regalar la respuesta)
                var d = g.definition
                listOf(g.term, g.term + "s", g.term + "es").forEach { f -> d = wordRx(f).replace(d, "___") }
                clip(d, 200) to g
            }

    /** Sin glosario suficiente: cada concepto con una oración del texto donde aparece (con el concepto tapado). */
    private fun contextPool(a: Analysis): List<Pair<String, Gloss>> =
        clozePool(a).distinctBy { it.term.key }.map { c -> clip(c.s.text.replaceRange(c.range, "___"), 200) to Gloss(c.term.label, c.s.text, c.s.para) }

    private fun pairSource(a: Analysis) = pairPool(a).let { if (it.size >= 3) it else contextPool(a) }

    fun pairs(a: Analysis, rnd: Random, boards: Int, size: Int): List<GPairs> {
        val pool = pairSource(a).shuffled(rnd)
        val per = size.coerceAtMost(pool.size)
        if (per < 3) return emptyList()
        return pool.chunked(per).filter { it.size == per }.take(boards).map { ch ->
            GPairs(ch.map { it.second.term }, ch.map { it.first }, ch.map { it.second.para })
        }
    }

    // ---------- ¿Verdadero o falso? ----------

    fun trueFalse(a: Analysis, rnd: Random, n: Int): List<GTrueFalse> {
        // En qué oraciones aparece cada concepto, para cambiar por uno que NO tenga relación con la oración
        val keysOf = HashMap<String, HashSet<String>>()
        for (s in a.sentences) for (k in s.keys) keysOf.getOrPut(k) { HashSet() }.addAll(s.keys)
        return clozePool(a).shuffled(rnd).distinctBy { it.term.key }.take(n).mapIndexed { i, c ->
            val surface = c.s.text.substring(c.range)
            val makeFalse = i % 2 == 1 || rnd.nextInt(4) == 0
            val swap = if (!makeFalse) null else sameKind(a, c.term, c.s.text, c.range).filter { o ->
                (keysOf[o.key].orEmpty() intersect c.s.keys).size <= 1
            }.shuffled(rnd).firstOrNull()
            if (swap == null) GTrueFalse(c.s.text, true, c.s.text, c.s.para)
            else {
                val w = likeForm(swap.label, surface)
                GTrueFalse(c.s.text.replaceRange(c.range, w), false, c.s.text, c.s.para, surface to w)
            }
        }
    }

    // ---------- Causa y efecto ----------

    private data class CauseRule(val rx: Regex, val causeFirst: Boolean)

    private val CAUSES = listOf(
        CauseRule(Regex("^(?:debido a|a causa de|gracias a)\\s+(.{8,}?),\\s+(.{12,})$", RegexOption.IGNORE_CASE), true),
        CauseRule(Regex("^(.{15,}?),?\\s+(?:por lo tanto|por eso|por ello|en consecuencia|de modo que|de ahí que|así que),?\\s+(.{12,})$", RegexOption.IGNORE_CASE), true),
        CauseRule(Regex("^(.{15,}?),?\\s+(?:porque|ya que|puesto que|dado que)\\s+(.{12,})$", RegexOption.IGNORE_CASE), false),
        CauseRule(Regex("^(.{10,}?)\\s+(?:provoca|produce|genera|causa|conduce a|lleva a|origina)\\s+(.{8,})$", RegexOption.IGNORE_CASE), true),
    )

    private val LEAD_EFFECT = Regex("^(?:por lo tanto|por eso|por ello|en consecuencia|de ahí que|como resultado|así),?\\s+", RegexOption.IGNORE_CASE)

    private val LEAD_LINK = Regex("^(?:sin embargo|no obstante|además|asimismo|por otra parte|por otro lado|en cambio|también|así|por eso|por ello|por lo tanto),\\s+", RegexOption.IGNORE_CASE)

    /** Sin punto final ni conector de arranque («Sin embargo, …»), con mayúscula. */
    private fun tidy(t: String) = LEAD_LINK.replace(t.trim(), "").trimEnd('.', ';', ',', ':').replaceFirstChar { it.uppercase() }

    private fun causePool(a: Analysis): List<Triple<String, String, Int>> {
        val out = ArrayList<Triple<String, String, Int>>()
        for ((i, s) in a.sentences.withIndex()) {
            val t = s.text.trim()
            // «Por lo tanto, …» al empezar: la causa es la oración anterior del mismo párrafo
            val lead = LEAD_EFFECT.find(t)
            val prev = a.sentences.getOrNull(i - 1)
            if (lead != null && prev != null && prev.para == s.para) {
                val cause = tidy(prev.text); val effect = tidy(t.substring(lead.range.last + 1))
                if (cause.length in 15..200 && effect.length in 10..200) { out.add(Triple(cause, effect, s.para)); continue }
            }
            if (t.length !in 40..320) continue
            for (r in CAUSES) {
                val m = r.rx.find(t) ?: continue
                val (x, y) = m.groupValues[1] to m.groupValues[2]
                val cause = tidy(if (r.causeFirst) x else y)
                val effect = tidy(if (r.causeFirst) y else x)
                if (cause.length in 8..170 && effect.length in 8..170) out.add(Triple(cause, effect, s.para))
                break
            }
        }
        return out.distinctBy { it.first.lowercase() }
    }

    fun causes(a: Analysis, rnd: Random, boards: Int, size: Int): List<GPairs> {
        val pool = causePool(a).shuffled(rnd)
        val per = size.coerceAtMost(pool.size)
        if (per < 3) return emptyList()
        return pool.chunked(per).filter { it.size == per }.take(boards).map { ch -> GPairs(ch.map { it.first }, ch.map { it.second }, ch.map { it.third }) }
    }

    // ---------- ¿Quién lo dijo? ----------

    private fun authorPool(a: Analysis): List<Pair<String, Sent>> {
        if (a.authors.size < 2) return emptyList()
        val out = ArrayList<Pair<String, Sent>>()
        for (au in a.authors) {
            val short = au.name.substringAfterLast(' ')
            au.sentences.filter { good(it) && wordRx(short).containsMatchIn(it.text) }
                // Que no nombre a otro autor (quedaría ambiguo)
                .filter { s -> a.authors.none { o -> o.key != au.key && wordRx(o.name.substringAfterLast(' ')).containsMatchIn(s.text) } }
                .take(4).forEach { out.add(au.name to it) }
        }
        return out
    }

    fun whoSaid(a: Analysis, rnd: Random, n: Int, options: Int): List<GChoice> {
        val names = a.authors.map { it.name }
        return authorPool(a).shuffled(rnd).take(n).map { (name, s) ->
            val short = name.substringAfterLast(' ')
            var t = s.text
            listOf(name, short).forEach { t = wordRx(it).replace(t, "___") }
            val opts = (names.filter { it != name }.shuffled(rnd).take(options - 1) + name).shuffled(rnd)
            GChoice(t, opts, opts.indexOf(name), s.text, s.para)
        }
    }

    // ---------- Ordena en el tiempo ----------

    fun timeline(a: Analysis, rnd: Random, n: Int, size: Int): List<GOrder> {
        val ev = a.timeline.filter { it.para >= 0 }.distinctBy { it.year }.distinctBy { it.text }
        if (ev.size < 4) return emptyList()
        val per = size.coerceAtMost(ev.size)
        return (0 until n).map {
            val pick = ev.shuffled(rnd).take(per).sortedBy { it.year }
            GOrder(pick.map { e -> clip(YEARS.replace(e.text.replace(e.label, "____", ignoreCase = true), "____"), 200) }, pick.map { it.label }, pick.first().para)
        }.distinctBy { it.labels }
    }
}
