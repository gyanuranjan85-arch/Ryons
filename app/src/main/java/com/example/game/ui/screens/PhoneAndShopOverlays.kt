package com.example.game.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WorkOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.GUN_LICENSE_PRICE
import com.example.game.HudSnapshot
import com.example.game.JobType
import com.example.game.OutfitStyle
import com.example.game.PhoneModel
import com.example.game.ShopCategory
import com.example.game.VehiclePaintOption
import com.example.game.WeaponType
import com.example.game.entities.VehicleMesh
import com.example.game.ui.components.LiquidGlass
import com.example.game.ui.components.LiquidGlass.glassAccentButton
import com.example.game.ui.components.LiquidGlass.glassPanel
import com.example.game.ui.components.LiquidGlass.glassPill
import com.example.game.world.WorldLocations
import com.example.ui.theme.RyonsAmber
import com.example.ui.theme.RyonsCoral
import com.example.ui.theme.RyonsEmerald
import com.example.ui.theme.RyonsGold
import com.example.ui.theme.RyonsIvory
import com.example.ui.theme.RyonsMist
import com.example.ui.theme.RyonsObsidian
import com.example.ui.theme.RyonsTeal

private enum class PhoneTab { HOME, JOBS, DIALER, ARMORY, GARAGE, MARKET, PROFILE }

