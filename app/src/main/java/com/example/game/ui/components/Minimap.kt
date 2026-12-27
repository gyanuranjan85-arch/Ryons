package com.example.game.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.withTransform
import com.example.game.world.MapPainter
import com.example.game.world.RoadNet
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.HudSnapshot
import com.example.game.LocationCategory
import com.example.game.LocationInfo
import com.example.game.ui.components.LiquidGlass.glassAccentButton
import com.example.game.ui.components.LiquidGlass.glassPanel
import com.example.game.ui.components.LiquidGlass.glassPill
import com.example.game.world.CityLayout
import com.example.game.world.TerrainSystem
import com.example.game.world.WorldLocations
import com.example.ui.theme.RyonsEmerald
import com.example.ui.theme.RyonsGold
import com.example.ui.theme.RyonsIvory
import com.example.ui.theme.RyonsMist
import com.example.ui.theme.RyonsObsidian
import com.example.ui.theme.RyonsTeal
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private val GpsCyan = Color(0xFF42DCFF)
private val OceanDeep = Color(0xFF144E6B)
private fun categoryColor(cat: LocationCategory): Color = Color(cat.colorHex)

/** Base map rasterised once, off the UI thread, from the same terrain functions as the 3D world. */
private val worldMapState = mutableStateOf<ImageBitmap?>(null)
private val worldMapLoader: Thread by lazy {
    Thread {
        worldMapState.value = android.graphics.Bitmap
            .createBitmap(MapPainter.render(720), 720, 720, android.graphics.Bitmap.Config.ARGB_8888)
            .asImageBitmap()
    }.apply { start() }
}

private fun DrawScope.drawRyonsGeography(s: Float, toPt: (Float, Float) -> Offset, showHighDetail: Boolean) {
    drawRect(OceanDeep)
    worldMapLoader
    val image = worldMapState.value ?: return // redraws by itself when ready
    val origin = toPt(-1800f, -1800f)
    withTransform({
        translate(origin.x, origin.y)
        scale(3600f * s / image.width, 3600f * s / image.height, pivot = Offset.Zero)
    }) { drawImage(image) }

    val nodes = RoadNet.nodes
    for (pass in 0..1) for (e in RoadNet.edges) {
        if (!showHighDetail && e.tier == CityLayout.RoadTier.RURAL && pass == 0) continue
        val a = toPt(nodes[e.a].x, nodes[e.a].z)
        val b = toPt(nodes[e.b].x, nodes[e.b].z)
        if (maxOf(a.x, b.x) < -20f || minOf(a.x, b.x) > size.width + 20f || maxOf(a.y, b.y) < -20f || minOf(a.y, b.y) > size.height + 20f) continue
        val w = (e.halfWidth * 1.7f * s).coerceAtLeast(if (e.tier == CityLayout.RoadTier.HIGHWAY) 2.4f else 1.2f)
        val color = if (pass == 0) Color(0xFF2B3038) else when (e.tier) {
            CityLayout.RoadTier.HIGHWAY -> Color(0xFFF2C661)
            CityLayout.RoadTier.RURAL -> Color(0xFFB89C74)
            else -> Color(0xFFE8E8E4)
        }
        drawLine(color, a, b, strokeWidth = if (pass == 0) w + 2f else w, cap = StrokeCap.Round)
    }
}

