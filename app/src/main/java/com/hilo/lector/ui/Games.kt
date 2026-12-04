package com.hilo.lector.ui

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hilo.lector.HiloViewModel
import com.hilo.lector.data.Book
import com.hilo.lector.data.StudyCard
import com.hilo.lector.data.pl
import com.hilo.lector.data.today
import com.hilo.lector.text.Analysis
import com.hilo.lector.text.GChoice
import com.hilo.lector.text.GExplain
import com.hilo.lector.text.GFlash
import com.hilo.lector.text.GOrder
import com.hilo.lector.text.GPairs
import com.hilo.lector.text.GTrueFalse
import com.hilo.lector.text.Games
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

/*
 * Apartado «Juegos»: cada juego practica una habilidad de lectura con TU documento
 * (la lógica y la investigación que la respalda están en text/Games.kt).
 */

// ---------- progreso guardado ----------

/** Nivel (1 a 3), mejor puntaje y veces jugadas de cada juego, más los días en que jugaste. */
private class GameProgress(
    val levels: MutableMap<String, Int>, val best: MutableMap<String, Int>, val plays: MutableMap<String, Int>, val days: MutableList<Long>,
    val right: MutableMap<String, Int> = HashMap(), val asked: MutableMap<String, Int> = HashMap(),
) {
    fun level(k: String) = levels[k] ?: 1
    /** Porcentaje de aciertos de siempre en ese juego (null si casi no lo jugaste). */
    fun accuracy(k: String): Int? = asked[k]?.takeIf { it >= 4 }?.let { ((right[k] ?: 0) * 100.0 / it).toInt() }
    fun playedToday() = today() in days
    /** Días seguidos jugando, contando hoy o ayer. */
    fun streak(): Int {
        val set = days.toSet(); var d = today(); if (d !in set) d -= 1
        var n = 0; while (d in set) { n++; d-- }
        return n
    }
}

private fun loadProgress(vm: HiloViewModel): GameProgress {
    val o = runCatching { JSONObject(vm.motor["juegos"]) }.getOrNull() ?: JSONObject()
    fun map(k: String) = HashMap<String, Int>().also { m -> o.optJSONObject(k)?.let { j -> j.keys().forEach { m[it] = j.optInt(it) } } }
    val days = ArrayList<Long>().also { l -> o.optJSONArray("dias")?.let { a -> for (i in 0 until a.length()) l.add(a.optLong(i)) } }
    return GameProgress(map("nivel"), map("mejor"), map("veces"), days, map("bien"), map("total"))
}

private fun saveProgress(vm: HiloViewModel, p: GameProgress) {
    fun obj(m: Map<String, Int>) = JSONObject().also { j -> m.forEach { (k, v) -> j.put(k, v) } }
    val o = JSONObject().put("nivel", obj(p.levels)).put("mejor", obj(p.best)).put("veces", obj(p.plays))
        .put("bien", obj(p.right)).put("total", obj(p.asked))
        .put("dias", JSONArray(p.days.distinct().sorted().takeLast(120)))
    vm.motor.put("juegos", o.toString())
}

// ---------- portada del apartado ----------

