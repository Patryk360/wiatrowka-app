package pl.patrykp.wiatrowka.journal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.launch
import pl.patrykp.wiatrowka.data.ShootingPlace
import pl.patrykp.wiatrowka.data.ShootingSession
import pl.patrykp.wiatrowka.data.Store

@Composable
fun JournalScreen(store: Store) {
    val data by store.data.collectAsState()
    val scope = rememberCoroutineScope()
    var editingSession by remember { mutableStateOf<ShootingSession?>(null) }
    var addingSession by remember { mutableStateOf(false) }
    val sessions = data.sessions.sortedByDescending { session -> session.dateMillis }
    val totalHits = sessions.sumOf { session -> session.hits }
    val totalMisses = sessions.sumOf { session -> session.misses }
    val totalShots = totalHits + totalMisses
    val accuracy = if (totalShots == 0) 0.0 else totalHits * 100.0 / totalShots
    val averageHits = if (sessions.isEmpty()) {
        0.0
    } else {
        totalHits.toDouble() / sessions.size
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Dziennik sesji", style = MaterialTheme.typography.headlineSmall)
            Button(onClick = { addingSession = true }) {
                Text("Dodaj sesję")
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text("Statystyki", fontWeight = FontWeight.Bold)
                Text("Sesje: ${sessions.size}")
                Text("Trafienia: $totalHits • pudła: $totalMisses")
                Text("Skuteczność: %.1f%%".format(accuracy))
                Text("Średnio trafień na sesję: %.1f".format(averageHits))
            }
        }
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (sessions.isEmpty()) {
                item {
                    Text("Nie masz jeszcze zapisanych sesji.")
                }
            }
            items(sessions, key = { session -> session.id }) { session ->
                val shots = session.hits + session.misses
                val sessionAccuracy = if (shots == 0) {
                    0.0
                } else {
                    session.hits * 100.0 / shots
                }
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            formatDate(session.dateMillis),
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            "${session.placeName.ifBlank { "Miejsce niepodane" }} • " +
                                "${session.distanceMeters} m",
                        )
                        Text(
                            "Trafienia ${session.hits}/${shots} • " +
                                "%.1f%%".format(sessionAccuracy),
                        )
                        if (session.rifle.isNotBlank() || session.pellet.isNotBlank()) {
                            Text(
                                listOf(session.rifle, session.pellet)
                                    .filter { value -> value.isNotBlank() }
                                    .joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        if (session.weather.isNotBlank() || session.wind.isNotBlank()) {
                            Text(
                                listOf(session.weather, session.wind)
                                    .filter { value -> value.isNotBlank() }
                                    .joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        if (session.meanSpreadMm != null || session.maxSpreadMm != null ||
                            session.targetScore != null
                        ) {
                            Text(
                                listOfNotNull(
                                    session.meanSpreadMm?.let { value ->
                                        "Średni rozrzut %.1f mm".format(value)
                                    },
                                    session.maxSpreadMm?.let { value ->
                                        "maks. %.1f mm".format(value)
                                    },
                                    session.targetScore?.let { value -> "punkty $value" },
                                ).joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        if (session.notes.isNotBlank()) {
                            Text(session.notes, style = MaterialTheme.typography.bodySmall)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { editingSession = session }) {
                                Text("Edytuj")
                            }
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        store.update { current ->
                                            current.copy(
                                                sessions = current.sessions.filterNot { item ->
                                                    item.id == session.id
                                                },
                                            )
                                        }
                                    }
                                },
                            ) {
                                Text("Usuń")
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(12.dp)) }
        }
    }

    if (addingSession) {
        SessionDialog(
            initial = ShootingSession(
                id = UUID.randomUUID().toString(),
                dateMillis = System.currentTimeMillis(),
            ),
            places = data.places,
            rifleNames = data.rifles.map { rifle -> rifle.name },
            pelletNames = data.pellets.map { pellet -> pellet.name },
            title = "Nowa sesja",
            onDismiss = { addingSession = false },
            onSave = { session ->
                scope.launch {
                    store.update { current ->
                        current.copy(sessions = current.sessions + session)
                    }
                    addingSession = false
                }
            },
        )
    }
    val sessionToEdit = editingSession
    if (sessionToEdit != null) {
        SessionDialog(
            initial = sessionToEdit,
            places = data.places,
            rifleNames = data.rifles.map { rifle -> rifle.name },
            pelletNames = data.pellets.map { pellet -> pellet.name },
            title = "Edytuj sesję",
            onDismiss = { editingSession = null },
            onSave = { session ->
                scope.launch {
                    store.update { current ->
                        current.copy(
                            sessions = current.sessions.map { existing ->
                                if (existing.id == session.id) session else existing
                            },
                        )
                    }
                    editingSession = null
                }
            },
        )
    }
}

