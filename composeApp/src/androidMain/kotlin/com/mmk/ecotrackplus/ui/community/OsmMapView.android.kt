package com.mmk.ecotrackplus.ui.community

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.mmk.ecotrackplus.domain.model.EcoLocation
import org.osmdroid.config.Configuration
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

@Composable
actual fun OsmMapView(
    modifier: Modifier,
    locations: List<EcoLocation>,
    centerLat: Double,
    centerLng: Double,
    onLocationClick: (EcoLocation) -> Unit
) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            // OSMDroid requires User-Agent configuration
            Configuration.getInstance().userAgentValue = "com.mmk.ecotrackplus"
            MapView(context).apply {
                setMultiTouchControls(true)
                controller.setZoom(13.0)
                controller.setCenter(GeoPoint(centerLat, centerLng))
            }
        },
        update = { mapView ->
            mapView.overlays.clear()
            locations.forEach { location ->
                val marker = Marker(mapView)
                marker.position = GeoPoint(location.position.latitude, location.position.longitude)
                marker.title = location.title
                marker.snippet = location.description
                marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                marker.setOnMarkerClickListener { m, _ ->
                    onLocationClick(location)
                    m.showInfoWindow()
                    true
                }
                mapView.overlays.add(marker)
            }
            mapView.invalidate()
        }
    )
}
