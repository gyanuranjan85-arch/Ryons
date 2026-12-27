package com.example.game.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.WorkOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.InteractType
import com.example.game.InteractableItem
import com.example.game.WeaponType
import com.example.game.WeatherType
import com.example.game.ui.components.LiquidGlass.glassAccentButton
import com.example.game.ui.components.LiquidGlass.glassPill
import com.example.ui.theme.RyonsCoral
import com.example.ui.theme.RyonsEmerald
import com.example.ui.theme.RyonsGold
import com.example.ui.theme.RyonsIvory
import com.example.ui.theme.RyonsObsidian
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private val AimCyan = Color(0xFF4CE0FF)

@Composable
fun TouchControlsLayer(
    inVehicle: Boolean,
    isCarjacking: Boolean,
    vehicleSpeedKmh: Int,
    vehicleGear: Int,
    vehicleName: String,
    vehicleHealthPct: Int,
    firstPersonCam: Boolean,
    weather: WeatherType,
    stamina: Float,
    isSprinting: Boolean,
    weapon: WeaponType,
    isReloading: Boolean,
    hitMarkerAlpha: Float,
    activePrompt: InteractableItem?,
    onJoystickChange: (x: Float, y: Float) -> Unit,
    onCameraDrag: (dx: Float, dy: Float) -> Unit,
    onJump: () -> Unit,
    onToggleSprint: () -> Unit,
    onInteract: () -> Unit,
    onFireState: (Boolean) -> Unit,
    onFireTap: () -> Unit,
    onAimState: (Boolean) -> Unit,
    onReload: () -> Unit,
    onDriveGas: (Float) -> Unit,
    onDriveBrake: (Float) -> Unit,
    onDriveSteer: (Float) -> Unit,
    onHandbrakeState: (Boolean) -> Unit,
    onHorn: () -> Unit,
    onToggleCam: () -> Unit,
    onExitVehicle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasGun = weapon != WeaponType.UNARMED && !inVehicle && !isCarjacking
    var aimActive by remember(weapon) { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        // Right-half smooth camera orbit surface
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(0.58f)
                .align(Alignment.CenterEnd)
                .pointerInput(Unit) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        onCameraDrag(drag.x, drag.y)
                    }
                }
        )

        // Precision center aiming crosshair when a firearm is equipped
        if (hasGun) {
            Canvas(modifier = Modifier.size(44.dp).align(Alignment.Center)) {
                val c = Offset(size.width * 0.5f, size.height * 0.5f)
                val gap = if (aimActive) 3.5.dp.toPx() else 7.dp.toPx()
                val arm = if (aimActive) 6.dp.toPx() else 4.5.dp.toPx()
                val col = if (aimActive) AimCyan else Color.White.copy(alpha = 0.85f)
                // Soft outer precision ring when aiming down sights
                if (aimActive) {
                    drawCircle(AimCyan.copy(alpha = 0.36f), 15.dp.toPx(), c, style = Stroke(1.4.dp.toPx()))
                }
                drawCircle(col, if (aimActive) 1.8.dp.toPx() else 1.4.dp.toPx(), c)
                drawLine(col, Offset(c.x - gap - arm, c.y), Offset(c.x - gap, c.y), 1.7.dp.toPx(), StrokeCap.Round)
                drawLine(col, Offset(c.x + gap, c.y), Offset(c.x + gap + arm, c.y), 1.7.dp.toPx(), StrokeCap.Round)
                drawLine(col, Offset(c.x, c.y - gap - arm), Offset(c.x, c.y - gap), 1.7.dp.toPx(), StrokeCap.Round)
                drawLine(col, Offset(c.x, c.y + gap), Offset(c.x, c.y + gap + arm), 1.7.dp.toPx(), StrokeCap.Round)

                // Crisp hit marker flash
                if (hitMarkerAlpha > 0.05f) {
                    val hc = RyonsCoral.copy(alpha = hitMarkerAlpha)
                    val outer = 10.dp.toPx()
                    val inner = 4.dp.toPx()
                    drawLine(hc, Offset(c.x - outer, c.y - outer), Offset(c.x - inner, c.y - inner), 2.3.dp.toPx(), StrokeCap.Round)
                    drawLine(hc, Offset(c.x + outer, c.y - outer), Offset(c.x + inner, c.y - inner), 2.3.dp.toPx(), StrokeCap.Round)
                    drawLine(hc, Offset(c.x - outer, c.y + outer), Offset(c.x - inner, c.y + inner), 2.3.dp.toPx(), StrokeCap.Round)
                    drawLine(hc, Offset(c.x + outer, c.y + outer), Offset(c.x + inner, c.y + inner), 2.3.dp.toPx(), StrokeCap.Round)
                }
            }
        }

        if (inVehicle) {
            DrivingControlsOverlay(
                speedKmh = vehicleSpeedKmh,
                gear = vehicleGear,
                vehicleName = vehicleName,
                healthPct = vehicleHealthPct,
                firstPersonCam = firstPersonCam,
                onGas = onDriveGas,
                onBrake = onDriveBrake,
                onSteer = onDriveSteer,
                onHandbrake = onHandbrakeState,
                onHorn = onHorn,
                onToggleCam = onToggleCam,
                onExit = onExitVehicle
            )
        } else if (!isCarjacking) {
            VirtualJoystick(
                onChange = onJoystickChange,
                modifier = Modifier.align(Alignment.BottomStart).padding(start = 24.dp, bottom = 20.dp)
            )

            // Right-side tactile thumb-arc controls
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 22.dp, bottom = 18.dp)
            ) {
                AnimatedVisibility(visible = activePrompt != null, enter = fadeIn(), exit = fadeOut()) {
                    activePrompt?.let { prompt ->
                        val isJob = prompt.type.name.startsWith("JOB_")
                        val icon = when {
                            prompt.type == InteractType.ENTER_VEHICLE -> Icons.Default.DirectionsCar
                            isJob -> Icons.Default.WorkOutline
                            else -> Icons.Default.TouchApp
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .testTag("interact_button")
                                .glassAccentButton(RoundedCornerShape(24.dp))
                                .clickable(onClick = onInteract)
                                .padding(horizontal = 18.dp, vertical = 12.dp)
                        ) {
                            Icon(icon, contentDescription = prompt.label, tint = RyonsObsidian, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(prompt.label.uppercase(), style = MaterialTheme.typography.labelLarge, color = RyonsObsidian, letterSpacing = 0.8.sp)
                        }
                    }
                }

                // Combat action row (Reload / Aim) when firearm equipped
                if (hasGun) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .testTag("reload_button")
                                .size(48.dp)
                                .glassPill(CircleShape, if (isReloading) LiquidGlass.GoldGlassFill else LiquidGlass.SpecularRim)
                                .clickable(onClick = onReload)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Reload", tint = if (isReloading) RyonsGold else RyonsIvory, modifier = Modifier.size(20.dp))
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .testTag("aim_button")
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(
                                    if (aimActive) Brush.radialGradient(listOf(AimCyan, Color(0xFF1F93BA)))
                                    else Brush.radialGradient(listOf(Color(0xA6162436), Color(0xC20C1420)))
                                )
                                .border(1.4.dp, if (aimActive) LiquidGlass.CyanGlassRim else LiquidGlass.SpecularRim, CircleShape)
                                .clickable {
                                    aimActive = !aimActive
                                    onAimState(aimActive)
                                }
                        ) {
                            Icon(Icons.Default.CenterFocusStrong, contentDescription = "Aim", tint = if (aimActive) RyonsObsidian else RyonsIvory, modifier = Modifier.size(23.dp))
                        }
                    }
                }

                // Primary action arc: Sprint / Jump / Fire
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .testTag("sprint_button")
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(
                                if (isSprinting) Brush.radialGradient(listOf(RyonsGold, Color(0xFFC59342)))
                                else Brush.radialGradient(listOf(Color(0xA6142132), Color(0xC20B131F)))
                            )
                            .border(1.2.dp, if (isSprinting) Color.White else Color(0x66FFFFFF), CircleShape)
                            .clickable(onClick = onToggleSprint)
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize().padding(3.dp)) {
                            drawArc(
                                color = Color(0x28FFFFFF),
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = 2.4.dp.toPx())
                            )
                            drawArc(
                                color = if (isSprinting) Color.White else RyonsGold.copy(alpha = 0.88f),
                                startAngle = -90f,
                                sweepAngle = 360f * stamina.coerceIn(0f, 1f),
                                useCenter = false,
                                style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                        Icon(
                            Icons.AutoMirrored.Filled.DirectionsRun,
                            contentDescription = "Sprint",
                            tint = if (isSprinting) RyonsObsidian else RyonsIvory,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .testTag("jump_button")
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(Brush.radialGradient(listOf(Color(0xB018293E), Color(0xCC0D1724))))
                            .border(1.4.dp, Color(0x80FFFFFF), CircleShape)
                            .clickable(onClick = onJump)
                    ) {
                        Icon(Icons.Default.ArrowUpward, contentDescription = "Jump", tint = RyonsIvory, modifier = Modifier.size(23.dp))
                    }

                    if (hasGun) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .testTag("fire_button")
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(Brush.radialGradient(listOf(Color(0xF0FF6F59), Color(0xE0C82E22))))
                                .border(1.8.dp, Color(0xCCFFFFFF), CircleShape)
                                .pointerInput(weapon) {
                                    detectTapGestures(
                                        onPress = {
                                            onFireTap()
                                            onFireState(true)
                                            tryAwaitRelease()
                                            onFireState(false)
                                        }
                                    )
                                }
                        ) {
                            Icon(Icons.Default.GpsFixed, contentDescription = "Fire", tint = Color.White, modifier = Modifier.size(30.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DrivingControlsOverlay(
    speedKmh: Int,
    gear: Int,
    vehicleName: String,
    healthPct: Int,
    firstPersonCam: Boolean,
    onGas: (Float) -> Unit,
    onBrake: (Float) -> Unit,
    onSteer: (Float) -> Unit,
    onHandbrake: (Boolean) -> Unit,
    onHorn: () -> Unit,
    onToggleCam: () -> Unit,
    onExit: () -> Unit
) {
    var leftDown by remember { mutableStateOf(false) }
    var rightDown by remember { mutableStateOf(false) }
    var driftDown by remember { mutableStateOf(false) }
    val gearText = if (gear == 0) "R" else "$gear"
    val healthCol = when {
        healthPct >= 65 -> RyonsEmerald
        healthPct >= 35 -> RyonsGold
        else -> RyonsCoral
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Steering pads (Left side)
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.align(Alignment.BottomStart).padding(start = 24.dp, bottom = 22.dp)
        ) {
            GlassHoldPedal(
                tag = "steer_left",
                fill = if (leftDown) Color(0xF0E5BE72) else Color(0xA6132032),
                rim = if (leftDown) Color.White else Color(0x66FFFFFF),
                widthDp = 68, heightDp = 68,
                onPressChange = { pressed ->
                    leftDown = pressed
                    onSteer(if (pressed) -1f else if (rightDown) 1f else 0f)
                }
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Steer Left", tint = if (leftDown) RyonsObsidian else RyonsIvory, modifier = Modifier.size(26.dp))
            }
            GlassHoldPedal(
                tag = "steer_right",
                fill = if (rightDown) Color(0xF0E5BE72) else Color(0xA6132032),
                rim = if (rightDown) Color.White else Color(0x66FFFFFF),
                widthDp = 68, heightDp = 68,
                onPressChange = { pressed ->
                    rightDown = pressed
                    onSteer(if (pressed) 1f else if (leftDown) -1f else 0f)
                }
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Steer Right", tint = if (rightDown) RyonsObsidian else RyonsIvory, modifier = Modifier.size(26.dp))
            }
        }

        // Sleek Digital Cockpit Speedometer + Auto Gear + Health Bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 18.dp)
                .glassPill(RoundedCornerShape(20.dp), LiquidGlass.CyanGlassRim)
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(if (gear == 0) RyonsCoral.copy(alpha = 0.85f) else RyonsGold.copy(alpha = 0.9f))
            ) {
                Text(gearText, style = MaterialTheme.typography.titleMedium, color = RyonsObsidian, fontWeight = FontWeight.Black)
            }
            Text("$speedKmh", style = MaterialTheme.typography.headlineLarge, color = RyonsIvory, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("KM/H", style = MaterialTheme.typography.labelSmall, color = AimCyan, fontSize = 9.sp)
                Text(vehicleName.uppercase(), style = MaterialTheme.typography.labelSmall, color = Color(0xCCFFFFFF), fontSize = 9.sp)
                LinearProgressIndicator(
                    progress = { (healthPct / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier.width(68.dp).height(3.dp).clip(RoundedCornerShape(2.dp)),
                    color = healthCol,
                    trackColor = Color(0x38FFFFFF)
                )
            }
        }

        // Right-side Camera / Horn / Exit + Drift / Brake / Gas pedals
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 22.dp, bottom = 20.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .testTag("camera_toggle_button")
                        .height(48.dp)
                        .glassPill(RoundedCornerShape(24.dp), if (firstPersonCam) LiquidGlass.GoldGlassFill else LiquidGlass.CyanGlassRim)
                        .clickable(onClick = onToggleCam)
                        .padding(horizontal = 12.dp)
                ) {
                    Icon(Icons.Default.Videocam, contentDescription = "Toggle camera", tint = if (firstPersonCam) RyonsGold else RyonsIvory, modifier = Modifier.size(18.dp))
                    Text(if (firstPersonCam) "1P" else "3P", style = MaterialTheme.typography.labelSmall, color = if (firstPersonCam) RyonsGold else RyonsIvory, fontWeight = FontWeight.Bold)
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.testTag("horn_button").size(48.dp).glassPill(CircleShape).clickable(onClick = onHorn)
                ) {
                    Icon(Icons.Default.NotificationsActive, contentDescription = "Horn", tint = RyonsGold, modifier = Modifier.size(20.dp))
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .testTag("exit_vehicle_button")
                        .height(48.dp)
                        .glassPill(RoundedCornerShape(24.dp))
                        .clickable(onClick = onExit)
                        .padding(horizontal = 14.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Exit vehicle", tint = RyonsIvory, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("EXIT", style = MaterialTheme.typography.labelSmall, color = RyonsIvory)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
                GlassHoldPedal(
                    tag = "handbrake_pedal",
                    fill = if (driftDown) Color(0xF0E5BE72) else Color(0xB82E2618),
                    rim = if (driftDown) Color.White else RyonsGold.copy(alpha = 0.72f),
                    widthDp = 62, heightDp = 56,
                    onPressChange = { pressed ->
                        driftDown = pressed
                        onHandbrake(pressed)
                    }
                ) {
                    Text("DRIFT", style = MaterialTheme.typography.labelSmall, color = if (driftDown) RyonsObsidian else RyonsGold, fontWeight = FontWeight.Bold)
                }
                GlassHoldPedal(
                    tag = "brake_pedal",
                    fill = RyonsCoral.copy(alpha = 0.85f),
                    rim = Color(0xAAFFFFFF),
                    widthDp = 62, heightDp = 64,
                    onPressChange = { onBrake(if (it) 1f else 0f) }
                ) {
                    Text("BRK", style = MaterialTheme.typography.labelLarge, color = RyonsIvory)
                }
                GlassHoldPedal(
                    tag = "gas_pedal",
                    fill = RyonsEmerald.copy(alpha = 0.90f),
                    rim = Color(0xCCFFFFFF),
                    widthDp = 68, heightDp = 90,
                    onPressChange = { onGas(if (it) 1f else 0f) }
                ) {
                    Text("GAS", style = MaterialTheme.typography.labelLarge, color = RyonsObsidian, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun GlassHoldPedal(
    tag: String,
    fill: Color,
    rim: Color,
    widthDp: Int,
    heightDp: Int,
    onPressChange: (Boolean) -> Unit,
    content: @Composable () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .testTag(tag)
            .width(widthDp.dp)
            .height(heightDp.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(fill)
            .border(1.4.dp, rim, RoundedCornerShape(18.dp))
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        onPressChange(true)
                        tryAwaitRelease()
                        onPressChange(false)
                    }
                )
            }
    ) { content() }
}

/**
 * Tactile AAA Floating Virtual Joystick with translucent glass bevel,
 * 4 directional chevrons, radial glow feedback, and silky 360-degree thumb knob.
 */
@Composable
private fun VirtualJoystick(
    onChange: (x: Float, y: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    var active by remember { mutableStateOf(false) }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .testTag("virtual_joystick")
            .size(128.dp)
            .pointerInput(Unit) {
                val maxR = size.width * 0.36f
                detectDragGestures(
                    onDragStart = { active = true },
                    onDragEnd = { active = false; knobOffset = Offset.Zero; onChange(0f, 0f) },
                    onDragCancel = { active = false; knobOffset = Offset.Zero; onChange(0f, 0f) }
                ) { change, drag ->
                    change.consume()
                    val c = knobOffset + drag
                    val len = hypot(c.x, c.y)
                    val cl = if (len > maxR) c * (maxR / len) else c
                    knobOffset = cl
                    onChange((cl.x / maxR).coerceIn(-1f, 1f), (-cl.y / maxR).coerceIn(-1f, 1f))
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width * 0.5f, size.height * 0.5f)
            val r = size.width * 0.44f
            // Translucent frosted disc
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x52122032), Color(0x880B131E)),
                    center = c,
                    radius = r
                ),
                radius = r,
                center = c
            )
            // Outer beveled ring
            drawCircle(
                color = if (active) AimCyan.copy(alpha = 0.85f) else Color(0x66FFFFFF),
                radius = r,
                center = c,
                style = Stroke(width = 1.6.dp.toPx())
            )
            // Subtle inner guide ring
            drawCircle(Color(0x28FFFFFF), r * 0.55f, c, style = Stroke(1.dp.toPx()))

            // 4 sleek directional chevrons
            val chevR = r * 0.78f
            val chevArm = 4.dp.toPx()
            val chevCol = if (active) RyonsGold.copy(alpha = 0.85f) else Color(0x66FFFFFF)
            for (angleDeg in listOf(0f, 90f, 180f, 270f)) {
                val rad = Math.toRadians(angleDeg.toDouble()).toFloat()
                val tip = Offset(c.x + cos(rad) * (chevR + chevArm * 0.6f), c.y + sin(rad) * (chevR + chevArm * 0.6f))
                val lx = -sin(rad)
                val ly = cos(rad)
                val base = Offset(c.x + cos(rad) * (chevR - chevArm * 0.6f), c.y + sin(rad) * (chevR - chevArm * 0.6f))
                val chev = Path().apply {
                    moveTo(base.x + lx * chevArm, base.y + ly * chevArm)
                    lineTo(tip.x, tip.y)
                    lineTo(base.x - lx * chevArm, base.y - ly * chevArm)
                }
                drawPath(chev, chevCol, style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round))
            }

            // Luminous thumb cap
            val kp = c + knobOffset
            if (active) {
                drawCircle(AimCyan.copy(alpha = 0.24f), 28.dp.toPx(), kp)
            }
            drawCircle(
                brush = Brush.radialGradient(
                    colors = if (active) listOf(Color.White, AimCyan) else listOf(Color(0xF0FFFFFF), Color(0xB8C7D2DE)),
                    center = Offset(kp.x - 4.dp.toPx(), kp.y - 4.dp.toPx()),
                    radius = 22.dp.toPx()
                ),
                radius = 21.dp.toPx(),
                center = kp
            )
            drawCircle(Color(0x55122032), 9.dp.toPx(), kp, style = Stroke(1.8.dp.toPx()))
        }
    }
}

@Composable
private fun RainOverlay() {
    var phase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last > 0L) {
                    phase = (phase + (now - last) / 1_000_000_000f * 1.9f) % 100f
                }
                last = now
            }
        }
    }
    Canvas(modifier = Modifier.fillMaxSize()) {
        val dropCount = 42
        val w = size.width
        val h = size.height
        val col = Color(0x52D8ECFF)
        for (i in 0 until dropCount) {
            val seed = (i * 73) % 100 / 100f
            val speed = 1.0f + ((i * 19) % 10) * 0.08f
            val t = (phase * speed + seed) % 1f
            val x = ((i * 137.5f) % w) - t * 90f
            val y = t * (h + 80f) - 40f
            drawLine(col, Offset(x, y), Offset(x - 10f, y + 36f), strokeWidth = 1.3.dp.toPx(), cap = StrokeCap.Round)
        }
    }
}
