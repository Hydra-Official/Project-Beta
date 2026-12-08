package com.pulse.music.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import com.pulse.music.ui.theme.PulseSurfaceElevated
import com.pulse.music.ui.theme.PulseSurfaceHigh
import com.pulse.music.ui.theme.PulseTextMuted

@Composable
fun ArtworkImage(
    url: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(8.dp),
    fallbackIcon: ImageVector = Icons.Rounded.MusicNote,
    iconSize: Dp = 28.dp,
    fallbackUrl: String? = null,
) {
    val primaryUrl = url?.takeIf { it.isNotBlank() } ?: fallbackUrl?.takeIf { it.isNotBlank() }
    val secondaryUrl = if (!url.isNullOrBlank() && !fallbackUrl.isNullOrBlank() && fallbackUrl != url) {
        fallbackUrl
    } else {
        null
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(PulseSurfaceHigh, PulseSurfaceElevated),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (primaryUrl == null) {
            Icon(
                imageVector = fallbackIcon,
                contentDescription = contentDescription,
                tint = PulseTextMuted,
                modifier = Modifier.size(iconSize),
            )
        } else {
            SubcomposeAsyncImage(
                model = primaryUrl,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = fallbackIcon,
                            contentDescription = null,
                            tint = PulseTextMuted.copy(alpha = 0.5f),
                            modifier = Modifier.size(iconSize),
                        )
                    }
                },
                error = {
                    if (secondaryUrl != null) {
                        SubcomposeAsyncImage(
                            model = secondaryUrl,
                            contentDescription = contentDescription,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                            error = {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = fallbackIcon,
                                        contentDescription = contentDescription,
                                        tint = PulseTextMuted,
                                        modifier = Modifier.size(iconSize),
                                    )
                                }
                            },
                        )
                    } else {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = fallbackIcon,
                                contentDescription = contentDescription,
                                tint = PulseTextMuted,
                                modifier = Modifier.size(iconSize),
                            )
                        }
                    }
                },
            )
        }
    }
}

@Composable
fun PlaylistMosaicArtwork(
    urls: List<String>,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(8.dp),
) {
    when {
        urls.isEmpty() -> ArtworkImage(
            url = null,
            contentDescription = contentDescription,
            modifier = modifier,
            shape = shape,
        )

        urls.size < 4 -> ArtworkImage(
            url = urls.first(),
            contentDescription = contentDescription,
            modifier = modifier,
            shape = shape,
        )

        else -> Column(
            modifier = modifier
                .clip(shape)
                .background(PulseSurfaceElevated),
        ) {
            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                ArtworkImage(
                    url = urls[0],
                    contentDescription = null,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    shape = RoundedCornerShape(0.dp),
                    iconSize = 16.dp,
                )
                ArtworkImage(
                    url = urls[1],
                    contentDescription = null,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    shape = RoundedCornerShape(0.dp),
                    iconSize = 16.dp,
                )
            }
            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                ArtworkImage(
                    url = urls[2],
                    contentDescription = null,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    shape = RoundedCornerShape(0.dp),
                    iconSize = 16.dp,
                )
                ArtworkImage(
                    url = urls[3],
                    contentDescription = null,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    shape = RoundedCornerShape(0.dp),
                    iconSize = 16.dp,
                )
            }
        }
    }
}

@Composable
fun GradientIconTile(
    icon: ImageVector,
    startColor: Color,
    endColor: Color,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(8.dp),
    iconSize: Dp = 28.dp,
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(Brush.linearGradient(colors = listOf(startColor, endColor))),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(iconSize),
        )
    }
}
