@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.hilo.lector.ui

import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.BorderColor
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Abc
import androidx.compose.material.icons.rounded.BubbleChart
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Route
import androidx.compose.foundation.relocation.bringIntoViewRequester
import com.hilo.lector.data.pl
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.QuestionMark
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Share
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.ui.draw.alpha
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.runtime.LaunchedEffect
import com.hilo.lector.data.Ficha
import com.hilo.lector.text.KeyWords
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hilo.lector.HiloViewModel
import com.hilo.lector.data.Book
import com.hilo.lector.data.Grade
import com.hilo.lector.data.STUDY_LANGS
import com.hilo.lector.data.Srs
import com.hilo.lector.data.StudyCard
import com.hilo.lector.data.today
import com.hilo.lector.text.Analysis
import com.hilo.lector.text.Question
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.produceState
import kotlinx.coroutines.CancellationException
import com.hilo.lector.pdf.AnnotStore
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/** Sesiones cortas: mejor 15 tarjetas hoy que 100 que no terminas. */
private const val SESSION = 15

/** Secciones que necesitan el análisis del texto. */
private val ANALYSIS_TABS = setOf("ruta", "juegos", "guia", "palabras", "glosario", "mapa", "ley", "plazos", "autores", "tiempo")

private fun tabsFor(a: Analysis?): List<Pair<String, String>> = buildList {
    add("ruta" to "Ruta"); add("juegos" to "Juegos"); add("guia" to "Guía"); add("palabras" to "Palabras"); add("glosario" to "Glosario"); add("mapa" to "Mapa")
    if (a?.law?.isLaw == true) add("ley" to "Ley")
    if (a?.law?.deadlines?.isNotEmpty() == true) add("plazos" to "Plazos")
    if (a?.authors?.isNotEmpty() == true) add("autores" to "Autores")
    if ((a?.timeline?.size ?: 0) >= 2) add("tiempo" to "Línea de tiempo")
    add("fichas" to "Fichas"); add("citas" to "Citas")
    add("tarjetas" to "Tarjetas"); add("resaltados" to "Resaltados"); add("apuntes" to "Apuntes")
}

private fun kindLabel(k: String) = when (k) {
    "vocab" -> "Vocabulario"
    "cloze" -> "Completar"
    "imagen" -> "Imagen tapada"
    "problema" -> "Problema paso a paso"
    "codigo" -> "Código"
    "formula" -> "Fórmula"
    else -> "Pregunta"
}

/** Pedido para estudiar un fragmento que se tocó en el lector. */
data class StudyRequest(
    val bookId: String,
    val sentence: String,
    val wordIndex: Int,
    val flow: Boolean,
    val pos: Int,
    val source: String,
    val onHighlight: ((kind: String) -> Unit)?,
    /** Lo que estaba elegido con las manijas, en caracteres dentro de [sentence] (-1 si nada). */
    val selStart: Int = -1,
    val selEnd: Int = -1,
)

private val SENTENCE_END = Regex("[.!?…;:](?=[\\s»”\"')\\]]|$)")

/** Rango de la oración que contiene la posición [offset] dentro de [text]. */
fun sentenceAround(text: String, offset: Int): Pair<Int, Int> {
    if (text.isEmpty()) return 0 to 0
    val o = offset.coerceIn(0, text.length - 1)
    var start = 0
    var end = text.length
    for (m in SENTENCE_END.findAll(text)) {
        val e = m.range.last + 1
        if (e <= o) start = e else { end = e; break }
    }
    while (start < end && text[start].isWhitespace()) start++
    // Oraciones muy largas (leyes): se recortan a unas 45 palabras alrededor del toque
    val words = Regex("\\S+").findAll(text.substring(start, end)).toList()
    if (words.size > 45) {
        val rel = o - start
        val k = words.indexOfFirst { it.range.last >= rel }.coerceAtLeast(0)
        val a = max(0, k - 20)
        val b = minOf(words.size - 1, a + 44)
        return (start + words[a].range.first) to (start + words[b].range.last + 1)
    }
    return start to end
}

/** Índice de la palabra (separada por espacios) que contiene la posición [rel] dentro de [s]. */
fun wordIndexAt(s: String, rel: Int): Int {
    val ws = Regex("\\S+").findAll(s).toList()
    if (ws.isEmpty()) return -1
    return ws.indexOfFirst { it.range.last >= rel }.let { if (it < 0) ws.size - 1 else it }
}

private fun core(w: String) = w.trim { !it.isLetterOrDigit() }

/**
 * Busca una palabra o concepto fuera de Hilo: diccionario, Wikipedia o traductor.
 * Usa el idioma del documento (español si no elegiste otro).
 */
fun lookup(ctx: Context, term: String, where: String, lang: String) {
    val q = term.trim().trim { !it.isLetterOrDigit() && it != ' ' }
    if (q.isEmpty()) return
    val l = lang.ifBlank { "es" }
    // Diccionario dentro de Hilo (sin internet): definiciones y, para una palabra, también su traducción
    val hook = DictUi.open
    if (hook != null && (where == "dic" || (where == "tr" && q.split(' ').size <= 3))) { hook(q, l == "en"); return }
    val enc = Uri.encode(q)
    val url = when (if (where == "web-dic") "dic" else where) {
        "dic" -> when (l) {
            "es" -> "https://dle.rae.es/$enc"
            "en" -> "https://dictionary.cambridge.org/dictionary/english/$enc"
            else -> "https://$l.wiktionary.org/wiki/${Uri.encode(q.lowercase())}"
        }
        "wiki" -> "https://$l.wikipedia.org/w/index.php?search=$enc"
        "jur" -> "https://dpej.rae.es/lema/${Uri.encode(q.lowercase())}"
        else -> "https://translate.google.com/?sl=${if (l == "es") "auto" else l}&tl=${if (l == "es") "en" else "es"}&text=$enc&op=translate"
    }
    runCatching {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

/** Botones para buscar un término en el diccionario, Wikipedia o el traductor. */
@Composable
fun LookupRow(term: String, lang: String) {
    val c = LocalHilo.current
    val ctx = LocalContext.current
    if (term.isBlank()) return
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Buscar «${term.take(40)}»", color = c.muted, fontSize = 12.sp)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { lookup(ctx, term, "dic", lang) }) {
                Icon(Icons.AutoMirrored.Rounded.MenuBook, null, tint = c.accent, modifier = Modifier.size(18.dp))
                Text("  Diccionario", color = c.ink)
            }
            OutlinedButton(onClick = { lookup(ctx, term, "wiki", lang) }) {
                Icon(Icons.Rounded.Public, null, tint = c.accent, modifier = Modifier.size(18.dp))
                Text("  Wikipedia", color = c.ink)
            }
            if (lang.isBlank() || lang == "es") {
                OutlinedButton(onClick = { lookup(ctx, term, "jur", lang) }) {
                    Icon(Icons.Rounded.Gavel, null, tint = c.accent, modifier = Modifier.size(18.dp))
                    Text("  Jurídico", color = c.ink)
                }
            }
            OutlinedButton(onClick = { lookup(ctx, term, "tr", lang) }) {
                Icon(Icons.Rounded.Translate, null, tint = c.accent, modifier = Modifier.size(18.dp))
                Text("  Traducir", color = c.ink)
            }
        }
    }
}

internal fun shareText(ctx: Context, title: String, text: String) {
    runCatching {
        val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_SUBJECT, title).putExtra(Intent.EXTRA_TEXT, text)
        ctx.startActivity(Intent.createChooser(i, "Compartir"))
    }
}

// =====================================================================
// Pantalla de estudio
// =====================================================================

