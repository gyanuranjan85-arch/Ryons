package com.example.game.ui.screens

import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Tune
import com.example.game.ui.components.GameTabBar
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WorkOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.GameSettings
import com.example.game.GraphicsQuality
import com.example.game.HudSnapshot
import com.example.game.OutfitStyle
import com.example.game.ShadowQuality
import com.example.game.TimePreset
import com.example.game.WeaponType
import com.example.game.WeatherType
import com.example.game.ui.EventBanner
import com.example.game.ui.components.LiquidGlass
import com.example.game.ui.components.LiquidGlass.glassAccentButton
import com.example.game.ui.components.LiquidGlass.glassPanel
import com.example.game.ui.components.LiquidGlass.glassPill
import com.example.game.ui.components.MinimapWidget
import com.example.ui.theme.RyonsCoral
import com.example.ui.theme.RyonsEmerald
import com.example.ui.theme.RyonsGold
import com.example.ui.theme.RyonsIvory
import com.example.ui.theme.RyonsMist
import com.example.ui.theme.RyonsMuted
import com.example.ui.theme.RyonsObsidian
import com.example.ui.theme.RyonsTeal

@Composable
fun MainMenuOverlay(
    onPlay: () -> Unit,
    onCharacter: () -> Unit,
    onSettings: () -> Unit,
    onExit: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xD9060A12), Color(0x6E060A12), Color.Transparent)
                )
            )
    ) {
        Column(
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(max = 310.dp)
                .padding(horizontal = 36.dp, vertical = 20.dp)
        ) {
            Text(
                text = "RYONS",
                style = MaterialTheme.typography.displayLarge,
                color = RyonsIvory,
                fontSize = 54.sp,
                letterSpacing = 9.sp
            )
            Box(
                modifier = Modifier
                    .padding(top = 6.dp, bottom = 28.dp)
                    .width(68.dp)
                    .height(2.5.dp)
                    .background(LiquidGlass.GoldGlassFill)
            )

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MenuGlassButton("PLAY", Icons.Default.PlayArrow, primary = true, testTag = "menu_play_button", onClick = onPlay)
                MenuGlassButton("CHARACTER", Icons.Default.Person, testTag = "menu_character_button", onClick = onCharacter)
                MenuGlassButton("SETTINGS", Icons.Default.Settings, testTag = "menu_settings_button", onClick = onSettings)
                MenuGlassButton("EXIT", Icons.AutoMirrored.Filled.ExitToApp, testTag = "menu_exit_button", onClick = onExit)
            }
        }
    }
}

@Composable
private fun MenuGlassButton(
    label: String,
    icon: ImageVector,
    primary: Boolean = false,
    testTag: String,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(4.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .testTag(testTag)
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .then(if (primary) Modifier.glassAccentButton(shape) else Modifier.glassPill(shape))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp)
    ) {
        Icon(
            icon,
            contentDescription = label,
            tint = if (primary) RyonsObsidian else RyonsGold,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(14.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = if (primary) RyonsObsidian else RyonsIvory,
            letterSpacing = 2.sp
        )
    }
}

@Composable
fun ModeSelectOverlay(
    onSinglePlayer: () -> Unit,
    onBack: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x99070C14))
            .padding(20.dp)
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 580.dp)
                .fillMaxWidth()
                .glassPanel(RoundedCornerShape(4.dp))
                .padding(22.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("mode_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = RyonsIvory)
                }
                Spacer(Modifier.width(6.dp))
                Text("SELECT MODE", style = MaterialTheme.typography.titleLarge, color = RyonsIvory, letterSpacing = 2.sp)
            }

            Spacer(Modifier.height(16.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .testTag("mode_single_player")
                        .weight(1f)
                        .glassPill(RoundedCornerShape(4.dp), LiquidGlass.GoldGlassFill)
                        .clickable(onClick = onSinglePlayer)
                        .padding(18.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(LiquidGlass.GoldGlassFill)
                    ) {
                        Icon(Icons.Default.Explore, contentDescription = "Single Player", tint = RyonsObsidian, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.height(14.dp))
                    Text("SINGLE PLAYER", style = MaterialTheme.typography.titleMedium, color = RyonsIvory)
                    Spacer(Modifier.height(4.dp))
                    Text("3.6 km Open World", style = MaterialTheme.typography.bodySmall, color = RyonsGold)
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0x5A0E1522))
                        .border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(4.dp))
                        .padding(18.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color(0x38FFFFFF))
                    ) {
                        Icon(Icons.Default.Public, contentDescription = "Multiplayer locked", tint = RyonsMuted, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("MULTIPLAYER", style = MaterialTheme.typography.titleMedium, color = RyonsMuted)
                        Icon(Icons.Default.Lock, contentDescription = "Locked", tint = RyonsMuted, modifier = Modifier.size(14.dp))
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("Offline", style = MaterialTheme.typography.bodySmall, color = RyonsMuted)
                }
            }
        }
    }
}

