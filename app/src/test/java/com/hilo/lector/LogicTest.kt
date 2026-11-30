package com.hilo.lector

import com.hilo.lector.data.Grade
import com.hilo.lector.data.Srs
import com.hilo.lector.data.StudyCard
import com.hilo.lector.text.Analyzer
import com.hilo.lector.text.Apa
import com.hilo.lector.text.KeyWords
import com.hilo.lector.text.Law
import com.hilo.lector.text.Sent
import com.hilo.lector.text.Social
import com.hilo.lector.text.TextTools
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pruebas de la lógica de Hilo: leyes, autores, citas, repaso y textos raros. */
class LogicTest {
    private val ley = listOf(
        "LIBRO PRIMERO", "DISPOSICIONES GENERALES", "TÍTULO I", "DE LOS PRINCIPIOS",
        "ARTÍCULO 1.- Tutela. Toda persona puede acudir a los tribunales, conforme a los artículos 3 y 5.",
        "ARTÍCULO 2.- Igualdad. Las partes son iguales.",
        "ARTÍCULO 3.- Plazos. La demanda se contesta dentro del plazo de treinta (30) días hábiles. Artículo 4.- Publicidad. Ver el artículo 2.",
        "CAPÍTULO II", "De los recursos",
        "ARTÍCULO 5.- Apelación. Se interpone en el plazo de cinco días. La acción prescribe a los diez años.",
        "Artículo 6 bis.- Casación. Según los artículos 5, 6 y 8.",
    )

    @Test fun reconoceArticulosYEstructura() {
        val l = Law.parse(ley)
        assertEquals(listOf("1", "2", "3", "4", "5", "6 bis"), l.articles.map { it.num })
        assertEquals(listOf("3", "5"), l.find("1")!!.refs)
        assertEquals(listOf("2"), l.find("4")!!.refs)
        assertNotNull(l.find("6bis"))
        assertTrue(l.headings.size >= 3)
        assertEquals("Tutela", l.find("1")!!.title)
    }

    @Test fun encuentraPlazos() {
        val p = Law.parse(ley).deadlines.map { it.amount to it.article }
        assertTrue(p.toString(), ("treinta (30) días hábiles" to "3") in p)
        assertTrue(p.toString(), ("cinco días" to "5") in p)
        assertTrue(p.toString(), ("diez años" to "5") in p)
    }

    @Test fun remisionesLargasNoRompen() {
        val big = "Ver los artículos " + (1..20000).joinToString(", ")
        assertTrue(Law.refsIn(big).size <= 40)
        val l = Law.parse(listOf("ARTÍCULO 1.- $big.", "ARTÍCULO 2.- a.", "ARTÍCULO 3.- b."))
        assertEquals(3, l.articles.size)
    }

    @Test fun ceroIzquierdaYBis() {
        val l = Law.parse(listOf("Art. 0005. Algo.", "ARTÍCULO 2 BIS.- B.", "Artículo 1bis.- A."))
        assertNotNull(l.find("5")); assertNotNull(l.find("2bis")); assertNotNull(l.find("1 bis"))
    }

    private val soc = listOf(
        "# Clásicos",
        "Para Marx, la estructura económica determina la conciencia social. Marx sostiene que la historia es la lucha de clases.",
        "Weber plantea que la religión influyó en el capitalismo (Weber, 1905). La burocracia es central en Weber.",
        "Durkheim estudió la división del trabajo en 1893 y el suicidio en 1897. Para Durkheim, la anomia es la falta de normas.",
        "# Contemporáneos",
        "Bourdieu (1979) propone el capital cultural. En el siglo XIX nace la sociología.",
        "Marx analiza el capitalismo y las clases sociales. Weber analiza el capitalismo y la burocracia. El capitalismo transforma la sociedad.",
        "Para Weber, el capitalismo moderno depende de la racionalidad. Para Marx, el capitalismo explota el trabajo de las clases.",
    )

    @Test fun autoresYLineaDeTiempo() {
        val a = Analyzer.analyze(soc, emptySet())
        val names = a.authors.map { it.name }
        assertTrue(names.toString(), names.containsAll(listOf("Karl Marx", "Max Weber", "Émile Durkheim", "Pierre Bourdieu")))
        val years = a.timeline.map { it.label }
        assertTrue(years.toString(), years.containsAll(listOf("1893", "1897", "1905", "1979", "Siglo XIX")))
        assertEquals(years.sortedBy { y -> a.timeline.first { it.label == y }.year }, years)
        val rows = Social.compare(a.authors.take(2), a.sentences) { a.labelOf(it) }
        assertTrue(rows.isNotEmpty())
    }