@Composable
fun StudyScreen(vm: HiloViewModel, bookId: String?) {
    val c = LocalHilo.current
    val ctx = LocalContext.current
    val books by vm.repo.books.collectAsStateWithLifecycle()
    val book = bookId?.let { id -> books.firstOrNull { it.id == id } }
    var review by remember { mutableStateOf<List<StudyCard>?>(null) }
    var deck by rememberSaveable(bookId) { mutableStateOf<String?>(bookId) }
    var vocabOnly by rememberSaveable { mutableStateOf(false) }
    var tab by rememberSaveable { mutableStateOf("ruta") }
    var game by remember { mutableStateOf<String?>(null) }     // juego abierto («mix» = entrenamiento)
    var gamesVer by remember { mutableIntStateOf(0) }
    var practice by remember { mutableStateOf<String?>(null) }
    var moreTabs by remember { mutableStateOf(false) }
    var cross by rememberSaveable { mutableStateOf(false) }
    var ficha by remember { mutableStateOf<Ficha?>(null) }
    var editing by remember { mutableStateOf<StudyCard?>(null) }
    var heldOpen by remember { mutableStateOf(false) }
    var quiz by remember { mutableStateOf<Pair<String, List<Question>>?>(null) }
    val study = vm.study
    val speaker = remember { Speaker(ctx) }
    DisposableEffect(Unit) { onDispose { speaker.shutdown() } }

    BackHandler {
        when {
            review != null -> review = null
            quiz != null -> quiz = null
            cross -> cross = false
            deck != bookId || vocabOnly -> { deck = bookId; vocabOnly = false }
            else -> vm.closeStudy()
        }
    }

    val current = deck?.let { id -> books.firstOrNull { it.id == id } }

    // Análisis del documento para la guía, las palabras, el glosario y el mapa
    var anProg by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var anError by remember(current?.id) { mutableStateOf(false) }
    val removedNow = current?.let { study.removedFor(it.id) }
    // Al quitar una palabra se recalcula en segundo plano y se sigue mostrando el análisis anterior
    var analysis by remember(current?.id) { mutableStateOf<Analysis?>(null) }
    LaunchedEffect(current?.id, removedNow, vm.tuneVersion) {
        val b = current ?: return@LaunchedEffect
        try {
            val a = vm.analysis(b) { p, n -> anProg = p to n }
            if (a.totalWords == 0) anError = true else analysis = a
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            anError = true
        } catch (e: OutOfMemoryError) {
            anError = true
            vm.toast = "El documento es demasiado grande para analizarlo entero en este celular."
        }
    }
    // Se recalcula solo cuando cambian las tarjetas, no en cada dibujo de la pantalla
    val due by remember(deck, vocabOnly) { androidx.compose.runtime.derivedStateOf { study.due(deck).filter { !vocabOnly || it.kind == "vocab" } } }
    val deckStats by remember {
        androidx.compose.runtime.derivedStateOf {
            val t = today()
            val m = HashMap<String, IntArray>()   // documento → [para hoy, total]
            for (c in study.cards) { val a = m.getOrPut(c.bookId) { IntArray(2) }; a[1]++; if (c.due <= t) a[0]++ }
            m
        }
    }

    // Repaso pedido desde otra pantalla (por ejemplo, el mazo de una clase)
    LaunchedEffect(vm.pendingReview) { vm.pendingReview?.let { if (it.isNotEmpty()) review = it; vm.pendingReview = null } }

    fun startReview(n: Int) {
        // Primero las frágiles; el resto mezclado por documento y tipo (repaso intercalado)
        val list = mixQueue(due).take(n)
        if (list.isEmpty()) vm.toast = "No hay tarjetas pendientes. ¡Estás al día!" else review = list
    }

    Box(Modifier.fillMaxSize().background(c.bg).windowInsetsPadding(WindowInsets.safeDrawing), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 760.dp).fillMaxSize()) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(4.dp)) {
                IconButton(onClick = {
                    if (cross) cross = false
                    else if (deck != bookId || vocabOnly) { deck = bookId; vocabOnly = false } else vm.closeStudy()
                }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Volver", tint = c.ink) }
                Column(Modifier.weight(1f)) {
                    Text(
                        when {
                            vocabOnly -> "Vocabulario de idiomas"
                            cross && current == null -> "Mapa entre documentos"
                            current != null -> current.title
                            else -> "Estudio"
                        },
                        style = MaterialTheme.typography.titleLarge, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    if (current != null && !vocabOnly) Text("Sala de estudio", color = c.muted, fontSize = 13.sp)
                }
                HelpButton(vm, if (current != null) "sala" else "repaso", tint = c.ink)
                if (current != null) TextButton(onClick = { vm.open(current) }) { Text("Abrir") }
            }

            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = TABLET_WIDTH,
            ) {
                if (cross && current == null) {
                    item { CrossMapView(vm) { id -> cross = false; deck = id; tab = "ruta" } }
                    return@LazyColumn
                }
                if (current == null && !vocabOnly) item {
                    // Las clases: estudiar por materia
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.surface).clickable { vm.screen = com.hilo.lector.Screen.Classes() }.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconTile(Icons.Rounded.School, c.lines[3])
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text("Tus clases (${vm.classes.classes.size})", color = c.ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("Estudia por materia: mapa de toda la clase, síntesis por temas y simulacro.", color = c.muted, fontSize = 13.sp)
                        }
                        HelpButton(vm, "clases", size = 18.dp)
                    }
                }
                // Modo simple: la portada muestra solo clases y el repaso; lo demás, a un toque
                val hubSimple = vm.settings.value.simple && !moreTabs
                if (current == null && !vocabOnly && hubSimple) item {
                    Text(
                        "Más: herramientas, energía y racha…", color = c.accent, fontSize = 14.sp,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(c.surface).clickable { moreTabs = true }.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
                if (current == null && !vocabOnly) item {
                    // Juegos con tus textos: abre la sala del último documento que leíste, en la pestaña Juegos
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.surface).clickable {
                            val last = books.filter { !it.trashed && it.type != "comic" }.maxByOrNull { maxOf(it.updated, it.added) }
                            if (last == null) vm.toast = "Agrega un documento para jugar con su texto." else { deck = last.id; tab = "juegos" }
                        }.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconTile(Icons.Rounded.SportsEsports, c.lines[4])
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text("Juegos con tus textos", color = c.ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("Rondas cortas para comprender, conectar ideas y recordar lo que lees.", color = c.muted, fontSize = 13.sp)
                        }
                        HelpButton(vm, "juegos", size = 18.dp)
                    }
                }
                if (current == null && !vocabOnly && !hubSimple) item {
                    // Herramientas a mano (calculadora, graficador, fasores, APA…), no al fondo de la pantalla
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.surface).clickable { vm.toolsOpen = true }.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconTile(Icons.Rounded.Calculate, c.lines[1])
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text("Herramientas", color = c.ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("Calculadora, graficador, fasores, matrices, estadística, APA, foto a texto y más.", color = c.muted, fontSize = 13.sp)
                        }
                        HelpButton(vm, "herramientas", size = 18.dp)
                    }
                }
                if (current == null && !vocabOnly && !hubSimple) item {
                    // Racha y plan según cómo está tu energía hoy
                    var energy by remember { mutableStateOf(false) }
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        StreakCard(vm)
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.band).clickable { energy = true }.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconTile(Icons.Rounded.BatteryChargingFull, c.lines[2])
                            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                Text("¿Cómo está tu energía?", color = c.ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text("Te propongo qué hacer hoy según cómo te sientes.", color = c.muted, fontSize = 13.sp)
                            }
                            HelpButton(vm, "energia", size = 18.dp)
                        }
                    }
                    if (energy) EnergyDialog(
                        vm,
                        onReview = { startReview(10) },
                        onSimulacro = { practice = "simulacro" },
                        onDismiss = { energy = false },
                    )
                }
                // En las pestañas que no son la Ruta, el resumen de hoy se achica a una línea para dejar lugar al contenido
                val compactTop = current != null && tab != "ruta"
                item {
                    if (!compactTop) TodayCard(
                        due.size, study.streak, study.todayCount, onStart = { startReview(SESSION) }, onQuick = { startReview(5) },
                        ahead = if (due.isEmpty()) study.newAhead(deck) else 0, onAhead = { study.pullNew(deck, com.hilo.lector.data.AnkiImport.NEW_PER_DAY) },
                    )
                    else if (due.isNotEmpty()) CompactToday(due.size) { startReview(SESSION) }
                }
                // Tarjetas apartadas porque la pregunta estaba mal
                val held = study.heldCards.filter { current == null || it.bookId == current.id }
                if (held.isNotEmpty() && !vocabOnly) item {
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.surface).clickable { heldOpen = true }.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("🛠", fontSize = 20.sp)
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text("En revisión (${held.size})", color = c.ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("Tarjetas que marcaste como mal hechas. Corrígelas y vuelven al repaso.", color = c.muted, fontSize = 13.sp)
                        }
                        HelpButton(vm, "tipos-error", size = 18.dp)
                    }
                    if (heldOpen) HeldDialog(vm, held, onEdit = { heldOpen = false; editing = it }) { heldOpen = false }
                }
                if (current != null && !vocabOnly && !compactTop) item { ExamCard(vm, current, analysis) }

                if (current == null && !vocabOnly) {
                    // Todas las barajas: una por documento, más la de idiomas
                    // Una sola pasada por las tarjetas para contar las de cada documento (antes se recorrían
                    // todas para cada documento, en cada dibujo: con miles de tarjetas tardaba segundos)
                    val stats = deckStats
                    val withCards = books.filter { b -> stats.containsKey(b.id) }
                    val vocab = study.cards.filter { it.kind == "vocab" }.sortedBy { it.due }
                    // Mazos importados de Anki
                    val decks = stats.keys.filter { it.startsWith("mazo:") }.sorted()
                    if (decks.isNotEmpty()) items(decks, key = { it }) { d ->
                        val all = study.cards.filter { it.bookId == d }
                        DeckRow("Mazo · " + d.removePrefix("mazo:"), stats[d]?.get(0) ?: 0, stats[d]?.get(1) ?: 0) {
                            val l = mixQueue(all.filter { it.due <= today() }).take(SESSION)
                            if (l.isEmpty()) vm.toast = "Ese mazo está al día." else review = l
                        }
                    }
                    if (withCards.isEmpty()) {
                        item { EmptyStudyHint() }
                    } else {
                        item { Label("Tus documentos") }
                        items(withCards, key = { it.id }) { b ->
                            DeckRow(b.title, stats[b.id]?.get(0) ?: 0, stats[b.id]?.get(1) ?: 0) { deck = b.id; tab = "ruta" }
                        }
                        if (vocab.isNotEmpty()) {
                            item {
                                DeckRow("Vocabulario de idiomas", vocab.count { it.due <= today() }, vocab.size) { vocabOnly = true }
                            }
                        }
                    }
                    item {
                        Text(
                            "Las tarjetas vuelven justo antes de que las olvides: si respondes bien, tardan más en volver; si fallas, vuelven pronto.",
                            color = c.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(onClick = { practice = "stats" }, modifier = Modifier.weight(1f).height(52.dp)) { Text("Estadísticas", color = c.ink) }
                            OutlinedButton(onClick = { practice = "simulacro" }, modifier = Modifier.weight(1f).height(52.dp)) { Text("Simulacro", color = c.ink) }
                            HelpButton(vm, "stats")
                        }
                    }
                    item { HubTools(vm, onCrossMap = { cross = true }, onDeck = { id -> deck = id; tab = "ruta" }) }
                } else if (vocabOnly) {
                    val vocab = study.cards.filter { it.kind == "vocab" }
                    // Mazos importados de Anki
                    val decks = study.cards.map { it.bookId }.filter { it.startsWith("mazo:") }.distinct().sorted()
                    if (decks.isNotEmpty()) items(decks, key = { it }) { d ->
                        val all = study.cards.filter { it.bookId == d }
                        DeckRow("Mazo · " + d.removePrefix("mazo:"), all.count { it.due <= today() }, all.size) {
                            val l = mixQueue(all.filter { it.due <= today() }).take(SESSION)
                            if (l.isEmpty()) vm.toast = "Ese mazo está al día." else review = l
                        }
                    }
                    items(vocab, key = { it.id }) { card -> CardRow(card, speaker) { editing = card } }
                } else if (current != null) {
                    val simple = vm.settings.value.simple && !moreTabs
                    val tabs = tabsFor(analysis).filter { !simple || it.first in setOf("ruta", "juegos", "tarjetas", "resaltados", "apuntes") }
                    if (analysis != null && tabs.none { it.first == tab }) tab = "ruta"
                    item {
                        // Una sola fila que se desliza (antes eran cuatro renglones de botones): icono + nombre
                        val rowScroll = rememberScrollState()
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rowScroll),
                            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // «?» de la pestaña que estás viendo
                            HelpButton(vm, when (tab) {
                                "ruta" -> "ruta"; "juegos" -> "juegos"; "guia" -> "guia-tab"; "palabras" -> "palabras"; "glosario" -> "glosario"; "mapa" -> "mapa"
                                "ley" -> "ley"; "plazos" -> "plazos"; "autores", "tiempo" -> "autores"; "fichas" -> "fichas"; "citas" -> "citas"
                                "tarjetas", "resaltados", "apuntes" -> "tarjetas-tab"; else -> "sala"
                            }, tint = c.accent)
                            tabs.forEach { (k, t) -> RoomTab(k, t, k == tab) { tab = k } }
                            if (simple) Text(
                                "Más…", color = c.accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.clip(RoundedCornerShape(50)).border(1.dp, c.accent.copy(alpha = 0.5f), RoundedCornerShape(50))
                                    .clickable { moreTabs = true }.padding(horizontal = 14.dp, vertical = 9.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                    }
                    if (tab in ANALYSIS_TABS) {
                        val an = analysis
                        when {
                            anError -> item {
                                Text("No encontré texto para analizar en este documento. Si es un PDF escaneado, activa «Reconocer texto en escaneados» en Ajustes.", color = c.muted)
                            }
                            an == null -> item {
                                Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    // Sin animación continua: dibujar 60 cuadros por segundo le quita procesador al análisis.
                                    // Solo cambia el contador, una vez por segundo.
                                    var secs by remember { mutableStateOf(0) }
                                    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(1000); secs++ } }
                                    Text("⏳", fontSize = 34.sp)
                                    Text(anProg?.let { (p, n) -> "Leyendo el documento… página ${p + 1} de $n" } ?: "Analizando el texto…", color = c.muted)
                                    if (secs >= 3) Text(
                                        "$secs s · un libro grande tarda la primera vez; después queda guardado y abre al instante.",
                                        color = c.muted, fontSize = 12.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    )
                                }
                            }
                            tab == "ruta" -> item {
                                RouteTab(vm, current, an, open = { practice = it }, goTab = { tab = it }, review = {
                                    val l = mixQueue(study.due(current.id)).take(SESSION)
                                    if (l.isEmpty()) vm.toast = "No hay tarjetas pendientes. ¡Estás al día!" else review = l
                                })
                            }
                            tab == "juegos" -> item { GamesTab(vm, current, an, gamesVer) { game = it } }
                            tab == "guia" -> item { GuideTab(vm, current, an) { t, qs -> quiz = t to qs } }
                            tab == "palabras" -> item { WordsTab(vm, current, an) { editing = it } }
                            tab == "glosario" -> item { GlossaryTab(vm, current, an) }
                            tab == "mapa" -> item { ConceptMapTab(vm, current, an) }
                            tab == "ley" -> {
                                item { OutlinedButton(onClick = { practice = "derecho" }, modifier = Modifier.fillMaxWidth()) { Text("Métodos para Derecho: silogismo, casos, plazos, interpretación…", color = c.ink) } }
                                item { LawTab(vm, current, an) }
                            }
                            tab == "plazos" -> item { DeadlinesTab(vm, current, an) }
                            tab == "autores" -> {
                                item { OutlinedButton(onClick = { practice = "sociologia" }, modifier = Modifier.fillMaxWidth()) { Text("Métodos para Sociología: paradigmas, Mills, diario, ensayo…", color = c.ink) } }
                                item { AuthorsTab(vm, current, an) { ficha = it } }
                            }
                            tab == "tiempo" -> item { TimelineTab(vm, current, an) }
                        }
                    }
                    when (tab) {
                        "fichas" -> item { FichasTab(vm, current, analysis) { ficha = it } }
                        "citas" -> item { CitesTab(vm, current) }
                        "tarjetas" -> {
                            item { NewCardButtons(onNew = { k -> editing = StudyCard(0, current.id, k, "", "", lang = study.langs[current.id].orEmpty(), due = today()) }) }
                            item { LangRow(study.langs[current.id].orEmpty()) { study.setLang(current.id, it) } }
                            item { TextButton(onClick = { exportDeck(vm, ctx, current) }) { Text("Exportar estas tarjetas a Anki") } }
                            val cards = study.cardsOf(current.id).sortedBy { it.due }
                            if (cards.isEmpty()) item { EmptyStudyHint() }
                            items(cards, key = { it.id }) { card -> CardRow(card, speaker) { editing = card } }
                        }
                        "resaltados" -> item { MarksTab(vm, current, onCard = { text, flow, pos, src ->
                            editing = StudyCard(0, current.id, "qa", "", text, source = src, sourcePos = pos, sourceFlow = flow, due = today())
                        }) }
                        "apuntes" -> item { NotesTab(vm, current) }
                    }
                }
            }
        }
    }

    editing?.let { card ->
        CardEditor(
            card = card,
            onDismiss = { editing = null },
            onSave = { nc ->
                if (nc.id == 0L) study.add(nc.copy(id = study.newId(), created = System.currentTimeMillis()))
                else if (nc.held.isNotEmpty()) study.update(nc.copy(held = "", due = today()))
                else study.update(nc)
                editing = null
                vm.toast = if (nc.held.isNotEmpty()) "Corregida: vuelve al repaso hoy." else "Tarjeta guardada."
            },
            onDelete = if (card.id != 0L) ({ study.delete(card.id); editing = null; vm.undoable("Tarjeta borrada") { study.add(card) } }) else null,
        )
    }

    quiz?.let { (t, qs) -> current?.let { b -> QuizOverlay(vm, b, t, qs) { quiz = null } } }

    ficha?.let { f -> current?.let { b -> FichaEditor(vm, b, analysis, f) { ficha = null } } }

    practice?.let { p -> PracticeOverlay(vm, current, analysis, p, onReview = { review = it }) { practice = null } }

    game?.let { g -> val b = current; val an = analysis; if (b != null && an != null) GamePlayer(vm, b, an, g) { game = null; gamesVer++ } }

    review?.let { list ->
        ReviewSession(
            vm = vm, cards = list, speaker = speaker,
            remaining = { study.due(deck).count { !vocabOnly || it.kind == "vocab" } },
            onMore = { startReview(SESSION) },
            onClose = { review = null },
        )
    }
}

