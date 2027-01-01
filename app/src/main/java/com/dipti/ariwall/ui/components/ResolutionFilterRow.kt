package com.dipti.ariwall.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.dipti.ariwall.domain.model.ResolutionFilter
import com.dipti.ariwall.ui.glass.GlassChip

@Composable
fun ResolutionFilterRow(
    selectedFilter: ResolutionFilter,
    onFilterSelected: (ResolutionFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ResolutionFilter.entries.forEach { filter ->
            GlassChip(
                label = filter.label,
                selected = filter == selectedFilter,
                onClick = { onFilterSelected(filter) },
            )
        }
    }
}
