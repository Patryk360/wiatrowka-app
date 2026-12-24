package pl.patrykp.wiatrowka

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.sp
import pl.patrykp.wiatrowka.ballistics.BallisticsScreen
import pl.patrykp.wiatrowka.data.Store
import pl.patrykp.wiatrowka.equipment.EquipmentScreen
import pl.patrykp.wiatrowka.journal.JournalScreen
import pl.patrykp.wiatrowka.map.MapScreen
import pl.patrykp.wiatrowka.stats.StatsScreen
import pl.patrykp.wiatrowka.target.TargetScreen
import pl.patrykp.wiatrowka.training.TrainingScreen
import pl.patrykp.wiatrowka.ui.UpdateBanner
import pl.patrykp.wiatrowka.ui.WiatrowkaTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = Store(applicationContext)
        setContent {
            WiatrowkaTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    AppContent(store)
                }
            }
        }
    }
}

private data class Tab(
    val label: String,
    val icon: ImageVector,
)

@Composable
private fun AppContent(store: Store) {
    val tabs = listOf(
        Tab("Mapa", Icons.Filled.Place),
        Tab("Trening", Icons.Filled.PlayArrow),
        Tab("Tarcza", Icons.Filled.Star),
        Tab("Dziennik", Icons.Filled.List),
        Tab("Postępy", Icons.Filled.DateRange),
        Tab("Balistyka", Icons.Filled.LocationOn),
        Tab("Sprzęt", Icons.Filled.Build),
    )
    var selectedTab by remember { mutableIntStateOf(0) }
    Scaffold(
        topBar = {
            Column(modifier = Modifier.statusBarsPadding()) {
                UpdateBanner()
            }
        },
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { index, tab ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = {
                            Icon(imageVector = tab.icon, contentDescription = tab.label)
                        },
                        label = {
                            Text(
                                text = tab.label,
                                maxLines = 1,
                                softWrap = false,
                                fontSize = 10.sp,
                            )
                        },
                    )
                }
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when (selectedTab) {
                0 -> MapScreen(store)
                1 -> TrainingScreen(store)
                2 -> TargetScreen(store)
                3 -> JournalScreen(store)
                4 -> StatsScreen(store)
                5 -> BallisticsScreen(store)
                else -> EquipmentScreen(store)
            }
        }
    }
}