@Composable
private fun CompactToday(due: Int, onStart: () -> Unit) {
    val c = LocalHilo.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface).clickable(onClick = onStart).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("$due ${if (due == 1) "tarjeta" else "tarjetas"} para hoy", color = c.ink, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Text("Repasar ›", color = c.accent, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun TodayCard(due: Int, streak: Int, todayCount: Int, onStart: () -> Unit, onQuick: () -> Unit, ahead: Int = 0, onAhead: () -> Unit = {}) {
    val c = LocalHilo.current
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.surface).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("PARA HOY", fontSize = 11.sp, letterSpacing = 0.8.sp, color = c.muted)
                Text(
                    if (due == 0) "Al día" else "$due ${if (due == 1) "tarjeta" else "tarjetas"}",
                    fontFamily = Fonts.display, fontWeight = FontWeight.Bold, fontSize = 30.sp, color = c.ink,
                )
                Text(
                    if (due == 0) "Crea tarjetas mientras lees: mantén el dedo sobre una palabra o frase."
                    else max(1, ceil(minOf(due, SESSION) * 0.2).toInt()).let { m -> if (m == 1) "Un minuto para esta ronda." else "Unos ${pl(m, "minuto", "minutos")} para esta ronda." },
                    fontSize = 13.sp, color = c.muted,
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Rounded.LocalFireDepartment, null, tint = if (streak > 0) Color(0xFFF08A24) else c.muted, modifier = Modifier.size(30.dp))
                Text("$streak ${if (streak == 1) "día" else "días"}", fontSize = 12.sp, color = c.ink, fontWeight = FontWeight.Medium)
                Text("hoy: $todayCount", fontSize = 11.sp, color = c.muted)
            }
        }
        if (due > 0) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onStart, modifier = Modifier.weight(1f).height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.accentInk),
                ) { Text("Repasar ${minOf(due, SESSION)}", fontSize = 16.sp) }
                if (due > 5) {
                    OutlinedButton(onClick = onQuick, modifier = Modifier.height(52.dp)) { Text("Solo 5", color = c.ink) }
                }
            }
        } else if (ahead > 0) {
            // Mazos grandes de Anki: las nuevas entran de a 20 por día, pero se puede pedir más
            OutlinedButton(onClick = onAhead, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Text("Aprender ${minOf(ahead, com.hilo.lector.data.AnkiImport.NEW_PER_DAY)} nuevas más", color = c.ink)
            }
        }
    }
}

