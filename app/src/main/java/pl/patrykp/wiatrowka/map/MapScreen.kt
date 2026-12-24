package pl.patrykp.wiatrowka.map

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import java.util.UUID
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import org.osmdroid.views.overlay.Polyline
import pl.patrykp.wiatrowka.data.AppData
import pl.patrykp.wiatrowka.data.Geo
import pl.patrykp.wiatrowka.data.PlaceStatus
import pl.patrykp.wiatrowka.data.RiskFeature
import pl.patrykp.wiatrowka.data.RiskLevel
import pl.patrykp.wiatrowka.data.ShootingPlace
import pl.patrykp.wiatrowka.data.Store

@Composable
fun MapScreen(store: Store) {
    val context = LocalContext.current
    val data by store.data.collectAsState()
    val scope = rememberCoroutineScope()
    var selectedPlaceId by remember { mutableStateOf<String?>(null) }
    var editingPlace by remember { mutableStateOf<ShootingPlace?>(null) }
    var pendingPoint by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var riskFeatures by remember { mutableStateOf<List<RiskFeature>>(emptyList()) }
    var riskStatus by remember {
        mutableStateOf("Strefy ryzyka nie zostały jeszcze pobrane dla tego obszaru.")
    }
    var loadingRisk by remember { mutableStateOf(false) }
    val mapView = remember {
        Configuration.getInstance().userAgentValue = context.packageName
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            zoomController.setVisibility(
                org.osmdroid.views.CustomZoomButtonsController.Visibility.NEVER,
            )
            controller.setZoom(13.0)
            controller.setCenter(GeoPoint(53.3372, 15.0447))
        }
    }
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            moveToCurrentLocation(context, mapView)
        }
    }
    val selectedPlace = data.places.firstOrNull { place -> place.id == selectedPlaceId }

    LaunchedEffect(data.places, selectedPlaceId, riskFeatures) {
        redrawOverlays(
            mapView = mapView,
            data = data,
            selectedPlaceId = selectedPlaceId,
            riskFeatures = riskFeatures,
            onPlaceClick = { placeId -> selectedPlaceId = placeId },
            onLongPress = { latitude, longitude ->
                pendingPoint = Pair(latitude, longitude)
            },
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
            ),
        ) {
            Text(
                text = "Mapa ocenia ryzyko z OpenStreetMap i nie jest pozwoleniem na strzelanie. " +
                    "Brak czerwonej strefy nie oznacza, że wolno strzelać. Zawsze sprawdź zgodę " +
                    "właściciela terenu, lokalne zakazy i bezpieczne tło.",
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(androidx.compose.ui.graphics.RectangleShape),
        ) {
            AndroidView(
                factory = { mapView },
                modifier = Modifier.fillMaxSize(),
            )
            Column(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.End,
            ) {
                Button(
                    onClick = {
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.ACCESS_FINE_LOCATION,
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) {
                            moveToCurrentLocation(context, mapView)
                        } else {
                            locationPermissionLauncher.launch(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                            )
                        }
                    },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        horizontal = 12.dp,
                        vertical = 6.dp,
                    ),
                ) {
                    Text("Lokalizacja", fontSize = 13.sp)
                }
                Button(
                    onClick = {
                        val center = mapView.mapCenter
                        pendingPoint = Pair(center.latitude, center.longitude)
                    },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        horizontal = 12.dp,
                        vertical = 6.dp,
                    ),
                ) {
                    Text("Dodaj tutaj", fontSize = 13.sp)
                }
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                androidx.compose.material3.FilledIconButton(
                    onClick = { mapView.controller.zoomIn() },
                ) {
                    androidx.compose.material3.Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Przybliż",
                    )
                }
                androidx.compose.material3.FilledIconButton(
                    onClick = { mapView.controller.zoomOut() },
                ) {
                    androidx.compose.material3.Icon(
                        imageVector = Icons.Filled.Remove,
                        contentDescription = "Oddal",
                    )
                }
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    enabled = !loadingRisk,
                    onClick = {
                        val bounds = mapView.boundingBox
                        val latitudeSpan = bounds.latNorth - bounds.latSouth
                        val longitudeSpan = bounds.lonEast - bounds.lonWest
                        if (latitudeSpan > 0.08 || longitudeSpan > 0.12) {
                            riskStatus = "Przybliż mapę. Strefy pobieram tylko dla mniejszego obszaru, " +
                                "żeby nie obciążać Overpass API."
                        } else {
                            loadingRisk = true
                            riskStatus = "Pobieram strefy ryzyka z OpenStreetMap..."
                            scope.launch {
                                try {
                                    val features = Overpass.fetchRiskFeatures(
                                        south = bounds.latSouth,
                                        west = bounds.lonWest,
                                        north = bounds.latNorth,
                                        east = bounds.lonEast,
                                    )
                                    riskFeatures = features
                                    riskStatus = "Pobrano ${features.size} obiektów ryzyka. " +
                                        "Dane mogą być niepełne albo nieaktualne."
                                } catch (error: Exception) {
                                    riskStatus = "Nie udało się pobrać stref: ${error.message}"
                                } finally {
                                    loadingRisk = false
                                }
                            }
                        }
                    },
                ) {
                    Text(if (loadingRisk) "Pobieram..." else "Pobierz strefy ryzyka")
                }
                OutlinedButton(
                    onClick = {
                        riskFeatures = emptyList()
                        riskStatus = "Strefy ryzyka zostały wyczyszczone."
                    },
                ) {
                    Text("Wyczyść")
                }
            }
            Text(
                riskStatus,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 3,
            )
            Legend()
            Text(
                "Długie przytrzymanie mapy dodaje nowe miejsce. Kliknij pinezkę, " +
                    "żeby zobaczyć sektor strzału.",
                style = MaterialTheme.typography.bodySmall,
            )
            if (selectedPlace != null) {
                SelectedPlaceCard(
                    place = selectedPlace,
                    riskFeatures = riskFeatures,
                    onEdit = { editingPlace = selectedPlace },
                    onDelete = {
                        scope.launch {
                            store.update { current ->
                                current.copy(
                                    places = current.places.filterNot { place ->
                                        place.id == selectedPlace.id
                                    },
                                )
                            }
                            selectedPlaceId = null
                        }
                    },
                )
            }
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .height(130.dp)
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (data.places.isEmpty()) {
                item {
                    Text("Nie masz jeszcze zapisanych miejsc.")
                }
            }
            items(data.places, key = { place -> place.id }) { place ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            selectedPlaceId = place.id
                            mapView.controller.animateTo(
                                GeoPoint(place.latitude, place.longitude),
                            )
                        },
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .background(statusColor(place.status), CircleShape),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(place.name, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            "${statusLabel(place.status)} • dystans ${place.distanceMeters} m • " +
                                "kierunek ${place.directionDegrees}° " +
                                "(${Geo.directionLabel(place.directionDegrees)})",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        if (place.notes.isNotBlank()) {
                            Text(place.notes, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(12.dp)) }
        }
    }

    val pointToAdd = pendingPoint
    if (pointToAdd != null) {
        PlaceDialog(
            initial = ShootingPlace(
                id = UUID.randomUUID().toString(),
                name = "",
                latitude = pointToAdd.first,
                longitude = pointToAdd.second,
                createdAtMillis = System.currentTimeMillis(),
            ),
            title = "Nowe miejsce",
            onDismiss = { pendingPoint = null },
            onSave = { place ->
                scope.launch {
                    store.update { current ->
                        current.copy(places = current.places + place)
                    }
                    selectedPlaceId = place.id
                    pendingPoint = null
                }
            },
        )
    }
    val placeToEdit = editingPlace
    if (placeToEdit != null) {
        PlaceDialog(
            initial = placeToEdit,
            title = "Edytuj miejsce",
            onDismiss = { editingPlace = null },
            onSave = { place ->
                scope.launch {
                    store.update { current ->
                        current.copy(
                            places = current.places.map { existing ->
                                if (existing.id == place.id) place else existing
                            },
                        )
                    }
                    editingPlace = null
                }
            },
        )
    }
}

