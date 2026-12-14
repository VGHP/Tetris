package com.example.tetris.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.tetris.R
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(onSplashFinished: () -> Unit) {
    var progress by remember { mutableFloatStateOf(0f) }
    val latestOnFinished by rememberUpdatedState(onSplashFinished)

    LaunchedEffect(Unit) {
        animate(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = tween(durationMillis = 2500, easing = FastOutSlowInEasing)
        ) { value, _ ->
            progress = value
        }
        delay(200)
        latestOnFinished()
    }

    val infiniteTransition = rememberInfiniteTransition(label = "splashPulsing")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlphaAnim"
    )

    Box(
        modifier = Modifier.fillMaxSize().background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.splash_bg),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 80.dp)
                .fillMaxWidth(0.65f)
                .height(18.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val blockGap = 6.dp.toPx()
                val blockSize = size.height * 0.7f
                if (blockSize <= 0f) return@Canvas

                val totalBlocks = (size.width / (blockSize + blockGap)).toInt().coerceAtLeast(1)
                val activeBlocks = (totalBlocks * progress).toInt()

                for (i in 0 until totalBlocks) {
                    val blockX = i * (blockSize + blockGap)
                    val blockY = (size.height - blockSize) / 2f

                    if (i < activeBlocks) {
                        val colorRatio = i.toFloat() / totalBlocks.toFloat()
                        val baseColor = Color(
                            red = 1f - colorRatio,
                            green = colorRatio,
                            blue = 1f
                        )

                        drawRoundRect(
                            color = baseColor.copy(alpha = 0.3f),
                            topLeft = Offset(blockX, blockY),
                            size = Size(blockSize, blockSize),
                            cornerRadius = CornerRadius(3f, 3f),
                            style = Stroke(width = 6f)
                        )
                        drawRoundRect(
                            color = baseColor,
                            topLeft = Offset(blockX, blockY),
                            size = Size(blockSize, blockSize),
                            cornerRadius = CornerRadius(3f, 3f)
                        )

                        if (i == activeBlocks - 1) {
                            val haloOffset = 2.dp.toPx()
                            drawRoundRect(
                                color = Color(0xFF00FFFF).copy(alpha = pulseAlpha * 0.5f),
                                topLeft = Offset(blockX - haloOffset, blockY - haloOffset),
                                size = Size(blockSize + haloOffset * 2f, blockSize + haloOffset * 2f),
                                cornerRadius = CornerRadius(5f, 5f),
                                style = Stroke(width = 10f)
                            )
                            drawRoundRect(
                                color = Color.White.copy(alpha = pulseAlpha * 0.8f),
                                topLeft = Offset(blockX + blockSize / 4f, blockY + blockSize / 4f),
                                size = Size(blockSize / 2f, blockSize / 2f),
                                cornerRadius = CornerRadius(2f, 2f)
                            )
                        }
                    } else {
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.15f),
                            topLeft = Offset(blockX, blockY),
                            size = Size(blockSize, blockSize),
                            cornerRadius = CornerRadius(3f, 3f),
                            style = Stroke(width = 2f)
                        )
                    }
                }
            }
        }
    }
}