@Composable
private fun EmptyStudyHint() {
    val c = LocalHilo.current
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.surface).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("Cómo crear tarjetas", fontWeight = FontWeight.Bold, color = c.ink)
        listOf(
            "Mientras lees, mantén el dedo sobre una palabra o frase.",
            "Toca las palabras clave y elige Completar, Vocabulario o Pregunta.",
            "También puedes resaltar la oración para tenerla en tus resaltados.",
            "Vuelve aquí cada día: una ronda corta es suficiente.",
        ).forEachIndexed { i, t -> Text("${i + 1}. $t", color = c.ink, fontSize = 14.sp) }
    }
}

@Composable
private fun DeckRow(title: String, due: Int, total: Int, onClick: () -> Unit) {
    val c = LocalHilo.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface).clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.School, null, tint = c.accent)
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(title, color = c.ink, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text("$total ${if (total == 1) "tarjeta" else "tarjetas"}", color = c.muted, fontSize = 13.sp)
        }
        if (due > 0) {
            Text(
                "$due hoy", color = c.accentInk, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(c.accent).padding(horizontal = 10.dp, vertical = 4.dp),
            )
        } else {
            Text("al día", color = c.muted, fontSize = 13.sp)
        }
    }
}

@Composable
private fun NewCardButtons(onNew: (String) -> Unit) {
    val c = LocalHilo.current
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("qa" to "+ Pregunta", "vocab" to "+ Vocabulario", "cloze" to "+ Completar").forEach { (k, l) ->
            OutlinedButton(onClick = { onNew(k) }) { Text(l, color = c.ink) }
        }
    }
}

@Composable
private fun LangRow(lang: String, onLang: (String) -> Unit) {
    val c = LocalHilo.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Label("Idioma del documento (para vocabulario y voz)")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            STUDY_LANGS.forEach { (code, name) ->
                val on = code == lang
                Text(
                    name, fontSize = 13.sp, color = if (on) c.accentInk else c.ink,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) c.accent else c.surface)
                        .clickable { onLang(code) }.padding(horizontal = 12.dp, vertical = 7.dp),
                )
            }
        }
    }
}

private fun dueLabel(c: StudyCard): String {
    if (c.held.isNotEmpty()) return "en revisión"
    val d = c.due - today()
    return when {
        d <= 0 -> "hoy"
        d == 1L -> "mañana"
        d < 30 -> "en ${pl(d, "día", "días")}"
        else -> "en ${(d / 30f).roundToInt()} meses"
    }
}

