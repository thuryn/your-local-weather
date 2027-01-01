package org.thosp.yourlocalweather.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.thosp.yourlocalweather.R
import org.thosp.yourlocalweather.model.CurrentWeatherDbHelper
import org.thosp.yourlocalweather.ui.theme.WeatherTheme
import org.thosp.yourlocalweather.utils.SolarPhase
import org.thosp.yourlocalweather.utils.SolarTwilightUtil
import org.thosp.yourlocalweather.utils.Utils
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun WeatherCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    borderColor: Color = WeatherTheme.colors.border,
    containerColor: Color = WeatherTheme.colors.card,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    val cardColors = CardDefaults.cardColors(containerColor = containerColor)
    val border = BorderStroke(1.dp, borderColor)

    if (onClick != null) {
        Card(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            colors = cardColors,
            border = border
        ) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
    } else {
        Card(
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            colors = cardColors,
            border = border
        ) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconTint: Color = WeatherTheme.colors.accent,
    trailing: (@Composable () -> Unit)? = null
) {
    val colors = WeatherTheme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (trailing != null) {
                Spacer(modifier = Modifier.width(8.dp))
                trailing()
            }
        }
        if (!subtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textMuted
            )
        }
    }
}

@Composable
fun WeatherBadge(
    text: String,
    color: Color = WeatherTheme.colors.accent,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f))
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = color,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun AccentIconBox(
    icon: ImageVector,
    accent: Color,
    boxSize: Dp = 44.dp,
    iconSize: Dp = 22.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(boxSize)
            .clip(RoundedCornerShape(14.dp))
            .background(accent.copy(alpha = 0.14f))
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun WeatherConditionGraphic(
    weatherRecord: CurrentWeatherDbHelper.WeatherRecord?,
    fontBasedIconSet: Boolean,
    size: Dp,
    iconTint: Color = WeatherTheme.colors.textPrimary,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    if (fontBasedIconSet) {
        val iconChar = remember(weatherRecord?.weather?.weatherId, weatherRecord?.weather?.sunrise, weatherRecord?.weather?.sunset) {
            Utils.getStrIconFromWEatherRecord(context, weatherRecord)
        }
        val colorInt = iconTint.toArgb()
        val bitmap = remember(iconChar, colorInt) {
            Utils.createWeatherIconWithColor(context, iconChar, colorInt).asImageBitmap()
        }
        Image(
            bitmap = bitmap,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = modifier.size(size)
        )
    } else {
        val resId = remember(weatherRecord?.weather?.weatherId, weatherRecord?.weather?.temperature, weatherRecord?.weather?.windSpeed, weatherRecord?.lastUpdatedTime) {
            Utils.getWeatherResourceIcon(weatherRecord)
        }
        Image(
            painter = painterResource(id = resId),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = modifier.size(size)
        )
    }
}

@Composable
fun ForecastWeatherGraphic(
    weatherId: Int?,
    maxTemp: Double,
    maxWind: Double,
    fontBasedIconSet: Boolean,
    size: Dp,
    iconTint: Color = WeatherTheme.colors.textPrimary,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    if (fontBasedIconSet) {
        val iconChar = remember(weatherId) {
            org.thosp.shared_resources.Utils.getStrIcon(context, weatherId, 0, 0)
        }
        val colorInt = iconTint.toArgb()
        val bitmap = remember(iconChar, colorInt) {
            Utils.createWeatherIconWithColor(context, iconChar, colorInt).asImageBitmap()
        }
        Image(
            bitmap = bitmap,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = modifier.size(size)
        )
    } else {
        val resId = remember(weatherId, maxTemp, maxWind) {
            Utils.getWeatherResourceIcon(weatherId, maxTemp, maxWind)
        }
        Image(
            painter = painterResource(id = resId),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = modifier.size(size)
        )
    }
}

@Composable
fun MetricTileCard(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    progress: Float? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val colors = WeatherTheme.colors
    WeatherCard(
        modifier = modifier,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                AccentIconBox(
                    icon = icon,
                    accent = accent,
                    boxSize = 34.dp,
                    iconSize = 18.dp
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (trailing != null) {
                trailing()
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            color = colors.textPrimary,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (progress != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(colors.insetBg)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(accent.copy(alpha = 0.6f), accent)
                            )
                        )
                )
            }
        }
    }
}

