@file:Suppress("UNUSED_PARAMETER")
package com.relo.appie.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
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

// ═══════════════════════════════════════════════════════════════════════════════
// ENHANCED IMAGE COMPONENTS WITH SHIMMER PLACEHOLDERS
// ═══════════════════════════════════════════════════════════════════════════════

/**
 * Creates shimmer effect brush for image loading placeholders
 */
@Composable
private fun imageShimmerBrush(
    baseColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    highlightColor: Color = MaterialTheme.colorScheme.surface
): Brush {
    val shimmerColors = listOf(
        baseColor,
        highlightColor,
        baseColor
    )
    
    val transition = rememberInfiniteTransition(label = "imageShimmer")
    val translateAnimation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = 1200,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "imageShimmerTranslate"
    )
    
    return Brush.linearGradient(
        colors = shimmerColors,
        start = Offset(translateAnimation - 500f, 0f),
        end = Offset(translateAnimation, 0f)
    )
}

/**
 * Profile image with shimmer placeholder instead of spinner
 * Provides better perceived performance with smooth loading
 * 
 * @param imageUrl URL of the profile image (nullable)
 * @param size Size of the circular image
 * @param placeholderIcon Icon to show if no image
 * @param crossfadeDuration Duration of crossfade animation in ms
 * @param contentDescription Accessibility description
 */
@Composable
fun OptimizedProfileImageWithShimmer(
    imageUrl: String?,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    placeholderIcon: ImageVector = Icons.Default.Person,
    crossfadeDuration: Int = 400,
    contentDescription: String? = "Profile photo",
    backgroundColor: Color = MaterialTheme.colorScheme.surfaceVariant
) {
    val context = LocalContext.current
    
    // Remember the image request to avoid recomposition
    val imageRequest = remember(imageUrl) {
        ImageRequest.Builder(context)
            .data(imageUrl)
            .crossfade(crossfadeDuration)
            .memoryCacheKey(imageUrl)
            .diskCacheKey(imageUrl)
            .build()
    }
    
    // Animation state for smooth fade-in
    var isLoaded by remember { mutableStateOf(false) }
    val alpha by animateFloatAsState(
        targetValue = if (isLoaded) 1f else 0f,
        animationSpec = tween(crossfadeDuration),
        label = "profileImageAlpha"
    )
    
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
            // Shimmer placeholder (always visible until loaded)
            if (!isLoaded) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(imageShimmerBrush())
                )
            }
            
            SubcomposeAsyncImage(
                model = imageRequest,
                contentDescription = contentDescription,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(alpha),
                contentScale = ContentScale.Crop
            ) {
                when (painter.state) {
                    is AsyncImagePainter.State.Loading -> {
                        // Keep shimmer showing
                    }
                    is AsyncImagePainter.State.Success -> {
                        LaunchedEffect(Unit) { isLoaded = true }
                        SubcomposeAsyncImageContent()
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
                    else -> {}
                }
            }
        }
    }
}

/**
 * General async image with shimmer placeholder and enhanced crossfade
 * 
 * @param imageUrl URL of the image
 * @param shape Shape to clip the image (default rounded corners)
 * @param crossfadeDuration Duration of crossfade animation in ms
 * @param contentScale How to scale the image
 * @param showBlurPlaceholder Show blurred version during load (premium feel)
 */
@Composable
fun OptimizedImageWithShimmer(
    imageUrl: String?,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(8.dp),
    crossfadeDuration: Int = 400,
    contentScale: ContentScale = ContentScale.Crop,
    contentDescription: String? = null,
    placeholderColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    errorIcon: ImageVector = Icons.Default.BrokenImage,
    showBlurPlaceholder: Boolean = false
) {
    val context = LocalContext.current
    
    // Stable image request
    val imageRequest = remember(imageUrl) {
        ImageRequest.Builder(context)
            .data(imageUrl)
            .crossfade(crossfadeDuration)
            .memoryCacheKey(imageUrl)
            .diskCacheKey(imageUrl)
            .build()
    }
    
    // Animation state for fade-in
    var isLoaded by remember { mutableStateOf(false) }
    val alpha by animateFloatAsState(
        targetValue = if (isLoaded) 1f else 0f,
        animationSpec = tween(crossfadeDuration),
        label = "imageAlpha"
    )
    
    Box(
        modifier = modifier.clip(shape),
        contentAlignment = Alignment.Center
    ) {
        // Shimmer placeholder background (shows during loading)
        if (!isLoaded) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(imageShimmerBrush())
            )
        }
        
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
                    is AsyncImagePainter.State.Loading -> {
                        // Show blur placeholder if enabled
                        if (showBlurPlaceholder) {
                            SubcomposeAsyncImageContent(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .blur(20.dp)
                                    .alpha(0.5f)
                            )
                        }
                    }
                    is AsyncImagePainter.State.Success -> {
                        LaunchedEffect(Unit) { isLoaded = true }
                        SubcomposeAsyncImageContent()
                    }
                    is AsyncImagePainter.State.Error -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = errorIcon,
                                contentDescription = "Failed to load image",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                            )
                        }
                    }
                    else -> {}
                }
            }
        }
    }
}

/**
 * Thumbnail with shimmer placeholder - optimized for lists
 * Minimal overhead with fast loading
 * 
 * @param imageUrl URL of the thumbnail
 * @param size Size of the thumbnail
 * @param crossfadeDuration Duration of crossfade animation in ms
 */
@Composable
fun OptimizedThumbnailWithShimmer(
    imageUrl: String?,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    shape: Shape = RoundedCornerShape(4.dp),
    crossfadeDuration: Int = 300
) {
    val context = LocalContext.current
    
    // Thumbnail-specific request with smaller size
    val imageRequest = remember(imageUrl) {
        ImageRequest.Builder(context)
            .data(imageUrl)
            .crossfade(crossfadeDuration)
            .size(size.value.toInt() * 2) // 2x for retina
            .memoryCacheKey("thumb_$imageUrl")
            .diskCacheKey("thumb_$imageUrl")
            .build()
    }
    
    var isLoaded by remember { mutableStateOf(false) }
    val alpha by animateFloatAsState(
        targetValue = if (isLoaded) 1f else 0f,
        animationSpec = tween(crossfadeDuration),
        label = "thumbnailAlpha"
    )
    
    Box(
        modifier = modifier
            .size(size)
            .clip(shape),
        contentAlignment = Alignment.Center
    ) {
        // Shimmer background
        if (!isLoaded) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(imageShimmerBrush())
            )
        }
        
        if (!imageUrl.isNullOrBlank()) {
            SubcomposeAsyncImage(
                model = imageRequest,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(alpha),
                contentScale = ContentScale.Crop
            ) {
                when (painter.state) {
                    is AsyncImagePainter.State.Success -> {
                        LaunchedEffect(Unit) { isLoaded = true }
                        SubcomposeAsyncImageContent()
                    }
                    else -> {}
                }
            }
        }
    }
}