/** Pestaña «Juegos» de la sala de estudio. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GamesTab(vm: HiloViewModel, book: Book, a: Analysis, version: Int, onPlay: (String) -> Unit) {
    val c = LocalHilo.current
    // Contar qué juegos alcanzan tarda en un libro grande: fuera del hilo de la pantalla
    val availOrNull by produceState<Map<String, Int>?>(null, a) { value = withContext(Dispatchers.Default) { Games.available(a) } }
    val avail = availOrNull ?: emptyMap()
    val prog = remember(version) { loadProgress(vm) }   // «version» sube al cerrar una partida
    val playable = Games.ALL.filter { (avail[it.key] ?: 0) >= Games.minimum(it.key) }
    var why by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.surface).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Juegos con tu texto", color = c.ink, fontFamily = Fonts.display, fontWeight = FontWeight.Bold, fontSize = 20.sp, modifier = Modifier.weight(1f))
                HelpButton(vm, "juegos", tint = c.accent)
            }
            Text(
                "Rondas cortas con lo que estás estudiando de «${book.title}». Practicar con tu propio material es lo que de verdad ayuda a comprender y recordar.",
                color = c.muted, fontSize = 14.sp, lineHeight = 20.sp,
            )
            val st = prog.streak()
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                // Meta del día: una ronda. Pequeña a propósito: lo que suma es volver cada día.
                val done = prog.playedToday()
                Text(
                    if (done) "✓ Meta de hoy cumplida" else "Meta de hoy: una ronda",
                    color = if (done) c.lines[1] else c.ink, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(if (done) c.lines[1].copy(alpha = 0.14f) else c.chip).padding(horizontal = 10.dp, vertical = 4.dp),
                )
                if (st > 0) Text("🔥 ${pl(st, "día seguido", "días seguidos")}", color = c.lines[2], fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            }
            if (availOrNull == null) Text("Preparando los juegos con tu texto…", color = c.muted, fontSize = 13.sp)
            if (playable.size >= 2) Button(
                onClick = { onPlay("mix") }, modifier = Modifier.fillMaxWidth().height(52.dp),
                colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.accentInk), shape = RoundedCornerShape(16.dp),
            ) { Text("▶  Entrenamiento de 5 minutos", fontWeight = FontWeight.Bold, fontSize = 16.sp) }
            if (playable.size >= 2) Text("Tres juegos distintos seguidos: alternar refuerza más que repetir uno solo.", color = c.muted, fontSize = 12.sp)
        }

        if (availOrNull != null) Games.ALL.sortedByDescending { (avail[it.key] ?: 0) >= Games.minimum(it.key) }.forEach { g ->
            val ok = (avail[g.key] ?: 0) >= Games.minimum(g.key)
            val lvl = prog.level(g.key)
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.surface)
                    .then(if (ok) Modifier.clickable { onPlay(g.key) } else Modifier)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(46.dp).clip(CircleShape).background(if (ok) c.chip else c.bg), contentAlignment = Alignment.Center) {
                    Text(g.emoji, fontSize = 22.sp, color = if (ok) c.ink else c.muted)
                }
                Column(Modifier.weight(1f).padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(g.title, color = if (ok) c.ink else c.muted, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f, fill = false))
                        Spacer(Modifier.width(8.dp))
                        Text(g.skill, color = c.accent, fontSize = 11.sp, modifier = Modifier.clip(RoundedCornerShape(50)).background(c.chip).padding(horizontal = 8.dp, vertical = 2.dp))
                    }
                    Text(
                        if (ok) g.what else when (g.key) {
                            "autor" -> "Hace falta un texto que cite a dos autores o más."
                            "fechas" -> "Hace falta un texto con cuatro fechas o más."
                            "causa" -> "Este texto casi no tiene causas y efectos explícitos («porque», «por lo tanto»…)."
                            "puente", "intruso" -> "Este texto es corto para encontrar conceptos conectados."
                            "parte" -> "Hace falta un texto con capítulos o títulos (un EPUB, un Word o un Markdown con encabezados)."
                            "explica" -> "Este texto es corto: hay pocos conceptos que se repitan con otros."
                            else -> "Este texto es corto para este juego."
                        },
                        color = c.muted, fontSize = 13.sp, lineHeight = 18.sp,
                    )
                    if (ok) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        repeat(3) { i -> Box(Modifier.size(7.dp).clip(CircleShape).background(if (i < lvl) c.accent else c.line)) }
                        Text("  Nivel $lvl", color = c.muted, fontSize = 12.sp)
                        prog.best[g.key]?.takeIf { it > 0 }?.let { Text(" · récord $it", color = c.muted, fontSize = 12.sp) }
                        prog.accuracy(g.key)?.let { Text(" · $it % bien", color = c.muted, fontSize = 12.sp) }
                    }
                }
            }
        }

        Text(
            if (why) "Ocultar por qué estos juegos" else "¿Por qué estos juegos y no «gimnasia cerebral»?",
            color = c.accent, fontSize = 14.sp, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { why = !why }.padding(vertical = 6.dp),
        )
        if (why) Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.surface).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                "Los juegos de memoria o reacción genéricos te hacen mejor en ese juego, pero casi no se notan al leer: así lo muestran los estudios que los revisaron. " +
                    "Lo que sí mejora la comprensión y la memoria es practicar con el texto que estudias:",
                color = c.ink, fontSize = 14.sp, lineHeight = 20.sp,
            )
            listOf(
                "Recordar sin mirar (práctica de recuperación): la técnica de estudio con más respaldo.",
                "Ver cómo está armado el texto (orden, causa y efecto): mejora mucho la comprensión, también con dificultades de lectura.",
                "Conectar conceptos, como en un mapa conceptual: ayuda a retener.",
                "Alternar juegos y volver otro día: reparte el esfuerzo y fija mejor que una sola sesión larga.",
                "Con TDAH: rondas cortas, respuesta al instante y niveles que se ajustan solos ayudan a sostener la atención.",
            ).forEach { Text("• $it", color = c.ink, fontSize = 14.sp, lineHeight = 20.sp) }
            Text("Cada pregunta sale de una oración de tu documento: si fallas, puedes ir a leerla o guardarla como tarjeta para el repaso.", color = c.muted, fontSize = 13.sp, lineHeight = 18.sp)
        }
    }
}

// ---------- la partida ----------

private sealed class GItem {
    abstract val game: String
    data class Choice(override val game: String, val q: GChoice, val typed: Boolean) : GItem()
    data class Order(override val game: String, val q: GOrder) : GItem()
    data class Pairs(override val game: String, val q: GPairs) : GItem()
    data class TrueFalse(override val game: String, val q: GTrueFalse, val seconds: Int) : GItem()
    data class Explain(override val game: String, val q: GExplain, val hint: Boolean) : GItem()
    data class Flash(override val game: String, val q: GFlash) : GItem()
}

/** Lo que quedó para repasar: texto para mostrar, de qué párrafo y cómo hacer la tarjeta. */
private data class Miss(val label: String, val para: Int, val front: String, val back: String, val kind: String)

private fun buildItems(a: Analysis, game: String, level: Int, mix: Boolean, rnd: Random): List<GItem> {
    val n = if (mix) 4 else 8
    return when (game) {
        "palabra" -> Games.cloze(a, rnd, n, if (level == 1) 3 else 4).map { GItem.Choice(game, it, typed = level >= 3) }
        "puente" -> Games.bridge(a, rnd, if (mix) 3 else 6, if (level == 1) 3 else 4).map { GItem.Choice(game, it, false) }
        "autor" -> Games.whoSaid(a, rnd, n, if (level == 1) 3 else 4).map { GItem.Choice(game, it, false) }
        "orden" -> Games.order(a, rnd, if (mix) 2 else 3, level + 2).map { GItem.Order(game, it) }
        "fechas" -> Games.timeline(a, rnd, if (mix) 1 else 3, level + 3).map { GItem.Order(game, it) }
        "parejas" -> Games.pairs(a, rnd, if (mix) 1 else 2, level + 2).map { GItem.Pairs(game, it) }
        "causa" -> Games.causes(a, rnd, if (mix) 1 else 2, level + 2).map { GItem.Pairs(game, it) }
        "vf" -> Games.trueFalse(a, rnd, if (mix) 6 else 10).map { GItem.TrueFalse(game, it, if (level >= 3) 12 else 0) }
        "intruso" -> Games.intruder(a, rnd, if (mix) 3 else 6, if (level >= 3) 4 else 3).map { GItem.Choice(game, it, false) }
        "parte" -> Games.partOf(a, rnd, if (mix) 3 else 6, if (level == 1) 2 else if (level == 2) 3 else 4).map { GItem.Choice(game, it, false) }
        "explica" -> Games.explain(a, rnd, if (mix) 1 else 3).map { GItem.Explain(game, it, hint = level == 1) }
        "relampago" -> when (level) {
            1 -> Games.flash(a, rnd, if (mix) 2 else 5, 3, 2, 0.8)
            2 -> Games.flash(a, rnd, if (mix) 2 else 5, 3, 3, 1.0)
            else -> Games.flash(a, rnd, if (mix) 2 else 5, 4, 4, 1.3)
        }.map { GItem.Flash(game, it) }
        else -> emptyList()
    }
}

