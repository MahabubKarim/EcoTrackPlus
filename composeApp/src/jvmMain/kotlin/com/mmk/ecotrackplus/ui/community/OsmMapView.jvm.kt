package com.mmk.ecotrackplus.ui.community

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.mmk.ecotrackplus.domain.model.EcoLocation

@Composable
actual fun OsmMapView(
    modifier: Modifier,
    locations: List<EcoLocation>,
    centerLat: Double,
    centerLng: Double,
    onLocationClick: (EcoLocation) -> Unit
) {
    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
        Text("OSM Map (Desktop) - Implementation Pending")
    }
}