@Composable
private fun SessionDialog(
    initial: ShootingSession,
    places: List<ShootingPlace>,
    rifleNames: List<String>,
    pelletNames: List<String>,
    title: String,
    onDismiss: () -> Unit,
    onSave: (ShootingSession) -> Unit,
) {
    var placeName by remember(initial.id) { mutableStateOf(initial.placeName) }
    var placeId by remember(initial.id) { mutableStateOf(initial.placeId) }
    var distance by remember(initial.id) { mutableStateOf(initial.distanceMeters.toString()) }
    var rifle by remember(initial.id) { mutableStateOf(initial.rifle) }
    var pellet by remember(initial.id) { mutableStateOf(initial.pellet) }
    var weather by remember(initial.id) { mutableStateOf(initial.weather) }
    var wind by remember(initial.id) { mutableStateOf(initial.wind) }
    var notes by remember(initial.id) { mutableStateOf(initial.notes) }
    var hits by remember(initial.id) { mutableStateOf(initial.hits.toString()) }
    var misses by remember(initial.id) { mutableStateOf(initial.misses.toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    "Data: ${formatDate(initial.dateMillis)}",
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedTextField(
                    value = placeName,
                    onValueChange = { value ->
                        placeName = value
                        placeId = null
                    },
                    label = { Text("Miejsce z mapy albo ręczne") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                if (places.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        places.forEach { place ->
                            FilterChip(
                                selected = placeId == place.id,
                                onClick = {
                                    placeName = place.name
                                    placeId = place.id
                                    distance = place.distanceMeters.toString()
                                },
                                label = { Text(place.name) },
                            )
                        }
                    }
                }
                NumberField(distance, { value -> distance = value }, "Dystans [m]")
                OutlinedTextField(
                    value = rifle,
                    onValueChange = { value -> rifle = value },
                    label = { Text("Wiatrówka") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                if (rifleNames.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        rifleNames.forEach { name ->
                            FilterChip(
                                selected = rifle == name,
                                onClick = { rifle = name },
                                label = { Text(name) },
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = pellet,
                    onValueChange = { value -> pellet = value },
                    label = { Text("Śrut") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                if (pelletNames.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        pelletNames.forEach { name ->
                            FilterChip(
                                selected = pellet == name,
                                onClick = { pellet = name },
                                label = { Text(name) },
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = weather,
                    onValueChange = { value -> weather = value },
                    label = { Text("Pogoda") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = wind,
                    onValueChange = { value -> wind = value },
                    label = { Text("Wiatr") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField(
                        value = hits,
                        onValueChange = { value -> hits = value },
                        label = "Trafienia",
                        modifier = Modifier.weight(1f),
                    )
                    NumberField(
                        value = misses,
                        onValueChange = { value -> misses = value },
                        label = "Pudła",
                        modifier = Modifier.weight(1f),
                    )
                }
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
                        initial.copy(
                            placeId = placeId,
                            placeName = placeName.trim(),
                            distanceMeters = distance.toIntOrNull() ?: 25,
                            rifle = rifle.trim(),
                            pellet = pellet.trim(),
                            weather = weather.trim(),
                            wind = wind.trim(),
                            notes = notes.trim(),
                            hits = hits.toIntOrNull() ?: 0,
                            misses = misses.toIntOrNull() ?: 0,
                        ),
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

@Composable
private fun NumberField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { next ->
            onValueChange(next.filter { character -> character.isDigit() })
        },
        label = { Text(label) },
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    )
}

private fun formatDate(millis: Long): String {
    return SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.forLanguageTag("pl-PL"))
        .format(Date(millis))
}