@Composable
private fun Legend() {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LegendItem(Color(0xFFD8433B), "nie strzelać")
        LegendItem(Color(0xFFF08A24), "droga")
        LegendItem(Color(0xFFE3C505), "ostrożnie")
        LegendItem(Color(0xFF2E9E5B), "sprawdzone")
    }
}

@Composable
private fun LegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .background(color, CircleShape),
        )
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun SelectedPlaceCard(
    place: ShootingPlace,
    riskFeatures: List<RiskFeature>,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val nearestRisk = riskFeatures
        .flatMap { feature ->
            feature.points.map { point ->
                feature to Geo.distanceMeters(
                    place.latitude,
                    place.longitude,
                    point.first,
                    point.second,
                )
            }
        }
        .minByOrNull { pair -> pair.second }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(place.name, fontWeight = FontWeight.Bold)
            Text(
                "${statusLabel(place.status)} • sektor ${place.sectorRangeMeters} m, " +
                    "szerokość ${place.sectorWidthDegrees}°, kierunek " +
                    "${place.directionDegrees}° (${Geo.directionLabel(place.directionDegrees)})",
                style = MaterialTheme.typography.bodySmall,
            )
            if (nearestRisk != null) {
                Text(
                    "Najbliższy pobrany obiekt ryzyka: ${nearestRisk.first.label}, " +
                        "ok. ${nearestRisk.second.toInt()} m.",
                    style = MaterialTheme.typography.bodySmall,
                )
            } else {
                Text(
                    "Pobierz strefy ryzyka, żeby zobaczyć najbliższy obiekt z OpenStreetMap.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onEdit) { Text("Edytuj") }
                OutlinedButton(onClick = onDelete) { Text("Usuń") }
            }
        }
    }
}

