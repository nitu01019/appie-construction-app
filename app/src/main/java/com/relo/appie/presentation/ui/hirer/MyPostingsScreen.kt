package com.relo.appie.presentation.ui.hirer

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.relo.appie.domain.model.UiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyPostingsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToDetail: (String) -> Unit,
    viewModel: HirerViewModel = hiltViewModel()
) {
    val postingsState by viewModel.myPostings.collectAsState()
    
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
            when (postingsState) {
                is UiState.Success -> {
                    val postings = (postingsState as UiState.Success).data
                    if (postings.isEmpty()) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Text("No job postings found.")
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            items(postings) { posting ->
                                DashboardPostingItem(
                                    posting = posting,
                                    onClick = { onNavigateToDetail(posting.requirementId) }
                                )
                            }
                        }
                    }
                }
                is UiState.Loading -> {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        CircularProgressIndicator()
                    }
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