    @Test fun citasApa() {
        assertEquals("Weber, M. (1922). Economía y sociedad. FCE.", Apa.reference("Max Weber", "1922", "Economía y sociedad", "FCE", ""))
        assertEquals("Berger, P., & Luckmann, T. (1966). La construcción social de la realidad.", Apa.reference("Peter Berger; Thomas Luckmann", "1966", "La construcción social de la realidad", "", ""))
        assertEquals("(Berger y Luckmann, 1966, p. 15)", Apa.inText("Peter Berger y Thomas Luckmann", "1966", "p. 15"))
        assertEquals("(Anónimo, s.f.)", Apa.inText("", "", ""))
        assertTrue(Apa.quote("hola", "Max Weber", "1922", "p. 3").startsWith("“hola”"))
    }

    @Test fun palabrasClave() {
        val keys = KeyWords.of("La anomia es la falta de normas que regulen la conducta y debilita la cohesión social", listOf("anomia"))
        assertEquals("anomia", keys.first())
        val (hit, miss) = KeyWords.coverage("cuando faltan normas la cohesión se debilita", keys)
        assertTrue(hit.containsAll(listOf("normas", "cohesión", "debilita")))
        assertTrue("anomia" in miss)
        assertEquals(0, KeyWords.coverage("", emptyList()).first.size)
    }

    @Test fun repasoEspaciadoFsrs() {
        var c = StudyCard(1, "b", "qa", "f", "r", due = 0)
        c = Srs.schedule(c, Grade.GOOD, 100); assertEquals(103, c.due)           // primera vez «Bien»: unos 3 días
        val first = c.stab
        c = Srs.schedule(c, Grade.GOOD, 103); assertTrue("crece: ${c.stab}", c.stab > first * 2 && c.due > 108)
        val easy = Srs.schedule(c, Grade.EASY, c.due); val good = Srs.schedule(c, Grade.GOOD, c.due)
        assertTrue(easy.interval > good.interval)
        val lapse = Srs.schedule(c, Grade.AGAIN, 200)
        assertEquals(200, lapse.due); assertEquals(1, lapse.lapses); assertTrue(lapse.stab < c.stab)
        var e = StudyCard(2, "b", "qa", "f", "r")
        repeat(30) { e = Srs.schedule(e, Grade.AGAIN, it.toLong()) }
        assertTrue(e.diff in 1f..10f && e.stab > 0f)
        // Tarjeta del sistema anterior (SM-2): se convierte sin perder su intervalo
        val old = StudyCard(3, "b", "qa", "f", "r", ease = 2.5f, interval = 20, reps = 4, due = 120)
        val n = Srs.schedule(old, Grade.GOOD, 120)
        assertTrue("intervalo ${n.interval}", n.interval > 20)
        assertTrue(n.recall(n.last) > 0.99f)
    }

    @Test fun textosRarosNoRompen() {
        val casos = listOf(
            emptyList(), listOf(""), listOf("# ", "#", "# # #"), List(200) { "123 ### ((((" },
            List(100) { "😀 社会学 социология مجتمع Sociedad." }, listOf("palabra ".repeat(100000)),
            List(2000) { "Artículo" }, listOf("artículos " + "y ".repeat(5000)),
        )
        for (p in casos) {
            val a = Analyzer.analyze(p, emptySet())
            assertTrue(a.totalWords >= 0)
        }
        assertEquals(0, TextTools.reflow("").size)
        assertTrue(Social.timeline(listOf(Sent("En el siglo MMMMXX y en 99999.", 0, emptySet())), emptyList()).isEmpty())
    }

