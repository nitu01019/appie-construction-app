package com.relo.appie.presentation.ui.findwork

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.relo.appie.domain.model.*

/**
 * Filter chips row for quick filtering
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilterChipsRow(
    filters: JobFilters,
    onDistanceClick: () -> Unit,
    onJobTypeClick: () -> Unit,
    onPayClick: () -> Unit,
    onClearFilters: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 4.dp)
    ) {
        // Distance filter chip
        item {
            FilterChip(
                selected = filters.maxDistanceKm != null,
                onClick = onDistanceClick,
                label = {
                    Text(
                        if (filters.maxDistanceKm != null) 
                            "< ${filters.maxDistanceKm.toInt()} km"
                        else 
                            "Distance"
                    )
                },
                leadingIcon = {
                    Icon(
                        Icons.Default.LocationOn,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            )
        }
        
        // Job type filter chip
        item {
            FilterChip(
                selected = filters.skillCategories.isNotEmpty(),
                onClick = onJobTypeClick,
                label = {
                    Text(
                        if (filters.skillCategories.isNotEmpty())
                            "${filters.skillCategories.size} selected"
                        else
                            "Job Type"
                    )
                },
                leadingIcon = {
                    Icon(
                        Icons.Default.Work,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            )
        }
        
        // Pay range filter chip
        item {
            val payLabel = when {
                filters.minPay != null && filters.maxPay != null -> 
                    "₹${filters.minPay.toInt()}-${filters.maxPay.toInt()}"
                filters.minPay != null -> "₹${filters.minPay.toInt()}+"
                filters.maxPay != null -> "Up to ₹${filters.maxPay.toInt()}"
                else -> "Pay Range"
            }
            
            FilterChip(
                selected = filters.minPay != null || filters.maxPay != null,
                onClick = onPayClick,
                label = { Text(payLabel) },
                leadingIcon = {
                    Icon(
                        Icons.Default.CurrencyRupee,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            )
        }
        
        // Immediate only filter chip
        item {
            FilterChip(
                selected = filters.immediateOnly,
                onClick = { /* Toggle immediate */ },
                label = { Text("Immediate") },
                leadingIcon = {
                    Icon(
                        Icons.Default.FlashOn,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            )
        }
        
        // Clear all filters
        if (!filters.isDefault()) {
            item {
                AssistChip(
                    onClick = onClearFilters,
                    label = { Text("Clear All") },
                    leadingIcon = {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                )
            }
        }
    }
}

/**
 * Distance filter bottom sheet content
 */
@Composable
fun DistanceFilterSheet(
    currentDistance: Double?,
    onSelect: (Double?) -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        Text(
            "Distance",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold
        )
        
        Spacer(modifier = Modifier.height(16.dp))
        
        DistanceFilter.entries.forEach { filter ->
            val selected = when {
                filter == DistanceFilter.ANY && currentDistance == null -> true
                currentDistance == filter.km -> true
                else -> false
            }
            
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { 
                        onSelect(if (filter == DistanceFilter.ANY) null else filter.km)
                        onDismiss()
                    }
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(filter.displayName)
                if (selected) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            
            if (filter != DistanceFilter.ANY) {
                Divider()
            }
        }
    }
}

/**
 * Job type filter bottom sheet content
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JobTypeFilterSheet(
    selectedTypes: List<SkillCategory>,
    onToggle: (SkillCategory) -> Unit,
    onApply: () -> Unit,
    onClear: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Job Type",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            
            if (selectedTypes.isNotEmpty()) {
                TextButton(onClick = onClear) {
                    Text("Clear")
                }
            }
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        // Grid of job types
        Column {
            SkillCategory.entries.chunked(2).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    row.forEach { skill ->
                        FilterChip(
                            selected = skill in selectedTypes,
                            onClick = { onToggle(skill) },
                            label = { Text(skill.displayName()) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    // Fill empty space if odd number
                    if (row.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        Button(
            onClick = onApply,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text("Apply Filter")
        }
    }
}

/**
 * Pay range filter bottom sheet content
 */
@Composable
fun PayFilterSheet(
    currentMin: Double?,
    currentMax: Double?,
    onSelect: (min: Double?, max: Double?) -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        Text(
            "Pay Range",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold
        )
        
        Spacer(modifier = Modifier.height(16.dp))
        
        PayFilter.entries.forEach { filter ->
            val selected = currentMin == filter.minAmount && currentMax == filter.maxAmount
            
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onSelect(filter.minAmount, filter.maxAmount)
                        onDismiss()
                    }
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(filter.displayName)
                if (selected) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            
            if (filter != PayFilter.HIGH) {
                Divider()
            }
        }
    }
}

/**
 * Active filter count badge
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilterBadge(count: Int) {
    if (count > 0) {
        Badge(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ) {
            Text(count.toString())
        }
    }
}
