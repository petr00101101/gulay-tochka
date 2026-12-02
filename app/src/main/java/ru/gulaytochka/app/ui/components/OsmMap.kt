package ru.gulaytochka.app.ui.components

import android.graphics.Color
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker

@Composable
fun OsmMap(
    modifier: Modifier = Modifier,
    centerLat: Double,
    centerLng: Double,
    pinLat: Double?,
    pinLng: Double?,
    onMapClick: (Double, Double) -> Unit,
) {
    val context = LocalContext.current
    val mapView = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            // SOFTWARE layer is much more stable on API 35+ emulators than OpenGL
            setLayerType(View.LAYER_TYPE_SOFTWARE, null)
            setBackgroundColor(Color.rgb(231, 237, 242))
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            controller.setZoom(12.0)
            isTilesScaledToDpi = true
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
        }
    }

    DisposableEffect(Unit) {
        mapView.onResume()
        onDispose {
            try {
                mapView.onPause()
            } catch (_: Exception) {
            }
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { mapView },
        update = { map ->
            try {
                map.overlays.removeAll { it is MapEventsOverlay || it is Marker }
                val receiver = object : MapEventsReceiver {
                    override fun singleTapConfirmedHelper(p: GeoPoint): Boolean {
                        onMapClick(p.latitude, p.longitude)
                        return true
                    }

                    override fun longPressHelper(p: GeoPoint): Boolean {
                        onMapClick(p.latitude, p.longitude)
                        return true
                    }
                }
                map.overlays.add(0, MapEventsOverlay(receiver))
                val showLat = pinLat ?: centerLat
                val showLng = pinLng ?: centerLng
                map.controller.setCenter(GeoPoint(showLat, showLng))
                if (pinLat != null && pinLng != null) {
                    val marker = Marker(map).apply {
                        position = GeoPoint(pinLat, pinLng)
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                        title = "Точка"
                    }
                    map.overlays.add(marker)
                }
                map.invalidate()
            } catch (_: Exception) {
                // Swallow map update glitches on broken emulator GPU
            }
        },
    )
}
