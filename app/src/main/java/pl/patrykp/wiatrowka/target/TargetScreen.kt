package pl.patrykp.wiatrowka.target

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import java.util.UUID
import kotlin.random.Random
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import pl.patrykp.wiatrowka.data.ShootingSession
import pl.patrykp.wiatrowka.data.Store

@Composable
fun TargetScreen(store: Store) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val bleTarget = remember { BleTarget(context) }
    val bleState by bleTarget.state.collectAsState()
    val bleMessage by bleTarget.message.collectAsState()
    val data by store.data.collectAsState()
    val hitEvents = remember { mutableStateListOf<HitEvent>() }
    var misses by remember { mutableStateOf(0) }
    var startedAtMillis by remember { mutableLongStateOf(0L) }
    var elapsedMillis by remember { mutableLongStateOf(0L) }
    var running by remember { mutableStateOf(false) }
    var saveDialogVisible by remember { mutableStateOf(false) }
    var savedMessage by remember { mutableStateOf("") }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        if (results.values.all { granted -> granted }) {
            bleTarget.startScan()
        }
    }

    DisposableEffect(bleTarget) {
        onDispose {
            bleTarget.disconnect()
        }
    }
    LaunchedEffect(bleTarget) {
        bleTarget.hits.collect { event ->
            if (!running) {
                running = true
                startedAtMillis = System.currentTimeMillis()
            }
            hitEvents.add(event)
        }
    }
    LaunchedEffect(running, startedAtMillis) {
        while (running) {
            elapsedMillis = System.currentTimeMillis() - startedAtMillis
            delay(100)
        }
    }

    val shots = hitEvents.size + misses
    val accuracy = if (shots == 0) 0.0 else hitEvents.size * 100.0 / shots

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Tarcza elektroniczna", style = MaterialTheme.typography.headlineSmall)
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .background(
                                when (bleState) {
                                    BleState.CONNECTED -> Color(0xFF2E9E5B)
                                    BleState.SCANNING, BleState.CONNECTING -> Color(0xFFE3C505)
                                    BleState.ERROR -> Color(0xFFD8433B)
                                    BleState.IDLE -> Color.Gray
                                },
                                CircleShape,
                            ),
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(bleMessage)
                }
                Text(
                    "Urządzenie BLE ma nazywać się ${BleTarget.DEVICE_NAME} i wysyłać " +
                        "powiadomienia HIT;numer;szczyt;czas_ms.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        enabled = bleState != BleState.SCANNING &&
                            bleState != BleState.CONNECTING,
                        onClick = {
                            val permissions = requiredBlePermissions()
                            val missing = permissions.filter { permission ->
                                ContextCompat.checkSelfPermission(
                                    context,
                                    permission,
                                ) != PackageManager.PERMISSION_GRANTED
                            }
                            if (missing.isEmpty()) {
                                bleTarget.startScan()
                            } else {
                                permissionLauncher.launch(missing.toTypedArray())
                            }
                        },
                    ) {
                        Text("Szukaj tarczy")
                    }
                    OutlinedButton(onClick = { bleTarget.disconnect() }) {
                        Text("Rozłącz")
                    }
                    OutlinedButton(
                        enabled = bleState == BleState.CONNECTED,
                        onClick = { bleTarget.sendTestHit() },
                    ) {
                        Text("Test (1)")
                    }
                }
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    "${hitEvents.size}",
                    style = MaterialTheme.typography.displayLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text("trafień • pudła $misses • skuteczność %.1f%%".format(accuracy))
                Text(
                    "Czas serii: ${formatElapsed(elapsedMillis)}",
                    style = MaterialTheme.typography.titleMedium,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (!running) {
                                running = true
                                startedAtMillis = System.currentTimeMillis() - elapsedMillis
                            }
                        },
                    ) {
                        Text("Start")
                    }
                    OutlinedButton(
                        onClick = {
                            running = false
                        },
                    ) {
                        Text("Stop")
                    }
                    OutlinedButton(
                        onClick = {
                            hitEvents.clear()
                            misses = 0
                            elapsedMillis = 0L
                            startedAtMillis = 0L
                            running = false
                            savedMessage = ""
                        },
                    ) {
                        Text("Reset")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (!running) {
                                running = true
                                startedAtMillis = System.currentTimeMillis()
                            }
                            val sequence = hitEvents.size + misses + 1
                            hitEvents.add(
                                HitEvent(
                                    sequence = sequence,
                                    peak = Random.nextInt(900, 3200),
                                    deviceMillis = elapsedMillis,
                                ),
                            )
                        },
                    ) {
                        Text("Symuluj trafienie")
                    }
                    OutlinedButton(
                        onClick = {
                            if (!running) {
                                running = true
                                startedAtMillis = System.currentTimeMillis()
                            }
                            misses += 1
                        },
                    ) {
                        Text("Pudło")
                    }
                }
                Button(
                    enabled = shots > 0,
                    onClick = { saveDialogVisible = true },
                ) {
                    Text("Zapisz serię w dzienniku")
                }
                if (savedMessage.isNotBlank()) {
                    Text(savedMessage, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        Text("Ostatnie trafienia", fontWeight = FontWeight.Bold)
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (hitEvents.isEmpty()) {
                item {
                    Text("Brak trafień w tej serii.")
                }
            }
            items(hitEvents.asReversed()) { event ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Strzał ${event.sequence} • szczyt piezo ${event.peak} • " +
                            "czas urządzenia ${event.deviceMillis} ms",
                        modifier = Modifier.padding(10.dp),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            item { Spacer(Modifier.height(12.dp)) }
        }
    }

    if (saveDialogVisible) {
        SaveSeriesDialog(
            placeNames = data.places.map { place -> place.name },
            onDismiss = { saveDialogVisible = false },
            onSave = { placeName, distance, rifle, pellet, notes ->
                scope.launch {
                    store.update { current ->
                        current.copy(
                            sessions = current.sessions + ShootingSession(
                                id = UUID.randomUUID().toString(),
                                dateMillis = System.currentTimeMillis(),
                                placeId = current.places
                                    .firstOrNull { place -> place.name == placeName }
                                    ?.id,
                                placeName = placeName,
                                distanceMeters = distance,
                                rifle = rifle,
                                pellet = pellet,
                                notes = notes,
                                hits = hitEvents.size,
                                misses = misses,
                                durationSeconds = elapsedMillis / 1000,
                            ),
                        )
                    }
                    saveDialogVisible = false
                    savedMessage = "Seria zapisana w dzienniku."
                }
            },
        )
    }
}

