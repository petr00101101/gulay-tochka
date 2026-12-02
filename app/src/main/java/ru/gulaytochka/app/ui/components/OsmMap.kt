package ru.gulaytochka.app.ui.components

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
            controller.setZoom(14.0)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
        }
    }

    DisposableEffect(Unit) {
        mapView.onResume()
        onDispose {
            mapView.onPause()
        }
    }

    AndroidView(
        modifier = modifier,
        factory = {
            mapView.overlays.removeIf { it is MapEventsOverlay || it is Marker }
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
            mapView.overlays.add(0, MapEventsOverlay(receiver))
            mapView
        },
        update = { map ->
            map.controller.setCenter(GeoPoint(centerLat, centerLng))
            map.overlays.removeAll { it is Marker }
            if (pinLat != null && pinLng != null) {
                val marker = Marker(map).apply {
                    position = GeoPoint(pinLat, pinLng)
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    title = "Точка"
                }
                map.overlays.add(marker)
                map.controller.setCenter(GeoPoint(pinLat, pinLng))
            }
            map.invalidate()
        },
    )
}