@Composable
fun InGamePhoneOverlay(
    hud: HudSnapshot,
    selectedPhoneId: String,
    ownedCars: Set<String>,
    carColors: Map<String, Int>,
    carDamage: Map<String, Int>,
    discoveredLocationsCount: Int,
    ownedWeapons: Set<String>,
    equippedWeaponId: String,
    hasGunLicense: Boolean,
    jobsCompleted: Int,
    ownedOutfitsCount: Int,
    onStartJob: (JobType) -> Unit,
    onCancelJob: () -> Unit,
    onRouteToCityHall: () -> Unit,
    onDial: (String) -> Unit,
    onBuyBoost: (name: String, price: Int, isSpeed: Boolean) -> Unit,
    onCarAction: (id: String, name: String, price: Int, meshIdx: Int) -> Unit,
    onPaintCar: (carId: String, colorHex: Int, paintName: String) -> Unit,
    onRepairCar: (carId: String) -> Unit,
    onStoreVehicle: () -> Unit,
    onWeaponAction: (WeaponType) -> Unit,
    onBuyAmmo: () -> Unit,
    onOpenMap: () -> Unit,
    onOpenWardrobe: () -> Unit,
    onClose: () -> Unit
) {
    val phone = PhoneModel.byId(selectedPhoneId)
    val accent = Color(phone.accentHex)
    var tab by remember { mutableStateOf(PhoneTab.HOME) }
    var dialDigits by remember { mutableStateOf("") }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x88050910))
            .padding(14.dp)
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 540.dp)
                .fillMaxWidth()
                .heightIn(max = 430.dp)
                .glassPanel(RoundedCornerShape(28.dp))
                .padding(14.dp)
        ) {
            // Smartphone status header
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                if (tab != PhoneTab.HOME) {
                    IconButton(onClick = { tab = PhoneTab.HOME }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = RyonsIvory)
                    }
                } else {
                    Spacer(Modifier.width(12.dp))
                }
                Text(
                    text = if (tab == PhoneTab.HOME) phone.name.uppercase() else tab.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = accent,
                    letterSpacing = 2.sp,
                    modifier = Modifier.weight(1f)
                )
                Text("$${hud.cash}", style = MaterialTheme.typography.labelLarge, color = RyonsEmerald)
                Spacer(Modifier.width(10.dp))
                Text(hud.formattedTime, style = MaterialTheme.typography.labelSmall, color = RyonsIvory)
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("phone_close_button").size(48.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close phone", tint = RyonsIvory)
                }
            }

            Spacer(Modifier.height(6.dp))

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (tab) {
                    PhoneTab.HOME -> {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize().padding(6.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth().weight(1f)) {
                                PhoneAppIcon("Jobs", Icons.Default.WorkOutline, RyonsGold, Modifier.weight(1f)) { tab = PhoneTab.JOBS }
                                PhoneAppIcon("Armory", Icons.Default.GpsFixed, RyonsCoral, Modifier.weight(1f)) { tab = PhoneTab.ARMORY }
                                PhoneAppIcon("Garage", Icons.Default.DirectionsCar, accent, Modifier.weight(1f)) { tab = PhoneTab.GARAGE }
                                PhoneAppIcon("City Hall", Icons.Default.AccountBalance, Color(0xFF7EC8FF), Modifier.weight(1f), onRouteToCityHall)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth().weight(1f)) {
                                PhoneAppIcon("Dialer", Icons.Default.Call, RyonsEmerald, Modifier.weight(1f)) { tab = PhoneTab.DIALER }
                                PhoneAppIcon("Map", Icons.Default.Map, RyonsTeal, Modifier.weight(1f), onOpenMap)
                                PhoneAppIcon("Wardrobe", Icons.Default.Checkroom, RyonsAmber, Modifier.weight(1f), onOpenWardrobe)
                                PhoneAppIcon("Profile", Icons.Default.Person, RyonsMist, Modifier.weight(1f)) { tab = PhoneTab.PROFILE }
                            }
                        }
                    }

                    PhoneTab.JOBS -> JobsGrid(
                        activeJobType = hud.activeJob?.type,
                        onStartJob = onStartJob,
                        onCancelJob = onCancelJob
                    )

                    PhoneTab.DIALER -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxSize().padding(4.dp)) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.SpaceBetween) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.fillMaxWidth().height(52.dp).glassPill(RoundedCornerShape(14.dp))
                                ) {
                                    Text(if (dialDigits.isEmpty()) "DIAL" else dialDigits, style = MaterialTheme.typography.titleLarge, color = RyonsIvory, letterSpacing = 3.sp)
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    QuickDialRow("911", "Police Interceptor") { onDial("911") }
                                    QuickDialRow("555-0100", "City Taxi") { onDial("555-0100") }
                                    QuickDialRow("555-0200", "City Clock") { onDial("555-0200") }
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                                listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("DEL", "0", "CALL")).forEach { row ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                        row.forEach { key ->
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                                    .then(if (key == "CALL") Modifier.glassAccentButton(RoundedCornerShape(12.dp)) else Modifier.glassPill(RoundedCornerShape(12.dp)))
                                                    .clickable {
                                                        when (key) {
                                                            "DEL" -> if (dialDigits.isNotEmpty()) dialDigits = dialDigits.dropLast(1)
                                                            "CALL" -> onDial(dialDigits)
                                                            else -> if (dialDigits.length < 10) dialDigits += key
                                                        }
                                                    }
                                            ) {
                                                when (key) {
                                                    "DEL" -> Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Delete", tint = RyonsIvory, modifier = Modifier.size(18.dp))
                                                    "CALL" -> Icon(Icons.Default.Call, contentDescription = "Call", tint = RyonsObsidian, modifier = Modifier.size(20.dp))
                                                    else -> Text(key, style = MaterialTheme.typography.titleMedium, color = RyonsIvory)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    PhoneTab.ARMORY -> ArmoryGrid(
                        ownedWeapons = ownedWeapons,
                        equippedWeaponId = equippedWeaponId,
                        hasGunLicense = hasGunLicense,
                        onWeaponAction = onWeaponAction,
                        onBuyAmmo = onBuyAmmo,
                        onRouteToCityHall = onRouteToCityHall
                    )

                    PhoneTab.GARAGE -> GarageGrid(
                        ownedCars = ownedCars,
                        carColors = carColors,
                        carDamage = carDamage,
                        inVehicle = hud.inVehicle,
                        onCarAction = onCarAction,
                        onPaintCar = onPaintCar,
                        onRepairCar = onRepairCar,
                        onStoreVehicle = onStoreVehicle
                    )

                    PhoneTab.MARKET -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize().padding(8.dp)) {
                            MarketCard("Energy Drink", "Speed 30s", 40, RyonsAmber, Modifier.weight(1f)) { onBuyBoost("Energy Drink", 40, true) }
                            MarketCard("Espresso Shot", "Full Stamina", 25, RyonsEmerald, Modifier.weight(1f)) { onBuyBoost("Espresso Shot", 25, false) }
                        }
                    }

                    PhoneTab.PROFILE -> {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize().padding(6.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                ProfileStatCard("LEVEL", "${hud.level}", RyonsGold, Modifier.weight(1f))
                                ProfileStatCard("JOBS", "$jobsCompleted", RyonsEmerald, Modifier.weight(1f))
                                ProfileStatCard("FLEET", "${ownedCars.size}/${VehicleMesh.VehicleType.entries.size}", RyonsTeal, Modifier.weight(1f))
                                ProfileStatCard("PLACES", "$discoveredLocationsCount/${WorldLocations.ALL.size}", RyonsAmber, Modifier.weight(1f))
                                ProfileStatCard("GUNS", "${(ownedWeapons.size - 1).coerceAtLeast(0)}/5", RyonsCoral, Modifier.weight(1f))
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .glassPill(RoundedCornerShape(14.dp), if (hasGunLicense) LiquidGlass.CyanGlassRim else LiquidGlass.SpecularRim)
                                    .clickable(onClick = onRouteToCityHall)
                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                            ) {
                                Icon(
                                    if (hasGunLicense) Icons.Default.VerifiedUser else Icons.Default.Lock,
                                    contentDescription = "License status",
                                    tint = if (hasGunLicense) RyonsTeal else RyonsGold,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = if (hasGunLicense) "Firearm License: Active" else "Firearm License: Required (City Hall · $$GUN_LICENSE_PRICE)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = RyonsIvory,
                                    modifier = Modifier.weight(1f)
                                )
                                if (!hasGunLicense) {
                                    Icon(Icons.Default.Navigation, contentDescription = "Route", tint = RyonsGold, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun JobsGrid(
    activeJobType: JobType?,
    onStartJob: (JobType) -> Unit,
    onCancelJob: () -> Unit
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize().padding(2.dp)
    ) {
        items(JobType.entries, key = { it.id }) { job ->
            val isActive = job == activeJobType
            val accent = Color(job.accentHex)
            Column(
                verticalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .testTag("job_card_${job.id}")
                    .heightIn(min = 82.dp)
                    .glassPill(RoundedCornerShape(14.dp), if (isActive) LiquidGlass.GoldGlassFill else LiquidGlass.SpecularRim)
                    .clickable { if (isActive) onCancelJob() else onStartJob(job) }
                    .padding(11.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(job.title, style = MaterialTheme.typography.labelLarge, color = RyonsIvory, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text("+$${job.pay}", style = MaterialTheme.typography.labelMedium, color = RyonsEmerald, fontWeight = FontWeight.Bold)
                }
                Text(job.shortHint, style = MaterialTheme.typography.labelSmall, color = RyonsMist, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 10.sp)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(job.buildingName, style = MaterialTheme.typography.labelSmall, color = accent, fontSize = 10.sp, modifier = Modifier.weight(1f))
                    Text(
                        text = if (isActive) "CANCEL" else "START",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isActive) RyonsCoral else RyonsGold,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun PhoneAppIcon(title: String, icon: ImageVector, tint: Color, modifier: Modifier, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .testTag("phone_app_${title.lowercase().replace(" ", "_")}")
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0x66111B2D))
            .border(1.dp, LiquidGlass.SpecularRim, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp)
    ) {
        Icon(icon, contentDescription = title, tint = tint, modifier = Modifier.size(28.dp))
        Spacer(Modifier.height(6.dp))
        Text(title, style = MaterialTheme.typography.labelMedium, color = RyonsIvory, maxLines = 1)
    }
}

@Composable
private fun QuickDialRow(num: String, label: String, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .glassPill(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp)
    ) {
        Text(num, style = MaterialTheme.typography.labelLarge, color = RyonsGold, modifier = Modifier.width(74.dp))
        Text(label, style = MaterialTheme.typography.bodySmall, color = RyonsIvory, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ProfileStatCard(title: String, value: String, color: Color, modifier: Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier.height(98.dp).glassPill(RoundedCornerShape(16.dp))
    ) {
        Text(value, style = MaterialTheme.typography.headlineMedium, color = color, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(title, style = MaterialTheme.typography.labelSmall, color = RyonsMist, letterSpacing = 1.sp)
    }
}

@Composable
private fun MarketCard(title: String, stat: String, price: Int, accent: Color, modifier: Modifier, onClick: () -> Unit) {
    Column(
        verticalArrangement = Arrangement.SpaceBetween,
        modifier = modifier
            .height(132.dp)
            .glassPill(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Bolt, contentDescription = title, tint = accent, modifier = Modifier.size(22.dp))
            Spacer(Modifier.weight(1f))
            Text("$$price", style = MaterialTheme.typography.titleMedium, color = RyonsEmerald, fontWeight = FontWeight.Bold)
        }
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium, color = RyonsIvory)
            Text(stat, style = MaterialTheme.typography.labelSmall, color = accent)
        }
    }
}

@Composable
private fun ArmoryGrid(
    ownedWeapons: Set<String>,
    equippedWeaponId: String,
    hasGunLicense: Boolean,
    onWeaponAction: (WeaponType) -> Unit,
    onBuyAmmo: () -> Unit,
    onRouteToCityHall: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
        if (!hasGunLicense) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .testTag("route_city_hall_banner")
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .glassPill(RoundedCornerShape(14.dp), LiquidGlass.GoldGlassFill)
                    .clickable(onClick = onRouteToCityHall)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Default.Lock, contentDescription = "License required", tint = RyonsGold, modifier = Modifier.size(18.dp))
                Text(
                    "Gun License required — Buy at City Hall ($$GUN_LICENSE_PRICE)",
                    style = MaterialTheme.typography.labelMedium,
                    color = RyonsIvory,
                    modifier = Modifier.weight(1f)
                )
                Icon(Icons.Default.Navigation, contentDescription = "GPS Route", tint = RyonsGold, modifier = Modifier.size(18.dp))
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
            items(WeaponType.SHOP_LIST, key = { it.id }) { weapon ->
                val owned = ownedWeapons.contains(weapon.id)
                val equipped = equippedWeaponId == weapon.id
                val locked = !owned && !hasGunLicense
                Column(
                    modifier = Modifier
                        .testTag("weapon_${weapon.id}")
                        .heightIn(min = 72.dp)
                        .glassPill(
                            RoundedCornerShape(14.dp),
                            if (equipped) LiquidGlass.GoldGlassFill else LiquidGlass.CyanGlassRim
                        )
                        .clickable { onWeaponAction(weapon) }
                        .padding(10.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(weapon.shortName, style = MaterialTheme.typography.labelSmall, color = if (locked) RyonsMist else RyonsGold, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = when {
                                equipped -> "EQUIPPED"
                                owned -> "EQUIP"
                                locked -> "LICENSE"
                                else -> "$${weapon.price}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = when {
                                equipped -> RyonsGold
                                owned -> RyonsMist
                                locked -> RyonsCoral
                                else -> RyonsEmerald
                            }
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(weapon.displayName, style = MaterialTheme.typography.titleSmall, color = if (locked) RyonsMist else RyonsIvory, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("DMG ${weapon.damage.toInt()}  MAG ${weapon.magSize}", style = MaterialTheme.typography.labelSmall, color = RyonsMist, fontSize = 10.sp)
                }
            }
            item {
                Column(
                    modifier = Modifier
                        .testTag("buy_ammo_button")
                        .heightIn(min = 72.dp)
                        .glassAccentButton(RoundedCornerShape(14.dp))
                        .clickable(onClick = onBuyAmmo)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("AMMO", style = MaterialTheme.typography.labelSmall, color = RyonsObsidian, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        Text("$120", style = MaterialTheme.typography.labelMedium, color = RyonsObsidian, fontWeight = FontWeight.Bold)
                    }
                    Text("Full Refill", style = MaterialTheme.typography.titleSmall, color = RyonsObsidian)
                    Text("All Firearms", style = MaterialTheme.typography.labelSmall, color = Color(0xCC0A0F17), fontSize = 10.sp)
                }
            }
        }
    }
}

@Composable
private fun GarageGrid(
    ownedCars: Set<String>,
    carColors: Map<String, Int>,
    carDamage: Map<String, Int>,
    inVehicle: Boolean,
    onCarAction: (id: String, name: String, price: Int, meshIdx: Int) -> Unit,
    onPaintCar: (carId: String, colorHex: Int, paintName: String) -> Unit,
    onRepairCar: (carId: String) -> Unit,
    onStoreVehicle: () -> Unit
) {
    val fleet = VehicleMesh.VehicleType.entries
    var selectedIdx by remember { mutableStateOf(0) }
    val selected = fleet.getOrElse(selectedIdx) { fleet.first() }
    val selOwned = ownedCars.contains(selected.vehicleId)
    val selDmg = carDamage[selected.vehicleId] ?: 0
    val selHealth = (100 - selDmg).coerceIn(15, 100)
    val selColor = carColors[selected.vehicleId]?.let { Color(it) } ?: when (selected) {
        VehicleMesh.VehicleType.HYPERCAR -> Color(0xFFDDA63A)
        VehicleMesh.VehicleType.SUPERCAR -> Color(0xFF21523E)
        VehicleMesh.VehicleType.OFFROAD_4X4 -> Color(0xFFA62426)
        VehicleMesh.VehicleType.SPORT_SEDAN -> Color(0xFF1E4478)
        VehicleMesh.VehicleType.LUXURY_SUV -> Color(0xFF333A44)
        VehicleMesh.VehicleType.TAXI -> Color(0xFFE6AC32)
        VehicleMesh.VehicleType.AMBULANCE -> Color(0xFFF2F4F8)
        else -> Color(0xFFC8CFD8)
    }

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
        // Left: 12-vehicle scrollable list
        LazyVerticalGrid(
            columns = GridCells.Fixed(1),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(0.95f).fillMaxSize()
        ) {
            items(fleet.size) { idx ->
                val v = fleet[idx]
                val owned = ownedCars.contains(v.vehicleId)
                val isSel = idx == selectedIdx
                val dotCol = carColors[v.vehicleId]?.let { Color(it) } ?: if (owned) RyonsGold else RyonsMist
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .testTag("car_${v.vehicleId}")
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .glassPill(
                            RoundedCornerShape(12.dp),
                            if (isSel) LiquidGlass.GoldGlassFill else if (owned) LiquidGlass.CyanGlassRim else LiquidGlass.SpecularRim
                        )
                        .clickable { selectedIdx = idx }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Canvas(modifier = Modifier.size(12.dp)) {
                        drawCircle(dotCol, size.minDimension * 0.48f, Offset(size.width * 0.5f, size.height * 0.5f))
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(v.displayName, style = MaterialTheme.typography.labelLarge, color = RyonsIvory, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(v.categoryLabel, style = MaterialTheme.typography.labelSmall, color = RyonsMist, fontSize = 9.sp, maxLines = 1)
                    }
                    Text(
                        text = if (owned) "OWN" else "$${v.price}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (owned) RyonsGold else RyonsEmerald,
                        fontSize = 10.sp
                    )
                }
            }
        }

        // Right: Inspector with Specs, Paint Swatches, Repair, Store & Spawn/Buy
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .weight(1.2f)
                .fillMaxSize()
                .glassPill(RoundedCornerShape(16.dp), LiquidGlass.CyanGlassRim)
                .padding(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(selected.displayName, style = MaterialTheme.typography.titleMedium, color = RyonsIvory, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(selected.categoryLabel, style = MaterialTheme.typography.labelSmall, color = RyonsGold, fontSize = 10.sp)
                }
                Text(
                    text = "$selHealth% HP",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selHealth >= 65) RyonsEmerald else if (selHealth >= 35) RyonsGold else RyonsCoral,
                    fontWeight = FontWeight.Bold
                )
            }

            // Vehicle physics ratings
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SpecBar("SPEED", selected.speedRating(), RyonsGold)
                SpecBar("ACCEL", selected.accelRating(), RyonsTeal)
                SpecBar("GRIP", selected.gripRating(), RyonsEmerald)
                SpecBar("OFF-RD", selected.offroadRating(), RyonsAmber)
            }

            // 8 metallic paint swatches
            if (selOwned) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("PAINT $100", style = MaterialTheme.typography.labelSmall, color = RyonsMist, fontSize = 9.sp)
                    Spacer(Modifier.weight(1f))
                    VehiclePaintOption.ALL.take(8).forEach { paint ->
                        val active = (carColors[selected.vehicleId] == paint.hex)
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color(paint.hex))
                                .border(if (active) 2.dp else 1.dp, if (active) Color.White else Color(0x66FFFFFF), CircleShape)
                                .clickable { onPaintCar(selected.vehicleId, paint.hex, paint.name) }
                        )
                    }
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(selColor).border(1.dp, Color.White, CircleShape))
                    Text("Buy to unlock paint & repair", style = MaterialTheme.typography.labelSmall, color = RyonsMist, fontSize = 10.sp)
                }
            }

            Spacer(Modifier.weight(1f))

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .testTag("garage_primary_action")
                        .weight(1.3f)
                        .height(48.dp)
                        .glassAccentButton(RoundedCornerShape(12.dp))
                        .clickable { onCarAction(selected.vehicleId, selected.displayName, selected.price, selectedIdx) }
                ) {
                    Text(
                        text = if (selOwned) "SPAWN" else "BUY $${selected.price}",
                        style = MaterialTheme.typography.labelMedium,
                        color = RyonsObsidian,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (selOwned && selDmg > 0) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .testTag("garage_repair_button")
                            .weight(1f)
                            .height(48.dp)
                            .glassPill(RoundedCornerShape(12.dp), LiquidGlass.CyanGlassRim)
                            .clickable { onRepairCar(selected.vehicleId) }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Default.Build, contentDescription = "Repair", tint = RyonsTeal, modifier = Modifier.size(15.dp))
                            Text("$150", style = MaterialTheme.typography.labelSmall, color = RyonsIvory)
                        }
                    }
                }
                if (inVehicle) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .testTag("garage_store_button")
                            .weight(0.9f)
                            .height(48.dp)
                            .glassPill(RoundedCornerShape(12.dp))
                            .clickable(onClick = onStoreVehicle)
                    ) {
                        Text("STORE", style = MaterialTheme.typography.labelSmall, color = RyonsIvory)
                    }
                }
            }
        }
    }
}