@Composable
private fun SaveSeriesDialog(
    placeNames: List<String>,
    onDismiss: () -> Unit,
    onSave: (String, Int, String, String, String) -> Unit,
) {
    var placeName by remember { mutableStateOf(placeNames.firstOrNull() ?: "") }
    var distance by remember { mutableStateOf("25") }
    var rifle by remember { mutableStateOf("") }
    var pellet by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Zapisz serię") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = placeName,
                    onValueChange = { value -> placeName = value },
                    label = { Text("Miejsce") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = distance,
                    onValueChange = { value ->
                        distance = value.filter { character -> character.isDigit() }
                    },
                    label = { Text("Dystans [m]") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = rifle,
                    onValueChange = { value -> rifle = value },
                    label = { Text("Wiatrówka") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = pellet,
                    onValueChange = { value -> pellet = value },
                    label = { Text("Śrut") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { value -> notes = value },
                    label = { Text("Notatki") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        placeName.trim(),
                        distance.toIntOrNull() ?: 25,
                        rifle.trim(),
                        pellet.trim(),
                        notes.trim(),
                    )
                },
            ) {
                Text("Zapisz")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Anuluj") }
        },
    )
}

private fun requiredBlePermissions(): List<String> {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        listOf(
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_CONNECT,
        )
    } else {
        listOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }
}

private fun formatElapsed(millis: Long): String {
    val totalSeconds = millis / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    val tenths = (millis % 1000) / 100
    return "%d:%02d.%d".format(minutes, seconds, tenths)
}