@Composable
fun InGameHudOverlay(
    hud: HudSnapshot,
    showFps: Boolean,
    onOpenMap: () -> Unit,
    onOpenPhone: () -> Unit,
    onCycleWeapon: () -> Unit,
    onCancelJob: () -> Unit,
    onPause: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
        // Top-Left: Natural Terrain Minimap + District, Clock, FPS & Active Job pill
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.align(Alignment.TopStart)
        ) {
            MinimapWidget(hud = hud, onClick = onOpenMap)

            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                Text(
                    text = hud.districtName.uppercase(),
                    style = MaterialTheme.typography.labelLarge,
                    color = RyonsIvory,
                    letterSpacing = 1.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .glassPill(RoundedCornerShape(4.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .glassPill(RoundedCornerShape(4.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.Schedule, contentDescription = "Clock", tint = RyonsGold, modifier = Modifier.size(13.dp))
                        Text(hud.formattedTime, style = MaterialTheme.typography.labelSmall, color = RyonsIvory)
                    }
                    if (hud.weather != WeatherType.CLEAR) {
                        Text(
                            text = hud.weather.label.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = RyonsTeal,
                            modifier = Modifier
                                .glassPill(RoundedCornerShape(4.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    if (showFps) {
                        Text(
                            text = "${hud.fps} FPS",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hud.fps >= 40) RyonsEmerald else RyonsGold,
                            modifier = Modifier
                                .glassPill(RoundedCornerShape(4.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                // Minimal glowing Active Job tracker pill
                hud.activeJob?.let { job ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .testTag("active_job_pill")
                            .glassPill(RoundedCornerShape(4.dp), LiquidGlass.GoldGlassFill)
                            .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
                    ) {
                        Icon(Icons.Default.WorkOutline, contentDescription = "Active job", tint = RyonsGold, modifier = Modifier.size(16.dp))
                        Column(modifier = Modifier.widthIn(max = 152.dp)) {
                            Text(
                                text = "${job.type.title} (${job.stage}/${job.totalStages})",
                                style = MaterialTheme.typography.labelSmall,
                                color = RyonsGold,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = job.targetLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = RyonsIvory,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (job.workProgress > 0.01f) {
                                Spacer(Modifier.height(3.dp))
                                LinearProgressIndicator(
                                    progress = { job.workProgress.coerceIn(0f, 1f) },
                                    modifier = Modifier.width(120.dp).height(3.dp).clip(RoundedCornerShape(2.dp)),
                                    color = RyonsEmerald,
                                    trackColor = Color(0x40FFFFFF)
                                )
                            }
                        }
                        IconButton(
                            onClick = onCancelJob,
                            modifier = Modifier.testTag("cancel_job_button").size(48.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Cancel job", tint = RyonsIvory, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        // Top-Right: Cash / Level / License / Weapon Cycle + Phone & Pause
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.align(Alignment.TopEnd)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(
                    horizontalAlignment = Alignment.End,
                    modifier = Modifier
                        .glassPill(RoundedCornerShape(4.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("$${hud.cash}", style = MaterialTheme.typography.titleMedium, color = RyonsEmerald, fontWeight = FontWeight.Bold)
                        Text("LV ${hud.level}", style = MaterialTheme.typography.labelSmall, color = RyonsGold)
                        if (hud.hasGunLicense) {
                            Icon(Icons.Default.VerifiedUser, contentDescription = "Gun license active", tint = RyonsTeal, modifier = Modifier.size(14.dp))
                        }
                    }
                    Spacer(Modifier.height(3.dp))
                    LinearProgressIndicator(
                        progress = { hud.xpProgress },
                        modifier = Modifier.width(92.dp).height(3.dp).clip(RoundedCornerShape(2.dp)),
                        color = RyonsGold,
                        trackColor = Color(0x40FFFFFF)
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .testTag("hud_phone_button")
                        .size(48.dp)
                        .glassPill(CircleShape, LiquidGlass.CyanGlassRim)
                        .clickable(onClick = onOpenPhone)
                ) {
                    Icon(Icons.Default.Smartphone, contentDescription = "Phone", tint = RyonsIvory, modifier = Modifier.size(21.dp))
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .testTag("hud_pause_button")
                        .size(48.dp)
                        .glassPill(CircleShape)
                        .clickable(onClick = onPause)
                ) {
                    Icon(Icons.Default.Pause, contentDescription = "Pause", tint = RyonsIvory, modifier = Modifier.size(22.dp))
                }
            }

            // Weapon Cycle & Ammo Pill (only on foot)
            if (!hud.inVehicle) {
                val hasGun = hud.weapon != WeaponType.UNARMED
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .testTag("hud_weapon_pill")
                        .heightIn(min = 48.dp)
                        .glassPill(RoundedCornerShape(4.dp), if (hasGun) LiquidGlass.CyanGlassRim else LiquidGlass.SpecularRim)
                        .clickable(onClick = onCycleWeapon)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        if (hasGun) Icons.Default.GpsFixed else Icons.Default.SwapHoriz,
                        contentDescription = "Cycle weapon",
                        tint = if (hasGun) RyonsGold else RyonsMist,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        if (hasGun) hud.weapon.shortName else "UNARMED",
                        style = MaterialTheme.typography.labelLarge,
                        color = RyonsIvory
                    )
                    if (hasGun) {
                        Text(
                            text = if (hud.isReloading) "RLD" else "${hud.ammoInMag}/${hud.reserveAmmo}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (hud.isReloading) RyonsGold else Color(0xCCFFFFFF)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun EventToastBanner(banner: EventBanner?) {
    Box(modifier = Modifier.fillMaxSize().padding(top = 14.dp), contentAlignment = Alignment.TopCenter) {
        AnimatedVisibility(
            visible = banner != null,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it }
        ) {
            banner?.let {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .glassPill(RoundedCornerShape(4.dp), LiquidGlass.CyanGlassRim)
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(it.title.uppercase(), style = MaterialTheme.typography.labelLarge, color = RyonsGold, letterSpacing = 1.sp)
                    Text(it.message, style = MaterialTheme.typography.bodySmall, color = RyonsIvory)
                }
            }
        }
    }
}

@Composable
fun PauseOverlay(
    hud: HudSnapshot,
    currentWeather: WeatherType,
    onResume: () -> Unit,
    onOpenMap: () -> Unit,
    onOpenCharacter: () -> Unit,
    onOpenSettings: () -> Unit,
    onTimePreset: (TimePreset) -> Unit,
    onWeatherPreset: (WeatherType) -> Unit,
    onSave: () -> Unit,
    onMainMenu: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x9E060A12))
            .padding(16.dp)
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .glassPanel(RoundedCornerShape(4.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("PAUSED", style = MaterialTheme.typography.headlineMedium, color = RyonsIvory, letterSpacing = 3.sp)
                    Text(
                        text = "${hud.districtName}  ·  ${hud.jobsCompleted} jobs",
                        style = MaterialTheme.typography.bodySmall,
                        color = RyonsGold
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatChip("$${hud.cash}", RyonsEmerald)
                    StatChip("LV ${hud.level}", RyonsGold)
                    StatChip(hud.formattedTime, RyonsIvory)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                    MenuGlassButton("RESUME", Icons.Default.PlayArrow, primary = true, testTag = "pause_resume_button", onClick = onResume)
                    MenuGlassButton("CITY MAP", Icons.Default.Map, testTag = "pause_map_button", onClick = onOpenMap)
                    MenuGlassButton("CHARACTER", Icons.Default.Person, testTag = "pause_character_button", onClick = onOpenCharacter)
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                    MenuGlassButton("SETTINGS", Icons.Default.Settings, testTag = "pause_settings_button", onClick = onOpenSettings)
                    MenuGlassButton("SAVE", Icons.Default.Save, testTag = "pause_save_button", onClick = onSave)
                    MenuGlassButton("MAIN MENU", Icons.AutoMirrored.Filled.ExitToApp, testTag = "pause_menu_button", onClick = onMainMenu)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                TimePreset.entries.forEach { preset ->
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .glassPill(RoundedCornerShape(4.dp))
                            .clickable { onTimePreset(preset) }
                            .padding(horizontal = 4.dp)
                    ) {
                        Text(preset.label.uppercase(), style = MaterialTheme.typography.labelSmall, color = RyonsIvory, maxLines = 1)
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                WeatherType.entries.forEach { wx ->
                    val active = wx == currentWeather
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .testTag("weather_${wx.name.lowercase()}")
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .then(
                                if (active) Modifier.glassAccentButton(RoundedCornerShape(4.dp))
                                else Modifier.glassPill(RoundedCornerShape(4.dp))
                            )
                            .clickable { onWeatherPreset(wx) }
                            .padding(horizontal = 4.dp)
                    ) {
                        Text(
                            wx.label.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) RyonsObsidian else RyonsIvory,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatChip(label: String, color: Color) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = color,
        modifier = Modifier
            .glassPill(RoundedCornerShape(4.dp))
            .padding(horizontal = 9.dp, vertical = 5.dp)
    )
}

@Composable
fun CharacterOverlay(
    cash: Int,
    selectedOutfitId: String,
    ownedOutfits: Set<String>,
    onSelectOutfit: (OutfitStyle) -> Unit,
    onDragRotate: (dx: Float, dy: Float) -> Unit,
    onDone: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(0.52f)
                .pointerInput(Unit) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        onDragRotate(drag.x, 0f)
                    }
                }
        )

        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .widthIn(min = 310.dp, max = 380.dp)
                .padding(14.dp)
                .glassPanel(RoundedCornerShape(4.dp))
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("WARDROBE", style = MaterialTheme.typography.titleLarge, color = RyonsIvory, modifier = Modifier.weight(1f))
                Text("$$cash", style = MaterialTheme.typography.titleMedium, color = RyonsEmerald, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(12.dp))

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(OutfitStyle.ALL, key = { it.id }) { outfit ->
                    val owned = ownedOutfits.contains(outfit.id)
                    val equipped = outfit.id == selectedOutfitId
                    Column(
                        modifier = Modifier
                            .testTag("outfit_${outfit.id}")
                            .heightIn(min = 76.dp)
                            .glassPill(
                                RoundedCornerShape(4.dp),
                                if (equipped) LiquidGlass.GoldGlassFill else LiquidGlass.SpecularRim
                            )
                            .clickable { onSelectOutfit(outfit) }
                            .padding(10.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Canvas(modifier = Modifier.size(22.dp)) {
                                drawCircle(Color(outfit.jacketColor), size.minDimension * 0.48f)
                                drawCircle(Color(outfit.accentColor), size.minDimension * 0.22f, Offset(size.width * 0.72f, size.height * 0.72f))
                            }
                            Spacer(Modifier.weight(1f))
                            if (equipped) {
                                Icon(Icons.Default.Check, contentDescription = "Equipped", tint = RyonsGold, modifier = Modifier.size(16.dp))
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(outfit.name, style = MaterialTheme.typography.labelLarge, color = RyonsIvory, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = when {
                                equipped -> "EQUIPPED"
                                owned -> "OWNED"
                                else -> "$${outfit.price}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = when {
                                equipped -> RyonsGold
                                owned -> RyonsMist
                                else -> RyonsEmerald
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .testTag("character_done_button")
                    .fillMaxWidth()
                    .height(48.dp)
                    .glassAccentButton(RoundedCornerShape(4.dp))
                    .clickable(onClick = onDone)
            ) {
                Text("DONE", style = MaterialTheme.typography.labelLarge, color = RyonsObsidian, letterSpacing = 2.sp)
            }
        }
    }
}

@Composable
fun SettingsOverlay(
    settings: GameSettings,
    onGraphicsQuality: (GraphicsQuality) -> Unit,
    onShadowQuality: (ShadowQuality) -> Unit,
    onCameraSensitivity: (Float) -> Unit,
    onInvertY: (Boolean) -> Unit,
    onMasterVolume: (Float) -> Unit,
    onSfxVolume: (Float) -> Unit,
    onAmbienceVolume: (Float) -> Unit,
    onRealTimeClock: (Boolean) -> Unit,
    onShowFps: (Boolean) -> Unit,
    onResetProgress: () -> Unit,
    onClose: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x9E060A12))
            .padding(14.dp)
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth()
                .glassPanel(RoundedCornerShape(4.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("SETTINGS", style = MaterialTheme.typography.titleLarge, color = RyonsIvory, letterSpacing = 2.sp, modifier = Modifier.weight(1f))
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("settings_close_button")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close settings", tint = RyonsIvory)
                }
            }

            var tab by remember { mutableStateOf(0) }
            GameTabBar(
                tabs = listOf(
                    "GRAPHICS" to Icons.Default.Tune,
                    "CONTROLS" to Icons.Default.SportsEsports,
                    "AUDIO" to Icons.Default.VolumeUp,
                    "GAME" to Icons.Default.Save
                ),
                selected = tab,
                onSelect = { tab = it }
            )

            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().height(200.dp).verticalScroll(rememberScrollState())
            ) {
                when (tab) {
                    0 -> {
                        Text("QUALITY", style = MaterialTheme.typography.labelSmall, color = RyonsGold, letterSpacing = 1.5.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                            GraphicsQuality.entries.forEach { q ->
                                GlassSegButton(
                                    label = q.label,
                                    selected = settings.graphicsQuality == q,
                                    onClick = { onGraphicsQuality(q) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Text("SHADOWS", style = MaterialTheme.typography.labelSmall, color = RyonsGold, letterSpacing = 1.5.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                            ShadowQuality.entries.forEach { q ->
                                GlassSegButton(
                                    label = q.label,
                                    selected = settings.shadowQuality == q,
                                    onClick = { onShadowQuality(q) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        SettingToggleRow("Show FPS", settings.showFps, onShowFps)
                    }
                    1 -> {
                        SettingSliderRow("Camera sensitivity", settings.cameraSensitivity, 0.4f..2.0f, onCameraSensitivity)
                        SettingToggleRow("Invert Y", settings.invertY, onInvertY)
                    }
                    2 -> {
                        SettingSliderRow("Master", settings.masterVolume, 0f..1f, onMasterVolume)
                        SettingSliderRow("SFX", settings.sfxVolume, 0f..1f, onSfxVolume)
                        SettingSliderRow("Ambience", settings.ambienceVolume, 0f..1f, onAmbienceVolume)
                    }
                    else -> {
                        SettingToggleRow("Live Clock", settings.useRealTimeClock, onRealTimeClock)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .testTag("settings_reset_button")
                                .fillMaxWidth()
                                .height(48.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(RyonsCoral.copy(alpha = 0.22f))
                                .border(1.dp, RyonsCoral.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                                .clickable(onClick = onResetProgress)
                        ) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Reset save", tint = RyonsCoral, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("RESET SAVE", style = MaterialTheme.typography.labelLarge, color = RyonsCoral)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassSegButton(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(4.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 48.dp)
            .then(if (selected) Modifier.glassAccentButton(shape) else Modifier.glassPill(shape))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp)
    ) {
        Text(
            label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) RyonsObsidian else RyonsIvory,
            maxLines = 1
        )
    }
}

@Composable
private fun SettingToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = RyonsIvory, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = RyonsObsidian,
                checkedTrackColor = RyonsGold,
                uncheckedThumbColor = RyonsMist,
                uncheckedTrackColor = Color(0x40FFFFFF)
            )
        )
    }
}

@Composable
private fun SettingSliderRow(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = RyonsIvory, modifier = Modifier.weight(1f))
            Text(String.format(java.util.Locale.US, "%.0f%%", ((value - range.start) / (range.endInclusive - range.start)) * 100f), style = MaterialTheme.typography.labelSmall, color = RyonsTeal)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = RyonsGold,
                activeTrackColor = RyonsGold,
                inactiveTrackColor = Color(0x38FFFFFF)
            )
        )
    }
}
