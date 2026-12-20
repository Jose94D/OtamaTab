package com.otamatab

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.compose.ui.graphics.toArgb
import java.io.FileOutputStream

/** The printable stem template: a strip as long as the black stem, with a line where each mark goes. */
object Stem {
    private const val PT = 72 / 25.4f  // PDF points per millimetre
    private const val W = 595; private const val H = 842  // A4

    fun print(context: Context, name: String, marks: List<Int>, low: Int, high: Int, deluxe: Boolean) {
        val title = "OtamaTab · ${name.ifBlank { tr("Mi tab", "My tab") }}"
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(W, H, 1).create())
        draw(page.canvas, title, marks, low, high, deluxe)
        doc.finishPage(page)
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(old: PrintAttributes?, new: PrintAttributes, cancel: CancellationSignal, cb: LayoutResultCallback, extras: Bundle?) =
                cb.onLayoutFinished(PrintDocumentInfo.Builder("otamatab-tallo.pdf").setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).setPageCount(1).build(), true)
            override fun onWrite(pages: Array<out PageRange>, out: ParcelFileDescriptor, cancel: CancellationSignal, cb: WriteResultCallback) {
                runCatching { FileOutputStream(out.fileDescriptor).use { doc.writeTo(it) } }
                    .onSuccess { cb.onWriteFinished(arrayOf(PageRange.ALL_PAGES)) }.onFailure { cb.onWriteFailed(it.message) }
            }
            override fun onFinish() = doc.close()
        }
        val attrs = PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).setMinMargins(PrintAttributes.Margins.NO_MARGINS).build()
        (context.getSystemService(Context.PRINT_SERVICE) as PrintManager).print(title, adapter, attrs)
    }

    private fun draw(c: android.graphics.Canvas, title: String, marks: List<Int>, low: Int, high: Int, deluxe: Boolean) {
        val bar = if (deluxe) Otamatone.DELUXE_STEM_MM else Otamatone.CLASSIC_STEM_MM
        fun mm(v: Double) = (v * PT).toFloat()
        val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Ink.toArgb(); textSize = 10f }
        val bold = Paint(ink).apply { typeface = Typeface.DEFAULT_BOLD; textSize = 14f }
        var y = mm(14.0)
        c.drawText(title, mm(14.0), y, bold)
        val model = if (deluxe) "Deluxe" else tr("Normal", "Classic")
        for (line in listOf(
            tr("Otamatone $model · ${marks.size} marcas · rango calibrado ${Otamatone.noteName(low)} a ${Otamatone.noteName(high)}", "Otamatone $model · ${marks.size} marks · calibrated range ${Otamatone.noteName(low)} to ${Otamatone.noteName(high)}"),
            tr("1. Imprime a tamaño real (100 %). La línea de abajo debe medir 5 cm.", "1. Print at actual size (100%). The line below must measure 5 cm."),
            tr("2. Recorta la tira y ponla junto al tallo negro, con el borde de arriba en la punta de arriba (cerca de la cola).", "2. Cut out the strip and lay it beside the black stem, its top edge at the top end (near the tail)."),
            tr("3. Pega cada marca en su línea y revísala con el Afinador: cada Otamatone, y sus pilas, cambian un poco.", "3. Stick each mark on its line and check it with the Tuner: every Otamatone, and its batteries, differ a little."),
        )) { y += mm(5.0); c.drawText(line, mm(14.0), y, ink) }
        y += mm(5.0)
        c.drawLine(mm(14.0), y, mm(64.0), y, Paint(ink).apply { strokeWidth = 1.5f })
        c.drawText("5 cm", mm(66.0), y + 3, ink)
        // The strip.
        val top = y + mm(10.0); val left = mm(30.0); val right = mm(48.0)
        c.drawRect(left, top, right, top + mm(bar), Paint(ink).apply { style = Paint.Style.STROKE; strokeWidth = 1f; pathEffect = android.graphics.DashPathEffect(floatArrayOf(4f, 3f), 0f) })
        c.drawText(tr("↑ cola", "↑ tail"), right + mm(2.0), top + mm(3.0), ink)
        c.drawText(tr("↓ cara", "↓ face"), right + mm(2.0), top + mm(bar), ink)
        marks.forEachIndexed { i, midi ->
            val yy = top + mm(Otamatone.stemMm(midi, low, high, bar))
            val color = markColor(i).toArgb()
            c.drawLine(left, yy, right, yy, Paint(ink).apply { this.color = color; strokeWidth = 2f })
            // Labels take turns left and right, since high marks get close together.
            val x = if (i % 2 == 0) left - mm(12.0) else right + mm(14.0)
            c.drawCircle(x, yy, mm(3.2), Paint(ink).apply { this.color = color })
            c.drawText("${i + 1}", x, yy + 3.5f, Paint(bold).apply { this.color = android.graphics.Color.WHITE; textSize = 10f; textAlign = Paint.Align.CENTER })
            c.drawText(Otamatone.noteName(midi), x + mm(if (i % 2 == 0) -4.5 else 4.5), yy + 3f, Paint(ink).apply { textSize = 8f; textAlign = if (i % 2 == 0) Paint.Align.RIGHT else Paint.Align.LEFT })
        }
    }
}
