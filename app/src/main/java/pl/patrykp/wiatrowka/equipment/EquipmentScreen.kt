package pl.patrykp.wiatrowka.equipment

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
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
import java.util.UUID
import kotlinx.coroutines.launch
import pl.patrykp.wiatrowka.ballistics.Ballistics
import pl.patrykp.wiatrowka.data.Pellet
import pl.patrykp.wiatrowka.data.Rifle
import pl.patrykp.wiatrowka.data.Store
import pl.patrykp.wiatrowka.data.ZeroEntry

@Composable
fun EquipmentScreen(store: Store) {
    val data by store.data.collectAsState()
    val scope = rememberCoroutineScope()
    var editingRifle by remember { mutableStateOf<Rifle?>(null) }
    var addingRifle by remember { mutableStateOf(false) }
    var editingPellet by remember { mutableStateOf<Pellet?>(null) }
    var addingPellet by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Wiatrówki", style = MaterialTheme.typography.titleLarge)
                Button(onClick = { addingRifle = true }) { Text("Dodaj") }
            }
        }
        if (data.rifles.isEmpty()) {
            item { Text("Brak wiatrówek w bazie.") }
        }
        items(data.rifles, key = { rifle -> rifle.id }) { rifle ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(rifle.name, fontWeight = FontWeight.Bold)
                    Text(
                        "Kaliber %.1f mm".format(rifle.caliberMm) +
                            if (rifle.type.isNotBlank()) " • ${rifle.type}" else "",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (rifle.muzzleVelocity > 0.0) {
                        Text(
                            "Prędkość %.0f m/s".format(rifle.muzzleVelocity),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    if (rifle.scopeName.isNotBlank()) {
                        Text(
                            "Celownik: ${rifle.scopeName}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    rifle.zeroEntries.sortedBy { entry -> entry.distanceMeters }
                        .forEach { entry ->
                            Text(
                                "Zero ${entry.distanceMeters} m: " +
                                    "góra-dół %+d, lewo-prawo %+d klików".format(
                                        entry.elevationClicks,
                                        entry.windageClicks,
                                    ),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { editingRifle = rifle }) { Text("Edytuj") }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    store.update { current ->
                                        current.copy(
                                            rifles = current.rifles.filterNot { item ->
                                                item.id == rifle.id
                                            },
                                        )
                                    }
                                }
                            },
                        ) { Text("Usuń") }
                    }
                }
            }
        }
        item {
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Śruty", style = MaterialTheme.typography.titleLarge)
                Button(onClick = { addingPellet = true }) { Text("Dodaj") }
            }
        }
        if (data.pellets.isEmpty()) {
            item { Text("Brak śrutów w bazie.") }
        }
        items(data.pellets, key = { pellet -> pellet.id }) { pellet ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(pellet.name, fontWeight = FontWeight.Bold)
                    Text(
                        "Kaliber %.1f mm • %.3f g (%.1f gr)".format(
                            pellet.caliberMm,
                            pellet.massGrams,
                            Ballistics.gramsToGrains(pellet.massGrams),
                        ) + if (pellet.ballisticCoefficient > 0.0) {
                            " • BC %.4f".format(pellet.ballisticCoefficient)
                        } else {
                            ""
                        },
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        "Zapas: ${pellet.stockCount} szt." +
                            if (pellet.pricePln > 0.0) {
                                " • cena %.2f zł".format(pellet.pricePln)
                            } else {
                                ""
                            },
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { editingPellet = pellet }) { Text("Edytuj") }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    store.update { current ->
                                        current.copy(
                                            pellets = current.pellets.filterNot { item ->
                                                item.id == pellet.id
                                            },
                                        )
                                    }
                                }
                            },
                        ) { Text("Usuń") }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }

    if (addingRifle) {
        RifleDialog(
            initial = Rifle(id = UUID.randomUUID().toString(), name = ""),
            title = "Nowa wiatrówka",
            onDismiss = { addingRifle = false },
            onSave = { rifle ->
                scope.launch {
                    store.update { current -> current.copy(rifles = current.rifles + rifle) }
                    addingRifle = false
                }
            },
        )
    }
    val rifleToEdit = editingRifle
    if (rifleToEdit != null) {
        RifleDialog(
            initial = rifleToEdit,
            title = "Edytuj wiatrówkę",
            onDismiss = { editingRifle = null },
            onSave = { rifle ->
                scope.launch {
                    store.update { current ->
                        current.copy(
                            rifles = current.rifles.map { item ->
                                if (item.id == rifle.id) rifle else item
                            },
                        )
                    }
                    editingRifle = null
                }
            },
        )
    }
    if (addingPellet) {
        PelletDialog(
            initial = Pellet(id = UUID.randomUUID().toString(), name = ""),
            title = "Nowy śrut",
            onDismiss = { addingPellet = false },
            onSave = { pellet ->
                scope.launch {
                    store.update { current -> current.copy(pellets = current.pellets + pellet) }
                    addingPellet = false
                }
            },
        )
    }
    val pelletToEdit = editingPellet
    if (pelletToEdit != null) {
        PelletDialog(
            initial = pelletToEdit,
            title = "Edytuj śrut",
            onDismiss = { editingPellet = null },
            onSave = { pellet ->
                scope.launch {
                    store.update { current ->
                        current.copy(
                            pellets = current.pellets.map { item ->
                                if (item.id == pellet.id) pellet else item
                            },
                        )
                    }
                    editingPellet = null
                }
            },
        )
    }
}