@Composable
private fun CardRow(card: StudyCard, speaker: Speaker, onClick: () -> Unit) {
    val c = LocalHilo.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface).clickable(onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("${kindLabel(card.kind)} · ${dueLabel(card)}", fontSize = 11.sp, color = c.muted)
            Text(card.front, color = c.ink, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (card.back.isNotBlank()) Text(card.back, color = c.accent, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (card.kind == "vocab" && card.lang.isNotBlank()) {
            IconButton(onClick = { speaker.say(card.front, card.lang) }) { Icon(Icons.AutoMirrored.Rounded.VolumeUp, "Escuchar", tint = c.ink) }
        }
    }
}

/** Resaltados del documento (texto y PDF), cada uno se puede volver tarjeta. */
@Composable
private fun MarksTab(vm: HiloViewModel, book: Book, onCard: (text: String, flow: Boolean, pos: Int, src: String) -> Unit) {
    val c = LocalHilo.current
    val ctx = LocalContext.current
    val annots = remember(book.id) { if (book.type == "pdf") AnnotStore(ctx.applicationContext, book.id) else null }
    data class Item(val text: String, val flow: Boolean, val pos: Int, val src: String, val color: Color, val delete: (() -> Unit)?)
    val items = buildList {
        annots?.strokes?.filter { it.highlight && it.text.isNotBlank() }?.sortedBy { it.page }?.let { list ->
            // Une los resaltados seguidos de la misma página en un solo fragmento
            var cur: Item? = null
            for (s in list) {
                val prev = cur
                cur = if (prev != null && prev.pos == s.page && !prev.flow) prev.copy(text = prev.text + " " + s.text)
                else { if (prev != null) add(prev); Item(s.text, false, s.page, "pág. ${s.page + 1}", Color(s.color), null) }
            }
            cur?.let { add(it) }
        }
        vm.study.marksOf(book.id).sortedBy { it.para }.forEach { m ->
            add(Item(m.text, true, m.para, "párrafo ${m.para + 1}", Color(m.color), { vm.study.deleteMark(m.id); vm.undoable("Resaltado borrado") { vm.study.addMark(m) } }))
        }
        annots?.notes?.sortedBy { it.page }?.forEach { n ->
            add(Item("Nota: " + n.text, false, n.page, "pág. ${n.page + 1}", Color(0xFFFFC94D), null))
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (items.isEmpty()) {
            Text(
                "Todavía no hay resaltados. En el PDF usa el pincel → Resaltar; en el modo Texto mantén el dedo sobre una oración y toca Resaltar.",
                color = c.muted, fontSize = 14.sp,
            )
        } else {
            OutlinedButton(onClick = {
                val note = vm.study.notes[book.id].orEmpty()
                val txt = buildString {
                    append(book.title).append("\n\n")
                    items.forEach { append("• ").append(it.text).append(" (").append(it.src).append(")\n") }
                    if (note.isNotBlank()) append("\nApuntes:\n").append(note)
                }
                shareText(ctx, "Resumen: ${book.title}", txt)
            }) { Text("Compartir resumen", color = c.ink) }
        }
        items.forEach { it ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surface).padding(12.dp),
            ) {
                Box(Modifier.width(4.dp).heightIn(min = 40.dp).clip(RoundedCornerShape(2.dp)).background(it.color))
                Column(Modifier.weight(1f).padding(start = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(it.text, color = c.ink, fontSize = 15.sp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(it.src, color = c.muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        TextButton(onClick = { onCard(it.text.removePrefix("Nota: "), it.flow, it.pos, it.src) }) { Text("Tarjeta") }
                        TextButton(onClick = { vm.openAt(book.id, it.flow, it.pos) }) { Text("Ir") }
                        it.delete?.let { del -> TextButton(onClick = del) { Text("Quitar", color = c.lines[0]) } }
                    }
                }
            }
        }
    }
}

@Composable
private fun NotesTab(vm: HiloViewModel, book: Book) {
    val c = LocalHilo.current
    var text by remember(book.id) { mutableStateOf(vm.study.notes[book.id].orEmpty()) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Tus apuntes de este documento. Se guardan solos.", color = c.muted, fontSize = 13.sp)
        OutlinedTextField(
            value = text,
            onValueChange = { text = it; vm.study.setNote(book.id, it) },
            placeholder = { Text("Ideas principales, conceptos, preguntas para la clase…") },
            minLines = 10,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

// =====================================================================
// Editar tarjeta
// =====================================================================

@Composable
private fun CardEditor(card: StudyCard, onDismiss: () -> Unit, onSave: (StudyCard) -> Unit, onDelete: (() -> Unit)?) {
    val c = LocalHilo.current
    var kind by remember { mutableStateOf(card.kind) }
    var front by remember { mutableStateOf(if (card.kind == "cloze") card.context.ifBlank { card.front } else card.front) }
    var back by remember { mutableStateOf(card.back) }
    var ctxText by remember { mutableStateOf(card.context) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        title = { Text(if (card.id == 0L) "Nueva tarjeta" else "Editar tarjeta") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ChoiceRow(listOf("Pregunta", "Vocabulario", "Completar"), listOf("qa", "vocab", "cloze").indexOf(kind)) { i ->
                    kind = listOf("qa", "vocab", "cloze")[i]
                }
                when (kind) {
                    "vocab" -> {
                        OutlinedTextField(front, { front = it }, label = { Text("Palabra o expresión") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(back, { back = it }, label = { Text("Significado o traducción") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(ctxText, { ctxText = it }, label = { Text("Oración de ejemplo (opcional)") }, modifier = Modifier.fillMaxWidth())
                    }
                    "cloze" -> {
                        OutlinedTextField(front, { front = it }, label = { Text("Oración completa") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(back, { back = it }, label = { Text("Palabras que se ocultan") }, modifier = Modifier.fillMaxWidth())
                        Text("Al repasar, esas palabras aparecen como [ … ] y tienes que recordarlas.", fontSize = 12.sp, color = c.muted)
                    }
                    else -> {
                        OutlinedTextField(front, { front = it }, label = { Text("Pregunta") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(back, { back = it }, label = { Text("Respuesta") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                    }
                }
                if (card.source.isNotBlank()) Text("De: ${card.source}", fontSize = 12.sp, color = c.muted)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (front.isBlank() || back.isBlank()) return@TextButton
                val nc = when (kind) {
                    "cloze" -> card.copy(kind = kind, context = front.trim(), front = clozeFront(front.trim(), back.trim()), back = back.trim())
                    "vocab" -> card.copy(kind = kind, front = front.trim(), back = back.trim(), context = ctxText.trim())
                    else -> card.copy(kind = kind, front = front.trim(), back = back.trim())
                }
                onSave(nc)
            }) { Text("Guardar") }
        },
        dismissButton = {
            Row {
                if (onDelete != null) TextButton(onClick = onDelete) { Text("Borrar", color = c.lines[0]) }
                TextButton(onClick = onDismiss) { Text("Cancelar") }
            }
        },
    )
}

/** Oculta las palabras de la respuesta dentro de la oración. */
fun clozeFront(sentence: String, answer: String): String {
    var s = sentence
    answer.split(Regex("\\s+")).map { core(it) }.filter { it.length > 1 }.forEach { w ->
        s = s.replace(Regex("(?<![\\p{L}\\p{N}])" + Regex.escape(w) + "(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE), "[ … ]")
    }
    return if (s == sentence) "$sentence\n\n(¿Qué falta? [ … ])" else s
}

// =====================================================================
// Repaso
// =====================================================================

@Composable
private fun ReviewSession(
    vm: HiloViewModel,
    cards: List<StudyCard>,
    speaker: Speaker,
    remaining: () -> Int,
    onMore: () -> Unit,
    onClose: () -> Unit,
) {
    val c = LocalHilo.current
    val books by vm.repo.books.collectAsStateWithLifecycle()
    var queue by remember(cards) { mutableStateOf(cards) }
    var idx by remember(cards) { mutableIntStateOf(0) }
    var showBack by remember(cards) { mutableStateOf(false) }
    val again = remember(cards) { HashMap<Long, Int>() }
    val start = remember(cards) { mutableLongStateOf(System.currentTimeMillis()) }
    var done by remember(cards) { mutableIntStateOf(0) }
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    var oral by rememberSaveable { mutableStateOf(false) }
    var spoken by remember(cards) { mutableStateOf("") }
    // Calibración: antes de ver la respuesta dices si la sabes; Hilo compara con tu acierto
    var conf by remember(cards) { mutableIntStateOf(0) }
    var overconf by remember(cards) { mutableIntStateOf(0) }
    var streakOk by remember(cards) { mutableIntStateOf(0) }
    // Al tocar «Otra vez»: 0 nada, 1 elegir qué pasó, 2 con qué la confundiste, 3 qué tenía de malo
    var failing by remember(cards) { mutableIntStateOf(0) }
    var confusedWith by remember(cards) { mutableStateOf("") }
    var errNo by remember(cards) { mutableIntStateOf(0) }
    var errConf by remember(cards) { mutableIntStateOf(0) }
    var errBad by remember(cards) { mutableIntStateOf(0) }
    val cur = queue.getOrNull(idx)
    val oralLang = cur?.lang?.ifBlank { null } ?: cur?.let { vm.study.langs[it.bookId] }.orEmpty()
    val dictate = rememberDictation(vm, oralLang) { spoken = it; showBack = true }
    LaunchedEffect(cur?.id, idx, oral) {
        spoken = ""
        if (oral && cur != null) speaker.say(cur.front.replace("[ … ]", "tal cosa").replace("\n", ". "), oralLang.ifBlank { "es" })
    }

    Box(
        Modifier.fillMaxSize().background(c.bg).windowInsetsPadding(WindowInsets.safeDrawing)
            .pointerInput(Unit) { detectTapGestures { } },
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxSize().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, "Terminar", tint = c.ink) }
                LinearProgressIndicator(
                    progress = { if (queue.isEmpty()) 1f else idx.toFloat() / queue.size },
                    color = c.accent, trackColor = c.chip,
                    modifier = Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp)), gapSize = 0.dp, drawStopIndicator = {},
                )
                Text("  ${minOf(idx + 1, queue.size)} / ${queue.size}", color = c.muted, fontSize = 14.sp)
                HelpButton(vm, "repaso", size = 18.dp)
                IconButton(onClick = { oral = !oral; if (!oral) speaker.stop(); vm.toast = if (oral) "Examen oral: escucha la pregunta y responde hablando." else "Examen oral apagado." }) {
                    Icon(if (oral) Icons.Rounded.Mic else Icons.Rounded.MicOff, "Examen oral", tint = if (oral) c.accent else c.muted)
                }
            }

            if (idx >= queue.size) {
                // Fin de la ronda
                val mins = max(1, ((System.currentTimeMillis() - start.longValue) / 60000).toInt())
                val left = remaining()
                Column(
                    Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(Icons.Rounded.LocalFireDepartment, null, tint = Color(0xFFF08A24), modifier = Modifier.size(56.dp))
                    Text("¡Ronda terminada!", fontFamily = Fonts.display, fontWeight = FontWeight.Bold, fontSize = 28.sp, color = c.ink)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Repasaste $done ${if (done == 1) "tarjeta" else "tarjetas"} en $mins min.\nRacha: ${vm.study.streak} ${if (vm.study.streak == 1) "día" else "días"}.",
                        color = c.muted, textAlign = TextAlign.Center, fontSize = 16.sp,
                    )
                    if (overconf > 0) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Ojo: en $overconf ${if (overconf == 1) "tarjeta dijiste" else "tarjetas dijiste"} «Lo sé» y fallaste. Esas vuelven pronto.",
                            color = c.lines[2], textAlign = TextAlign.Center, fontSize = 14.sp,
                        )
                    }
                    if (errNo + errConf + errBad > 0) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            listOfNotNull(
                                errNo.takeIf { it > 0 }?.let { "$it sin saber" },
                                errConf.takeIf { it > 0 }?.let { "$it ${if (it == 1) "confusión" else "confusiones"}" },
                                errBad.takeIf { it > 0 }?.let { "$it ${if (it == 1) "apartada" else "apartadas"} para corregir" },
                            ).joinToString(" · ").replaceFirstChar { it.uppercase() } + ".",
                            color = c.muted, textAlign = TextAlign.Center, fontSize = 14.sp,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    SessionClose(vm, cards.firstOrNull()?.bookId)
                    Spacer(Modifier.height(24.dp))
                    if (left > 0) {
                        Button(
                            onClick = onMore,
                            colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.accentInk),
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                        ) { Text("Otra ronda (quedan $left)") }
                        Spacer(Modifier.height(8.dp))
                    }
                    OutlinedButton(onClick = onClose, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Terminar por hoy", color = c.ink) }
                }
                return@Column
            }

            val card = queue[idx]
            val src = books.firstOrNull { it.id == card.bookId }
            Column(
                Modifier.weight(1f).fillMaxWidth().padding(vertical = 16.dp).clip(RoundedCornerShape(22.dp)).background(c.surface)
                    .clickable { showBack = true }.padding(22.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(kindLabel(card.kind).uppercase(), fontSize = 11.sp, letterSpacing = 0.8.sp, color = c.muted, modifier = Modifier.weight(1f))
                    if (card.kind == "vocab" && card.lang.isNotBlank()) {
                        IconButton(onClick = { speaker.say(card.front, card.lang) }) { Icon(Icons.AutoMirrored.Rounded.VolumeUp, "Escuchar", tint = c.accent) }
                    }
                }
                when {
                    card.kind == "imagen" -> {
                        Text(card.front, color = c.ink, fontSize = 19.sp, lineHeight = 26.sp)
                        OcclusionView(card.context, showBack)
                    }
                    isRich(card.front) -> RichText(card.front, c.ink, 19.sp)
                    else -> Text(card.front, color = c.ink, fontSize = if (card.front.length < 40) 26.sp else 19.sp, lineHeight = if (card.front.length < 40) 32.sp else 27.sp)
                }
                if (showBack) {
                    if (spoken.isNotBlank()) {
                        val keys = remember(card.id) { KeyWords.of(card.back, emptyList(), 8) }
                        val (hit, miss) = KeyWords.coverage(spoken, keys)
                        val pct = if (keys.isEmpty()) 0 else hit.size * 100 / keys.size
                        Text("Dijiste: «$spoken»", color = c.ink, fontSize = 15.sp)
                        Text(
                            "Coincide en $pct %" + if (miss.isNotEmpty()) " · te faltó: " + miss.take(5).joinToString(", ") else "",
                            color = if (pct >= 60) c.lines[1] else c.lines[2], fontSize = 13.sp, fontWeight = FontWeight.Medium,
                        )
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(c.line))
                    when {
                        card.kind == "problema" -> ProblemSteps(card.back.split(Regex("\\n\\s*\\n|\\n(?=\\d+[.)] )")).map { it.trim() }.filter { it.isNotBlank() }, c.ink)
                        isRich(card.back) -> RichText(card.back, c.accent, 19.sp, FontWeight.Medium)
                        else -> Text(card.back, color = c.accent, fontSize = 22.sp, fontWeight = FontWeight.Medium, lineHeight = 28.sp)
                    }
                    if (card.kind == "cloze" && card.context.isNotBlank()) {
                        Text(card.context, color = c.ink, fontSize = 16.sp, lineHeight = 23.sp)
                    }
                    if (card.confused.isNotEmpty()) {
                        Text(
                            "Ojo: antes la confundiste con " + card.confused.joinToString(" · ") { "«$it»" } + ".",
                            color = c.lines[2], fontSize = 14.sp, fontWeight = FontWeight.Medium,
                        )
                    }
                    if (card.kind == "vocab" && card.context.isNotBlank()) {
                        val ans = core(card.front)
                        Text(
                            buildAnnotatedString {
                                val i = card.context.indexOf(ans, ignoreCase = true)
                                if (i >= 0 && ans.isNotEmpty()) {
                                    append(card.context.substring(0, i))
                                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = c.accent)) { append(card.context.substring(i, i + ans.length)) }
                                    append(card.context.substring(i + ans.length))
                                } else append(card.context)
                            },
                            color = c.ink, fontSize = 15.sp, lineHeight = 22.sp,
                        )
                    }
                    if (src != null && card.sourcePos >= 0) {
                        TextButton(onClick = { vm.openAt(card.bookId, card.sourceFlow, card.sourcePos) }) {
                            Text("Ver en «${src.title.take(30)}» · ${card.source}", fontSize = 13.sp)
                        }
                    } else if (src != null) {
                        Text("De: ${src.title}", color = c.muted, fontSize = 12.sp)
                    }
                } else {
                    Spacer(Modifier.height(8.dp))
                    Text("Piensa la respuesta y toca la tarjeta.", color = c.muted, fontSize = 13.sp)
                }
            }

            // Califica y pasa a la siguiente. «Otra vez» pregunta antes qué pasó.
            fun commit(g: Grade, with: String? = null) {
                if (vm.settings.value.haptics) haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                if (with != null) vm.study.confuse(card, with, conf) else vm.study.grade(card, g, conf)
                if (conf == 1 && g == Grade.AGAIN) overconf++
                conf = 0
                done++
                // Dificultad deseable: si aciertas 10 seguidas, adelanta las más difíciles
                streakOk = if (g >= Grade.GOOD) streakOk + 1 else 0
                if (streakOk == 10 && idx + 1 < queue.size) {
                    val rest = queue.drop(idx + 1).sortedByDescending { it.diff }
                    queue = queue.take(idx + 1) + rest
                    vm.toast = "¡10 seguidas! Ahora vienen las más difíciles."
                    streakOk = 0
                }
                val n = again[card.id] ?: 0
                if (g == Grade.AGAIN && n < 2) {
                    again[card.id] = n + 1
                    queue = queue + (vm.study.cards.firstOrNull { it.id == card.id } ?: Srs.schedule(card, g))
                }
                idx++
                showBack = false
            }
            if (!showBack) {
                if (oral) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = dictate,
                            colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.accentInk),
                            modifier = Modifier.weight(1f).height(60.dp),
                        ) { Icon(Icons.Rounded.Mic, null); Text("  Responder hablando", fontSize = 16.sp) }
                        OutlinedButton(onClick = { showBack = true }, modifier = Modifier.height(60.dp)) { Text("Ver", color = c.ink) }
                    }
                } else Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("¿La sabes? Responde en tu cabeza y elige:", color = c.muted, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(Triple(1, "Lo sé", c.accent), Triple(2, "Dudo", c.lines[2]), Triple(3, "No lo sé", c.muted)).forEach { (k, label, col) ->
                            Box(
                                Modifier.weight(1f).height(58.dp).clip(RoundedCornerShape(14.dp)).background(col.copy(alpha = 0.16f))
                                    .border(2.dp, col, RoundedCornerShape(14.dp)).clickable { conf = k; showBack = true },
                                contentAlignment = Alignment.Center,
                            ) { Text(label, color = c.ink, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
                        }
                    }
                }
            } else if (failing == 0) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        Triple(Grade.AGAIN, "Otra vez", c.lines[0]),
                        Triple(Grade.HARD, "Difícil", c.lines[2]),
                        Triple(Grade.GOOD, "Bien", c.accent),
                        Triple(Grade.EASY, "Fácil", c.lines[3]),
                    ).forEach { (g, label, col) ->
                        Column(
                            Modifier.weight(1f).height(64.dp).clip(RoundedCornerShape(14.dp)).background(col)
                                .clickable { if (g == Grade.AGAIN) { failing = 1; confusedWith = "" } else commit(g) },
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                        ) {
                            Text(label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text(Srs.preview(card, g), color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp)
                        }
                    }
                }
            } else {
                FailPanel(
                    vm, card, step = failing, typed = confusedWith,
                    onTyped = { confusedWith = it },
                    onStep = { failing = it },
                    onNotKnown = { errNo++; failing = 0; commit(Grade.AGAIN) },
                    onConfused = { w -> errConf++; failing = 0; commit(Grade.AGAIN, w) },
                    onBad = { why ->
                        errBad++; failing = 0
                        vm.study.hold(card, why)
                        conf = 0; idx++; showBack = false
                        vm.toast = "Tarjeta apartada para revisar. No cuenta como fallo."
                    },
                )
            }
        }
    }
}

