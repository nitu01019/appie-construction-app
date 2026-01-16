package com.relo.appie.presentation.ui.hirer

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.relo.appie.domain.model.RequirementPosting
import com.relo.appie.domain.model.UiState
import com.relo.appie.presentation.components.PostingsListSkeleton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyPostingsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToDetail: (String) -> Unit,
    viewModel: HirerViewModel = hiltViewModel()
) {
    // OPTIMIZATION: Lifecycle-aware state collection
    val postingsState by viewModel.myPostings.collectAsStateWithLifecycle()
    
    LaunchedEffect(Unit) {
        viewModel.fetchMyPostings()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("My Postings", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when (val state = postingsState) {
                is UiState.Success<List<RequirementPosting>> -> {
                    val postings = state.data
                    if (postings.isEmpty()) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Text("No job postings found.")
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            // OPTIMIZATION: Use key for efficient recomposition
                            items(
                                items = postings,
                                key = { posting -> posting.requirementId }
                            ) { posting ->
                                DashboardPostingItem(
                                    posting = posting,
                                    onClick = { onNavigateToDetail(posting.requirementId) }
                                )
                            }
                        }
                    }
                }
                is UiState.Loading -> {
                    // Show skeleton loading instead of spinner
                    PostingsListSkeleton(itemCount = 4)
                }
                is UiState.Error -> {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Text("Failed to load postings", color = MaterialTheme.colorScheme.error)
                    }
                }
                else -> {}
            }
        }
    }
}