@Composable
private fun SpecBar(label: String, value: Float, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = RyonsMist, fontSize = 9.sp, modifier = Modifier.width(42.dp))
        LinearProgressIndicator(
            progress = { value.coerceIn(0.05f, 1f) },
            modifier = Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp)),
            color = color,
            trackColor = Color(0x30FFFFFF)
        )
    }
}

@Composable
fun ShopOverlay(
    category: ShopCategory,
    cash: Int,
    selectedOutfitId: String,
    ownedOutfits: Set<String>,
    selectedPhoneId: String,
    ownedPhones: Set<String>,
    ownedCars: Set<String>,
    carColors: Map<String, Int>,
    carDamage: Map<String, Int>,
    inVehicle: Boolean,
    ownedWeapons: Set<String>,
    equippedWeaponId: String,
    hasGunLicense: Boolean,
    jobsCompleted: Int,
    onBuyLicense: () -> Unit,
    onStartJob: (JobType) -> Unit,
    onRouteToCityHall: () -> Unit,
    onBuyOutfit: (OutfitStyle) -> Unit,
    onBuyPhone: (PhoneModel) -> Unit,
    onBuyBoost: (name: String, price: Int, isSpeed: Boolean) -> Unit,
    onCarAction: (id: String, name: String, price: Int, meshIdx: Int) -> Unit,
    onPaintCar: (carId: String, colorHex: Int, paintName: String) -> Unit,
    onRepairCar: (carId: String) -> Unit,
    onStoreVehicle: () -> Unit,
    onWeaponAction: (WeaponType) -> Unit,
    onBuyAmmo: () -> Unit,
    onClose: () -> Unit
) {
    val icon = when (category) {
        ShopCategory.CLOTHES -> Icons.Default.Checkroom
        ShopCategory.PHONES -> Icons.Default.Smartphone
        ShopCategory.MARKET -> Icons.Default.Storefront
        ShopCategory.CAFE -> Icons.Default.LocalCafe
        ShopCategory.GARAGE -> Icons.Default.DirectionsCar
        ShopCategory.ARMORY -> Icons.Default.GpsFixed
        ShopCategory.CITY_HALL -> Icons.Default.AccountBalance
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x96060A12))
            .padding(14.dp)
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 580.dp)
                .fillMaxWidth()
                .heightIn(max = 420.dp)
                .glassPanel(RoundedCornerShape(24.dp))
                .padding(18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Icon(icon, contentDescription = category.title, tint = RyonsGold, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(10.dp))
                Text(category.title.uppercase(), style = MaterialTheme.typography.titleLarge, color = RyonsIvory, letterSpacing = 2.sp, modifier = Modifier.weight(1f))
                Text("$$cash", style = MaterialTheme.typography.titleMedium, color = RyonsEmerald, fontWeight = FontWeight.Bold)
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("shop_close_button").size(48.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close shop", tint = RyonsIvory)
                }
            }

            Spacer(Modifier.height(10.dp))

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (category) {
                    ShopCategory.CLOTHES -> LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(OutfitStyle.ALL, key = { it.id }) { outfit ->
                            val owned = ownedOutfits.contains(outfit.id)
                            val eq = outfit.id == selectedOutfitId
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .heightIn(min = 58.dp)
                                    .glassPill(RoundedCornerShape(14.dp), if (eq) LiquidGlass.GoldGlassFill else LiquidGlass.SpecularRim)
                                    .clickable { onBuyOutfit(outfit) }
                                    .padding(12.dp)
                            ) {
                                Canvas(modifier = Modifier.size(20.dp)) {
                                    drawCircle(Color(outfit.jacketColor), size.minDimension * 0.48f)
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(outfit.name, style = MaterialTheme.typography.labelLarge, color = RyonsIvory, maxLines = 1)
                                    Text(
                                        if (eq) "EQUIPPED" else if (owned) "OWNED" else "$${outfit.price}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (eq) RyonsGold else if (owned) RyonsMist else RyonsEmerald
                                    )
                                }
                            }
                        }
                    }

                    ShopCategory.PHONES -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        PhoneModel.ALL.forEach { phone ->
                            val owned = ownedPhones.contains(phone.id)
                            val eq = phone.id == selectedPhoneId
                            Column(
                                verticalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(136.dp)
                                    .glassPill(RoundedCornerShape(16.dp), if (eq) LiquidGlass.GoldGlassFill else LiquidGlass.SpecularRim)
                                    .clickable { onBuyPhone(phone) }
                                    .padding(14.dp)
                            ) {
                                Icon(Icons.Default.Smartphone, contentDescription = phone.name, tint = Color(phone.accentHex), modifier = Modifier.size(24.dp))
                                Column {
                                    Text(phone.name, style = MaterialTheme.typography.titleMedium, color = RyonsIvory)
                                    Text("+${phone.cashBonusPct}% Cash", style = MaterialTheme.typography.labelSmall, color = Color(phone.accentHex))
                                    Text(
                                        if (eq) "EQUIPPED" else if (owned) "OWNED" else "$${phone.price}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (eq) RyonsGold else if (owned) RyonsMist else RyonsEmerald
                                    )
                                }
                            }
                        }
                    }

                    ShopCategory.MARKET -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        MarketCard("Speed Drink", "Speed 30s", 40, RyonsAmber, Modifier.weight(1f)) { onBuyBoost("Speed Drink", 40, true) }
                        MarketCard("Recovery Pack", "Full Stamina", 25, RyonsEmerald, Modifier.weight(1f)) { onBuyBoost("Recovery Pack", 25, false) }
                    }

                    ShopCategory.CAFE -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        MarketCard("Double Espresso", "Speed 30s", 22, RyonsAmber, Modifier.weight(1f)) { onBuyBoost("Double Espresso", 22, true) }
                        MarketCard("Barista Shift", "Earn +$110", 0, RyonsEmerald, Modifier.weight(1f)) { onStartJob(JobType.BARISTA) }
                    }

                    ShopCategory.GARAGE -> GarageGrid(
                        ownedCars = ownedCars,
                        carColors = carColors,
                        carDamage = carDamage,
                        inVehicle = inVehicle,
                        onCarAction = onCarAction,
                        onPaintCar = onPaintCar,
                        onRepairCar = onRepairCar,
                        onStoreVehicle = onStoreVehicle
                    )

                    ShopCategory.ARMORY -> ArmoryGrid(
                        ownedWeapons = ownedWeapons,
                        equippedWeaponId = equippedWeaponId,
                        hasGunLicense = hasGunLicense,
                        onWeaponAction = onWeaponAction,
                        onBuyAmmo = onBuyAmmo,
                        onRouteToCityHall = onRouteToCityHall
                    )

                    ShopCategory.CITY_HALL -> Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(
                                verticalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .testTag("buy_gun_license_button")
                                    .weight(1f)
                                    .height(144.dp)
                                    .then(
                                        if (hasGunLicense) Modifier.glassPill(RoundedCornerShape(18.dp), LiquidGlass.CyanGlassRim)
                                        else Modifier.glassAccentButton(RoundedCornerShape(18.dp))
                                    )
                                    .clickable(onClick = onBuyLicense)
                                    .padding(14.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                    Icon(
                                        Icons.Default.VerifiedUser,
                                        contentDescription = "Gun License",
                                        tint = if (hasGunLicense) RyonsTeal else RyonsObsidian,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(Modifier.weight(1f))
                                    Text(
                                        text = if (hasGunLicense) "ISSUED" else "$$GUN_LICENSE_PRICE",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (hasGunLicense) RyonsTeal else RyonsObsidian,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Column {
                                    Text(
                                        "Gun License",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (hasGunLicense) RyonsIvory else RyonsObsidian
                                    )
                                    Text(
                                        if (hasGunLicense) "Unlocks Armory" else "Required for firearms",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (hasGunLicense) RyonsMist else Color(0xCC0A0F17)
                                    )
                                }
                            }

                            Column(
                                verticalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .testTag("city_hall_security_job")
                                    .weight(1f)
                                    .height(144.dp)
                                    .glassPill(RoundedCornerShape(18.dp), LiquidGlass.GoldGlassFill)
                                    .clickable { onStartJob(JobType.SECURITY) }
                                    .padding(14.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                    Icon(Icons.Default.WorkOutline, contentDescription = "Security Job", tint = RyonsGold, modifier = Modifier.size(24.dp))
                                    Spacer(Modifier.weight(1f))
                                    Text("+$260", style = MaterialTheme.typography.titleMedium, color = RyonsEmerald, fontWeight = FontWeight.Bold)
                                }
                                Column {
                                    Text("Security Patrol", style = MaterialTheme.typography.titleMedium, color = RyonsIvory)
                                    Text("Clear 3 patrol points", style = MaterialTheme.typography.labelSmall, color = RyonsGold)
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            ProfileStatCard("JOBS DONE", "$jobsCompleted", RyonsEmerald, Modifier.weight(1f))
                            ProfileStatCard("LICENSE", if (hasGunLicense) "ACTIVE" else "NONE", if (hasGunLicense) RyonsTeal else RyonsCoral, Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}