/** Una ronda: un juego o el entrenamiento mixto («mix»). */
@Composable
fun GamePlayer(vm: HiloViewModel, book: Book, a: Analysis, key: String, onClose: () -> Unit) {
    val c = LocalHilo.current
    val haptic = LocalHapticFeedback.current
    var seed by remember { mutableIntStateOf(Random.nextInt()) }
    val prog = remember { loadProgress(vm) }
    // Juegos de la ronda: en el mixto, tres disponibles, empezando por los que menos jugaste.
    // Se arma fuera del hilo de la pantalla (en un libro grande, buscar los reactivos tarda).
    val round by produceState<Pair<List<String>, List<GItem>>?>(null, seed) {
        value = withContext(Dispatchers.Default) {
            val plan = if (key != "mix") listOf(key) else {
                val av = Games.available(a)
                Games.ALL.filter { (av[it.key] ?: 0) >= Games.minimum(it.key) }.shuffled(Random(seed))
                    .sortedBy { prog.plays[it.key] ?: 0 }.take(3).map { it.key }
            }
            val rnd = Random(seed)
            plan to plan.flatMap { g -> runCatching { buildItems(a, g, prog.level(g), key == "mix", rnd) }.getOrDefault(emptyList()) }
        }
    }
    val plan = round?.first.orEmpty()
    val items = round?.second.orEmpty()
    val startLevels = remember(round) { plan.associateWith { prog.level(it) } }
    var idx by remember(seed) { mutableIntStateOf(0) }
    var points by remember(seed) { mutableIntStateOf(0) }
    var streak by remember(seed) { mutableIntStateOf(0) }
    val got = remember(seed) { HashMap<String, Pair<Int, Int>>() }    // juego → (aciertos, total)
    val misses = remember(seed) { mutableStateListOf<Miss>() }
    var finished by remember(seed) { mutableStateOf(false) }

    fun buzz(ok: Boolean) {
        if (vm.settings.value.haptics) haptic.performHapticFeedback(if (ok) HapticFeedbackType.TextHandleMove else HapticFeedbackType.LongPress)
    }

    /** Registra el resultado de un reactivo (score de 0 a 1) y pasa al siguiente. */
    fun record(item: GItem, score: Double, miss: Miss?) {
        val ok = score >= 0.99
        val (g, t) = got[item.game] ?: (0 to 0)
        got[item.game] = (g + if (ok) 1 else 0) to (t + 1)
        if (ok) { streak++; points += 10 + minOf(streak - 1, 5) * 2 } else { streak = 0; points += (score * 10).toInt() }
        if (!ok && miss != null) misses.add(miss)
        buzz(ok)
    }

    fun next() {
        if (idx + 1 >= items.size) {
            finished = true
            plan.forEach { g ->
                val (ok, tot) = got[g] ?: (0 to 0)
                prog.levels[g] = Games.nextLevel(prog.level(g), ok, tot)
                prog.plays[g] = (prog.plays[g] ?: 0) + 1
                prog.right[g] = (prog.right[g] ?: 0) + ok
                prog.asked[g] = (prog.asked[g] ?: 0) + tot
            }
            val bestKey = if (key == "mix") "mix" else key
            if (points > (prog.best[bestKey] ?: 0)) prog.best[bestKey] = points
            prog.days.add(today())
            saveProgress(vm, prog)
        } else idx++
    }

    val title = if (key == "mix") "Entrenamiento" else Games.info(key).let { "${it.emoji} ${it.title}" }
    OverlayFrame(title, onClose = onClose) {
        if (round == null) {
            Text("Armando la ronda con tu texto…", color = c.muted)
            return@OverlayFrame
        }
        if (items.isEmpty()) {
            Text("Este documento no alcanza para armar una ronda de este juego. Prueba con otro juego o con un texto más largo.", color = c.muted)
            return@OverlayFrame
        }
        if (finished) {
            RoundSummary(vm, book, prog, plan, startLevels, got, points, misses, isMix = key == "mix", onAgain = { seed = Random.nextInt() }, onClose = onClose)
            return@OverlayFrame
        }
        val item = items[idx]
        // Encabezado: avance, puntos y racha
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (key == "mix") Text(Games.info(item.game).let { "${it.emoji} ${it.title}" }, color = c.ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.weight(1f))
            else Text("${idx + 1} de ${items.size}", color = c.muted, fontSize = 14.sp, modifier = Modifier.weight(1f))
            if (streak >= 2) Text("🔥 $streak  ", color = c.lines[2], fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text("⭐ $points", color = c.ink, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
        val shown by animateFloatAsState((idx.toFloat() / items.size), tween(400), label = "avance")
        LinearProgressIndicator(
            progress = { shown }, modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
            color = c.accent, trackColor = c.line, drawStopIndicator = {}, gapSize = 0.dp,
        )
        when (item) {
            is GItem.Choice -> ChoiceGame(vm, book, item, onDone = { s, m -> record(item, s, m) }, onNext = { next() })
            is GItem.Order -> OrderGame(vm, book, item, onDone = { s, m -> record(item, s, m) }, onNext = { next() })
            is GItem.Pairs -> PairsGame(item, onDone = { s, m -> record(item, s, m) }, onNext = { next() })
            is GItem.TrueFalse -> TrueFalseGame(vm, book, item, onDone = { s, m -> record(item, s, m) }, onNext = { next() })
            is GItem.Explain -> ExplainGame(vm, book, item, onDone = { s, m -> record(item, s, m) }, onNext = { next() })
            is GItem.Flash -> FlashGame(vm, book, item, onDone = { s, m -> record(item, s, m) }, onNext = { next() })
        }
    }
}

// ---------- piezas visuales comunes ----------

@Composable
private fun PromptCard(content: @Composable () -> Unit) {
    val c = LocalHilo.current
    // Tarjeta de la pregunta: con una franja del color de Hilo a la izquierda, para que se distinga de las opciones
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.surface).height(IntrinsicSize.Min)) {
        Box(Modifier.width(5.dp).fillMaxHeight().background(c.accent))
        Box(Modifier.weight(1f).padding(18.dp)) { content() }
    }
}

/** Texto con el hueco «_____» resaltado. */
@Composable
private fun BlankText(t: String, size: Int = 18) {
    val c = LocalHilo.current
    val s = buildAnnotatedString {
        var rest = t
        while (true) {
            val i = rest.indexOf("___")
            if (i < 0) { append(rest); break }
            append(rest.substring(0, i))
            var j = i; while (j < rest.length && rest[j] == '_') j++
            withStyle(SpanStyle(color = c.accent, fontWeight = FontWeight.Bold)) { append(" ______ ") }
            rest = rest.substring(j)
        }
    }
    Text(s, color = c.ink, fontSize = size.sp, lineHeight = (size * 1.45).sp)
}

