package it.bollettometro.ui

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import it.bollettometro.MainViewModel
import it.bollettometro.Screen
import it.bollettometro.domain.Joke
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Formato di tools/Cifra.java: sale (16), iv (12), foto cifrata AES-GCM. */
private fun openPhoto(context: Context, word: String): ImageBitmap? = runCatching {
    val data = context.assets.open("regalo.bin").use { it.readBytes() }
    val key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        .generateSecret(PBEKeySpec(word.toCharArray(), data.copyOfRange(0, 16), 200_000, 256)).encoded
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, data, 16, 12))
    val plain = cipher.doFinal(data, 28, data.size - 28)
    BitmapFactory.decodeByteArray(plain, 0, plain.size).asImageBitmap()
}.getOrNull()

@Composable
fun SurpriseScreen(vm: MainViewModel) {
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences("surpraissss", Context.MODE_PRIVATE) }
    // La domanda si fa finché non risponde giusto, poi il telefono se ne ricorda.
    var word by remember { mutableStateOf(preferences.getString("parola", null)) }
    var photo by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(word) {
        val w = word ?: return@LaunchedEffect
        photo = withContext(Dispatchers.Default) { openPhoto(context, w) }
    }

    if (word == null) {
        Question(
            onRight = {
                preferences.edit().putString("parola", it).apply()
                word = it
            },
            onDismiss = vm::back,
        )
    }

    Page(
        "💖 Surpraissss 💖", tab = Screen.Home, onTab = vm::tab,
        bottom = { TextLink("Torna indietro", vm::back) },
    ) {
        val image = photo ?: return@Page
        Hearts(listOf("💕", "🌸", "🥰", "💖", "🌷", "😘", "💕"), 28)
        Box(
            Modifier.fillMaxWidth()
                .shadow(10.dp, RoundedCornerShape(30.dp), spotColor = Color(0x66BE285A))
                .background(Color.White, RoundedCornerShape(30.dp))
                .border(6.dp, PinkBorder, RoundedCornerShape(30.dp))
                .padding(12.dp)
        ) {
            Image(
                image, "Una mamma sorridente tiene in braccio un bimbo, davanti a una moto",
                Modifier.fillMaxWidth().aspectRatio(image.width.toFloat() / image.height).clip(RoundedCornerShape(20.dp)),
                contentScale = ContentScale.Fit,
            )
        }
        Hearts(listOf("💗", "💓", "💞", "❤️", "💞", "💓", "💗"), 26)
        Text(
            "ti voglio tanto bene mamma", Modifier.fillMaxWidth(),
            style = style(30, 900, PinkText).copy(lineHeight = 38.sp), textAlign = TextAlign.Center,
        )
        Hearts(listOf("🌹", "🧸", "🤗", "💝", "🌻", "🦋"), 30)
    }
}

/** Emoji che pulsano sfalsate; ferme se le animazioni sono disattivate nel telefono. */
@Composable
private fun Hearts(emoji: List<String>, size: Int) {
    val transition = rememberInfiniteTransition(label = "batti")
    Row(
        Modifier.fillMaxWidth().clearAndSetSemantics { },
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
    ) {
        emoji.forEachIndexed { i, e ->
            val scale by transition.animateFloat(
                1f, 1.25f,
                infiniteRepeatable(
                    tween(700, easing = EaseInOut), RepeatMode.Reverse,
                    initialStartOffset = StartOffset(i * 150),
                ),
                label = "batti$i",
            )
            Text(e, Modifier.graphicsLayer { scaleX = scale; scaleY = scale }, fontSize = size.sp)
        }
    }
}

@Composable
private fun Question(onRight: (String) -> Unit, onDismiss: () -> Unit) {
    var answer by remember { mutableStateOf("") }
    var mistakes by remember { mutableIntStateOf(0) }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().background(Background, RoundedCornerShape(30.dp))
                .border(6.dp, PinkBorder, RoundedCornerShape(30.dp)).padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                Joke.QUESTION, Modifier.fillMaxWidth(),
                style = style(25, 900, PinkText).copy(lineHeight = 31.sp), textAlign = TextAlign.Center,
            )
            Field(answer, { answer = it }, description = "La tua risposta")
            if (mistakes > 0) {
                Text(
                    Joke.wrong[(mistakes - 1) % Joke.wrong.size], Modifier.fillMaxWidth(),
                    style = style(19, 900, Ink), textAlign = TextAlign.Center,
                )
            }
            PillButton("Rispondi", {
                val word = Joke.key(answer)
                if (word != null) onRight(word) else {
                    mistakes++
                    answer = ""
                }
            })
            TextLink("Torna indietro", onDismiss)
        }
    }
}