    @Test fun juegosConElTexto() {
        val paras = java.io.File("../.github/test/muestra_teoria.txt").takeIf { it.exists() }?.readLines()?.filter { it.isNotBlank() }
            ?: listOf(
                "Para Marx, la estructura económica determina la conciencia social. Marx sostiene que la historia es la historia de la lucha de clases y que el capitalismo genera alienación.",
                "Para Durkheim, la anomia surge cuando falla la cohesión social y la división del trabajo. Durkheim estudió la división del trabajo en 1893 y el suicidio en 1897.",
                "Weber, en cambio, plantea que la religión influyó en el surgimiento del capitalismo (Weber, 1905). La acción social y la burocracia son conceptos centrales en Weber.",
            )
        val a = Analyzer.analyze(paras, emptySet())
        val r = kotlin.random.Random(3)
        val cl = com.hilo.lector.text.Games.cloze(a, r, 5, 4)
        assertTrue(cl.isNotEmpty())
        cl.forEach { q ->
            assertTrue(q.answer in q.options.indices)
            assertEquals(q.options.size, q.options.map { it.lowercase() }.distinct().size)   // sin opciones repetidas
            assertTrue(q.prompt.contains("_____"))
            assertEquals(q.source, q.prompt.replace("_____", q.options[q.answer]))           // la respuesta completa la oración original
        }
        com.hilo.lector.text.Games.trueFalse(a, r, 6).forEach { t ->
            if (t.isTrue) assertEquals(t.original, t.statement) else assertTrue(t.statement != t.original && t.swapped != null)
        }
        com.hilo.lector.text.Games.bridge(a, r, 3, 3).forEach { q -> assertTrue(q.answer in q.options.indices) }
        com.hilo.lector.text.Games.timeline(a, r, 1, 4).forEach { o -> assertEquals(o.pieces.size, o.labels.size); assertTrue(o.pieces.none { p -> Regex("1[0-9]{3}").containsMatchIn(p) }) }
        assertEquals(1.0, com.hilo.lector.text.Games.orderScore(listOf(0, 1, 2, 3)), 0.0)
        assertEquals(0.0, com.hilo.lector.text.Games.orderScore(listOf(3, 2, 1, 0)), 0.0)
        assertTrue(com.hilo.lector.text.Games.typedOk("Anomía", "anomia"))
        assertTrue(!com.hilo.lector.text.Games.typedOk("clase", "casa"))
        assertEquals(3, com.hilo.lector.text.Games.nextLevel(2, 9, 10))
        assertEquals(1, com.hilo.lector.text.Games.nextLevel(2, 2, 10))
    }