/** Botón grande de respuesta; al corregir se pinta verde (correcta) o rojo (la que elegiste mal). */
@Composable
private fun AnswerButton(text: String, state: Int, enabled: Boolean, index: Int = -1, onClick: () -> Unit) {
    // state: 0 normal, 1 correcta, 2 elegida y mal, 3 atenuada
    val c = LocalHilo.current
    val good = c.lines[1]; val bad = c.lines[0]
    val bg by animateColorAsState(
        when (state) { 1 -> good.copy(alpha = 0.18f); 2 -> bad.copy(alpha = 0.15f); else -> c.surface }, tween(220), label = "fondo",
    )
    val border = when (state) { 1 -> good; 2 -> bad; else -> c.line }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(14.dp)).background(bg).border(1.5.dp, border, RoundedCornerShape(14.dp))
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Letra de la opción (A, B, C…) en un círculo: al corregir, se vuelve ✓ o ✗
        if (index >= 0) {
            val badge = when (state) { 1 -> good; 2 -> bad; else -> c.chip }
            Box(Modifier.padding(end = 12.dp).size(30.dp).clip(CircleShape).background(badge), contentAlignment = Alignment.Center) {
                Text(
                    when (state) { 1 -> "✓"; 2 -> "✗"; else -> ('A' + index).toString() },
                    color = if (state == 1 || state == 2) Color.White else c.muted, fontWeight = FontWeight.Bold, fontSize = 14.sp,
                )
            }
        }
        Text(text, color = if (state == 3) c.muted else c.ink, fontSize = 16.sp, lineHeight = 22.sp, modifier = Modifier.weight(1f))
        if (index < 0) when (state) {
            1 -> Text("✓", color = good, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            2 -> Text("✗", color = bad, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }
    }
}

/** Después de responder: qué pasó, la fuente, ir al texto, guardar como tarjeta y seguir. */
@Composable
private fun Feedback(vm: HiloViewModel, book: Book, ok: Boolean, headline: String, detail: String?, para: Int, card: Miss?, onNext: () -> Unit) {
    val c = LocalHilo.current
    var saved by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background((if (ok) c.lines[1] else c.lines[2]).copy(alpha = 0.12f)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(headline, color = c.ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        detail?.takeIf { it.isNotBlank() }?.let { Text(it, color = c.ink, fontSize = 14.sp, lineHeight = 20.sp) }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (para >= 0) TextButton(onClick = { vm.openAt(book.id, true, para) }) { Text("Ver en el texto") }
            if (!ok && card != null) TextButton(onClick = {
                if (!saved) {
                    vm.study.add(StudyCard(vm.study.newId(), book.id, card.kind, card.front, card.back, context = card.label,
                        source = if (para >= 0) "párrafo ${para + 1}" else "", sourcePos = para, sourceFlow = true, due = today(), created = System.currentTimeMillis()))
                    saved = true; vm.toast = "Tarjeta creada: vuelve en el repaso."
                }
            }, enabled = !saved) { Text(if (saved) "Tarjeta guardada" else "Hacer tarjeta") }
        }
    }
    Button(
        onClick = onNext, modifier = Modifier.fillMaxWidth().height(52.dp),
        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.accentInk), shape = RoundedCornerShape(16.dp),
    ) { Text("Seguir", fontWeight = FontWeight.Bold, fontSize = 16.sp) }
}

private val CHEERS = listOf("¡Bien!", "¡Exacto!", "¡Eso es!", "¡Muy bien!", "¡Correcto!")

// ---------- opción múltiple (y respuesta escrita) ----------

@Composable
private fun ChoiceGame(vm: HiloViewModel, book: Book, item: GItem.Choice, onDone: (Double, Miss?) -> Unit, onNext: () -> Unit) {
    val c = LocalHilo.current
    val q = item.q
    var picked by remember(q) { mutableIntStateOf(-1) }
    var typed by remember(q) { mutableStateOf("") }
    var typedResult by remember(q) { mutableStateOf<Boolean?>(null) }
    val right = q.options[q.answer]
    val answered = picked >= 0 || typedResult != null

    val miss = when (item.game) {
        "palabra" -> Miss(q.prompt, q.para, q.prompt.replace(Regex("_{3,}"), "[ … ]"), right, "cloze")
        "intruso" -> Miss(q.note, q.para, "¿Qué une a ${q.options.filterIndexed { i, _ -> i != q.answer }.joinToString(", ") { "«$it»" }} en el texto?", q.source.ifBlank { q.note }, "qa")
        "parte" -> Miss(q.prompt, q.para, "¿En qué parte del texto se dice esto? «${q.prompt.take(200)}»", right, "qa")
        "autor" -> Miss(q.prompt, q.para, "¿Quién sostiene esto? " + q.prompt.replace(Regex("_{3,}"), "…"), right, "qa")
        else -> Miss(q.prompt, q.para, q.prompt.replace("¿Qué oración une", "¿Qué une").replace("?", " en el texto?"), q.source, "qa")
    }

    Text(
        when (item.game) {
            "palabra" -> if (item.typed) "Escribe la palabra que falta" else "¿Qué palabra falta?"
            "autor" -> "¿Qué autor va en el espacio?"
            "intruso" -> "Tres de estos conceptos van juntos en tu texto. Uno no."
            "parte" -> "¿De qué capítulo sale esta oración?"
            else -> "Elige la oración que conecta las dos ideas"
        },
        color = c.muted, fontSize = 14.sp,
    )
    PromptCard { BlankText(q.prompt, when (item.game) { "puente" -> 19; "intruso" -> 21; else -> 18 }) }

    if (item.typed) {
        OutlinedTextField(
            typed, { typed = it }, singleLine = true, enabled = typedResult == null, label = { Text("Tu respuesta") },
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = {
                if (typed.isNotBlank() && typedResult == null) { val ok = Games.typedOk(typed, right); typedResult = ok; onDone(if (ok) 1.0 else 0.0, miss) }
            }),
        )
        if (typedResult == null) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { val ok = Games.typedOk(typed, right); typedResult = ok; onDone(if (ok) 1.0 else 0.0, miss) }, enabled = typed.isNotBlank(),
                modifier = Modifier.weight(1f).height(50.dp), colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.accentInk),
            ) { Text("Comprobar") }
            OutlinedButton(onClick = { typedResult = false; onDone(0.0, miss) }, modifier = Modifier.height(50.dp)) { Text("No sé", color = c.ink) }
        }
    } else {
        q.options.forEachIndexed { i, o ->
            val st = when {
                !answered -> 0
                i == q.answer -> 1
                i == picked -> 2
                else -> 3
            }
            AnswerButton(o, st, enabled = !answered, index = i) { picked = i; onDone(if (i == q.answer) 1.0 else 0.0, miss) }
        }
    }

    if (answered) {
        val ok = picked == q.answer || typedResult == true
        Feedback(
            vm, book, ok,
            headline = when {
                ok -> CHEERS[q.prompt.length % CHEERS.size]
                item.game == "puente" -> "No es esa: la correcta está en verde"
                else -> "Era «$right»"
            },
            detail = when (item.game) {
                "puente" -> if (ok) "Esa oración nombra los dos conceptos juntos. " + q.note else q.note
                "palabra" -> (if (item.typed && !ok) "La respuesta era «$right». " else "") + q.note
                "intruso" -> q.note + if (q.source.isNotBlank()) "\n\nEn el texto: «${q.source}»" else ""
                "parte" -> q.note
                else -> if (ok) "" else "La oración completa: «${q.source}»"
            },
            para = q.para, card = miss, onNext = onNext,
        )
    }
}

