package pl.patrykp.wiatrowka.training

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pl.patrykp.wiatrowka.data.ShootingSession
import pl.patrykp.wiatrowka.data.Store
import pl.patrykp.wiatrowka.equipment.parseDecimal

private enum class EditMode {
    HITS,
    CALIBRATION,
}

@Composable
fun TargetAnalysisScreen(store: Store) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val data by store.data.collectAsState()
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    val points = remember { mutableStateListOf<HitPoint>() }
    val calibrationPoints = remember { mutableStateListOf<HitPoint>() }
    var mode by remember { mutableStateOf(EditMode.HITS) }
    var diameterText by remember { mutableStateOf("170") }
    var distanceText by remember { mutableStateOf("25") }
    var threshold by remember { mutableStateOf(0.55f) }
    var statusMessage by remember { mutableStateOf("") }
    var savedMessage by remember { mutableStateOf("") }
    var rifleId by remember { mutableStateOf<String?>(null) }
    var pelletId by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val loaded = withContext(Dispatchers.IO) { decodeBitmap(context, uri) }
                if (loaded != null) {
                    bitmap = loaded
                    points.clear()
                    calibrationPoints.clear()
                    statusMessage = "Zdjęcie wczytane. Wykryj trafienia albo dodaj je dotknięciem."
                } else {
                    statusMessage = "Nie udało się wczytać zdjęcia."
                }
            }
        }
    }

    val currentBitmap = bitmap
    val diameterMm = parseDecimal(diameterText) ?: 170.0
    val distanceMeters = distanceText.toIntOrNull() ?: 25
    val calibrationDistancePx = if (calibrationPoints.size == 2) {
        TargetAnalysis.distancePx(calibrationPoints[0], calibrationPoints[1])
    } else {
        0.0
    }
    val pixelsPerMm = TargetAnalysis.pixelsPerMm(calibrationDistancePx, diameterMm)
    val centerPoint = if (calibrationPoints.size == 2) {
        HitPoint(
            (calibrationPoints[0].xPx + calibrationPoints[1].xPx) / 2f,
            (calibrationPoints[0].yPx + calibrationPoints[1].yPx) / 2f,
        )
    } else if (currentBitmap != null) {
        HitPoint(currentBitmap.width / 2f, currentBitmap.height / 2f)
    } else {
        null
    }
    val analysis = if (currentBitmap != null && centerPoint != null && pixelsPerMm > 0.0) {
        TargetAnalysis.analyze(
            points = points.toList(),
            centerXPx = centerPoint.xPx,
            centerYPx = centerPoint.yPx,
            pixelsPerMm = pixelsPerMm,
            distanceMeters = distanceMeters,
            targetRadiusMm = diameterMm / 2.0,
        )
    } else {
        null
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Analiza tarczy", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Wybierz zdjęcie tarczy, skalibruj średnicę dwoma dotknięciami na brzegach tarczy, " +
                "a potem popraw wykryte trafienia dotknięciem.",
            style = MaterialTheme.typography.bodySmall,
        )
        Button(onClick = { picker.launch("image/*") }) {
            Text("Wybierz zdjęcie z galerii")
        }
        if (statusMessage.isNotBlank()) {
            Text(statusMessage, style = MaterialTheme.typography.bodySmall)
        }

        if (currentBitmap != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = mode == EditMode.HITS,
                    onClick = { mode = EditMode.HITS },
                    label = { Text("Trafienia") },
                )
                FilterChip(
                    selected = mode == EditMode.CALIBRATION,
                    onClick = { mode = EditMode.CALIBRATION },
                    label = { Text("Kalibracja") },
                )
            }
            Text(
                when (mode) {
                    EditMode.HITS ->
                        "Dotknij, żeby dodać trafienie. Dotknij istniejący punkt, żeby go usunąć."
                    EditMode.CALIBRATION ->
                        "Dotknij lewego i prawego brzegu tarczy. Środek między punktami to środek tarczy."
                },
                style = MaterialTheme.typography.bodySmall,
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(currentBitmap.width.toFloat() / currentBitmap.height.toFloat()),
            ) {
                Image(
                    bitmap = currentBitmap.asImageBitmap(),
                    contentDescription = "Zdjęcie tarczy",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.FillBounds,
                )
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(currentBitmap, mode) {
                            detectTapGestures { offset ->
                                val scaleX = currentBitmap.width / size.width.toFloat()
                                val scaleY = currentBitmap.height / size.height.toFloat()
                                val tap = HitPoint(offset.x * scaleX, offset.y * scaleY)
                                when (mode) {
                                    EditMode.HITS -> {
                                        val removeIndex = TargetDetection.nearestPointIndex(
                                            points,
                                            tap,
                                            30.0 * scaleX,
                                        )
                                        if (removeIndex >= 0) {
                                            points.removeAt(removeIndex)
                                        } else {
                                            points.add(tap)
                                        }
                                    }
                                    EditMode.CALIBRATION -> {
                                        if (calibrationPoints.size >= 2) {
                                            calibrationPoints.clear()
                                        }
                                        calibrationPoints.add(tap)
                                    }
                                }
                            }
                        },
                ) {
                    val scaleX = currentBitmap.width / size.width
                    val scaleY = currentBitmap.height / size.height
                    fun toOffset(point: HitPoint): Offset {
                        return Offset(
                            (point.xPx / scaleX).toFloat(),
                            (point.yPx / scaleY).toFloat(),
                        )
                    }
                    calibrationPoints.forEach { point ->
                        drawCircle(
                            color = Color(0xFF1565C0),
                            radius = 10f,
                            center = toOffset(point),
                        )
                    }
                    if (centerPoint != null) {
                        val centerOffset = toOffset(centerPoint)
                        drawLine(
                            color = Color(0xFF1565C0),
                            start = Offset(centerOffset.x - 14f, centerOffset.y),
                            end = Offset(centerOffset.x + 14f, centerOffset.y),
                            strokeWidth = 2f,
                        )
                        drawLine(
                            color = Color(0xFF1565C0),
                            start = Offset(centerOffset.x, centerOffset.y - 14f),
                            end = Offset(centerOffset.x, centerOffset.y + 14f),
                            strokeWidth = 2f,
                        )
                    }
                    points.forEach { point ->
                        drawCircle(
                            color = Color(0xFFD8433B),
                            radius = 9f,
                            center = toOffset(point),
                        )
                        drawCircle(
                            color = Color.White,
                            radius = 3f,
                            center = toOffset(point),
                        )
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Czułość wykrywania: %.2f".format(threshold))
                Slider(
                    value = threshold,
                    onValueChange = { value -> threshold = value },
                    valueRange = 0.3f..0.8f,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            scope.launch {
                                val detected = withContext(Dispatchers.Default) {
                                    TargetDetection.detectHits(
                                        currentBitmap,
                                        TargetDetection.clampThreshold(threshold.toDouble()),
                                    )
                                }
                                points.clear()
                                points.addAll(detected)
                                statusMessage = "Wykryto ${detected.size} trafień. " +
                                    "Popraw ręcznie, jeśli czegoś brakuje."
                            }
                        },
                    ) { Text("Wykryj trafienia") }
                    OutlinedButton(
                        onClick = {
                            points.clear()
                            savedMessage = ""
                        },
                    ) { Text("Wyczyść punkty") }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = diameterText,
                    onValueChange = { value ->
                        diameterText = value.filter { character ->
                            character.isDigit() || character == '.' || character == ','
                        }
                    },
                    label = { Text("Średnica tarczy [mm]") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                OutlinedTextField(
                    value = distanceText,
                    onValueChange = { value ->
                        distanceText = value.filter { character -> character.isDigit() }
                    },
                    label = { Text("Dystans [m]") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }
            if (calibrationPoints.size < 2) {
                Text(
                    "Brak kalibracji: wyniki w mm pojawią się po zaznaczeniu dwóch brzegów tarczy.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Text("Punktów trafień: ${points.size}")
        }

        if (analysis != null) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text("Wynik analizy", fontWeight = FontWeight.Bold)
                    Text("Trafienia: ${analysis.hitCount} • punkty: ${analysis.score}")
                    Text(
                        "Środek grupy: %+.1f mm w poziomie, %+.1f mm w pionie".format(
                            analysis.offsetXMm,
                            analysis.offsetYMm,
                        ),
                    )
                    Text("Średni rozrzut: %.1f mm".format(analysis.meanSpreadMm))
                    Text("Maksymalny rozrzut: %.1f mm".format(analysis.maxSpreadMm))
                    Text(
                        "Korekta celownika (1 klik = 1/4 MOA, %.2f mm/klik):"
                            .format(analysis.correction.mmPerClick),
                    )
                    Text(analysis.correction.verticalLabel)
                    Text(analysis.correction.horizontalLabel)
                }
            }
            if (data.rifles.isNotEmpty()) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    data.rifles.forEach { rifle ->
                        FilterChip(
                            selected = rifleId == rifle.id,
                            onClick = { rifleId = if (rifleId == rifle.id) null else rifle.id },
                            label = { Text(rifle.name) },
                        )
                    }
                }
            }
            if (data.pellets.isNotEmpty()) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    data.pellets.forEach { pellet ->
                        FilterChip(
                            selected = pelletId == pellet.id,
                            onClick = { pelletId = if (pelletId == pellet.id) null else pellet.id },
                            label = { Text(pellet.name) },
                        )
                    }
                }
            }
            Button(
                onClick = {
                    val selectedRifle = data.rifles.firstOrNull { rifle -> rifle.id == rifleId }
                    val selectedPellet = data.pellets.firstOrNull { pellet -> pellet.id == pelletId }
                    scope.launch {
                        store.update { current ->
                            current.copy(
                                sessions = current.sessions + ShootingSession(
                                    id = UUID.randomUUID().toString(),
                                    dateMillis = System.currentTimeMillis(),
                                    distanceMeters = distanceMeters,
                                    rifle = selectedRifle?.name ?: "",
                                    pellet = selectedPellet?.name ?: "",
                                    notes = "Analiza tarczy ze zdjęcia",
                                    hits = analysis.hitCount,
                                    misses = 0,
                                    rifleId = rifleId,
                                    pelletId = pelletId,
                                    meanSpreadMm = analysis.meanSpreadMm,
                                    maxSpreadMm = analysis.maxSpreadMm,
                                    targetScore = analysis.score,
                                ),
                            )
                        }
                        savedMessage = "Wynik zapisany jako sesja w dzienniku."
                    }
                },
            ) { Text("Zapisz wynik jako sesję") }
            if (savedMessage.isNotBlank()) {
                Text(savedMessage, style = MaterialTheme.typography.bodySmall)
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

private fun decodeBitmap(context: android.content.Context, uri: Uri): Bitmap? {
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        var sampleSize = 1
        val maxSide = 2000
        while (bounds.outWidth / sampleSize > maxSide || bounds.outHeight / sampleSize > maxSide) {
            sampleSize *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, options)
        }
    } catch (error: Exception) {
        null
    }
}