    @Test fun documentosReales() {
        // Títulos de un PDF: se unen los de dos líneas; no son títulos el primer renglón de un párrafo ni los números sueltos
        fun L(t: String, top: Float, h: Float) = TextTools.PageLine(t, top, top + h)
        val page = listOf(
            L("Cuántos cortes", 0.10f, 0.03f), L("debemos hacer", 0.135f, 0.03f),
            L("Para cortar se usa la mano izquierda y se hacen tres", 0.20f, 0.015f), L("montones sobre la mesa.", 0.22f, 0.015f),
            L("Las lecturas concretas son aquellas que", 0.26f, 0.03f), L("preguntan por un tema en particular.", 0.30f, 0.015f),
            L("5", 0.40f, 0.04f), L("Otro renglón del texto normal de la página", 0.50f, 0.015f), L("y uno más para la mediana.", 0.52f, 0.015f),
        )
        val txt = TextTools.pageText(page).split("\n")
        assertTrue(txt.contains("# Cuántos cortes debemos hacer"))
        assertTrue(txt.none { it == "# 5" || it.startsWith("# Las lecturas") })
        // Texto girado partido en pedacitos: se descarta
        val vertical = (0 until 12).map { L(listOf("Se", "mu", "est", "ra t", "al c")[it % 5], 0.1f + it * 0.05f, 0.01f) } + L("Una línea de verdad con texto suficiente", 0.9f, 0.015f)
        assertEquals("Una línea de verdad con texto suficiente", TextTools.pageText(vertical))
        // Libro digital mal armado: párrafo cortado al cambiar de página y capítulos que solo están en el índice
        val paras = listOf(
            "Índice", "I Prólogo 4", "Autonomía y dignidad 18", "Familia y reproducción 23", "Vanguardia o comunidad 25",
            "I Prólogo", "Este libro reúne textos escritos en", "distintos momentos de la lucha.",
            "• Autonomía y dignidad", "La autonomía es una práctica cotidiana.", "Familia y reproducción", "La familia sostiene la vida.",
            "Vanguardia o comunidad", "Las comunidades deciden en asamblea.",
        )
        val t = TextTools.tidy(paras)
        assertTrue(t.contains("Este libro reúne textos escritos en distintos momentos de la lucha."))
        assertTrue(t.containsAll(listOf("# I Prólogo", "# Autonomía y dignidad", "# Familia y reproducción", "# Vanguardia o comunidad")))
        assertTrue(t.count { it.startsWith("# ") } == 4)            // el índice mismo no se marca
        // Un párrafo de una página entera se parte entre oraciones
        val long = (1..40).joinToString(" ") { "Esta es la oración número $it del párrafo larguísimo." }
        assertTrue(TextTools.tidy(listOf(long)).size >= 3)
        // Escaneo con espacios dentro de las palabras
        val good = (1..60).joinToString(" ") { "El sistema económico de la sociedad depende del desarrollo para los métodos de crecimiento." }
        val broken = listOf(good, "E l sistem a económ ico d e l p aís de crecimiento p a ra los m étodos.") + (1..10).map { "d e l sistem a p a ra" }
        val fixed = TextTools.fixSpaced(broken)
        assertTrue(fixed[1], fixed[1].contains("sistema económico del") && fixed[1].contains("para los métodos") && fixed[1].contains("de crecimiento"))
        assertEquals(good, fixed[0])
        // Un texto normal no se toca
        val normal = listOf("La sociedad y el estado son dos ideas que a menudo se confunden en el uso cotidiano de la lengua.")
        assertEquals(normal, TextTools.fixSpaced(normal))
        // Letras separadas en una línea de PDF: los huecos chicos son dentro de la palabra
        assertEquals("del sistema económico", TextTools.joinLine(listOf("d", "e", "l", "sistem", "a", "económ", "ico"), listOf(0.5f, 0.5f, 4f, 0.6f, 4.2f, 0.4f), 10f))
        assertEquals("de la sociedad y el estado hoy", TextTools.joinLine(listOf("de", "la", "sociedad", "y", "el", "estado", "hoy"), listOf(3f, 3f, 3f, 3f, 3f, 3f), 10f))
        // Glosario: no son términos «De París», «Más importante», «E l descrito» ni listas («son los siguientes:»)
        val g = Analyzer.findDefinitions(listOf(
            Sent("La de París fue una masacre comparable a la de Tlatelolco en 1968.", 0, emptySet()),
            Sent("Lo más importante es que la investigación histórica alcanza las primeras décadas.", 1, emptySet()),
            Sent("E l descrito es el denominado caso del margen extensivo de la tierra.", 2, emptySet()),
            Sent("Los datos recolectados son los siguientes:", 3, emptySet()),
            Sent("La anomia es un estado de desorientación moral de la sociedad.", 4, emptySet()),
        ), setOf("anomia"))
        assertEquals(listOf("Anomia"), g.map { it.term })
        // Direcciones web y futuros no son conceptos
        val an = Analyzer.analyze(listOf(
            "El capitalismo tendrá crisis. Ver https://www.clacso.org/libros/capitalismo y www.clacso.org para más.",
            "El capitalismo deberá cambiar; el capitalismo tendrá que adaptarse a la crisis del capitalismo.",
        ), emptySet())
        assertTrue(an.terms.none { it.key in setOf("https", "www", "clacso", "org", "tendrá", "deberá") })
    }