// ---------- ordenar ----------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OrderGame(vm: HiloViewModel, book: Book, item: GItem.Order, onDone: (Double, Miss?) -> Unit, onNext: () -> Unit) {
    val c = LocalHilo.current
    val q = item.q
    val n = q.pieces.size
    // Mezcla que nunca deja todo en su lugar
    val shuffled = remember(q) {
        val r = Random(q.pieces.hashCode())
        var s = (0 until n).shuffled(r); var tries = 0
        while (s == (0 until n).toList() && tries++ < 10) s = (0 until n).shuffled(r)
        s
    }
    val chosen = remember(q) { mutableStateListOf<Int>() }
    var checked by remember(q) { mutableStateOf(false) }
    val isTime = q.labels.isNotEmpty()

    Text(
        if (isTime) "Toca los hechos del más antiguo al más reciente" else "Toca las oraciones en el orden en que van en el párrafo",
        color = c.muted, fontSize = 14.sp,
    )
    // Lo que ya ordenaste (tocar una pieza la devuelve, mientras no hayas comprobado)
    if (chosen.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        chosen.forEachIndexed { pos, pieceIdx ->
            val right = pieceIdx == pos
            val bc = when { !checked -> c.accent; right -> c.lines[1]; else -> c.lines[0] }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface).border(1.5.dp, bc, RoundedCornerShape(14.dp))
                    .then(if (!checked) Modifier.clickable { chosen.removeAt(pos) } else Modifier).padding(12.dp),
            ) {
                Text("${pos + 1}", color = bc, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.width(26.dp))
                Column(Modifier.weight(1f)) {
                    if (checked && isTime) Text(q.labels[pieceIdx], color = c.accent, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    SignalText(q.pieces[pieceIdx], highlight = checked && !isTime)
                }
                if (checked) Text(if (right) "✓" else "✗", color = bc, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
        }
    }
    // Las que quedan por ubicar
    if (!checked) shuffled.filter { it !in chosen }.forEach { pieceIdx ->
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.chip).clickable { chosen.add(pieceIdx) }.padding(12.dp),
        ) { Text(q.pieces[pieceIdx], color = c.ink, fontSize = 15.sp, lineHeight = 21.sp) }
    }
    if (!checked && chosen.size == n) Button(
        onClick = {
            checked = true
            val s = Games.orderScore(chosen.toList())
            onDone(s, Miss(q.pieces.first(), q.para, if (isTime) "Ordena: " + q.pieces.joinToString(" / ") else "¿Cómo sigue el párrafo que empieza «${q.pieces.first().take(80)}…»?",
                if (isTime) q.labels.joinToString(" → ") else q.pieces.drop(1).joinToString(" "), "qa"))
        },
        modifier = Modifier.fillMaxWidth().height(52.dp), colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.accentInk), shape = RoundedCornerShape(16.dp),
    ) { Text("Comprobar", fontWeight = FontWeight.Bold, fontSize = 16.sp) }
    if (!checked && chosen.isNotEmpty() && chosen.size < n) Text("Toca una pieza numerada para devolverla.", color = c.muted, fontSize = 12.sp)

    if (checked) {
        val s = Games.orderScore(chosen.toList())
        val ok = s >= 0.99
        Feedback(
            vm, book, ok,
            headline = if (ok) "¡Orden perfecto!" else if (s >= 0.5) "Casi: algunas piezas van en otro lugar" else "El orden era otro",
            detail = if (ok) (if (isTime) "" else "Las palabras resaltadas («sin embargo», «por lo tanto»…) son las pistas del orden.")
            else (if (isTime) "Orden correcto: " + q.labels.joinToString(" → ") else "El orden correcto:\n" + q.pieces.mapIndexed { i, p -> "${i + 1}. $p" }.joinToString("\n")),
            para = q.para, card = null, onNext = onNext,
        )
    }
}

/** Oración con las palabras de enlace resaltadas (pistas del orden). */
@Composable
private fun SignalText(t: String, highlight: Boolean) {
    val c = LocalHilo.current
    if (!highlight) { Text(t, color = c.ink, fontSize = 15.sp, lineHeight = 21.sp); return }
    val rs = Games.signals(t)
    val s = buildAnnotatedString {
        var last = 0
        rs.forEach { r ->
            append(t.substring(last, r.first))
            withStyle(SpanStyle(color = c.accent, fontWeight = FontWeight.Bold)) { append(t.substring(r.first, r.last + 1)) }
            last = r.last + 1
        }
        append(t.substring(last))
    }
    Text(s, color = c.ink, fontSize = 15.sp, lineHeight = 21.sp)
}

