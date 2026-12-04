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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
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
    zoom: Double = 12.0,
    onMapClick: (Double, Double) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val clickHandler = remember { ClickHolder(onMapClick) }
    clickHandler.onClick = onMapClick
    val lastPin = remember { DoubleArray(2) { Double.NaN } }
    val lastCenter = remember { DoubleArray(2) { Double.NaN } }

    val mapView = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            setLayerType(View.LAYER_TYPE_SOFTWARE, null)
            setBackgroundColor(Color.rgb(231, 237, 242))
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            controller.setZoom(zoom)
            isTilesScaledToDpi = true
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            val receiver = object : MapEventsReceiver {
                override fun singleTapConfirmedHelper(p: GeoPoint): Boolean {
                    clickHandler.onClick(p.latitude, p.longitude)
                    return true
                }

                override fun longPressHelper(p: GeoPoint): Boolean {
                    clickHandler.onClick(p.latitude, p.longitude)
                    return true
                }
            }
            overlays.add(0, MapEventsOverlay(receiver))
            controller.setCenter(GeoPoint(centerLat, centerLng))
            setOnTouchListener { v, _ ->
                v.parent?.requestDisallowInterceptTouchEvent(true)
                false
            }
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            try {
                when (event) {
                    Lifecycle.Event.ON_RESUME -> mapView.onResume()
                    Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                    else -> Unit
                }
            } catch (_: Exception) {
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            try {
                mapView.onResume()
            } catch (_: Exception) {
            }
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            try {
                mapView.onPause()
            } catch (_: Exception) {
            }
            try {
                mapView.onDetach()
            } catch (_: Exception) {
            }
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { mapView },
        update = { map ->
            try {
                map.overlays.removeAll { it is Marker }
                if (pinLat != null && pinLng != null) {
                    val marker = Marker(map).apply {
                        position = GeoPoint(pinLat, pinLng)
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                        title = "Точка"
                    }
                    map.overlays.add(marker)
                    val pinMoved = lastPin[0] != pinLat || lastPin[1] != pinLng
                    if (pinMoved) {
                        map.controller.animateTo(GeoPoint(pinLat, pinLng))
                        lastPin[0] = pinLat
                        lastPin[1] = pinLng
                        lastCenter[0] = centerLat
                        lastCenter[1] = centerLng
                    } else {
                        // Center request changed while pin stays - recenter viewport
                        val centerMoved =
                            lastCenter[0] != centerLat || lastCenter[1] != centerLng
                        if (centerMoved) {
                            map.controller.setCenter(GeoPoint(centerLat, centerLng))
                            lastCenter[0] = centerLat
                            lastCenter[1] = centerLng
                        }
                    }
                } else {
                    lastPin[0] = Double.NaN
                    lastPin[1] = Double.NaN
                    map.controller.setCenter(GeoPoint(centerLat, centerLng))
                    lastCenter[0] = centerLat
                    lastCenter[1] = centerLng
                }
                map.invalidate()
            } catch (_: Exception) {
            }
        },
    )
}

private class ClickHolder(var onClick: (Double, Double) -> Unit)
