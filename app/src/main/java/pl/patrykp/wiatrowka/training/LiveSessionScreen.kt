package pl.patrykp.wiatrowka.training

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import java.util.UUID
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import pl.patrykp.wiatrowka.data.ShootingSession
import pl.patrykp.wiatrowka.data.Store
import pl.patrykp.wiatrowka.data.WeatherSnapshot
import pl.patrykp.wiatrowka.target.BleState
import pl.patrykp.wiatrowka.target.BleTarget
import pl.patrykp.wiatrowka.weather.WeatherApi
import pl.patrykp.wiatrowka.weather.WeatherRatingRules

@Composable
fun LiveSessionScreen(store: Store) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val data by store.data.collectAsState()
    val bleTarget = remember { BleTarget(context) }
    val bleState by bleTarget.state.collectAsState()
    val bleMessage by bleTarget.message.collectAsState()

    var rifleId by remember { mutableStateOf<String?>(null) }
    var pelletId by remember { mutableStateOf<String?>(null) }
    var placeId by remember { mutableStateOf<String?>(null) }
    var distance by remember { mutableStateOf("25") }
    var hits by remember { mutableIntStateOf(0) }
    var misses by remember { mutableIntStateOf(0) }
    var running by remember { mutableStateOf(false) }
    var startedAtMillis by remember { mutableLongStateOf(0L) }
    var elapsedMillis by remember { mutableLongStateOf(0L) }
    var timedMode by remember { mutableStateOf(false) }
    var shotLimitSeconds by remember { mutableIntStateOf(20) }
    var shotEndsAtMillis by remember { mutableLongStateOf(0L) }
    var shotRemainingMillis by remember { mutableLongStateOf(0L) }
    var shotPausedRemainingMillis by remember { mutableLongStateOf(0L) }
    var weatherSnapshot by remember { mutableStateOf<WeatherSnapshot?>(null) }
    var weatherMessage by remember { mutableStateOf("") }
    var weatherLoading by remember { mutableStateOf(false) }
    var savedMessage by remember { mutableStateOf("") }

    val blePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        if (results.values.all { granted -> granted }) {
            bleTarget.startScan()
        }
    }
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            weatherMessage = "Pobierz pogodę jeszcze raz."
        }
    }

    DisposableEffect(bleTarget) {
        onDispose { bleTarget.disconnect() }
    }
    LaunchedEffect(bleTarget) {
        bleTarget.hits.collect {
            if (!running) {
                running = true
                startedAtMillis = System.currentTimeMillis() - elapsedMillis
            }
            hits += 1
            if (timedMode) {
                shotEndsAtMillis = System.currentTimeMillis() + shotLimitSeconds * 1000L
                shotPausedRemainingMillis = 0L
            }
        }
    }
    LaunchedEffect(running, timedMode, shotLimitSeconds) {
        if (!running) {
            if (shotEndsAtMillis > 0L) {
                shotPausedRemainingMillis =
                    (shotEndsAtMillis - System.currentTimeMillis()).coerceAtLeast(0L)
                shotEndsAtMillis = 0L
            }
            shotRemainingMillis = if (timedMode) {
                if (shotPausedRemainingMillis > 0L) {
                    shotPausedRemainingMillis
                } else {
                    shotLimitSeconds * 1000L
                }
            } else {
                0L
            }
            return@LaunchedEffect
        }
        if (!timedMode) {
            shotEndsAtMillis = 0L
            shotRemainingMillis = 0L
            shotPausedRemainingMillis = 0L
            return@LaunchedEffect
        }
        if (shotEndsAtMillis == 0L) {
            val remaining = if (shotPausedRemainingMillis > 0L) {
                shotPausedRemainingMillis
            } else {
                shotLimitSeconds * 1000L
            }
            shotEndsAtMillis = System.currentTimeMillis() + remaining
            shotPausedRemainingMillis = 0L
        }
        while (running && timedMode) {
            val remaining = shotEndsAtMillis - System.currentTimeMillis()
            if (remaining <= 0L) {
                misses += 1
                shotEndsAtMillis = System.currentTimeMillis() + shotLimitSeconds * 1000L
                shotRemainingMillis = shotLimitSeconds * 1000L
            } else {
                shotRemainingMillis = remaining
            }
            delay(100)
        }
    }
    LaunchedEffect(running, startedAtMillis) {
        while (running) {
            elapsedMillis = System.currentTimeMillis() - startedAtMillis
            delay(100)
        }
    }

    val shots = hits + misses
    val accuracy = if (shots == 0) 0.0 else hits * 100.0 / shots
    val selectedRifle = data.rifles.firstOrNull { rifle -> rifle.id == rifleId }
    val selectedPellet = data.pellets.firstOrNull { pellet -> pellet.id == pelletId }
    val selectedPlace = data.places.firstOrNull { place -> place.id == placeId }

    fun startTimerIfNeeded() {
        if (!running) {
            running = true
            startedAtMillis = System.currentTimeMillis() - elapsedMillis
        }
    }

    fun fetchWeather() {
        val place = selectedPlace
        val coordinates = if (place != null) {
            Pair(place.latitude, place.longitude)
        } else {
            lastKnownLocation(context)
        }
        if (coordinates == null) {
            if (ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACCESS_FINE_LOCATION,
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
            }
            weatherMessage = "Brak lokalizacji. Wybierz miejsce z mapy albo włącz GPS."
            return
        }
        weatherLoading = true
        weatherMessage = ""
        scope.launch {
            val result = WeatherApi.fetch(coordinates.first, coordinates.second)
            weatherLoading = false
            result.onSuccess { snapshot ->
                weatherSnapshot = snapshot
            }.onFailure {
                weatherMessage = "Nie udało się pobrać pogody."
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Trening na żywo", style = MaterialTheme.typography.headlineSmall)

        if (data.rifles.isNotEmpty()) {
            Text("Wiatrówka", fontWeight = FontWeight.Bold)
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
            Text("Śrut", fontWeight = FontWeight.Bold)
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
        if (data.places.isNotEmpty()) {
            Text("Miejsce", fontWeight = FontWeight.Bold)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                data.places.forEach { place ->
                    FilterChip(
                        selected = placeId == place.id,
                        onClick = {
                            placeId = if (placeId == place.id) null else place.id
                            if (placeId != null) {
                                distance = place.distanceMeters.toString()
                            }
                        },
                        label = { Text(place.name) },
                    )
                }
            }
        }
        OutlinedTextField(
            value = distance,
            onValueChange = { value ->
                distance = value.filter { character -> character.isDigit() }
            },
            label = { Text("Dystans [m]") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Pogoda", fontWeight = FontWeight.Bold)
                val snapshot = weatherSnapshot
                if (snapshot != null) {
                    Text(WeatherApi.describe(snapshot))
                    val rating = WeatherRatingRules.rate(snapshot.windSpeedKmh, snapshot.windGustsKmh)
                    Text(
                        WeatherRatingRules.label(rating),
                        fontWeight = FontWeight.Bold,
                    )
                } else {
                    Text("Pogoda zapisze się razem z sesją.")
                }
                if (weatherMessage.isNotBlank()) {
                    Text(weatherMessage, style = MaterialTheme.typography.bodySmall)
                }
                OutlinedButton(
                    enabled = !weatherLoading,
                    onClick = { fetchWeather() },
                ) {
                    Text(if (weatherLoading) "Pobieram..." else "Pobierz pogodę")
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Tarcza BLE (opcjonalnie)", fontWeight = FontWeight.Bold)
                Text(bleMessage, style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        enabled = bleState != BleState.SCANNING && bleState != BleState.CONNECTING,
                        onClick = {
                            val permissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                listOf(
                                    Manifest.permission.BLUETOOTH_SCAN,
                                    Manifest.permission.BLUETOOTH_CONNECT,
                                )
                            } else {
                                listOf(Manifest.permission.ACCESS_FINE_LOCATION)
                            }
                            val missing = permissions.filter { permission ->
                                ContextCompat.checkSelfPermission(
                                    context,
                                    permission,
                                ) != PackageManager.PERMISSION_GRANTED
                            }
                            if (missing.isEmpty()) {
                                bleTarget.startScan()
                            } else {
                                blePermissionLauncher.launch(missing.toTypedArray())
                            }
                        },
                    ) { Text("Połącz tarczę") }
                    OutlinedButton(onClick = { bleTarget.disconnect() }) { Text("Rozłącz") }
                    OutlinedButton(
                        enabled = bleState == BleState.CONNECTED,
                        onClick = { bleTarget.sendTestHit() },
                    ) { Text("Test (1)") }
                }
                Text(
                    "Trafienia z tarczy doliczają się same.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Tryb czasowy", fontWeight = FontWeight.Bold)
                    Switch(
                        checked = timedMode,
                        onCheckedChange = { enabled ->
                            timedMode = enabled
                            shotEndsAtMillis = 0L
                            shotPausedRemainingMillis = 0L
                            shotRemainingMillis = if (enabled) {
                                shotLimitSeconds * 1000L
                            } else {
                                0L
                            }
                        },
                    )
                }
                if (timedMode) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(10, 20, 30, 60).forEach { seconds ->
                            FilterChip(
                                selected = shotLimitSeconds == seconds,
                                onClick = {
                                    shotLimitSeconds = seconds
                                    shotEndsAtMillis = 0L
                                    shotPausedRemainingMillis = 0L
                                    shotRemainingMillis = seconds * 1000L
                                },
                                label = { Text("$seconds s") },
                            )
                        }
                    }
                    Text(
                        "Strzał: %.1f s".format(shotRemainingMillis / 1000.0),
                        style = MaterialTheme.typography.displayMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "Brak trafienia w czasie liczy się jako pudło.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Text(
                    "$hits",
                    style = MaterialTheme.typography.displayLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text("trafień • pudła $misses • strzały $shots • skuteczność %.1f%%".format(accuracy))
                Text(
                    "Czas: ${formatElapsed(elapsedMillis)}",
                    style = MaterialTheme.typography.titleMedium,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        modifier = Modifier
                            .weight(1f)
                            .height(72.dp),
                        onClick = {
                            startTimerIfNeeded()
                            hits += 1
                            if (timedMode) {
                                shotEndsAtMillis =
                                    System.currentTimeMillis() + shotLimitSeconds * 1000L
                                shotPausedRemainingMillis = 0L
                            }
                        },
                    ) { Text("Trafienie", style = MaterialTheme.typography.titleLarge) }
                    OutlinedButton(
                        modifier = Modifier
                            .weight(1f)
                            .height(72.dp),
                        onClick = {
                            startTimerIfNeeded()
                            misses += 1
                            if (timedMode) {
                                shotEndsAtMillis =
                                    System.currentTimeMillis() + shotLimitSeconds * 1000L
                                shotPausedRemainingMillis = 0L
                            }
                        },
                    ) { Text("Pudło", style = MaterialTheme.typography.titleLarge) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            if (running) {
                                running = false
                            } else {
                                startTimerIfNeeded()
                            }
                        },
                    ) { Text(if (running) "Pauza" else "Start") }
                    OutlinedButton(
                        onClick = { hits = (hits - 1).coerceAtLeast(0) },
                    ) { Text("Cofnij trafienie") }
                    OutlinedButton(
                        onClick = { misses = (misses - 1).coerceAtLeast(0) },
                    ) { Text("Cofnij pudło") }
                    OutlinedButton(
                        onClick = {
                            hits = 0
                            misses = 0
                            elapsedMillis = 0L
                            startedAtMillis = 0L
                            running = false
                            shotEndsAtMillis = 0L
                            shotPausedRemainingMillis = 0L
                            shotRemainingMillis = if (timedMode) {
                                shotLimitSeconds * 1000L
                            } else {
                                0L
                            }
                            savedMessage = ""
                        },
                    ) { Text("Reset") }
                }
                Button(
                    enabled = shots > 0,
                    onClick = {
                        running = false
                        val snapshot = weatherSnapshot
                        scope.launch {
                            store.update { current ->
                                val updatedPellets = current.pellets.map { pellet ->
                                    if (pellet.id == pelletId) {
                                        pellet.copy(
                                            stockCount = (pellet.stockCount - shots)
                                                .coerceAtLeast(0),
                                        )
                                    } else {
                                        pellet
                                    }
                                }
                                current.copy(
                                    pellets = updatedPellets,
                                    sessions = current.sessions + ShootingSession(
                                        id = UUID.randomUUID().toString(),
                                        dateMillis = System.currentTimeMillis(),
                                        placeId = placeId,
                                        placeName = selectedPlace?.name ?: "",
                                        distanceMeters = distance.toIntOrNull() ?: 25,
                                        rifle = selectedRifle?.name ?: "",
                                        pellet = selectedPellet?.name ?: "",
                                        weather = snapshot?.let { value ->
                                            WeatherApi.describe(value)
                                        } ?: "",
                                        wind = snapshot?.let { value ->
                                            WeatherApi.windText(value)
                                        } ?: "",
                                        hits = hits,
                                        misses = misses,
                                        durationSeconds = elapsedMillis / 1000,
                                        rifleId = rifleId,
                                        pelletId = pelletId,
                                        weatherSnapshot = snapshot,
                                    ),
                                )
                            }
                            savedMessage = "Sesja zapisana w dzienniku."
                            hits = 0
                            misses = 0
                            elapsedMillis = 0L
                            startedAtMillis = 0L
                            shotEndsAtMillis = 0L
                            shotPausedRemainingMillis = 0L
                            shotRemainingMillis = if (timedMode) {
                                shotLimitSeconds * 1000L
                            } else {
                                0L
                            }
                        }
                    },
                ) { Text("Zakończ i zapisz sesję") }
                if (savedMessage.isNotBlank()) {
                    Text(savedMessage, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

private fun lastKnownLocation(context: Context): Pair<Double, Double>? {
    return try {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
        )
        providers
            .mapNotNull { provider -> manager.getLastKnownLocation(provider) }
            .maxByOrNull { location -> location.time }
            ?.let { location -> Pair(location.latitude, location.longitude) }
    } catch (error: SecurityException) {
        null
    } catch (error: IllegalArgumentException) {
        null
    }
}

private fun formatElapsed(millis: Long): String {
    val totalSeconds = millis / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    val tenths = (millis % 1000) / 100
    return "%d:%02d.%d".format(minutes, seconds, tenths)
}
