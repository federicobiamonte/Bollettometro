package it.bollettometro.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.bollettometro.R

val Orange = Color(0xFFD9480F)
val OrangeDark = Color(0xFFA8360A)
val Ink = Color(0xFF2B1A12)
val Muted = Color(0xFF6B5348)
val Background = Color(0xFFFFF6F0)
val WhatsApp = Color(0xFF0F6B3C)
val Delete = Color(0xFFA11212)
val FieldBorder = Color(0xFFB89A8A)
val NavBorder = Color(0xFFF6D9C8)
val PeachBg = Color(0xFFFFE3D3)
val LightBg = Color(0xFFFFE9A8)
val LightFg = Color(0xFF7A4D00)
val WaterBg = Color(0xFFD3EBFF)
val WaterFg = Color(0xFF0B5394)
val ReminderBg = Color(0xFFFFF3D6)
val ReminderBorder = Color(0xFFF59E0B)
val PinkBorder = Color(0xFFFFB3C7)
val PinkText = Color(0xFFB4235A)

@OptIn(ExperimentalTextApi::class)
private fun nunito(weight: Int) =
    Font(R.font.nunito, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))

val Nunito = FontFamily(nunito(500), nunito(700), nunito(900))

fun style(size: Int, weight: Int = 500, color: Color = Color.Unspecified) =
    TextStyle(fontFamily = Nunito, fontSize = size.sp, fontWeight = FontWeight(weight), color = color)

/** Le icone del mock: tratto 2.4 su griglia 24x24. */
private fun icon(vararg paths: String): ImageVector =
    ImageVector.Builder(defaultWidth = 28.dp, defaultHeight = 28.dp, viewportWidth = 24f, viewportHeight = 24f).apply {
        paths.forEach {
            addPath(
                pathData = PathParser().parsePathString(it).toNodes(),
                stroke = SolidColor(Color.Black), strokeLineWidth = 2.4f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            )
        }
    }.build()

private fun circle(cx: Float, cy: Float, r: Float) =
    "M${cx - r} $cy a$r $r 0 1 0 ${2 * r} 0 a$r $r 0 1 0 ${-2 * r} 0"

object Icons {
    val Plus = icon("M12 5v14M5 12h14")
    val Bolt = icon("M13 2 4 14h7l-1 8 9-12h-7z")
    val Drop = icon("M12 3s6 6.5 6 11a6 6 0 0 1-12 0c0-4.5 6-11 6-11z")
    val Heart = icon("M12 20s-8-5-8-11a4.5 4.5 0 0 1 8-3 4.5 4.5 0 0 1 8 3c0 6-8 11-8 11z")
    val Home = icon("M3 11l9-8 9 8", "M5 10v10h14V10")
    val List = icon("M8 6h12M8 12h12M8 18h12M4 6h.01M4 12h.01M4 18h.01")
    val Door = icon("M5 21V4h14v17M3 21h18M15 12h.01")
    val People = icon(circle(9f, 8f, 3.5f), "M3 20a6 6 0 0 1 12 0M16 5a3.5 3.5 0 0 1 0 6M18 14a6 6 0 0 1 3 6")
    val Calendar = icon(
        "M6 5h12a3 3 0 0 1 3 3v10a3 3 0 0 1-3 3H6a3 3 0 0 1-3-3V8a3 3 0 0 1 3-3z", "M3 10h18M8 3v4M16 3v4"
    )
    val Camera = icon("M4 8h3l2-3h6l2 3h3v11H4z", circle(12f, 13f, 3.5f))
    val Pencil = icon("M4 20l1-4L16 5l3 3L8 19z")
}