@Composable
private fun PlaceDialog(
    initial: ShootingPlace,
    title: String,
    onDismiss: () -> Unit,
    onSave: (ShootingPlace) -> Unit,
) {
    var name by remember(initial.id) { mutableStateOf(initial.name) }
    var notes by remember(initial.id) { mutableStateOf(initial.notes) }
    var status by remember(initial.id) { mutableStateOf(initial.status) }
    var distance by remember(initial.id) { mutableStateOf(initial.distanceMeters.toFloat()) }
    var direction by remember(initial.id) { mutableStateOf(initial.directionDegrees.toFloat()) }
    var range by remember(initial.id) { mutableStateOf(initial.sectorRangeMeters.toFloat()) }
    var width by remember(initial.id) { mutableStateOf(initial.sectorWidthDegrees.toFloat()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { value -> name = value },
                    label = { Text("Nazwa miejsca") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PlaceStatus.entries.forEach { option ->
                        FilterChip(
                            selected = status == option,
                            onClick = { status = option },
                            label = { Text(statusLabel(option)) },
                        )
                    }
                }
                Text("Dystans do tarczy: ${distance.toInt()} m")
                Slider(
                    value = distance,
                    onValueChange = { value -> distance = value },
                    valueRange = 5f..100f,
                    steps = 94,
                )
                Text(
                    "Kierunek strzału: ${direction.toInt()}° " +
                        "(${Geo.directionLabel(direction.toInt())})",
                )
                Slider(
                    value = direction,
                    onValueChange = { value -> direction = value },
                    valueRange = 0f..359f,
                    steps = 358,
                )
                Text("Zasięg sektora: ${range.toInt()} m")
                Slider(
                    value = range,
                    onValueChange = { value -> range = value },
                    valueRange = 20f..300f,
                    steps = 55,
                )
                Text("Szerokość sektora: ${width.toInt()}°")
                Slider(
                    value = width,
                    onValueChange = { value -> width = value },
                    valueRange = 10f..90f,
                    steps = 15,
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { value -> notes = value },
                    label = { Text("Notatki: kulochwyt, tło, zgoda właściciela") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                )
                Text(
                    "Współrzędne: %.6f, %.6f".format(initial.latitude, initial.longitude),
                    style = MaterialTheme.typography.bodySmall,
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
                            notes = notes.trim(),
                            status = status,
                            distanceMeters = distance.toInt(),
                            directionDegrees = direction.toInt(),
                            sectorRangeMeters = range.toInt(),
                            sectorWidthDegrees = width.toInt(),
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

private fun redrawOverlays(
    mapView: MapView,
    data: AppData,
    selectedPlaceId: String?,
    riskFeatures: List<RiskFeature>,
    onPlaceClick: (String) -> Unit,
    onLongPress: (Double, Double) -> Unit,
) {
    mapView.overlays.clear()
    val receiver = object : MapEventsReceiver {
        override fun singleTapConfirmedHelper(point: GeoPoint): Boolean = false

        override fun longPressHelper(point: GeoPoint): Boolean {
            onLongPress(point.latitude, point.longitude)
            return true
        }
    }
    mapView.overlays.add(MapEventsOverlay(receiver))
    for (feature in riskFeatures) {
        val geoPoints = feature.points.map { point -> GeoPoint(point.first, point.second) }
        val color = riskColor(feature.level)
        if (feature.closed && geoPoints.size > 2) {
            val polygon = Polygon(mapView)
            polygon.points = geoPoints
            polygon.fillPaint.color = AndroidColor.argb(
                70,
                AndroidColor.red(color),
                AndroidColor.green(color),
                AndroidColor.blue(color),
            )
            polygon.outlinePaint.color = color
            polygon.outlinePaint.strokeWidth = 3f
            polygon.title = feature.label
            mapView.overlays.add(polygon)
        } else if (geoPoints.size == 1) {
            val marker = Marker(mapView)
            marker.position = geoPoints.first()
            marker.title = feature.label
            marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            mapView.overlays.add(marker)
        } else {
            val line = Polyline(mapView)
            line.setPoints(geoPoints)
            line.outlinePaint.color = color
            line.outlinePaint.strokeWidth = if (feature.level == RiskLevel.ORANGE) 7f else 5f
            line.title = feature.label
            mapView.overlays.add(line)
        }
    }
    val selectedPlace = data.places.firstOrNull { place -> place.id == selectedPlaceId }
    if (selectedPlace != null) {
        val sector = Polygon(mapView)
        sector.points = Geo.sectorPoints(selectedPlace).map { point ->
            GeoPoint(point.first, point.second)
        }
        sector.fillPaint.color = AndroidColor.argb(55, 216, 67, 59)
        sector.outlinePaint.color = AndroidColor.rgb(216, 67, 59)
        sector.outlinePaint.strokeWidth = 4f
        sector.title = "Sektor strzału: ${selectedPlace.name}"
        mapView.overlays.add(sector)
    }
    for (place in data.places) {
        val marker = Marker(mapView)
        marker.position = GeoPoint(place.latitude, place.longitude)
        marker.title = place.name
        marker.snippet = "${statusLabel(place.status)} • ${place.distanceMeters} m • " +
            "${place.directionDegrees}°"
        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
        marker.setOnMarkerClickListener { clickedMarker, _ ->
            onPlaceClick(place.id)
            clickedMarker.showInfoWindow()
            true
        }
        mapView.overlays.add(marker)
    }
    mapView.invalidate()
}

private fun moveToCurrentLocation(context: Context, mapView: MapView) {
    try {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
        )
        val location = providers
            .mapNotNull { provider -> manager.getLastKnownLocation(provider) }
            .maxByOrNull { candidate -> candidate.time }
        if (location != null) {
            mapView.controller.animateTo(GeoPoint(location.latitude, location.longitude))
            mapView.controller.setZoom(15.0)
        }
    } catch (error: SecurityException) {
        Unit
    }
}

private fun statusLabel(status: PlaceStatus): String {
    return when (status) {
        PlaceStatus.VERIFIED -> "sprawdzone"
        PlaceStatus.UNCERTAIN -> "niepewne"
        PlaceStatus.DO_NOT_SHOOT -> "nie strzelać"
    }
}

private fun statusColor(status: PlaceStatus): Color {
    return when (status) {
        PlaceStatus.VERIFIED -> Color(0xFF2E9E5B)
        PlaceStatus.UNCERTAIN -> Color(0xFFE3C505)
        PlaceStatus.DO_NOT_SHOOT -> Color(0xFFD8433B)
    }
}

private fun riskColor(level: RiskLevel): Int {
    return when (level) {
        RiskLevel.RED -> AndroidColor.rgb(216, 67, 59)
        RiskLevel.ORANGE -> AndroidColor.rgb(240, 138, 36)
        RiskLevel.YELLOW -> AndroidColor.rgb(227, 197, 5)
    }
}
