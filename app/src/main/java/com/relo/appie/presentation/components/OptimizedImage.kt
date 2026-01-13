package com.relo.appie.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImagePainter
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import coil.request.ImageRequest

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * OPTIMIZED IMAGE COMPONENTS - Lightning Fast Image Loading
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * FEATURES:
 * 1. Automatic disk + memory caching via Coil
 * 2. Smooth fade-in animation on load
 * 3. Placeholder and error states
 * 4. Crossfade between placeholder and image
 * 5. Optimized for recomposition (uses remember)
 * 
 * USAGE:
 * - OptimizedProfileImage: For circular profile photos
 * - OptimizedAsyncImage: For general images with custom shape
 * - OptimizedThumbnail: For small thumbnails in lists
 * 
 * Backend devs: Just use these instead of raw AsyncImage for better performance
 * ═══════════════════════════════════════════════════════════════════════════════
 */

/**
 * Optimized profile image with circular shape and placeholder
 * 
 * @param imageUrl URL of the profile image (nullable)
 * @param size Size of the circular image
 * @param placeholderIcon Icon to show while loading or if no image
 * @param contentDescription Accessibility description
 */
@Composable
fun OptimizedProfileImage(
    imageUrl: String?,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    placeholderIcon: ImageVector = Icons.Default.Person,
    contentDescription: String? = "Profile photo",
    backgroundColor: Color = MaterialTheme.colorScheme.surfaceVariant
) {
    val context = LocalContext.current
    
    // Remember the image request to avoid recomposition
    val imageRequest = remember(imageUrl) {
        ImageRequest.Builder(context)
            .data(imageUrl)
            .crossfade(300)
            .memoryCacheKey(imageUrl)
            .diskCacheKey(imageUrl)
            .build()
    }
    
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(backgroundColor),
        contentAlignment = Alignment.Center
    ) {
        if (imageUrl.isNullOrBlank()) {
            // No image - show placeholder
            Icon(
                imageVector = placeholderIcon,
                contentDescription = contentDescription,
                modifier = Modifier.size(size * 0.6f),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            SubcomposeAsyncImage(
                model = imageRequest,
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            ) {
                val state = painter.state
                
                when (state) {
                    is AsyncImagePainter.State.Loading -> {
                        // Shimmer placeholder while loading
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(backgroundColor),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(size * 0.4f),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                            )
                        }
                    }
                    is AsyncImagePainter.State.Error -> {
                        // Error - show fallback icon
                        Icon(
                            imageVector = placeholderIcon,
                            contentDescription = contentDescription,
                            modifier = Modifier.size(size * 0.6f),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    else -> {
                        // Success - show image with fade-in
                        SubcomposeAsyncImageContent(
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }
}

/**
 * Optimized async image with custom shape and smooth loading
 * 
 * @param imageUrl URL of the image
 * @param shape Shape to clip the image (default rounded corners)
 * @param contentScale How to scale the image
 */
@Composable
fun OptimizedAsyncImage(
    imageUrl: String?,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(8.dp),
    contentScale: ContentScale = ContentScale.Crop,
    contentDescription: String? = null,
    placeholderColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    errorIcon: ImageVector = Icons.Default.BrokenImage
) {
    val context = LocalContext.current
    
    // Stable image request
    val imageRequest = remember(imageUrl) {
        ImageRequest.Builder(context)
            .data(imageUrl)
            .crossfade(300)
            .memoryCacheKey(imageUrl)
            .diskCacheKey(imageUrl)
            .build()
    }
    
    // Animation state for fade-in
    var isLoaded by remember { mutableStateOf(false) }
    val alpha by animateFloatAsState(
        targetValue = if (isLoaded) 1f else 0f,
        animationSpec = tween(300),
        label = "imageAlpha"
    )
    
    Box(
        modifier = modifier.clip(shape),
        contentAlignment = Alignment.Center
    ) {
        // Placeholder background
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(placeholderColor)
        )
        
        if (!imageUrl.isNullOrBlank()) {
            SubcomposeAsyncImage(
                model = imageRequest,
                contentDescription = contentDescription,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(alpha),
                contentScale = contentScale
            ) {
                when (painter.state) {
                    is AsyncImagePainter.State.Success -> {
                        LaunchedEffect(Unit) { isLoaded = true }
                        SubcomposeAsyncImageContent()
                    }
                    is AsyncImagePainter.State.Error -> {
                        Icon(
                            imageVector = errorIcon,
                            contentDescription = "Failed to load image",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        )
                    }
                    else -> {
                        // Loading - placeholder already visible
                    }
                }
            }
        }
    }
}

/**
 * Small optimized thumbnail for lists (minimal overhead)
 * 
 * @param imageUrl URL of the thumbnail
 * @param size Size of the thumbnail
 */
@Composable
fun OptimizedThumbnail(
    imageUrl: String?,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    shape: Shape = RoundedCornerShape(4.dp)
) {
    val context = LocalContext.current
    
    // Thumbnail-specific request with smaller size
    val imageRequest = remember(imageUrl) {
        ImageRequest.Builder(context)
            .data(imageUrl)
            .crossfade(200)
            .size(size.value.toInt() * 2) // 2x for retina
            .memoryCacheKey("thumb_$imageUrl")
            .diskCacheKey("thumb_$imageUrl")
            .build()
    }
    
    SubcomposeAsyncImage(
        model = imageRequest,
        contentDescription = null,
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentScale = ContentScale.Crop
    ) {
        when (painter.state) {
            is AsyncImagePainter.State.Success -> SubcomposeAsyncImageContent()
            else -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                )
            }
        }
    }
}

/**
 * Preload images for a list (call before displaying)
 * Helps reduce perceived load time
 */
@Composable
fun PreloadImages(imageUrls: List<String?>) {
    val context = LocalContext.current
    
    LaunchedEffect(imageUrls) {
        imageUrls.filterNotNull().take(10).forEach { url ->
            // Trigger Coil to preload
            coil.ImageLoader(context).enqueue(
                ImageRequest.Builder(context)
                    .data(url)
                    .memoryCacheKey(url)
                    .diskCacheKey(url)
                    .build()
            )
        }
    }
}