// ---------- parejas ----------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PairsGame(item: GItem.Pairs, onDone: (Double, Miss?) -> Unit, onNext: () -> Unit) {
    val c = LocalHilo.current
    val q = item.q
    val n = q.left.size
    val isCause = item.game == "causa"
    val rightOrder = remember(q) { (0 until n).shuffled(Random(q.right.hashCode())) }
    var sel by remember(q) { mutableIntStateOf(-1) }               // concepto elegido
    val matched = remember(q) { mutableStateListOf<Int>() }
    var errors by remember(q) { mutableIntStateOf(0) }
    var firstFailed by remember(q) { mutableIntStateOf(-1) }        // la primera pareja que costó: esa va a la tarjeta
    var wrongFlash by remember(q) { mutableIntStateOf(-1) }
    var done by remember(q) { mutableStateOf(false) }
    val colors = listOf(c.lines[3], c.lines[1], c.lines[4], c.lines[2], c.lines[0])

    LaunchedEffect(wrongFlash) { if (wrongFlash >= 0) { delay(650); wrongFlash = -1 } }

    Text(
        if (isCause) "Elige una causa y después lo que provoca" else "Elige un concepto y después lo que significa",
        color = c.muted, fontSize = 14.sp,
    )
    // Arriba: conceptos (o causas)
    if (isCause) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        (0 until n).forEach { i -> PairChip(q.left[i], i == sel, matched.indexOf(i).let { if (it >= 0) colors[it % colors.size] else null }, full = true) { if (i !in matched && !done) sel = i } }
    } else FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        (0 until n).forEach { i -> PairChip(q.left[i], i == sel, matched.indexOf(i).let { if (it >= 0) colors[it % colors.size] else null }, full = false) { if (i !in matched && !done) sel = i } }
    }
    Text(if (isCause) "Efectos" else "Significados", color = c.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
    rightOrder.forEach { j ->
        val m = matched.indexOf(j)
        val col = if (m >= 0) colors[m % colors.size] else null
        val bc = when { col != null -> col; wrongFlash == j -> c.lines[0]; else -> c.line }
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(col?.copy(alpha = 0.12f) ?: c.surface).border(1.5.dp, bc, RoundedCornerShape(14.dp))
                .then(if (m < 0 && !done) Modifier.clickable {
                    if (sel < 0) return@clickable
                    if (sel == j) {
                        matched.add(j); sel = -1
                        if (matched.size == n) {
                            done = true
                            val s = ((n - errors).coerceAtLeast(0)).toDouble() / n
                            val f = firstFailed.coerceAtLeast(0)
                            onDone(s, if (errors > 0) Miss(q.left[f], q.paras[f],
                                if (isCause) "¿Qué provoca esto? ${q.left[f]}" else "¿Qué significa «${q.left[f]}» en el texto?",
                                q.right[f], "qa") else null)
                        }
                    } else { errors++; wrongFlash = j; if (firstFailed < 0) firstFailed = sel }
                } else Modifier).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (col != null) Box(Modifier.size(10.dp).clip(CircleShape).background(col))
            if (col != null) Spacer(Modifier.width(10.dp))
            Text(q.right[j], color = c.ink, fontSize = 15.sp, lineHeight = 21.sp, modifier = Modifier.weight(1f))
        }
    }
    if (done) {
        val c2 = LocalHilo.current
        val perfect = errors == 0
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background((if (perfect) c2.lines[1] else c2.lines[2]).copy(alpha = 0.12f)).padding(14.dp),
        ) {
            Text(if (perfect) "¡Todas unidas sin errores!" else "Listo, con ${pl(errors, "intento fallido", "intentos fallidos")}", color = c2.ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
        Button(
            onClick = onNext, modifier = Modifier.fillMaxWidth().height(52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = c2.accent, contentColor = c2.accentInk), shape = RoundedCornerShape(16.dp),
        ) { Text("Seguir", fontWeight = FontWeight.Bold, fontSize = 16.sp) }
    }
}

@Composable
private fun PairChip(text: String, selected: Boolean, matchedColor: Color?, full: Boolean, onClick: () -> Unit) {
    val c = LocalHilo.current
    val bg = when { matchedColor != null -> matchedColor.copy(alpha = 0.18f); selected -> c.accent; else -> c.chip }
    val fg = when { matchedColor != null -> c.ink; selected -> c.accentInk; else -> c.ink }
    Row(
        (if (full) Modifier.fillMaxWidth() else Modifier).clip(RoundedCornerShape(14.dp)).background(bg)
            .border(1.5.dp, matchedColor ?: (if (selected) c.accent else Color.Transparent), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (matchedColor != null) { Text("✓ ", color = matchedColor, fontWeight = FontWeight.Bold) }
        Text(text, color = fg, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, lineHeight = 20.sp)
    }
}

// ---------- verdadero o falso ----------

@Composable
private fun TrueFalseGame(vm: HiloViewModel, book: Book, item: GItem.TrueFalse, onDone: (Double, Miss?) -> Unit, onNext: () -> Unit) {
    val c = LocalHilo.current
    val q = item.q
    var answer by remember(q) { mutableStateOf<Boolean?>(null) }
    var timedOut by remember(q) { mutableStateOf(false) }
    var left by remember(q) { mutableIntStateOf(item.seconds * 10) }
    val miss = Miss(q.statement, q.para, if (q.swapped != null) q.original.replaceFirst(q.swapped.first, "[ … ]") else q.statement, q.swapped?.first ?: "Verdadero", if (q.swapped != null) "cloze" else "qa")

    // Nivel 3: diez o doce segundos para decidir (la barra baja de a poco)
    if (item.seconds > 0) LaunchedEffect(q) {
        while (left > 0 && answer == null) { delay(100); left-- }
        if (answer == null) { timedOut = true; answer = !q.isTrue; onDone(0.0, miss) }
    }

    Text("¿La frase dice lo mismo que el texto?", color = c.muted, fontSize = 14.sp)
    if (item.seconds > 0 && answer == null) LinearProgressIndicator(
        progress = { left / (item.seconds * 10f) }, modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(50)),
        color = if (left < 30) c.lines[0] else c.lines[2], trackColor = c.line, gapSize = 0.dp, drawStopIndicator = {},
    )
    PromptCard { Text(q.statement, color = c.ink, fontSize = 19.sp, lineHeight = 27.sp) }
    if (answer == null) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(true to "Verdadero", false to "Falso").forEach { (v, t) ->
            val col = if (v) c.lines[1] else c.lines[0]
            Box(
                Modifier.weight(1f).height(64.dp).clip(RoundedCornerShape(16.dp)).background(col.copy(alpha = 0.12f)).border(1.5.dp, col, RoundedCornerShape(16.dp))
                    .clickable { answer = v; onDone(if (v == q.isTrue) 1.0 else 0.0, miss) },
                contentAlignment = Alignment.Center,
            ) { Text(t, color = c.ink, fontWeight = FontWeight.Bold, fontSize = 17.sp) }
        }
    } else {
        val ok = !timedOut && answer == q.isTrue
        val detail = if (q.isTrue) "La frase es tal cual el texto." else {
            val (orig, put) = q.swapped!!
            "Cambiaba «$orig» por «$put». El texto dice: «${q.original}»"
        }
        Feedback(
            vm, book, ok,
            headline = when { timedOut -> "Se acabó el tiempo: era ${if (q.isTrue) "verdadero" else "falso"}"; ok -> CHEERS[q.statement.length % CHEERS.size]; else -> "Era ${if (q.isTrue) "verdadero" else "falso"}" },
            detail = detail, para = q.para, card = if (q.isTrue) null else miss, onNext = onNext,
        )
    }
}