/** Los tres tipos de error al fallar una tarjeta. */
@Composable
private fun FailPanel(
    vm: HiloViewModel,
    card: StudyCard,
    step: Int,
    typed: String,
    onTyped: (String) -> Unit,
    onStep: (Int) -> Unit,
    onNotKnown: () -> Unit,
    onConfused: (String) -> Unit,
    onBad: (String) -> Unit,
) {
    val c = LocalHilo.current
    @Composable
    fun Choice(title: String, sub: String, col: Color, onClick: () -> Unit) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(col.copy(alpha = 0.14f))
                .border(1.5.dp, col, RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Text(title, color = c.ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(sub, color = c.muted, fontSize = 12.sp)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                when (step) { 2 -> "¿Con qué la confundiste?"; 3 -> "¿Qué tenía de malo?"; else -> "¿Qué pasó?" },
                color = c.ink, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { onStep(if (step == 1) 0 else 1) }) { Text("Volver") }
        }
        when (step) {
            1 -> {
                Choice("No lo sabía", "Cuenta como fallo y vuelve pronto.", c.lines[0], onNotKnown)
                Choice("Lo confundí con otra cosa…", "Fallo, y anoto con qué para avisarte la próxima vez.", c.lines[2]) { onStep(2) }
                Choice("La pregunta estaba mal", "La aparto para que la corrijas. No cuenta como fallo.", c.muted) { onStep(3) }
            }
            2 -> {
                // Sugerencias: otras respuestas cortas del mismo documento que se parecen a esta
                val sugg = remember(card.id) {
                    val mine = KeyWords.of(card.front + " " + card.back, emptyList(), 12).map { it.lowercase() }.toSet()
                    vm.study.cards.asSequence()
                        .filter { it.id != card.id && it.bookId == card.bookId && it.back.isNotBlank() && it.back.length <= 40 && !it.back.equals(card.back, true) }
                        .map { o -> o.back.trim() to (o.front + " " + o.back).lowercase().split(Regex("[^\\p{L}\\p{N}]+")).count { it in mine } }
                        .sortedByDescending { it.second }.map { it.first }.distinct().take(4).toList()
                }
                OutlinedTextField(
                    value = typed, onValueChange = onTyped, singleLine = true,
                    placeholder = { Text("Ej.: prescripción / caducidad") },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (sugg.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    sugg.forEach { t ->
                        Box(
                            Modifier.clip(RoundedCornerShape(50)).background(c.chip).clickable { onTyped(t) }.padding(horizontal = 12.dp, vertical = 7.dp),
                        ) { Text(t, color = c.ink, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    }
                }
                Button(
                    onClick = { onConfused(typed) }, enabled = typed.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.accentInk),
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                ) { Text("Guardar y seguir") }
            }
            else -> FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("La respuesta está mal", "La pregunta es ambigua", "Le falta contexto", "Está repetida", "Está mal recortada").forEach { why ->
                    Box(
                        Modifier.clip(RoundedCornerShape(50)).background(c.chip).clickable { onBad(why) }.padding(horizontal = 14.dp, vertical = 10.dp),
                    ) { Text(why, color = c.ink, fontSize = 14.sp) }
                }
            }
        }
    }
}