@Composable
fun WindCompassMini(
    windDegrees: Float,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val borderColor = WeatherTheme.colors.border
    val bgColor = WeatherTheme.colors.insetBg
    Canvas(modifier = modifier.size(30.dp)) {
        val radius = size.minDimension / 2f
        drawCircle(color = bgColor, radius = radius)
        drawCircle(color = borderColor, radius = radius, style = Stroke(width = 1.2.dp.toPx()))
        rotate(degrees = windDegrees) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val tip = Offset(center.x, center.y - radius * 0.58f)
            val tail = Offset(center.x, center.y + radius * 0.45f)
            drawLine(
                color = accent,
                start = tail,
                end = tip,
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawCircle(color = accent, radius = 2.5.dp.toPx(), center = tip)
        }
    }
}

@Composable
fun DaylightArcCard(
    sunriseSec: Long,
    sunsetSec: Long,
    sunriseFormatted: String,
    sunsetFormatted: String,
    modifier: Modifier = Modifier,
    civilDawnSec: Long? = null,
    civilDuskSec: Long? = null,
    civilDawnFormatted: String = "—",
    civilDuskFormatted: String = "—",
    isContinuousTwilight: Boolean = false
) {
    val colors = WeatherTheme.colors
    val nowSec = System.currentTimeMillis() / 1000L
    val curveState = remember(sunriseSec, sunsetSec, civilDawnSec, civilDuskSec, nowSec) {
        SolarTwilightUtil.computeSolarCurveState(
            nowSec = nowSec,
            sunriseSec = sunriseSec,
            sunsetSec = sunsetSec,
            civilDawnSec = civilDawnSec,
            civilDuskSec = civilDuskSec
        )
    }

    WeatherCard(
        modifier = modifier,
        borderColor = colors.gold.copy(alpha = 0.35f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AccentIconBox(
                    icon = Icons.Rounded.WbTwilight,
                    accent = colors.gold,
                    boxSize = 34.dp,
                    iconSize = 18.dp
                )
                Text(
                    text = stringResource(R.string.label_daylight),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
            }
            if (sunriseSec > 0 && sunsetSec > sunriseSec) {
                val totalMinutes = ((sunsetSec - sunriseSec) / 60).toInt()
                val h = totalMinutes / 60
                val m = totalMinutes % 60
                WeatherBadge(text = "${h}h ${m}m", color = colors.gold)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (curveState.hasTwilightWings) 88.dp else 66.dp)
        ) {
            val padX = 18.dp.toPx()
            val curveWidth = size.width - padX * 2f
            val topY = 12.dp.toPx()
            val bottomY = size.height - 10.dp.toPx()
            val hasValidSun = sunriseSec > 0L && sunsetSec > sunriseSec

            if (curveState.hasTwilightWings) {
                val wingRad = SolarTwilightUtil.TWILIGHT_WING_RAD
                val wingDepthRatio = sin(wingRad).toFloat()
                val amplitude = (bottomY - topY) / (1f + wingDepthRatio)
                val horizonY = topY + amplitude
                val srFrac = curveState.sunriseFraction
                val ssFrac = curveState.sunsetFraction

                fun pointAt(u: Float): Offset {
                    val theta = -wingRad + u.toDouble() * (PI + 2.0 * wingRad)
                    val x = padX + curveWidth * u
                    val y = horizonY - amplitude * sin(theta).toFloat()
                    return Offset(x, y)
                }

                fun buildSegmentPath(uStart: Float, uEnd: Float, steps: Int = 40): Path {
                    val path = Path()
                    if (uEnd <= uStart) return path
                    val startPt = pointAt(uStart)
                    path.moveTo(startPt.x, startPt.y)
                    for (i in 1..steps) {
                        val u = uStart + (uEnd - uStart) * (i.toFloat() / steps)
                        val pt = pointAt(u)
                        path.lineTo(pt.x, pt.y)
                    }
                    return path
                }

                // Subtle civil twilight band below horizon
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            colors.indigo.copy(alpha = if (colors.isDark) 0.14f else 0.10f),
                            colors.indigo.copy(alpha = 0.02f)
                        ),
                        startY = horizonY,
                        endY = bottomY
                    ),
                    topLeft = Offset(padX - 6.dp.toPx(), horizonY),
                    size = Size(curveWidth + 12.dp.toPx(), bottomY - horizonY)
                )

                // Soft warm glow under daylight arch above horizon
                val daylightFill = buildSegmentPath(srFrac, ssFrac, steps = 48).apply {
                    val ssPt = pointAt(ssFrac)
                    val srPt = pointAt(srFrac)
                    lineTo(ssPt.x, horizonY)
                    lineTo(srPt.x, horizonY)
                    close()
                }
                drawPath(
                    path = daylightFill,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            colors.gold.copy(alpha = if (colors.isDark) 0.15f else 0.12f),
                            colors.gold.copy(alpha = 0.01f)
                        ),
                        startY = topY,
                        endY = horizonY
                    )
                )

                // Horizon line (0°)
                drawLine(
                    color = colors.border,
                    start = Offset(padX - 8.dp.toPx(), horizonY),
                    end = Offset(size.width - padX + 8.dp.toPx(), horizonY),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
                )

                // Civil twilight reference line (-6°)
                drawLine(
                    color = colors.indigo.copy(alpha = 0.30f),
                    start = Offset(padX - 4.dp.toPx(), bottomY),
                    end = Offset(size.width - padX + 4.dp.toPx(), bottomY),
                    strokeWidth = 0.8.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 6f))
                )

                val trackStroke = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                val litStroke = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)

                // Base tracks: twilight wings (indigo) + daylight arch (border)
                drawPath(
                    path = buildSegmentPath(0f, srFrac, steps = 16),
                    color = colors.indigo.copy(alpha = 0.38f),
                    style = trackStroke
                )
                drawPath(
                    path = buildSegmentPath(srFrac, ssFrac, steps = 48),
                    color = colors.border,
                    style = trackStroke
                )
                drawPath(
                    path = buildSegmentPath(ssFrac, 1f, steps = 16),
                    color = colors.indigo.copy(alpha = 0.38f),
                    style = trackStroke
                )

                // Lit progress along curve
                val p = curveState.progress
                if (p > 0f) {
                    val leftEnd = p.coerceAtMost(srFrac)
                    if (leftEnd > 0f) {
                        drawPath(
                            path = buildSegmentPath(0f, leftEnd, steps = 16),
                            color = colors.indigo,
                            style = litStroke
                        )
                    }
                    if (p > srFrac) {
                        val dayEnd = p.coerceAtMost(ssFrac)
                        drawPath(
                            path = buildSegmentPath(srFrac, dayEnd, steps = 48),
                            brush = Brush.horizontalGradient(
                                colors = listOf(colors.gold.copy(alpha = 0.7f), colors.gold, colors.coral),
                                startX = pointAt(srFrac).x,
                                endX = pointAt(ssFrac).x
                            ),
                            style = litStroke
                        )
                    }
                    if (p > ssFrac) {
                        drawPath(
                            path = buildSegmentPath(ssFrac, p, steps = 16),
                            brush = Brush.horizontalGradient(
                                colors = listOf(colors.coral, colors.indigo),
                                startX = pointAt(ssFrac).x,
                                endX = pointAt(1f).x
                            ),
                            style = litStroke
                        )
                    }
                }

                // Event markers: dawn, sunrise, sunset, dusk
                drawCircle(color = colors.indigo, radius = 3.dp.toPx(), center = pointAt(0f))
                drawCircle(color = colors.gold, radius = 3.5.dp.toPx(), center = pointAt(srFrac))
                drawCircle(color = colors.coral, radius = 3.5.dp.toPx(), center = pointAt(ssFrac))
                drawCircle(color = colors.indigo, radius = 3.dp.toPx(), center = pointAt(1f))

                // Current sun position marker
                val sunPos = pointAt(p)
                val sunColor = when (curveState.phase) {
                    SolarPhase.DAYTIME -> colors.gold
                    SolarPhase.MORNING_TWILIGHT -> colors.indigo
                    SolarPhase.EVENING_TWILIGHT -> colors.coral
                    SolarPhase.BEFORE_DAWN, SolarPhase.AFTER_DUSK -> colors.textMuted
                }
                drawCircle(color = sunColor.copy(alpha = 0.25f), radius = 10.5.dp.toPx(), center = sunPos)
                drawCircle(color = sunColor, radius = 5.5.dp.toPx(), center = sunPos)
            } else {
                val arcWidth = curveWidth
                val arcHeight = (size.height - 16.dp.toPx()) * 2f
                val topLeft = Offset(padX, 8.dp.toPx())
                val horizonY = size.height - 8.dp.toPx()

                drawLine(
                    color = colors.border,
                    start = Offset(padX - 8.dp.toPx(), horizonY),
                    end = Offset(size.width - padX + 8.dp.toPx(), horizonY),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
                )

                drawArc(
                    color = colors.border,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = Size(arcWidth, arcHeight),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )

                if (hasValidSun) {
                    val daylightProgress = curveState.progress
                    val sweep = 180f * daylightProgress
                    drawArc(
                        brush = Brush.horizontalGradient(
                            listOf(colors.gold.copy(alpha = 0.6f), colors.gold, colors.coral)
                        ),
                        startAngle = 180f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = Size(arcWidth, arcHeight),
                        style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
                    )

                    val angleRad = PI * (1.0 - daylightProgress)
                    val cx = padX + arcWidth / 2f + (arcWidth / 2f) * cos(angleRad).toFloat()
                    val cy = topLeft.y + arcHeight / 2f - (arcHeight / 2f) * sin(angleRad).toFloat()
                    val sunColor = if (curveState.phase == SolarPhase.DAYTIME) colors.gold else colors.textMuted
                    drawCircle(color = sunColor.copy(alpha = 0.25f), radius = 10.5.dp.toPx(), center = Offset(cx, cy))
                    drawCircle(color = sunColor, radius = 5.5.dp.toPx(), center = Offset(cx, cy))
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.Start) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(colors.gold)
                    )
                    Text(
                        text = stringResource(R.string.label_sunrise),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textMuted
                    )
                }
                Text(
                    text = sunriseFormatted.ifBlank { "—" },
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = stringResource(R.string.label_sunset),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textMuted
                    )
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(colors.coral)
                    )
                }
                Text(
                    text = sunsetFormatted.ifBlank { "—" },
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (curveState.hasTwilightWings || isContinuousTwilight) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                color = colors.insetBg,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(colors.indigo)
                        )
                        Text(
                            text = stringResource(R.string.label_civil_twilight),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.indigo,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    if (isContinuousTwilight) {
                        Text(
                            text = stringResource(R.string.label_continuous_twilight),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Medium
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(horizontalAlignment = Alignment.Start) {
                                Text(
                                    text = stringResource(R.string.label_civil_dawn),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textMuted
                                )
                                Text(
                                    text = civilDawnFormatted.ifBlank { "—" },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.textPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = stringResource(R.string.label_civil_dusk),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textMuted
                                )
                                Text(
                                    text = civilDuskFormatted.ifBlank { "—" },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.textPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun UvIndexBadge(uvIndex: Float) {
    val colors = WeatherTheme.colors
    val (labelRes, badgeColor) = when {
        uvIndex < 3f -> R.string.label_uv_low to colors.mint
        uvIndex < 6f -> R.string.label_uv_moderate to colors.gold
        uvIndex < 8f -> R.string.label_uv_high to colors.coral
        uvIndex < 11f -> R.string.label_uv_very_high to colors.danger
        else -> R.string.label_uv_extreme to Color(0xFFA855F7)
    }
    WeatherBadge(text = stringResource(labelRes), color = badgeColor)
}

@Composable
fun NavigationRouteCard(
    title: String,
    description: String,
    icon: ImageVector,
    accent: Color,
    badgeText: String? = null,
    onClick: () -> Unit
) {
    val colors = WeatherTheme.colors
    WeatherCard(onClick = onClick) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            AccentIconBox(
                icon = icon,
                accent = accent,
                boxSize = 46.dp,
                iconSize = 24.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                    if (!badgeText.isNullOrBlank()) {
                        WeatherBadge(text = badgeText, color = accent)
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textMuted
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = colors.textMuted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
