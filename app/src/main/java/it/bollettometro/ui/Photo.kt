package it.bollettometro.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import it.bollettometro.MainViewModel
import it.bollettometro.Screen
import it.bollettometro.domain.BillParser
import it.bollettometro.domain.BillType
import it.bollettometro.domain.OcrLine

/** Le foto restano in memoria: si legge il testo e si buttano. */
@Composable
fun PhotoScreen(vm: MainViewModel) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var granted by remember {
        mutableStateOf(context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LaunchedEffect(Unit) { if (!granted) ask.launch(Manifest.permission.CAMERA) }

    val camera = remember {
        LifecycleCameraController(context).apply { setEnabledUseCases(CameraController.IMAGE_CAPTURE) }
    }
    val recognizer = remember { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }
    DisposableEffect(granted) {
        if (granted) camera.bindToLifecycle(owner)
        onDispose { camera.unbind() }
    }

    var pages by remember { mutableIntStateOf(0) }
    var read by remember { mutableStateOf(listOf<List<OcrLine>>()) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    fun shoot() {
        busy = true
        message = null
        camera.takePicture(context.mainExecutor, object : ImageCapture.OnImageCapturedCallback() {
            @OptIn(ExperimentalGetImage::class)
            override fun onCaptureSuccess(image: ImageProxy) {
                val media = image.image
                if (media == null) {
                    image.close()
                    busy = false
                    return
                }
                recognizer.process(InputImage.fromMediaImage(media, image.imageInfo.rotationDegrees))
                    .addOnSuccessListener {
                        read = read + listOf(it.textBlocks.flatMap { block -> block.lines }.mapNotNull { line ->
                            line.boundingBox?.let { b -> OcrLine(line.text, b.left, b.top, b.right, b.bottom, line.angle) }
                        })
                        pages++
                        message = "Pagina $pages letta. Tocca “Ho finito le pagine”."
                    }
                    .addOnFailureListener { message = "Non sono riuscito a leggere. Riprova." }
                    .addOnCompleteListener {
                        image.close()
                        busy = false
                    }
            }

            override fun onError(exception: ImageCaptureException) {
                message = "La foto non è riuscita. Riprova."
                busy = false
            }
        })
    }

    fun finish() {
        val type = vm.bill.type ?: return
        val r = BillParser.parse(read, type)
        val note = when {
            r.price.isEmpty() -> ""
            r.adjusted -> "Calcolato: spesa prima degli acconti, divisa per i ${type.unit}"
            else -> "Calcolato: totale diviso i ${type.unit}"
        }
        vm.bill = vm.bill.copy(
            from = r.from, to = r.to, price = r.price, consumption = r.consumption, total = r.total, priceNote = note,
        )
        vm.go(Screen.BillData)
    }

    Page("Fotografa la bolletta", overline = "Pagina ${pages + 1}") {
        Box(
            Modifier.fillMaxWidth().height(400.dp).clip(RoundedCornerShape(24.dp)).background(Color(0xFF3B2B23)),
            contentAlignment = Alignment.Center,
        ) {
            if (granted) AndroidView(
                factory = {
                    PreviewView(it).apply {
                        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                        controller = camera
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                Modifier.size(230.dp, 330.dp).drawBehind {
                    drawRoundRect(
                        Color(0xFFFFB088), cornerRadius = CornerRadius(14.dp.toPx()),
                        style = Stroke(4.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(24f, 18f))),
                    )
                }.padding(12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    when {
                        !granted -> "Per fare la foto serve il permesso della fotocamera"
                        vm.bill.type == BillType.ACQUA ->
                            "Acqua: fotografa la prima pagina, quella con “Importo da pagare”"
                        else -> "Luce: fotografa la prima pagina, quella con “Quanto pago”"
                    },
                    style = style(21, 700, Color.White), textAlign = TextAlign.Center,
                )
            }
        }
        message?.let { Text(it, style = style(18, 900, OrangeDark)) }
        PillButton(
            if (busy) "Leggo…" else "Scatta",
            { if (granted) shoot() else ask.launch(Manifest.permission.CAMERA) },
            height = 72.dp, icon = Icons.Camera, enabled = !busy,
        )
        PillButton("Ho finito le pagine", ::finish, filled = false, enabled = !busy)
        TextLink("Torna indietro", vm::back)
    }
}
