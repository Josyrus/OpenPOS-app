package com.josyrus.openpos.ui.local.sell

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.FileProvider
import com.josyrus.openpos.R
import com.josyrus.openpos.domain.model.Ticket
import com.josyrus.openpos.domain.print.Receipt
import com.josyrus.openpos.ui.common.appContainer
import com.josyrus.openpos.ui.components.Kind
import com.josyrus.openpos.ui.components.PosButton
import java.io.File

/** Manda el ticket como imagen por la app que se elija: para quien no tiene impresora. */
@Composable
fun ShareTicketButton(t: Ticket, modifier: Modifier = Modifier) {
    val c = appContainer()
    val context = LocalContext.current
    val label = stringResource(R.string.sell_share_receipt)
    PosButton(label, Kind.Plain, modifier, R.drawable.ic_share) {
        share(context, t.saleId, draw(Receipt.text(t, WIDTH, c.strings, accents = true), c.logo.bitmap()), label)
    }
}

private const val WIDTH = 32 // letras por renglón, como el rollo de 58 mm

/** El mismo texto del ticket impreso, en blanco y negro, con el logo arriba. */
private fun draw(text: String, logo: Bitmap?): Bitmap {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { typeface = Typeface.MONOSPACE; textSize = 36f; color = Color.BLACK }
    val lines = text.trimEnd().lines()
    val margin = 40f; val row = 48f
    val inner = paint.measureText("0".repeat(WIDTH))
    val scale = logo?.let { minOf(inner / 2 / it.width, 240f / it.height) } ?: 0f
    val top = margin + if (logo != null) logo.height * scale + margin else 0f
    val out = Bitmap.createBitmap((inner + 2 * margin).toInt(), (top + lines.size * row + margin).toInt(), Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    canvas.drawColor(Color.WHITE)
    if (logo != null) (out.width - logo.width * scale).div(2).let { x -> canvas.drawBitmap(logo, null, RectF(x, margin, x + logo.width * scale, margin + logo.height * scale), paint) }
    lines.forEachIndexed { i, l ->
        val y = top + i * row - paint.ascent()
        // Un renglón lleno termina en su importe: se alinea a la derecha aunque haya letras más anchas (chino).
        val right = if (l.length == WIDTH) l.substringAfterLast(' ', "") else ""
        canvas.drawText(l.removeSuffix(right).trimEnd(), margin, y, paint)
        canvas.drawText(right, margin + inner - paint.measureText(right), y, paint)
    }
    return out
}

private fun share(context: Context, saleId: Long, image: Bitmap, title: String) {
    val dir = File(context.cacheDir, "tickets").apply { mkdirs() }
    dir.listFiles()?.filter { it.lastModified() < System.currentTimeMillis() - 86_400_000 }?.forEach(File::delete) // los de ayer ya se mandaron
    val file = File(dir, "ticket-$saleId.png")
    file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fotos", file)
    val send = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = android.content.ClipData.newRawUri(null, uri) // así la vista previa del menú también puede leerla
    context.startActivity(Intent.createChooser(send, title))
}
