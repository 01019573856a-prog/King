package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.network.PlatformKind
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.CyanSecondary
import com.example.ui.theme.EmeraldSuccess

@Composable
fun PlatformBrandIcon(
    kind: PlatformKind,
    size: Dp = 52.dp,
    modifier: Modifier = Modifier,
) {
    when (kind) {
        PlatformKind.YOUTUBE -> {
            Box(
                modifier = modifier
                    .size(size)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFFFF0033)),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.size(size * 0.48f)) {
                    val path = Path().apply {
                        moveTo(this@Canvas.size.width * 0.25f, this@Canvas.size.height * 0.15f)
                        lineTo(this@Canvas.size.width * 0.88f, this@Canvas.size.height * 0.50f)
                        lineTo(this@Canvas.size.width * 0.25f, this@Canvas.size.height * 0.85f)
                        close()
                    }
                    drawPath(path = path, color = Color.White)
                }
            }
        }

        PlatformKind.TIKTOK -> {
            Box(
                modifier = modifier
                    .size(size)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF11131A)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = Color(0xFF25F4EE),
                    modifier = Modifier
                        .size(size * 0.56f)
                        .padding(end = 2.dp, bottom = 2.dp),
                )
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = Color(0xFFFE2C55),
                    modifier = Modifier
                        .size(size * 0.56f)
                        .padding(start = 2.dp, top = 2.dp),
                )
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = "تيك توك",
                    tint = Color.White,
                    modifier = Modifier.size(size * 0.54f),
                )
            }
        }

        PlatformKind.INSTAGRAM -> {
            Box(
                modifier = modifier
                    .size(size)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                Color(0xFFF58529),
                                Color(0xFFDD2A7B),
                                Color(0xFF8134AF),
                                Color(0xFF515BD4),
                            ),
                        ),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.size(size * 0.56f)) {
                    val stroke = Stroke(width = this.size.minDimension * 0.11f)
                    drawRoundRect(
                        color = Color.White,
                        cornerRadius = CornerRadius(this.size.minDimension * 0.28f),
                        style = stroke,
                    )
                    drawCircle(
                        color = Color.White,
                        radius = this.size.minDimension * 0.23f,
                        style = stroke,
                    )
                    drawCircle(
                        color = Color.White,
                        radius = this.size.minDimension * 0.07f,
                        center = Offset(this.size.width * 0.76f, this.size.height * 0.24f),
                    )
                }
            }
        }

        PlatformKind.FACEBOOK -> {
            Box(
                modifier = modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(Color(0xFF1877F2)),
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.material3.Text(
                    text = "f",
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = (size.value * 0.56f).sp,
                )
            }
        }

        PlatformKind.TWITTER -> {
            Box(
                modifier = modifier
                    .size(size)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF0F1419)),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.size(size * 0.48f)) {
                    val stroke = this.size.minDimension * 0.15f
                    drawLine(
                        color = Color.White,
                        start = Offset(this.size.width * 0.15f, this.size.height * 0.15f),
                        end = Offset(this.size.width * 0.85f, this.size.height * 0.85f),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = Color.White,
                        start = Offset(this.size.width * 0.85f, this.size.height * 0.15f),
                        end = Offset(this.size.width * 0.15f, this.size.height * 0.85f),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round,
                    )
                }
            }
        }

        PlatformKind.TELEGRAM -> {
            Box(
                modifier = modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(Color(0xFF2AABEE)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "تليجرام",
                    tint = Color.White,
                    modifier = Modifier.size(size * 0.52f),
                )
            }
        }

        PlatformKind.WHATSAPP -> {
            Box(
                modifier = modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(EmeraldSuccess),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Chat,
                    contentDescription = "واتساب",
                    tint = Color.White,
                    modifier = Modifier.size(size * 0.52f),
                )
            }
        }

        PlatformKind.WEB -> {
            Box(
                modifier = modifier
                    .size(size)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.linearGradient(listOf(CoralPrimary, CyanSecondary)),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Language,
                    contentDescription = "المواقع",
                    tint = Color.White,
                    modifier = Modifier.size(size * 0.54f),
                )
            }
        }
    }
}