// ---------- explícalo con tus palabras ----------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExplainGame(vm: HiloViewModel, book: Book, item: GItem.Explain, onDone: (Double, Miss?) -> Unit, onNext: () -> Unit) {
    val c = LocalHilo.current
    val q = item.q
    var typed by remember(q) { mutableStateOf("") }
    var shown by remember(q) { mutableStateOf(false) }
    val words = typed.trim().split(Regex("\\s+")).count { it.isNotBlank() }
    val miss = Miss("Explica «${q.concept}»", q.para, "Explica con tus palabras: ¿qué es «${q.concept}» en el texto y con qué se relaciona?",
        q.sources.first() + if (q.keywords.isNotEmpty()) " (Se relaciona con: ${q.keywords.joinToString(", ")})" else "", "qa")

    fun compare(gaveUp: Boolean) {
        shown = true
        val cov = if (gaveUp) 0 else Games.covered(typed, q.keywords).size
        onDone(if (!gaveUp && Games.explainOk(typed, q.keywords)) 1.0 else cov.toDouble() / q.keywords.size.coerceAtLeast(1) * 0.8, miss)
    }

    Text("Escribe en dos o tres frases qué es y con qué se relaciona en tu texto. No hace falta que sea perfecto.", color = c.muted, fontSize = 14.sp, lineHeight = 19.sp)
    PromptCard {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(q.concept, color = c.ink, fontFamily = Fonts.display, fontWeight = FontWeight.Bold, fontSize = 26.sp)
            if (item.hint && !shown) Text("Pista: en el texto aparece junto a «${q.keywords.first()}».", color = c.muted, fontSize = 13.sp)
        }
    }
    OutlinedTextField(
        typed, { typed = it }, enabled = !shown, label = { Text("Con tus palabras") }, minLines = 3, maxLines = 7,
        modifier = Modifier.fillMaxWidth(),
    )
    if (!shown) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = { compare(false) }, enabled = words >= 3,
            modifier = Modifier.weight(1f).height(50.dp), colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.accentInk),
        ) { Text("Comparar con el texto") }
        OutlinedButton(onClick = { compare(true) }, modifier = Modifier.height(50.dp)) { Text("No sé", color = c.ink) }
    }
    if (shown) {
        val cov = Games.covered(typed, q.keywords).toSet()
        val ok = typed.isNotBlank() && Games.explainOk(typed, q.keywords)
        Text("Ideas que lo acompañan en el texto", color = c.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            q.keywords.forEachIndexed { i, k ->
                val hit = i in cov
                Text(
                    (if (hit) "✓ " else "") + k, color = c.ink, fontSize = 14.sp, fontWeight = if (hit) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(if (hit) c.lines[1].copy(alpha = 0.18f) else c.chip)
                        .border(1.dp, if (hit) c.lines[1] else Color.Transparent, RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
        Feedback(
            vm, book, ok,
            headline = when {
                typed.isBlank() -> "Así lo dice el texto"
                ok -> "¡Bien explicado! Nombraste ${cov.size} de ${q.keywords.size} ideas"
                cov.isNotEmpty() -> "Vas bien: nombraste ${cov.size} de ${q.keywords.size}"
                else -> "Compara con lo que dice el texto"
            },
            detail = q.sources.joinToString("\n\n") { "«$it»" } +
                if (!ok) "\n\nVuelve a intentarlo mañana: explicarlo otra vez, con lo que ahora sabes, es lo que lo fija." else "",
            para = q.para, card = miss, onNext = onNext,
        )
    }
}

// ---------- lectura relámpago ----------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlashGame(vm: HiloViewModel, book: Book, item: GItem.Flash, onDone: (Double, Miss?) -> Unit, onNext: () -> Unit) {
    val c = LocalHilo.current
    val q = item.q
    var phase by remember(q) { mutableIntStateOf(0) }            // 0 listo, 1 leyendo, 2 marcando, 3 corregido
    var left by remember(q) { mutableIntStateOf(q.seconds * 10) }
    val marked = remember(q) { mutableStateListOf<Int>() }

    if (phase == 1) LaunchedEffect(q) {
        while (left > 0) { delay(100); left-- }
        phase = 2
    }

    when (phase) {
        0 -> {
            Text("Vas a tener ${q.seconds} segundos para leer una oración. Después se esconde y marcas qué conceptos tenía.", color = c.muted, fontSize = 14.sp, lineHeight = 19.sp)
            Button(
                onClick = { phase = 1 }, modifier = Modifier.fillMaxWidth().height(56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.accentInk), shape = RoundedCornerShape(16.dp),
            ) { Text("Estoy listo: mostrar", fontWeight = FontWeight.Bold, fontSize = 16.sp) }
        }
        1 -> {
            Text("Lee con atención…", color = c.muted, fontSize = 14.sp)
            LinearProgressIndicator(
                progress = { left / (q.seconds * 10f) }, modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(50)),
                color = if (left < 20) c.lines[0] else c.lines[2], trackColor = c.line, gapSize = 0.dp, drawStopIndicator = {},
            )
            PromptCard { Text(q.passage, color = c.ink, fontSize = 20.sp, lineHeight = 29.sp) }
            TextButton(onClick = { phase = 2 }) { Text("Ya la leí") }
        }
        else -> {
            if (phase == 3) PromptCard {
                // La oración de nuevo, con los conceptos que estaban resaltados
                val present = q.present.map { q.options[it] }
                val s = buildAnnotatedString {
                    val t = q.passage
                    val marks = present.mapNotNull { w -> Games.findWord(t, w) }.sortedBy { it.first }
                    var last = 0
                    marks.forEach { r ->
                        if (r.first < last) return@forEach
                        append(t.substring(last, r.first))
                        withStyle(SpanStyle(color = c.accent, fontWeight = FontWeight.Bold)) { append(t.substring(r.first, r.last + 1)) }
                        last = r.last + 1
                    }
                    append(t.substring(last))
                }
                Text(s, color = c.ink, fontSize = 17.sp, lineHeight = 25.sp)
            } else Text("¿Cuáles estaban en la oración? Marca ${pl(q.present.size, "concepto", "conceptos")}.", color = c.ink, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                q.options.forEachIndexed { i, o ->
                    val on = i in marked
                    val inside = i in q.present
                    val (bg, bd) = when {
                        phase < 3 -> (if (on) c.accent else c.chip) to (if (on) c.accent else Color.Transparent)
                        on && inside -> c.lines[1].copy(alpha = 0.18f) to c.lines[1]
                        on -> c.lines[0].copy(alpha = 0.14f) to c.lines[0]
                        inside -> c.surface to c.lines[2]
                        else -> c.surface to Color.Transparent
                    }
                    val mark = when { phase < 3 -> ""; on && inside -> "✓ "; on -> "✗ "; inside -> "· "; else -> "" }
                    Text(
                        mark + o, color = if (phase < 3 && on) c.accentInk else c.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(bg).border(1.5.dp, bd, RoundedCornerShape(14.dp))
                            .then(if (phase == 2) Modifier.clickable { if (on) marked.remove(i) else marked.add(i) } else Modifier)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }
            if (phase == 2) Button(
                onClick = {
                    phase = 3
                    val sc = Games.flashScore(q, marked.toSet())
                    onDone(sc, null)
                },
                enabled = marked.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().height(52.dp), colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.accentInk), shape = RoundedCornerShape(16.dp),
            ) { Text("Comprobar", fontWeight = FontWeight.Bold, fontSize = 16.sp) }
            if (phase == 3) {
                val sc = Games.flashScore(q, marked.toSet())
                val hits = marked.count { it in q.present }
                val falseMarks = marked.count { it !in q.present }
                Feedback(
                    vm, book, sc >= 0.99,
                    headline = when { sc >= 0.99 -> "¡Todos, sin errores!"; hits > 0 -> "Encontraste $hits de ${q.present.size}"; else -> "Esta vez se escaparon" },
                    detail = buildList {
                        if (falseMarks > 0) add(if (falseMarks == 1) "Marcaste uno que no estaba (✗)." else "Marcaste $falseMarks que no estaban (✗).")
                        if (hits < q.present.size) add("Los que faltaron van con un punto.")
                        if (sc >= 0.99) add("Leer buscando algo concreto es lo que mantiene la atención en el texto.")
                    }.joinToString(" "),
                    para = q.para, card = null, onNext = onNext,
                )
            }
        }
    }
}

// ---------- resumen de la ronda ----------

@Composable
private fun RoundSummary(
    vm: HiloViewModel, book: Book, prog: GameProgress, plan: List<String>, startLevels: Map<String, Int>,
    got: Map<String, Pair<Int, Int>>, points: Int, misses: List<Miss>, isMix: Boolean, onAgain: () -> Unit, onClose: () -> Unit,
) {
    val c = LocalHilo.current
    val ok = got.values.sumOf { it.first }
    val tot = got.values.sumOf { it.second }.coerceAtLeast(1)
    val p = ok.toDouble() / tot
    Column(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(when { p >= 0.9 -> "🏆"; p >= 0.7 -> "🌟"; p >= 0.5 -> "👍"; else -> "🌱" }, fontSize = 54.sp)
        Text("$ok de $tot", color = c.ink, fontFamily = Fonts.display, fontWeight = FontWeight.Bold, fontSize = 30.sp)
        Text("⭐ ${pl(points, "punto", "puntos")}", color = c.muted, fontSize = 16.sp)
        Text(
            when { p >= 0.9 -> "Lo tienes muy claro."; p >= 0.7 -> "Muy bien: vas entendiendo el texto."; p >= 0.5 -> "Buen trabajo. Lo que fallaste es lo que más conviene repasar."; else -> "Cada error es una pista de qué volver a leer. Mañana va a salir mejor." },
            color = c.ink, fontSize = 15.sp, textAlign = TextAlign.Center, lineHeight = 21.sp,
        )
    }
    // Niveles que subieron o bajaron
    plan.forEach { g ->
        val before = startLevels[g] ?: 1
        val now = prog.level(g)
        val info = Games.info(g)
        val (gk, gt) = got[g] ?: (0 to 0)
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface).padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(info.emoji, fontSize = 20.sp)
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text(info.title, color = c.ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text("$gk de $gt", color = c.muted, fontSize = 12.sp)
            }
            Text(
                when { now > before -> "⬆ Nivel $now"; now < before -> "Nivel $now"; else -> "Nivel $now" },
                color = if (now > before) c.lines[1] else c.muted, fontWeight = if (now > before) FontWeight.Bold else FontWeight.Normal, fontSize = 13.sp,
            )
        }
    }
    if (plan.any { prog.level(it) > (startLevels[it] ?: 1) }) Text("Subiste de nivel: la próxima ronda trae más opciones o piezas.", color = c.lines[1], fontSize = 13.sp)

    if (misses.isNotEmpty()) {
        Text("Para repasar", color = c.ink, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.padding(top = 6.dp))
        misses.take(8).forEach { m ->
            var saved by remember(m) { mutableStateOf(false) }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface).padding(12.dp)) {
                Text(m.label.replace(Regex("_{3,}"), "…").take(220), color = c.ink, fontSize = 14.sp, lineHeight = 19.sp)
                Text("Respuesta: ${m.back.take(160)}", color = c.muted, fontSize = 13.sp, lineHeight = 18.sp)
                Row {
                    if (m.para >= 0) TextButton(onClick = { vm.openAt(book.id, true, m.para) }) { Text("Ver en el texto") }
                    TextButton(onClick = {
                        if (!saved) {
                            vm.study.add(StudyCard(vm.study.newId(), book.id, m.kind, m.front, m.back, context = m.label,
                                source = if (m.para >= 0) "párrafo ${m.para + 1}" else "", sourcePos = m.para, sourceFlow = true, due = today(), created = System.currentTimeMillis()))
                            saved = true
                        }
                    }, enabled = !saved) { Text(if (saved) "Tarjeta guardada" else "Hacer tarjeta") }
                }
            }
        }
        var allSaved by remember(misses.size) { mutableStateOf(false) }
        if (misses.size > 1) TextButton(enabled = !allSaved, onClick = {
            allSaved = true
            misses.forEach { m ->
                if (vm.study.cards.none { it.bookId == book.id && it.front == m.front }) vm.study.add(StudyCard(vm.study.newId(), book.id, m.kind, m.front, m.back, context = m.label,
                    source = if (m.para >= 0) "párrafo ${m.para + 1}" else "", sourcePos = m.para, sourceFlow = true, due = today(), created = System.currentTimeMillis()))
            }
            vm.toast = "Listo: ${pl(misses.size, "tarjeta", "tarjetas")} para el repaso."
        }) { Text(if (allSaved) "Tarjetas creadas" else "Hacer tarjetas de todo lo que fallé") }
    }

    Button(
        onClick = onAgain, modifier = Modifier.fillMaxWidth().height(52.dp).padding(top = 4.dp),
        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.accentInk), shape = RoundedCornerShape(16.dp),
    ) { Text(if (isMix) "Otro entrenamiento" else "Otra ronda", fontWeight = FontWeight.Bold, fontSize = 16.sp) }
    OutlinedButton(onClick = onClose, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(16.dp)) { Text("Volver", color = c.ink) }
    Text("Volver mañana a jugar con este texto fija más que jugar mucho hoy.", color = c.muted, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
}