/** Simple readable pin per category (no stacked halos). */
private fun DrawScope.drawLocationIcon(cat: LocationCategory, c: Offset, r: Float, color: Color) {
    drawRoundRect(Color(0xF2101822), Offset(c.x - r, c.y - r), Size(r * 2, r * 2), CornerRadius(r * 0.45f))
    val k = r * 0.58f
    val t = r * 0.28f
    fun shape(vararg p: Float) = Path().apply {
        moveTo(c.x + p[0] * k, c.y + p[1] * k)
        for (i in 2 until p.size step 2) lineTo(c.x + p[i] * k, c.y + p[i + 1] * k)
        close()
    }
    when (cat) {
        LocationCategory.MOUNTAIN -> drawPath(shape(-1f, 0.8f, 0f, -0.9f, 1f, 0.8f), color)
        LocationCategory.FOREST -> drawPath(shape(-0.8f, 0.4f, 0f, -1f, 0.8f, 0.4f, 0.2f, 0.4f, 0.2f, 1f, -0.2f, 1f, -0.2f, 0.4f), color)
        LocationCategory.DAM -> drawPath(shape(-1f, -0.8f, 1f, -0.8f, 0.55f, 0.8f, -0.55f, 0.8f), color)
        LocationCategory.SERVICE -> {
            drawLine(color, Offset(c.x - k, c.y), Offset(c.x + k, c.y), t)
            drawLine(color, Offset(c.x, c.y - k), Offset(c.x, c.y + k), t)
        }
        LocationCategory.CITY, LocationCategory.VILLAGE -> drawPath(shape(-1f, -0.1f, 0f, -1f, 1f, -0.1f, 0.7f, -0.1f, 0.7f, 0.9f, -0.7f, 0.9f, -0.7f, -0.1f), color)
        LocationCategory.INDUSTRIAL -> drawPath(shape(-1f, 0.9f, -1f, -0.9f, -0.5f, -0.9f, -0.5f, 0f, 0.2f, -0.5f, 0.2f, 0f, 1f, -0.5f, 1f, 0.9f), color)
        LocationCategory.SHOP -> drawPath(shape(-0.9f, -0.4f, 0.9f, -0.4f, 0.7f, 0.9f, -0.7f, 0.9f), color)
        LocationCategory.FUEL -> drawPath(shape(0f, -1f, 0.75f, 0.3f, 0f, 1f, -0.75f, 0.3f), color)
        else -> drawPath(shape(0f, -1f, 1f, 0f, 0f, 1f, -1f, 0f), color)
    }
}

@Composable
fun MinimapWidget(
    hud: HudSnapshot,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .testTag("minimap_button")
            .size(106.dp)
            .clip(CircleShape)
            .background(OceanDeep)
            .border(1.5.dp, Color(0x88FFFFFF), CircleShape)
            .clickable(onClick = onClick)
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(2.dp).clip(CircleShape)) {
            val scale = size.width / 500f
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val toS: (Float, Float) -> Offset = { wx, wz ->
                Offset(cx + (wx - hud.playerX) * scale, cy + (wz - hud.playerZ) * scale)
            }

            drawRyonsGeography(s = scale, toPt = toS, showHighDetail = false)

            // Nearby buildings
            if (worldMapState.value != null) for (b in CityLayout.BUILDINGS) {
                if (abs(b.cx - hud.playerX) > 280f || abs(b.cz - hud.playerZ) > 280f) continue
                drawRect(
                    color = if (b.isHollowGlass) Color(0xCCECC573) else Color(0xAA788799),
                    topLeft = toS(b.cx - b.w * 0.5f, b.cz - b.d * 0.5f),
                    size = Size(b.w * scale, b.d * scale)
                )
            }

            if (hud.routePoints.size >= 2) {
                val p = Path()
                val p0 = toS(hud.routePoints[0].x, hud.routePoints[0].z)
                p.moveTo(p0.x, p0.y)
                for (i in 1 until hud.routePoints.size) {
                    val pi = toS(hud.routePoints[i].x, hud.routePoints[i].z)
                    p.lineTo(pi.x, pi.y)
                }
                drawPath(p, GpsCyan.copy(alpha = 0.35f), style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(p, GpsCyan, style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }

            for (loc in WorldLocations.ALL) {
                if (!loc.isMajor && loc.category != LocationCategory.SERVICE && loc.category != LocationCategory.GARAGE && loc.category != LocationCategory.FUEL) continue
                if (abs(loc.x - hud.playerX) > 310f || abs(loc.z - hud.playerZ) > 310f) continue
                val pt = toS(loc.x, loc.z)
                val col = categoryColor(loc.category)
                drawLocationIcon(loc.category, pt, 4.5.dp.toPx(), col)
            }

            hud.activeJob?.let { job ->
                val jp = toS(job.targetX, job.targetZ)
                drawCircle(RyonsGold.copy(alpha = 0.34f), 8.dp.toPx(), jp)
                drawCircle(RyonsGold, 4.2.dp.toPx(), jp, style = Stroke(1.8.dp.toPx()))
                drawCircle(Color.White, 1.8.dp.toPx(), jp)
            }

            for (c in hud.carDots) {
                drawCircle(Color(0xD8FFE599), 1.4.dp.toPx(), toS(c.x, c.z))
            }

            drawPlayerArrow(Offset(cx, cy), hud.playerYaw, 7.5.dp.toPx())
        }

        Text(
            text = "N",
            style = MaterialTheme.typography.labelSmall,
            color = RyonsGold,
            fontSize = 9.sp,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 3.dp)
                .clip(CircleShape)
                .background(Color(0xAA0C1520))
                .padding(horizontal = 4.dp)
        )
    }
}