    @Test fun juegosNuevos() {
        val G = com.hilo.lector.text.Games
        val paras = listOf(
            "# La división del trabajo según Durkheim",
            "Durkheim estudia cómo la división del trabajo mantiene unida a la sociedad moderna.",
            "En las sociedades tradicionales predomina la solidaridad mecánica, basada en la semejanza de creencias.",
            "Con la industria aparece la solidaridad orgánica, que nace de la interdependencia entre funciones distintas.",
            "La conciencia colectiva pierde fuerza en la sociedad moderna, pero la solidaridad orgánica la reemplaza en parte.",
            "# Marx y el conflicto de clases",
            "Marx sostiene que la historia es la historia de la lucha de clases.",
            "La burguesía es dueña de los medios de producción y el proletariado vende su fuerza de trabajo.",
            "La alienación aparece cuando el obrero no se reconoce en el producto de su trabajo.",
            "La conciencia de clase permite al proletariado organizarse contra la burguesía.",
            "# Weber y la racionalización",
            "Weber analiza la acción social a partir del sentido que le dan los actores.",
            "La burocracia es la forma más eficiente de dominación legal, basada en reglas impersonales.",
            "La dominación carismática descansa en las cualidades extraordinarias de un líder.",
            "La jaula de hierro describe una burocracia que encierra a las personas en reglas.",
        )
        val a = Analyzer.analyze(paras, emptySet())
        val r = kotlin.random.Random(5)
        // ¿De qué parte es?: la respuesta es el capítulo donde está la oración
        val parts = G.partOf(a, r, 4, 3)
        assertTrue(parts.isNotEmpty())
        val chs = a.guides.map { it.chapter }
        parts.forEach { q ->
            assertTrue(q.answer in q.options.indices)
            val ch = chs.first { q.para >= it.startPara && q.para < it.endPara }
            assertEquals(ch.title, q.options[q.answer])
        }
        // Lectura relámpago: lo que hay que marcar está en la oración y lo demás no
        G.flash(a, r, 3, 3, 3, 1.0).forEach { f ->
            f.present.forEach { i -> assertTrue(G.findWord(f.passage, f.options[i]) != null) }
            f.options.indices.filter { it !in f.present }.forEach { i -> assertTrue(G.findWord(f.passage, f.options[i]) == null) }
            assertEquals(1.0, G.flashScore(f, f.present), 0.0)
            assertEquals(0.0, G.flashScore(f, f.options.indices.filter { it !in f.present }.toSet()), 0.0)
        }
        // Explícalo: cuenta las ideas por la raíz y sin tildes
        assertEquals(listOf(0, 1), G.covered("Tiene que ver con la burocracia y las REGLAS", listOf("burocracia", "reglas", "líder")))
        assertTrue(G.explainOk("la burocracia y sus reglas", listOf("burocracia", "reglas", "líder", "dominación")))
        assertTrue(!G.explainOk("no sé", listOf("burocracia", "reglas")))
        // El intruso: nunca aparece con los del grupo
        val pr = Analyzer.analyze(java.io.File("../.github/test/muestra_teoria.txt").takeIf { it.exists() }?.readLines()?.filter { it.isNotBlank() } ?: paras, emptySet())
        G.intruder(pr, r, 3, 3).forEach { q ->
            val odd = q.options[q.answer]
            val group = q.options.filter { it != odd }
            pr.sentences.forEach { s -> if (G.findWord(s.text, odd) != null) assertTrue(group.none { g -> G.findWord(s.text, g) != null && s.text.lowercase().contains(g.lowercase()) }) }
        }
        assertTrue(G.available(a).keys.containsAll(G.ALL.map { it.key }))
    }

    @Test fun tildesYEncabezadosDePagina() {
        val paras = List(20) { "TEORIA SOCIOLOGICA CONTEMPORANEA ${it + 1}" } +
            List(20) { "La teoría de la sociedad estudia la acción social y la teoría del conflicto." } +
            listOf("Una teoria escrita sin tilde en el escaneo.")
        val a = Analyzer.analyze(paras, emptySet())
        val teoria = a.allWords.first { it.key == "teoría" }
        assertEquals(41, teoria.count)                       // «teoria» suelta cuenta con «teoría», sin el encabezado
        assertTrue(a.allWords.none { it.key == "teoria" || it.key == "contemporanea" })
        // Y el análisis se puede guardar y volver a leer
        val bytes = java.io.ByteArrayOutputStream().also { java.io.ObjectOutputStream(it).use { o -> o.writeObject(a) } }.toByteArray()
        val b = java.io.ObjectInputStream(bytes.inputStream()).use { it.readObject() } as com.hilo.lector.text.Analysis
        assertEquals(a.totalWords, b.totalWords)
        assertEquals(a.sentences.size, b.sentences.size)
    }

    @Test fun libroGrandeEnTiempoRazonable() {
        val words = listOf("sociedad", "capitalismo", "ideología", "clase", "estado", "poder", "norma", "Marx", "Weber", "de", "la", "que", "en")
        val r = kotlin.random.Random(3)
        val paras = List(6000) { (1..60).joinToString(" ") { words[r.nextInt(words.size)] } + " en ${1800 + it % 200}." }
        val t0 = System.currentTimeMillis()
        val a = Analyzer.analyze(paras, emptySet())
        val ms = System.currentTimeMillis() - t0
        println("Libro de ${a.totalWords} palabras analizado en $ms ms")
        assertTrue("tardó $ms ms", ms < 20000)
    }
}
