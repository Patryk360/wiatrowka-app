package pl.patrykp.wiatrowka.training

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import pl.patrykp.wiatrowka.data.Store

@Composable
fun TrainingScreen(store: Store) {
    var analysisMode by remember { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = !analysisMode,
                onClick = { analysisMode = false },
                label = { Text("Sesja na żywo") },
            )
            FilterChip(
                selected = analysisMode,
                onClick = { analysisMode = true },
                label = { Text("Analiza tarczy") },
            )
        }
        if (analysisMode) {
            TargetAnalysisScreen(store)
        } else {
            LiveSessionScreen(store)
        }
    }
}
