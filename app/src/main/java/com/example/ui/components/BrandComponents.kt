package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.PakistanCities
import com.example.model.RideStatus
import com.example.model.VehicleType
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.BrandBlack
import com.example.ui.theme.BrandCharcoal
import com.example.ui.theme.BrandDarkGreen
import com.example.ui.theme.BrandDeepGreen
import com.example.ui.theme.BrandEmerald
import com.example.ui.theme.BrandGold
import com.example.ui.theme.BrandGoldContainer
import com.example.ui.theme.BrandMintContainer
import com.example.ui.theme.BrandMintWash
import com.example.ui.theme.BrandWhite
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun ApniSawariLogo(
    modifier: Modifier = Modifier,
    emblemSize: Dp = 44.dp,
    onDarkSurface: Boolean = false,
    showSubtitle: Boolean = true
) {
    val strings = LocalAppStrings.current
    val primaryText = if (onDarkSurface) BrandWhite else BrandBlack
    val accentColor = if (onDarkSurface) BrandMintContainer else BrandDarkGreen

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ApniSawariEmblem(size = emblemSize, inverted = onDarkSurface)
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = if (strings.isUrdu) "اپنی سواری" else "Apni Sawari",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = primaryText
                )
                if (!strings.isUrdu) {
                    Text(
                        text = "اپنی سواری",
                        style = MaterialTheme.typography.titleSmall,
                        color = accentColor,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            if (showSubtitle) {
                Text(
                    text = if (strings.isUrdu) "Apni Sawari • پاکستان" else "Pakistan's Ride Network",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (onDarkSurface) BrandWhite.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun ApniSawariEmblem(
    size: Dp = 56.dp,
    inverted: Boolean = false
) {
    val bgTop = if (inverted) BrandWhite else BrandDarkGreen
    val bgBottom = if (inverted) BrandMintWash else BrandDeepGreen
    val markColor = if (inverted) BrandDarkGreen else BrandWhite
    val accentDot = BrandGold

    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.28f))
            .background(Brush.linearGradient(listOf(bgTop, bgBottom)))
            .border(1.5.dp, if (inverted) BrandMintContainer else BrandEmerald, RoundedCornerShape(size * 0.28f)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.68f)) {
            val w = this.size.width
            val h = this.size.height

            // Outer road-pin arch
            val pinPath = Path().apply {
                moveTo(w * 0.5f, h * 0.94f)
                cubicTo(w * 0.14f, h * 0.64f, w * 0.12f, h * 0.34f, w * 0.26f, h * 0.18f)
                cubicTo(w * 0.38f, h * 0.05f, w * 0.62f, h * 0.05f, w * 0.74f, h * 0.18f)
                cubicTo(w * 0.88f, h * 0.34f, w * 0.86f, h * 0.64f, w * 0.5f, h * 0.94f)
                close()
            }
            drawPath(
                path = pinPath,
                color = markColor,
                style = Stroke(width = w * 0.11f, cap = StrokeCap.Round)
            )

            // Inner road curve / crescent wheel
            drawArc(
                color = markColor,
                startAngle = 150f,
                sweepAngle = 240f,
                useCenter = false,
                topLeft = Offset(w * 0.31f, h * 0.23f),
                size = androidx.compose.ui.geometry.Size(w * 0.38f, h * 0.38f),
                style = Stroke(width = w * 0.09f, cap = StrokeCap.Round)
            )

            // Bright gold destination beacon inside pin
            drawCircle(
                color = accentDot,
                radius = w * 0.09f,
                center = Offset(w * 0.50f, h * 0.42f)
            )
        }
    }
}