private fun DrawScope.drawPlayerArrow(center: Offset, yawDeg: Float, size: Float) {
    val rad = Math.toRadians(yawDeg.toDouble()).toFloat()
    val fx = sin(rad); val fz = cos(rad)
    val rx = -cos(rad); val rz = sin(rad)
    drawCircle(GpsCyan.copy(alpha = 0.24f), size * 1.15f, center)
    val tip = Offset(center.x + fx * size, center.y + fz * size)
    val left = Offset(center.x - fx * size * 0.55f + rx * size * 0.58f, center.y - fz * size * 0.55f + rz * size * 0.58f)
    val right = Offset(center.x - fx * size * 0.55f - rx * size * 0.58f, center.y - fz * size * 0.55f - rz * size * 0.58f)
    val back = Offset(center.x - fx * size * 0.16f, center.y - fz * size * 0.16f)
    val p = Path().apply {
        moveTo(tip.x, tip.y); lineTo(left.x, left.y); lineTo(back.x, back.y); lineTo(right.x, right.y); close()
    }
    drawPath(p, Color.White)
    drawPath(p, GpsCyan, style = Stroke(1.3.dp.toPx(), join = StrokeJoin.Round))
}

/**
 * Full-Screen 3,600 m × 3,600 m RYONS World Map preserving existing Liquid Glass UI styling.
 * Features live location Search, Category Filtering, 84 authentic markers, non-overlapping labels,
 * zoom/pan, road-following A* GPS navigation, and Location Info Panel.
 */
