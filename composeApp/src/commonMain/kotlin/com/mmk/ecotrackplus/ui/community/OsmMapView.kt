package com.mmk.ecotrackplus.ui.community

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.mmk.ecotrackplus.domain.model.EcoLocation

@Composable
expect fun OsmMapView(
    modifier: Modifier,
    locations: List<EcoLocation>,
    centerLat: Double,
    centerLng: Double,
    onLocationClick: (EcoLocation) -> Unit
)