@Composable
private fun RifleDialog(
    initial: Rifle,
    title: String,
    onDismiss: () -> Unit,
    onSave: (Rifle) -> Unit,
) {
    var name by remember(initial.id) { mutableStateOf(initial.name) }
    var caliber by remember(initial.id) { mutableStateOf(formatNumber(initial.caliberMm)) }
    var type by remember(initial.id) { mutableStateOf(initial.type) }
    var velocity by remember(initial.id) {
        mutableStateOf(if (initial.muzzleVelocity > 0.0) formatNumber(initial.muzzleVelocity) else "")
    }
    var scopeName by remember(initial.id) { mutableStateOf(initial.scopeName) }
    var zeroText by remember(initial.id) {
        mutableStateOf(
            initial.zeroEntries.sortedBy { entry -> entry.distanceMeters }
                .joinToString("\n") { entry ->
                    "${entry.distanceMeters}:${entry.elevationClicks}:${entry.windageClicks}"
                },
        )
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TextField(name, { value -> name = value }, "Nazwa")
                DecimalField(caliber, { value -> caliber = value }, "Kaliber [mm]")
                TextField(type, { value -> type = value }, "Typ (np. sprężynowa, PCP)")
                DecimalField(velocity, { value -> velocity = value }, "Prędkość [m/s]")
                TextField(scopeName, { value -> scopeName = value }, "Celownik")
                OutlinedTextField(
                    value = zeroText,
                    onValueChange = { value -> zeroText = value },
                    label = { Text("Zerowanie: dystans:kliki g-d:kliki l-p, po jednej linii") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                )
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = {
                    onSave(
                        initial.copy(
                            name = name.trim(),
                            caliberMm = parseDecimal(caliber) ?: 4.5,
                            type = type.trim(),
                            muzzleVelocity = parseDecimal(velocity) ?: 0.0,
                            scopeName = scopeName.trim(),
                            zeroEntries = parseZeroEntries(zeroText),
                        ),
                    )
                },
            ) { Text("Zapisz") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Anuluj") }
        },
    )
}

@Composable
private fun PelletDialog(
    initial: Pellet,
    title: String,
    onDismiss: () -> Unit,
    onSave: (Pellet) -> Unit,
) {
    var name by remember(initial.id) { mutableStateOf(initial.name) }
    var caliber by remember(initial.id) { mutableStateOf(formatNumber(initial.caliberMm)) }
    var mass by remember(initial.id) {
        mutableStateOf(if (initial.massGrams > 0.0) formatNumber(initial.massGrams) else "")
    }
    var massGrains by remember(initial.id) {
        mutableStateOf(
            if (initial.massGrams > 0.0) {
                formatNumber(Ballistics.gramsToGrains(initial.massGrams))
            } else {
                ""
            },
        )
    }
    var bc by remember(initial.id) {
        mutableStateOf(
            if (initial.ballisticCoefficient > 0.0) {
                formatNumber(initial.ballisticCoefficient)
            } else {
                ""
            },
        )
    }
    var stock by remember(initial.id) { mutableStateOf(initial.stockCount.toString()) }
    var price by remember(initial.id) {
        mutableStateOf(if (initial.pricePln > 0.0) formatNumber(initial.pricePln) else "")
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TextField(name, { value -> name = value }, "Nazwa")
                DecimalField(caliber, { value -> caliber = value }, "Kaliber [mm]")
                DecimalField(
                    value = mass,
                    onValueChange = { value ->
                        mass = value
                        val grams = parseDecimal(value)
                        massGrains = if (grams != null) {
                            formatNumber(Ballistics.gramsToGrains(grams))
                        } else {
                            ""
                        }
                    },
                    label = "Masa [g]",
                )
                DecimalField(
                    value = massGrains,
                    onValueChange = { value ->
                        massGrains = value
                        val grains = parseDecimal(value)
                        mass = if (grains != null) {
                            formatNumber(Ballistics.grainsToGrams(grains))
                        } else {
                            ""
                        }
                    },
                    label = "Masa [gr]",
                )
                DecimalField(bc, { value -> bc = value }, "Współczynnik balistyczny BC")
                OutlinedTextField(
                    value = stock,
                    onValueChange = { value ->
                        stock = value.filter { character -> character.isDigit() }
                    },
                    label = { Text("Ilość w zapasie [szt.]") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                DecimalField(price, { value -> price = value }, "Cena [zł]")
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = {
                    onSave(
                        initial.copy(
                            name = name.trim(),
                            caliberMm = parseDecimal(caliber) ?: 4.5,
                            massGrams = parseDecimal(mass) ?: 0.0,
                            ballisticCoefficient = parseDecimal(bc) ?: 0.0,
                            stockCount = stock.toIntOrNull() ?: 0,
                            pricePln = parseDecimal(price) ?: 0.0,
                        ),
                    )
                },
            ) { Text("Zapisz") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Anuluj") }
        },
    )
}

@Composable
private fun TextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
    )
}

@Composable
private fun DecimalField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { next ->
            onValueChange(next.filter { character -> character.isDigit() || character == '.' || character == ',' })
        },
        label = { Text(label) },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    )
}

fun parseDecimal(value: String): Double? {
    return value.trim().replace(',', '.').toDoubleOrNull()
}

fun formatNumber(value: Double): String {
    return if (value == value.toLong().toDouble()) {
        value.toLong().toString()
    } else {
        value.toString()
    }
}

fun parseZeroEntries(text: String): List<ZeroEntry> {
    return text.lines().mapNotNull { line ->
        val parts = line.trim().split(":")
        if (parts.size != 3) {
            null
        } else {
            val distance = parts[0].trim().toIntOrNull()
            val elevation = parts[1].trim().toIntOrNull()
            val windage = parts[2].trim().toIntOrNull()
            if (distance == null || elevation == null || windage == null) {
                null
            } else {
                ZeroEntry(distance, elevation, windage)
            }
        }
    }
}