/** Tarjetas apartadas porque la pregunta estaba mal: corregirlas, volverlas al repaso o borrarlas. */
@Composable
private fun HeldDialog(vm: HiloViewModel, list: List<StudyCard>, onEdit: (StudyCard) -> Unit, onDismiss: () -> Unit) {
    val c = LocalHilo.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("En revisión (${list.size})") },
        text = {
            Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Las apartaste porque la pregunta estaba mal. No salen en el repaso ni cuentan en tus estadísticas hasta que las corrijas.", color = c.muted, fontSize = 13.sp)
                list.forEach { card ->
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.bg).padding(10.dp)) {
                        Text(card.held, color = c.lines[2], fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        Text(card.front, color = c.ink, fontSize = 14.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        if (card.back.isNotBlank()) Text(card.back, color = c.accent, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Row {
                            TextButton(onClick = { onEdit(card) }) { Text("Corregir") }
                            TextButton(onClick = { vm.study.release(card); vm.toast = "Vuelve al repaso hoy." }) { Text("Volver al repaso") }
                            TextButton(onClick = { vm.study.delete(card.id); vm.undoable("Tarjeta borrada") { vm.study.add(card) } }) { Text("Borrar", color = c.lines[0]) }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Listo") } },
    )
}

// =====================================================================
// Estudiar un fragmento desde el lector
// =====================================================================

/** Panel para estudiar un fragmento: elegir palabras clave, crear tarjetas, subrayar, buscar y guardar. */
@Composable
fun StudySheet(vm: HiloViewModel, req: StudyRequest, onDismiss: () -> Unit) {
    val c = LocalHilo.current
    val ctx = LocalContext.current
    // Palabras con su posición en la oración, para marcar las que venían elegidas
    val spans = remember(req) { Regex("\\S+").findAll(req.sentence).map { it.range }.toList() }
    val words = remember(req) { spans.map { req.sentence.substring(it) } }
    var sel by remember(req) {
        val pre = if (req.selStart >= 0 && req.selEnd > req.selStart)
            spans.indices.filter { spans[it].last >= req.selStart && spans[it].first < req.selEnd }.toSet() else emptySet()
        mutableStateOf(pre.ifEmpty { if (req.wordIndex in words.indices) setOf(req.wordIndex) else emptySet() })
    }
    var mode by remember(req) { mutableStateOf("") }   // "", "vocab", "qa"
    val answer = words.indices.filter { it in sel }.joinToString(" ") { core(words[it]) }
    var meaning by remember(req) { mutableStateOf("") }
    var question by remember(req) { mutableStateOf("") }
    var reply by remember(req) { mutableStateOf(req.sentence) }
    val lang = vm.study.langs[req.bookId].orEmpty()
    val bookTitle = vm.repo.get(req.bookId)?.title.orEmpty()

    fun create(card: StudyCard) {
        vm.study.add(card.copy(id = vm.study.newId(), created = System.currentTimeMillis(), due = today()))
        vm.toast = "Tarjeta creada. La repasas en Estudio."
        onDismiss()
    }
    fun base(kind: String) = StudyCard(
        0, req.bookId, kind, "", "", lang = lang, source = req.source, sourcePos = req.pos, sourceFlow = req.flow,
    )

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = c.surface) {
        Column(
            Modifier.padding(horizontal = 18.dp).padding(bottom = 28.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Estudiar este fragmento", fontFamily = Fonts.display, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = c.ink, modifier = Modifier.weight(1f))
                    HelpButton(vm, "fragmento")
                }
                Text(listOf(bookTitle, req.source).filter { it.isNotBlank() }.joinToString(" · "), color = c.muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }

            // 1. El fragmento: se tocan las palabras clave
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.bg).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (sel.isEmpty()) "Toca las palabras clave" else "Elegidas: «${answer.take(60)}»",
                        color = if (sel.isEmpty()) c.muted else c.accent, fontSize = 13.sp, fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    if (sel.isNotEmpty()) Text("Limpiar", color = c.muted, fontSize = 13.sp, modifier = Modifier.clip(RoundedCornerShape(50)).clickable { sel = emptySet() }.padding(horizontal = 8.dp, vertical = 2.dp))
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    words.forEachIndexed { i, w ->
                        val on = i in sel
                        Text(
                            w, fontSize = 17.sp, lineHeight = 24.sp, color = if (on) c.accentInk else c.ink,
                            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier.clip(RoundedCornerShape(8.dp))
                                .background(if (on) c.accent else Color.Transparent)
                                .clickable { sel = if (on) sel - i else sel + i }
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                        )
                    }
                }
            }

            // 2. Crear una tarjeta de repaso
            when (mode) {
                "vocab" -> SheetSection("Tarjeta de vocabulario") {
                    Text("«$answer»", fontWeight = FontWeight.Bold, color = c.ink, fontSize = 18.sp)
                    OutlinedTextField(meaning, { meaning = it }, label = { Text("Significado o traducción") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { mode = "" }) { Text("Volver") }
                        Button(
                            onClick = { if (meaning.isNotBlank()) create(base("vocab").copy(front = answer, back = meaning.trim(), context = req.sentence)) },
                            enabled = meaning.isNotBlank(), modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.accentInk),
                        ) { Text("Guardar tarjeta") }
                    }
                }
                "qa" -> SheetSection("Tarjeta de pregunta") {
                    OutlinedTextField(question, { question = it }, label = { Text("Pregunta") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(reply, { reply = it }, label = { Text("Respuesta") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { mode = "" }) { Text("Volver") }
                        Button(
                            onClick = { if (question.isNotBlank() && reply.isNotBlank()) create(base("qa").copy(front = question.trim(), back = reply.trim())) },
                            enabled = question.isNotBlank() && reply.isNotBlank(), modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.accentInk),
                        ) { Text("Guardar tarjeta") }
                    }
                }
                else -> SheetSection("Crear tarjeta de repaso") {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SheetTile(
                            Icons.Rounded.Style, "Completar",
                            if (sel.isEmpty()) "Elige primero las palabras que quieres ocultar" else "Oculta «${answer.take(24)}» y tú lo recuerdas",
                            sel.isNotEmpty(), Modifier.weight(1f), primary = true,
                        ) { create(base("cloze").copy(front = clozeFront(req.sentence, answer), back = answer, context = req.sentence)) }
                        SheetTile(Icons.Rounded.QuestionMark, "Pregunta", "Escribe tu pregunta y su respuesta", true, Modifier.weight(1f)) {
                            question = if (sel.isNotEmpty()) "¿Qué es o qué significa «$answer»?" else ""
                            mode = "qa"
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SheetTile(Icons.Rounded.Translate, "Vocabulario", "Palabra y su significado (idiomas)", sel.isNotEmpty(), Modifier.weight(1f)) { mode = "vocab" }
                        SheetTile(Icons.Rounded.Lightbulb, "Explícalo", "Con tus palabras, como a un niño (Feynman)", true, Modifier.weight(1f)) {
                            val term = answer.ifBlank { words.getOrNull(req.wordIndex)?.let { core(it) }.orEmpty() }
                            vm.feynman = FeynmanReq(req.bookId, term.ifBlank { req.sentence.take(60) }, req.sentence, emptyList())
                            onDismiss()
                        }
                    }
                }
            }

            // 3. Subrayar con su tipo (lectura activa con colores)
            if (req.onHighlight != null && mode == "") SheetSection("Subrayar como") {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (listOf(Triple("", "Resaltar", PLAIN_HL)) + com.hilo.lector.data.MARK_KINDS).forEach { (k, label, col) ->
                        Row(
                            Modifier.clip(RoundedCornerShape(50)).background(Color(col).copy(alpha = 0.22f))
                                .border(1.dp, Color(col), RoundedCornerShape(50))
                                .clickable { req.onHighlight.invoke(k); onDismiss() }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(12.dp).clip(CircleShape).background(Color(col)))
                            Text(label, color = c.ink, fontSize = 14.sp, modifier = Modifier.padding(start = 6.dp))
                        }
                    }
                }
                Text("Definición, tesis, ejemplo, crítica, dato o duda: cada color es un tipo de idea. Las dudas aparecen en tu ruta de estudio.", color = c.muted, fontSize = 12.sp)
            }

            if (mode == "") {
                // 4. Buscar el término
                LookupRow(term = answer.ifBlank { words.getOrNull(req.wordIndex)?.let { core(it) }.orEmpty() }, lang = lang)
                ArticleRefsRow(vm, req.bookId, req.sentence)

                // 5. Guardar
                SheetSection("Guardar") {
                    val chosen = run {
                        val idx = sel.sorted()
                        if (idx.size >= 4 && idx.last() - idx.first() == idx.size - 1) idx.joinToString(" ") { words[it] } else req.sentence
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SheetChip(Icons.Rounded.FormatQuote, "Citar (APA)") { saveQuote(vm, req, chosen); onDismiss() }
                        SheetChip(Icons.Rounded.EditNote, "A mis apuntes") {
                            val old = vm.study.notes[req.bookId].orEmpty()
                            val entry = "> «$chosen» (${req.source})"
                            vm.study.setNote(req.bookId, if (old.isBlank()) entry else old.trimEnd() + "\n\n" + entry)
                            vm.toast = "Guardado en Apuntes."
                            onDismiss()
                        }
                        SheetChip(Icons.Rounded.ContentCopy, "Copiar") {
                            copyText(ctx, if (sel.isEmpty()) req.sentence else answer); vm.toast = "Copiado."; onDismiss()
                        }
                        SheetChip(Icons.Rounded.Share, "Compartir") { share(ctx, "«${req.sentence}» — ${listOf(bookTitle, req.source).filter { it.isNotBlank() }.joinToString(", ")}") }
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    val c = LocalHilo.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title.uppercase(), color = c.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        content()
    }
}

@Composable
private fun SheetTile(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String, enabled: Boolean, modifier: Modifier, primary: Boolean = false, onClick: () -> Unit) {
    val c = LocalHilo.current
    val bg = if (primary && enabled) c.accent else c.bg
    val fg = if (primary && enabled) c.accentInk else c.ink
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(bg).border(1.dp, if (primary && enabled) c.accent else c.line, RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, onClick = onClick).padding(12.dp)
            .then(if (enabled) Modifier else Modifier.alpha(0.45f)),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, null, tint = if (primary && enabled) fg else c.accent, modifier = Modifier.size(22.dp))
        Text(title, color = fg, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Text(sub, color = fg.copy(alpha = 0.75f), fontSize = 12.sp, lineHeight = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun SheetChip(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    val c = LocalHilo.current
    Row(
        Modifier.clip(RoundedCornerShape(50)).border(1.dp, c.line, RoundedCornerShape(50)).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = c.accent, modifier = Modifier.size(18.dp))
        Text(label, color = c.ink, fontSize = 14.sp, modifier = Modifier.padding(start = 6.dp))
    }
}

private fun roomIcon(k: String) = when (k) {
    "ruta" -> Icons.Rounded.Route
    "juegos" -> Icons.Rounded.SportsEsports
    "guia" -> Icons.Rounded.MenuBook
    "palabras" -> Icons.Rounded.BubbleChart
    "glosario" -> Icons.Rounded.Abc
    "mapa" -> Icons.Rounded.Hub
    "ley" -> Icons.Rounded.Gavel
    "plazos" -> Icons.Rounded.Event
    "autores" -> Icons.Rounded.Groups
    "tiempo" -> Icons.Rounded.Timeline
    "fichas" -> Icons.Rounded.StickyNote2
    "citas" -> Icons.Rounded.FormatQuote
    "tarjetas" -> Icons.Rounded.Style
    "resaltados" -> Icons.Rounded.BorderColor
    else -> Icons.Rounded.EditNote
}

/** Pestaña de la sala de estudio: la elegida se pinta y se acomoda a la vista. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun RoomTab(key: String, label: String, on: Boolean, onClick: () -> Unit) {
    val c = LocalHilo.current
    val bring = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
    LaunchedEffect(on) { if (on) runCatching { bring.bringIntoView() } }
    Row(
        Modifier.bringIntoViewRequester(bring).clip(RoundedCornerShape(50))
            .background(if (on) c.accent else c.surface)
            .border(1.dp, if (on) c.accent else c.line.copy(alpha = 0.6f), RoundedCornerShape(50))
            .clickable(onClick = onClick).padding(start = 12.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(roomIcon(key), null, tint = if (on) c.accentInk else c.accent, modifier = Modifier.size(17.dp))
        Text(label, color = if (on) c.accentInk else c.ink, fontSize = 14.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1)
    }
}
