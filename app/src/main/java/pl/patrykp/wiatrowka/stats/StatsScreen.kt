package pl.patrykp.wiatrowka.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import pl.patrykp.wiatrowka.data.Store

@Composable
fun StatsScreen(store: Store) {
    val data by store.data.collectAsState()
    var rifleFilter by remember { mutableStateOf<String?>(null) }
    var pelletFilter by remember { mutableStateOf<String?>(null) }
    var distanceFilter by remember { mutableStateOf<Int?>(null) }
    val filter = StatsFilter(rifleFilter, pelletFilter, distanceFilter)
    val summary = remember(data.sessions, filter) { Stats.summary(data.sessions, filter) }
    val points = remember(data.sessions, filter) { Stats.series(data.sessions, filter) }
    val spreadPoints = points.mapNotNull { point -> point.meanSpreadMm?.let { value -> point.dateMillis to value } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Text("Statystyki postępu", style = MaterialTheme.typography.headlineSmall)
        }
        item {
            FilterRow(
                label = "Wiatrówka",
                options = Stats.rifleNames(data.sessions),
                selected = rifleFilter,
                onSelect = { value -> rifleFilter = value },
            )
        }
        item {
            FilterRow(
                label = "Śrut",
                options = Stats.pelletNames(data.sessions),
                selected = pelletFilter,
                onSelect = { value -> pelletFilter = value },
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Dystans", fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = distanceFilter == null,
                        onClick = { distanceFilter = null },
                        label = { Text("Wszystkie") },
                    )
                    Stats.distances(data.sessions).forEach { distance ->
                        FilterChip(
                            selected = distanceFilter == distance,
                            onClick = { distanceFilter = distance },
                            label = { Text("$distance m") },
                        )
                    }
                }
            }
        }
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text("Podsumowanie", fontWeight = FontWeight.Bold)
                    Text("Sesje: ${summary.sessionCount} • strzały: ${summary.totalShots}")
                    Text("Średnia skuteczność: %.1f%%".format(summary.averageAccuracyPercent))
                    Text("Najlepsza sesja: %.1f%%".format(summary.bestAccuracyPercent))
                    if (summary.sessionCount >= 2) {
                        val trend = summary.accuracyTrendPercent
                        Text(
                            "Trend skuteczności: %+.1f pkt proc.".format(trend),
                        )
                    }
                    val averageSpread = summary.averageSpreadMm
                    if (averageSpread != null) {
                        Text("Średni rozrzut: %.1f mm".format(averageSpread))
                    }
                }
            }
        }
        item {
            Text("Skuteczność w czasie [%]", fontWeight = FontWeight.Bold)
        }
        item {
            if (points.size < 2) {
                Text("Za mało sesji, żeby narysować wykres.")
            } else {
                LineChart(
                    values = points.map { point -> point.accuracyPercent },
                    maxValue = 100.0,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        item {
            Text("Średni rozrzut w czasie [mm]", fontWeight = FontWeight.Bold)
        }
        item {
            if (spreadPoints.size < 2) {
                Text("Brak danych o rozrzucie. Dodaje je analiza tarczy.")
            } else {
                val maxSpread = spreadPoints.maxOf { pair -> pair.second } * 1.2
                LineChart(
                    values = spreadPoints.map { pair -> pair.second },
                    maxValue = maxSpread.coerceAtLeast(1.0),
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun FilterRow(
    label: String,
    options: List<String>,
    selected: String?,
    onSelect: (String?) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, fontWeight = FontWeight.Bold)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = selected == null,
                onClick = { onSelect(null) },
                label = { Text("Wszystkie") },
            )
            options.forEach { option ->
                FilterChip(
                    selected = selected == option,
                    onClick = { onSelect(option) },
                    label = { Text(option) },
                )
            }
        }
    }
}

@Composable
private fun LineChart(
    values: List<Double>,
    maxValue: Double,
    color: Color,
) {
    val axisColor = MaterialTheme.colorScheme.outline
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(160.dp),
    ) {
        val leftPad = 8f
        val rightPad = 8f
        val topPad = 10f
        val bottomPad = 10f
        val chartWidth = size.width - leftPad - rightPad
        val chartHeight = size.height - topPad - bottomPad
        drawLine(
            color = axisColor,
            start = Offset(leftPad, topPad + chartHeight),
            end = Offset(leftPad + chartWidth, topPad + chartHeight),
            strokeWidth = 2f,
        )
        drawLine(
            color = axisColor,
            start = Offset(leftPad, topPad),
            end = Offset(leftPad, topPad + chartHeight),
            strokeWidth = 2f,
        )
        if (values.isEmpty()) {
            return@Canvas
        }
        val stepX = if (values.size == 1) 0f else chartWidth / (values.size - 1)
        val path = Path()
        values.forEachIndexed { index, value ->
            val x = leftPad + stepX * index
            val fraction = (value / maxValue).coerceIn(0.0, 1.0)
            val y = topPad + chartHeight - (fraction * chartHeight).toFloat()
            if (index == 0) {
                path.moveTo(x, y)
            } else {
                path.lineTo(x, y)
            }
            drawCircle(color = color, radius = 5f, center = Offset(x, y))
        }
        drawPath(path = path, color = color, style = Stroke(width = 3f))
    }
}
