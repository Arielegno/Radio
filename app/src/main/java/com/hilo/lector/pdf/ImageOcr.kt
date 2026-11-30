package com.hilo.lector.pdf

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.hilo.lector.text.TextTools
import kotlinx.coroutines.suspendCancellableCoroutine
import org.jsoup.Jsoup
import org.jsoup.parser.Parser
import java.io.File
import java.util.zip.ZipFile
import kotlin.coroutines.resume
import kotlin.math.max

/**
 * Documentos de Word (u OpenDocument) que son fotos o escaneos pegados como imágenes:
 * sin esto Hilo los abría vacíos. Se reconoce el texto de cada imagen, en el orden del documento.
 */
object ImageOcr {
    private val IMG = Regex("\\.(png|jpe?g|webp|bmp|gif)$", RegexOption.IGNORE_CASE)

    /** Las imágenes del documento en el orden en que aparecen (nombres dentro del zip). */
    fun images(type: String, f: File): List<String> = runCatching {
        ZipFile(f).use { z ->
            fun text(n: String) = z.getEntry(n)?.let { e -> z.getInputStream(e).use { it.readBytes().toString(Charsets.UTF_8) } }
            val all = z.entries().toList().map { it.name }.filter { IMG.containsMatchIn(it) }
            val ordered = when (type) {
                "docx" -> {
                    val rels = text("word/_rels/document.xml.rels")?.let { Jsoup.parse(it, "", Parser.xmlParser()) }
                    val target = rels?.getElementsByTag("Relationship")?.associate { it.attr("Id") to "word/" + it.attr("Target").removePrefix("/word/").removePrefix("./") }.orEmpty()
                    val doc = text("word/document.xml").orEmpty()
                    Regex("r:(?:embed|id)=\"(rId\\d+)\"").findAll(doc).mapNotNull { target[it.groupValues[1]] }.filter { it in all }.toList()
                }
                "odt" -> Regex("xlink:href=\"([^\"]+)\"").findAll(text("content.xml").orEmpty()).map { it.groupValues[1] }.filter { it in all }.toList()
                else -> emptyList()
            }
            (ordered + all.sorted()).distinct()
        }
    }.getOrDefault(emptyList())

    /** Texto de las imágenes, en párrafos. Las imágenes chicas (íconos, logos) se saltan. */
    suspend fun read(f: File, names: List<String>, progress: (Int, Int) -> Unit): List<String> {
        val rec = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            val pages = ArrayList<String>()
            ZipFile(f).use { z ->
                names.forEachIndexed { i, n ->
                    progress(i, names.size)
                    val bytes = z.getEntry(n)?.let { e -> z.getInputStream(e).use { it.readBytes() } } ?: return@forEachIndexed
                    val bmp = decode(bytes) ?: return@forEachIndexed
                    try {
                        if (bmp.width < 300 || bmp.height < 200) return@forEachIndexed
                        val res: Text? = suspendCancellableCoroutine { cont ->
                            rec.process(InputImage.fromBitmap(bmp, 0))
                                .addOnSuccessListener { cont.resume(it) }
                                .addOnFailureListener { cont.resume(null) }
                        }
                        val h = bmp.height.toFloat()
                        val lines = res?.textBlocks?.flatMap { it.lines }?.mapNotNull { ln ->
                            val bb = ln.boundingBox ?: return@mapNotNull null
                            TextTools.PageLine(ln.text, bb.top / h, bb.bottom / h)
                        }.orEmpty().sortedBy { it.top }
                        if (lines.isNotEmpty()) pages.add(TextTools.pageText(lines))
                    } finally {
                        bmp.recycle()
                    }
                }
            }
            return TextTools.tocHeadings(TextTools.reflow(TextTools.stripRepeats(pages).joinToString("\n")))
        } finally {
            rec.close()
        }
    }

    /** Achica las fotos enormes antes de reconocerlas (una página escaneada no necesita más de 2.000 px). */
    private fun decode(bytes: ByteArray): Bitmap? {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
        if (o.outWidth <= 0) return null
        var sample = 1
        while (max(o.outWidth, o.outHeight) / sample > 2400) sample *= 2
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
    }
}