@Composable
fun FullCityMapOverlay(
    hud: HudSnapshot,
    discoveredLocations: Set<String>,
    onSetCustomWaypoint: (x: Float, z: Float) -> Unit,
    onRouteToLocation: (LocationInfo) -> Unit,
    onViewLocation: (LocationInfo) -> Unit,
    onClearWaypoint: () -> Unit,
    onClose: () -> Unit
) {
    var zoom by remember { mutableFloatStateOf(0.95f) }
    var panX by remember { mutableFloatStateOf(-hud.playerX * 0.35f) }
    var panZ by remember { mutableFloatStateOf(-hud.playerZ * 0.35f) }
    var selectedLoc by remember { mutableStateOf<LocationInfo?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var activeCategory by remember { mutableStateOf<LocationCategory?>(null) }
    var showSearchResults by remember { mutableStateOf(false) }

    val filteredLocations = remember(searchQuery, activeCategory) {
        WorldLocations.ALL.filter { loc ->
            val catOk = activeCategory == null || loc.category == activeCategory
            val q = searchQuery.trim()
            val qOk = q.isEmpty() || loc.name.contains(q, ignoreCase = true) || loc.category.label.contains(q, ignoreCase = true)
            catOk && qOk
        }
    }

    val labelPaint = remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textAlign = android.graphics.Paint.Align.CENTER
            textSize = 25f
            setShadowLayer(5f, 0f, 1.5f, android.graphics.Color.argb(220, 6, 10, 16))
        }
    }
    val subLabelPaint = remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(235, 240, 242, 245)
            textAlign = android.graphics.Paint.Align.CENTER
            textSize = 20f
            setShadowLayer(4f, 0f, 1f, android.graphics.Color.argb(220, 6, 10, 16))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OceanDeep)
            .clipToBounds()
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(filteredLocations, zoom) {
                    detectTransformGestures { _, pan, gestureZoom, _ ->
                        zoom = (zoom * gestureZoom).coerceIn(0.55f, 8.5f)
                        val worldPerPx = 3720f / (size.width.coerceAtLeast(1) * zoom)
                        panX = (panX + pan.x * worldPerPx).coerceIn(-1780f, 1780f)
                        panZ = (panZ + pan.y * worldPerPx).coerceIn(-1780f, 1780f)
                    }
                }
                .pointerInput(filteredLocations, zoom) {
                    detectTapGestures { offset ->
                        val s = (size.width * zoom) / 3720f
                        val cx = size.width * 0.5f
                        val cy = size.height * 0.5f
                        val wx = (offset.x - cx) / s - panX
                        val wz = (offset.y - cy) / s - panZ
                        val hitRadiusWorld = (34.dp.toPx() / s).coerceIn(30f, 145f)
                        val hit = filteredLocations
                            .filter { it.isMajor || activeCategory != null || searchQuery.isNotBlank() || zoom >= 1.25f }
                            .minByOrNull { hypot(it.x - wx, it.z - wz) }
                            ?.takeIf { hypot(it.x - wx, it.z - wz) <= hitRadiusWorld }
                        if (hit != null) {
                            selectedLoc = hit
                            showSearchResults = false
                        } else if (selectedLoc != null || showSearchResults) {
                            selectedLoc = null
                            showSearchResults = false
                        } else {
                            onSetCustomWaypoint(wx.coerceIn(-1720f, 1720f), wz.coerceIn(-1720f, 1720f))
                        }
                    }
                }
        ) {
            val s = (size.width * zoom) / 3720f
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val toPt: (Float, Float) -> Offset = { wx, wz -> Offset(cx + (wx + panX) * s, cy + (wz + panZ) * s) }

            drawRyonsGeography(s = s, toPt = toPt, showHighDetail = true)

            // Building footprints when zoomed in
            if (zoom >= 1.6f) {
                for (b in CityLayout.BUILDINGS) {
                    val tl = toPt(b.cx - b.w * 0.5f, b.cz - b.d * 0.5f)
                    val sw = b.w * s; val sd = b.d * s
                    if (tl.x + sw < -24f || tl.x > size.width + 24f || tl.y + sd < -24f || tl.y > size.height + 24f) continue
                    val roofCol = when {
                        b.isHollowGlass -> Color(0xFFE0BC6E)
                        b.style == CityLayout.BuildingStyle.HOSPITAL -> Color(0xFFEBEFF4)
                        b.style == CityLayout.BuildingStyle.POLICE_STATION -> Color(0xFF4F7AB5)
                        b.style == CityLayout.BuildingStyle.FIRE_STATION -> Color(0xFFB5493E)
                        b.style == CityLayout.BuildingStyle.BANK -> Color(0xFFD5C49E)
                        b.style == CityLayout.BuildingStyle.BARN -> Color(0xFF9C4238)
                        b.style == CityLayout.BuildingStyle.GLASS_TOWER -> Color(0xFF6A8CA8)
                        b.style == CityLayout.BuildingStyle.MALL -> Color(0xFF5FAAC4)
                        b.style == CityLayout.BuildingStyle.UNIVERSITY -> Color(0xFF527E98)
                        else -> Color(0xFF607080)
                    }
                    drawRect(roofCol, tl, Size(sw, sd))
                }
            }

            // Active road-following GPS Route
            if (hud.routePoints.size >= 2) {
                val path = Path()
                val start = toPt(hud.routePoints[0].x, hud.routePoints[0].z)
                path.moveTo(start.x, start.y)
                for (i in 1 until hud.routePoints.size) {
                    val p = toPt(hud.routePoints[i].x, hud.routePoints[i].z)
                    path.lineTo(p.x, p.y)
                }
                drawPath(path, GpsCyan.copy(alpha = 0.30f), style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(path, GpsCyan, style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }

            // Filtered location markers + smart non-overlapping labels
            val placedLabels = mutableListOf<Offset>()
            val showAll = activeCategory != null || searchQuery.isNotBlank()
            for (loc in filteredLocations.sortedByDescending { it.isMajor }) {
                if (!showAll && !loc.isMajor && zoom < 1.25f) continue
                val pt = toPt(loc.x, loc.z)
                if (pt.x < -60f || pt.x > size.width + 60f || pt.y < -60f || pt.y > size.height + 60f) continue
                val col = categoryColor(loc.category)
                val isSelected = selectedLoc?.id == loc.id
                val isDisc = discoveredLocations.contains(loc.id)
                val outerR = if (isSelected) 13.dp.toPx() else if (loc.isMajor) 9.dp.toPx() else 7.dp.toPx()
                if (isSelected) drawCircle(Color.White, outerR * 1.35f, pt, style = Stroke(2.dp.toPx()))
                drawLocationIcon(loc.category, pt, outerR, if (isDisc || isSelected) col else col.copy(alpha = 0.75f))

                val showLabel = isSelected || showAll || (loc.isMajor && zoom >= 0.60f) || zoom >= 2.0f
                if (showLabel) {
                    val labelPos = Offset(pt.x, pt.y - outerR - 8f)
                    val tooClose = !isSelected && placedLabels.any { abs(it.x - labelPos.x) < 126f && abs(it.y - labelPos.y) < 32f }
                    if (!tooClose) {
                        placedLabels.add(labelPos)
                        drawContext.canvas.nativeCanvas.drawText(
                            loc.name, labelPos.x, labelPos.y,
                            if (loc.isMajor || isSelected) labelPaint else subLabelPaint
                        )
                    }
                }
            }

            // Active Job golden beacon
            hud.activeJob?.let { job ->
                val jp = toPt(job.targetX, job.targetZ)
                drawCircle(RyonsGold.copy(alpha = 0.28f), 15.dp.toPx(), jp)
                drawCircle(RyonsGold, 7.5.dp.toPx(), jp, style = Stroke(2.4.dp.toPx()))
                drawCircle(Color.White, 2.5.dp.toPx(), jp)
            }

            val wx = hud.waypointX; val wz = hud.waypointZ
            if (wx != null && wz != null) {
                val wp = toPt(wx, wz)
                drawCircle(GpsCyan.copy(alpha = 0.28f), 12.dp.toPx(), wp)
                drawCircle(GpsCyan, 6.2.dp.toPx(), wp, style = Stroke(2.2.dp.toPx()))
                drawCircle(Color.White, 2.4.dp.toPx(), wp)
            }

            drawPlayerArrow(toPt(hud.playerX, hud.playerZ), hud.playerYaw, 10.5.dp.toPx())
        }

        // Top Bar: Search + Discovery Count + Close
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.align(Alignment.TopStart).padding(14.dp).widthIn(max = 520.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .testTag("map_search_box")
                        .widthIn(min = 210.dp, max = 300.dp)
                        .heightIn(min = 48.dp)
                        .glassPill(RoundedCornerShape(24.dp))
                        .padding(horizontal = 14.dp)
                ) {
                    Icon(Icons.Default.Search, contentDescription = "Search locations", tint = RyonsGold, modifier = Modifier.size(18.dp))
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = {
                            searchQuery = it
                            showSearchResults = it.isNotBlank()
                        },
                        singleLine = true,
                        textStyle = TextStyle(color = RyonsIvory, fontSize = 13.sp, fontWeight = FontWeight.Medium),
                        cursorBrush = SolidColor(RyonsGold),
                        decorationBox = { inner ->
                            if (searchQuery.isEmpty()) Text("Search ${WorldLocations.ALL.size} locations…", color = RyonsMist, fontSize = 13.sp)
                            inner()
                        },
                        modifier = Modifier.weight(1f)
                    )
                    if (searchQuery.isNotEmpty()) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(32.dp).clickable {
                                searchQuery = ""
                                showSearchResults = false
                            }
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search", tint = RyonsMist, modifier = Modifier.size(16.dp))
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .glassPill(RoundedCornerShape(24.dp))
                        .padding(horizontal = 12.dp)
                ) {
                    Icon(Icons.Default.Explore, contentDescription = "Discovered", tint = RyonsGold, modifier = Modifier.size(15.dp))
                    Text("${discoveredLocations.size}/${WorldLocations.ALL.size}", style = MaterialTheme.typography.labelMedium, color = RyonsIvory)
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                FilterChipPill("All", activeCategory == null, RyonsGold) { activeCategory = null }
                LocationCategory.entries.forEach { cat ->
                    FilterChipPill(cat.label.substringBefore(" "), activeCategory == cat, categoryColor(cat)) {
                        activeCategory = if (activeCategory == cat) null else cat
                    }
                }
            }

            if (showSearchResults && filteredLocations.isNotEmpty()) {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .widthIn(min = 240.dp, max = 320.dp)
                        .heightIn(max = 220.dp)
                        .glassPanel(RoundedCornerShape(16.dp))
                        .padding(8.dp)
                ) {
                    items(filteredLocations.take(12), key = { it.id }) { loc ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    selectedLoc = loc
                                    panX = -loc.x
                                    panZ = -loc.z
                                    zoom = 2.4f
                                    showSearchResults = false
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(categoryColor(loc.category)))
                            Text(loc.name, color = RyonsIvory, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                            Text(loc.category.label.substringBefore(" "), color = RyonsMist, fontSize = 10.sp)
                        }
                    }
                }
            }
        }

        // Top-Right Close Button
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .testTag("close_map_button")
                .align(Alignment.TopEnd)
                .padding(14.dp)
                .size(48.dp)
                .glassPill(CircleShape)
                .clickable(onClick = onClose)
        ) {
            Icon(Icons.Default.Close, contentDescription = "Close map", tint = RyonsIvory, modifier = Modifier.size(22.dp))
        }

        // Top-Center GPS Distance Pill
        if (hud.routeDistMeters > 0) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .testTag("clear_route_pill")
                    .align(Alignment.TopEnd)
                    .padding(top = 14.dp, end = 72.dp)
                    .heightIn(min = 48.dp)
                    .glassPill(RoundedCornerShape(24.dp), LiquidGlass.CyanGlassRim)
                    .clickable(onClick = onClearWaypoint)
                    .padding(horizontal = 14.dp)
            ) {
                Icon(Icons.Default.Navigation, contentDescription = null, tint = GpsCyan, modifier = Modifier.size(16.dp))
                val distLabel = if (hud.routeDistMeters >= 1000) String.format(Locale.US, "%.1f km", hud.routeDistMeters / 1000f) else "${hud.routeDistMeters} m"
                val destName = hud.waypointLabel?.let { "$it · " } ?: ""
                Text("$destName$distLabel", style = MaterialTheme.typography.labelLarge, color = RyonsIvory)
                Icon(Icons.Default.Close, contentDescription = "Clear route", tint = GpsCyan, modifier = Modifier.size(14.dp))
            }
        }

        // Location Info Panel
        AnimatedVisibility(
            visible = selectedLoc != null,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier.align(Alignment.BottomStart).padding(16.dp)
        ) {
            selectedLoc?.let { loc ->
                val catColor = categoryColor(loc.category)
                val isDisc = discoveredLocations.contains(loc.id)
                val distM = hypot(loc.x - hud.playerX, loc.z - hud.playerZ).toInt()
                val distStr = if (distM >= 1000) String.format(Locale.US, "%.1f km away", distM / 1000f) else "$distM m away"

                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .testTag("location_info_panel")
                        .widthIn(min = 290.dp, max = 380.dp)
                        .glassPanel(RoundedCornerShape(22.dp))
                        .padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(catColor.copy(alpha = 0.22f))
                                .border(1.dp, catColor.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(loc.category.label.uppercase(), style = MaterialTheme.typography.labelSmall, color = catColor, fontSize = 10.sp)
                        }
                        if (isDisc) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                Icon(Icons.Default.CheckCircle, contentDescription = "Discovered", tint = RyonsEmerald, modifier = Modifier.size(13.dp))
                                Text("Visited", style = MaterialTheme.typography.labelSmall, color = RyonsEmerald, fontSize = 10.sp)
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        Text(distStr, style = MaterialTheme.typography.labelSmall, color = RyonsMist, fontSize = 10.sp)
                    }

                    Text(loc.name, style = MaterialTheme.typography.titleLarge, color = RyonsIvory, fontWeight = FontWeight.Bold)
                    Text(loc.description, style = MaterialTheme.typography.bodySmall, color = RyonsMist, lineHeight = 16.sp)

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .testTag("loc_set_gps_button")
                                .weight(1.3f)
                                .heightIn(min = 48.dp)
                                .glassAccentButton(RoundedCornerShape(14.dp))
                                .clickable {
                                    onRouteToLocation(loc)
                                    selectedLoc = null
                                }
                                .padding(horizontal = 12.dp)
                        ) {
                            Icon(Icons.Default.Navigation, contentDescription = "Set GPS", tint = RyonsObsidian, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("SET GPS", style = MaterialTheme.typography.labelLarge, color = RyonsObsidian)
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .testTag("loc_view_button")
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .glassPill(RoundedCornerShape(14.dp), LiquidGlass.CyanGlassRim)
                                .clickable {
                                    onViewLocation(loc)
                                    selectedLoc = null
                                }
                                .padding(horizontal = 10.dp)
                        ) {
                            Icon(Icons.Default.Visibility, contentDescription = "View location", tint = RyonsTeal, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("VIEW", style = MaterialTheme.typography.labelMedium, color = RyonsIvory)
                        }

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .testTag("loc_cancel_button")
                                .size(48.dp)
                                .glassPill(RoundedCornerShape(14.dp))
                                .clickable { selectedLoc = null }
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = RyonsIvory, modifier = Modifier.size(19.dp))
                        }
                    }
                }
            }
        }

        // Bottom-Right Zoom & Center controls
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
        ) {
            MapGlassBtn(Icons.Default.Add, "Zoom In", "map_zoom_in") { zoom = (zoom * 1.38f).coerceAtMost(8.5f) }
            MapGlassBtn(Icons.Default.Remove, "Zoom Out", "map_zoom_out") { zoom = (zoom / 1.38f).coerceAtLeast(0.55f) }
            MapGlassBtn(Icons.Default.MyLocation, "Center", "map_center") {
                panX = -hud.playerX
                panZ = -hud.playerZ
                zoom = 2.0f
            }
        }
    }
}

@Composable
private fun FilterChipPill(
    label: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .heightIn(min = 34.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(if (active) accent.copy(alpha = 0.28f) else Color(0x99121B26))
                .border(1.dp, if (active) accent else Color(0x44FFFFFF), RoundedCornerShape(18.dp))
                .padding(horizontal = 12.dp)
        ) {
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                color = if (active) RyonsIvory else RyonsMist
            )
        }
    }
}

@Composable
private fun MapGlassBtn(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    desc: String,
    tag: String,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .testTag(tag)
            .size(48.dp)
            .glassPill(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Icon(icon, contentDescription = desc, tint = RyonsIvory, modifier = Modifier.size(20.dp))
    }
}
