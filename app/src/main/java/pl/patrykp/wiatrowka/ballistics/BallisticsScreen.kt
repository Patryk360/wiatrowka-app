package pl.patrykp.wiatrowka.ballistics

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import pl.patrykp.wiatrowka.data.Store
import pl.patrykp.wiatrowka.equipment.formatNumber
import pl.patrykp.wiatrowka.equipment.parseDecimal

@Composable
fun BallisticsScreen(store: Store) {
    val data by store.data.collectAsState()
    var velocity by remember { mutableStateOf("250") }
    var mass by remember { mutableStateOf("0.547") }
    var bc by remember { mutableStateOf("0.021") }
    var maxDistance by remember { mutableStateOf("100") }
    var zeroDistance by remember { mutableStateOf("25") }
    var windSpeed by remember { mutableStateOf("10") }
    var windAngle by remember { mutableStateOf("90") }
    var sightHeight by remember { mutableStateOf("40") }

    val input = BallisticInput(
        muzzleVelocity = parseDecimal(velocity) ?: 250.0,
        massGrams = parseDecimal(mass) ?: 0.547,
        ballisticCoefficient = parseDecimal(bc) ?: 0.021,
        maxDistanceMeters = (maxDistance.toIntOrNull() ?: 100).coerceIn(10, 300),
        windSpeedKmh = parseDecimal(windSpeed) ?: 0.0,
        windAngleDegrees = parseDecimal(windAngle) ?: 90.0,
        sightHeightMm = parseDecimal(sightHeight) ?: 40.0,
        zeroDistanceMeters = (zeroDistance.toIntOrNull() ?: 25).coerceIn(5, 200),
    )
    val rows = remember(input) { Ballistics.computeTable(input) }
    val targetRow = rows.lastOrNull { row -> row.distanceMeters <= input.maxDistanceMeters }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Text("Kalkulator balistyczny", style = MaterialTheme.typography.headlineSmall)
        }
        item {
            Text("Typowe śruty", fontWeight = FontWeight.Bold)
        }
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Ballistics.typicalPellets.forEach { typical ->
                    FilterChip(
                        selected = false,
                        onClick = {
                            mass = formatNumber(typical.massGrams)
                            bc = formatNumber(typical.ballisticCoefficient)
                        },
                        label = { Text(typical.name) },
                    )
                }
            }
        }
        if (data.pellets.isNotEmpty()) {
            item {
                Text("Twoje śruty", fontWeight = FontWeight.Bold)
            }
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    data.pellets.forEach { pellet ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                if (pellet.massGrams > 0.0) {
                                    mass = formatNumber(pellet.massGrams)
                                }
                                if (pellet.ballisticCoefficient > 0.0) {
                                    bc = formatNumber(pellet.ballisticCoefficient)
                                }
                            },
                            label = { Text(pellet.name) },
                        )
                    }
                }
            }
        }
        if (data.rifles.isNotEmpty()) {
            item {
                Text("Twoje wiatrówki", fontWeight = FontWeight.Bold)
            }
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    data.rifles.forEach { rifle ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                if (rifle.muzzleVelocity > 0.0) {
                                    velocity = formatNumber(rifle.muzzleVelocity)
                                }
                            },
                            label = { Text(rifle.name) },
                        )
                    }
                }
            }
        }
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumberInput(velocity, { value -> velocity = value }, "Prędkość [m/s]", Modifier.weight(1f))
                        NumberInput(mass, { value -> mass = value }, "Masa śrutu [g]", Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumberInput(bc, { value -> bc = value }, "BC", Modifier.weight(1f))
                        NumberInput(sightHeight, { value -> sightHeight = value }, "Wys. celownika [mm]", Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumberInput(maxDistance, { value -> maxDistance = value }, "Dystans max [m]", Modifier.weight(1f))
                        NumberInput(zeroDistance, { value -> zeroDistance = value }, "Zero [m]", Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumberInput(windSpeed, { value -> windSpeed = value }, "Wiatr [km/h]", Modifier.weight(1f))
                        NumberInput(windAngle, { value -> windAngle = value }, "Kąt wiatru [°]", Modifier.weight(1f))
                    }
                    Text(
                        "Kąt wiatru: 90° to pełny wiatr boczny, 0° to wiatr w twarz lub w plecy.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        "Energia przy wylocie: %.1f J • masa %.2f gr".format(
                            Ballistics.energyJoules(input.massGrams, input.muzzleVelocity),
                            Ballistics.gramsToGrains(input.massGrams),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
        if (targetRow != null) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            "Holdover na ${input.maxDistanceMeters} m",
                            fontWeight = FontWeight.Bold,
                        )
                        Text(Ballistics.holdoverText(targetRow))
                        if (kotlin.math.abs(targetRow.windDriftCm) >= 0.1) {
                            Text(
                                "Znoszenie przez wiatr: %.1f cm".format(targetRow.windDriftCm),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth()) {
                HeaderCell("m", Modifier.width(44.dp))
                HeaderCell("m/s", Modifier.width(64.dp))
                HeaderCell("J", Modifier.width(52.dp))
                HeaderCell("opad cm", Modifier.width(76.dp))
                HeaderCell("MOA", Modifier.width(60.dp))
                HeaderCell("mil", Modifier.width(60.dp))
                HeaderCell("wiatr cm", Modifier.width(76.dp))
            }
        }
        items(rows) { row ->
            Row(modifier = Modifier.fillMaxWidth()) {
                Text("${row.distanceMeters}", modifier = Modifier.width(44.dp))
                Text("%.0f".format(row.velocity), modifier = Modifier.width(64.dp))
                Text("%.1f".format(row.energyJoules), modifier = Modifier.width(52.dp))
                Text("%.1f".format(row.dropCm), modifier = Modifier.width(76.dp))
                Text("%.1f".format(row.dropMoa), modifier = Modifier.width(60.dp))
                Text("%.2f".format(row.dropMil), modifier = Modifier.width(60.dp))
                Text("%.1f".format(row.windDriftCm), modifier = Modifier.width(76.dp))
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun HeaderCell(text: String, modifier: Modifier) {
    Text(text, modifier = modifier, fontWeight = FontWeight.Bold)
}

@Composable
private fun NumberInput(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { next ->
            onValueChange(next.filter { character -> character.isDigit() || character == '.' || character == ',' || character == '-' })
        },
        label = { Text(label) },
        modifier = modifier,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    )
}