@Composable
fun ModeBadgePill(
    label: String,
    modifier: Modifier = Modifier,
    containerColor: Color = BrandGoldContainer,
    borderColor: Color = BrandGold,
    contentColor: Color = BrandBlack
) {
    Surface(
        modifier = modifier,
        color = containerColor,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(contentColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun DemoModePill(modifier: Modifier = Modifier) {
    val strings = LocalAppStrings.current
    ModeBadgePill(
        label = strings.testModeBadge,
        modifier = modifier.testTag("demo_mode_pill")
    )
}

@Composable
fun DemoModeBanner(
    text: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = BrandGoldContainer,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, BrandGold.copy(alpha = 0.65f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Info,
                contentDescription = null,
                tint = BrandBlack,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = BrandBlack,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
fun VehiclePhotoCard(
    vehicleType: VehicleType,
    farePkr: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val borderColor = if (selected) BrandDarkGreen else MaterialTheme.colorScheme.outline
    val containerColor = if (selected) BrandMintWash else MaterialTheme.colorScheme.surface

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("vehicle_card_${vehicleType.id}")
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(if (selected) 2.5.dp else 1.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = if (selected) 4.dp else 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(width = 104.dp, height = 78.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(BrandBlack)
            ) {
                Image(
                    painter = painterResource(id = vehicleType.photoRes),
                    contentDescription = strings.vehicleTitle(vehicleType),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                if (selected) {
                    Surface(
                        color = BrandDarkGreen,
                        shape = CircleShape,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Verified,
                            contentDescription = null,
                            tint = BrandWhite,
                            modifier = Modifier
                                .padding(3.dp)
                                .size(14.dp)
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = strings.vehicleTitle(vehicleType),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = BrandBlack,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = strings.vehicleDesc(vehicleType),
                    style = MaterialTheme.typography.bodySmall,
                    color = BrandBlack.copy(alpha = 0.72f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Person,
                            contentDescription = null,
                            tint = BrandDarkGreen,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = "${vehicleType.seats} ${strings.seatUnit}",
                            style = MaterialTheme.typography.labelSmall,
                            color = BrandBlack
                        )
                    }
                    Text(
                        text = "• ${vehicleType.etaMinutes} ${strings.minAway}",
                        style = MaterialTheme.typography.labelSmall,
                        color = BrandDarkGreen,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${strings.pkrPrefix} $farePkr",
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) BrandDarkGreen else BrandBlack
                )
            }
        }
    }
}

@Composable
fun SimulatedRouteMap(
    cityId: String,
    pickup: String,
    dropoff: String,
    distanceKm: Double,
    activeStatus: RideStatus? = null,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val city = PakistanCities.findById(cityId)
    val pLandmark = city.landmarks.firstOrNull {
        it.nameEn.equals(pickup.trim(), true) || it.nameUr == pickup.trim()
    }
    val dLandmark = city.landmarks.firstOrNull {
        it.nameEn.equals(dropoff.trim(), true) || it.nameUr == dropoff.trim()
    }

    val startX = pLandmark?.mapX ?: 0.24f
    val startY = pLandmark?.mapY ?: 0.68f
    val endX = dLandmark?.mapX ?: 0.78f
    val endY = dLandmark?.mapY ?: 0.28f

    val infiniteTransition = rememberInfiniteTransition(label = "route_pulse")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_t"
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .height(176.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = BrandCharcoal),
        border = BorderStroke(1.dp, BrandDarkGreen)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height

                // Dark sleek Pakistani city grid background
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFF0E1B14), Color(0xFF13261C))
                    )
                )

                // Subtle road grid lines
                val gridColor = Color(0xFF1F3B2C)
                for (i in 1..6) {
                    val y = h * (i / 7f)
                    drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1.5f)
                }
                for (i in 1..8) {
                    val x = w * (i / 9f)
                    drawLine(gridColor, Offset(x, 0f), Offset(x, h), strokeWidth = 1.5f)
                }

                // Major diagonal boulevard
                drawLine(
                    color = Color(0xFF284D39),
                    start = Offset(0f, h * 0.85f),
                    end = Offset(w, h * 0.15f),
                    strokeWidth = 6f
                )

                // City landmark dots
                city.landmarks.forEach { lm ->
                    drawCircle(
                        color = BrandWhite.copy(alpha = 0.25f),
                        radius = 4f,
                        center = Offset(w * lm.mapX, h * lm.mapY)
                    )
                }

                val pOffset = Offset(w * startX, h * startY)
                val dOffset = Offset(w * endX, h * endY)
                val ctrlOffset = Offset(
                    (pOffset.x + dOffset.x) / 2f,
                    minOf(pOffset.y, dOffset.y) - h * 0.18f
                )

                val routePath = Path().apply {
                    moveTo(pOffset.x, pOffset.y)
                    quadraticTo(ctrlOffset.x, ctrlOffset.y, dOffset.x, dOffset.y)
                }

                // Route glow + dashed line
                drawPath(
                    path = routePath,
                    color = BrandEmerald.copy(alpha = 0.45f),
                    style = Stroke(width = 14f, cap = StrokeCap.Round)
                )
                drawPath(
                    path = routePath,
                    color = BrandMintContainer,
                    style = Stroke(
                        width = 5f,
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), -pulse * 24f)
                    )
                )

                // Moving driver marker along quadratic bezier
                val t = when (activeStatus) {
                    RideStatus.DRIVER_ASSIGNED -> 0.25f + 0.15f * pulse
                    RideStatus.DRIVER_ARRIVED -> 0.04f
                    RideStatus.IN_PROGRESS -> 0.25f + 0.65f * pulse
                    RideStatus.COMPLETED -> 1f
                    else -> pulse
                }
                val oneMinusT = 1f - t
                val markerX = oneMinusT * oneMinusT * pOffset.x + 2 * oneMinusT * t * ctrlOffset.x + t * t * dOffset.x
                val markerY = oneMinusT * oneMinusT * pOffset.y + 2 * oneMinusT * t * ctrlOffset.y + t * t * dOffset.y

                drawCircle(
                    color = BrandGold.copy(alpha = 0.35f),
                    radius = 16f,
                    center = Offset(markerX, markerY)
                )
                drawCircle(
                    color = BrandGold,
                    radius = 8f,
                    center = Offset(markerX, markerY)
                )

                // Pickup green beacon
                drawCircle(color = BrandMintWash, radius = 14f, center = pOffset)
                drawCircle(color = BrandEmerald, radius = 8f, center = pOffset)

                // Dropoff crisp white/black pin
                drawCircle(color = BrandWhite, radius = 14f, center = dOffset)
                drawCircle(color = BrandBlack, radius = 7f, center = dOffset)
            }

            // Top overlay chips: City + Distance
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = BrandBlack.copy(alpha = 0.82f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, BrandEmerald)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MyLocation,
                            contentDescription = null,
                            tint = BrandMintContainer,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (strings.isUrdu) city.nameUr else city.nameEn,
                            style = MaterialTheme.typography.labelMedium,
                            color = BrandWhite
                        )
                    }
                }

                Surface(
                    color = BrandDarkGreen.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(50)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DirectionsCar,
                            contentDescription = null,
                            tint = BrandWhite,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "$distanceKm ${strings.kmUnit}",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = BrandWhite
                        )
                    }
                }
            }

            // Bottom route label strip
            Surface(
                color = BrandBlack.copy(alpha = 0.78f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
            ) {
                Text(
                    text = "${pickup.ifBlank { "..." }}  →  ${dropoff.ifBlank { "..." }}",
                    style = MaterialTheme.typography.labelMedium,
                    color = BrandWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }
    }
}

@Composable
fun LargeActionButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = BrandDarkGreen,
    contentColor: Color = BrandWhite,
    testTag: String = ""
) {
    Button(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 3.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold
        )
    }
}
