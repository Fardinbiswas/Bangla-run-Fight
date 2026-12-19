package com.example.friendsfight.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.friendsfight.engine3d.CharacterAnimState
import com.example.friendsfight.engine3d.CharacterPreviewGLView
import com.example.friendsfight.game.*

@Composable
fun ShopScreen(
    initialTab: Int = 0, // 0 = Skill Upgrades, 1 = Weapon Shop
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val statsRepo = remember { PlayerStatsRepository(context) }
    val weaponRepo = remember { WeaponRepository(context) }

    var selectedTab by remember { mutableIntStateOf(initialTab) }
    var totalCoins by remember { mutableIntStateOf(statsRepo.getTotalCoins()) }
    var attributes by remember { mutableStateOf(statsRepo.getAttributes()) }
    var ownedWeapons by remember { mutableStateOf(weaponRepo.getOwnedWeaponIds()) }
    var equippedWeaponId by remember { mutableStateOf(weaponRepo.getEquippedWeaponId()) }
    var refreshCounter by remember { mutableIntStateOf(0) }

    var inspectedWeapon by remember {
        mutableStateOf(
            WeaponCatalog.findById(weaponRepo.getEquippedWeaponId()) ?: WeaponCatalog.allWeapons.first()
        )
    }
    var previewRotation by remember { mutableFloatStateOf(24f) }
    var pendingPurchase by remember { mutableStateOf<WeaponDef?>(null) }
    var pendingUpgrade by remember { mutableStateOf<Pair<WeaponDef, Int>?>(null) }
    var statusBanner by remember { mutableStateOf("") }

    val baseHero = remember {
        val id = statsRepo.getSelectedCharacterId()
        (getAllPlayableCharacters() + EnemyRoster300.bonusUnlockableHeroes).find { it.id == id }
            ?: createFardin(0f)
    }

    fun refresh() {
        totalCoins = statsRepo.getTotalCoins()
        attributes = statsRepo.getAttributes()
        ownedWeapons = weaponRepo.getOwnedWeaponIds()
        equippedWeaponId = weaponRepo.getEquippedWeaponId()
        refreshCounter++
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0F0C29), Color(0xFF282258), Color(0xFF1A1935))
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(40.dp)
                            .background(Color(0xFF1F4068), CircleShape)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                    Text(
                        text = if (selectedTab == 1) "3D WEAPON SHOP" else "SKILL UPGRADES",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color(0xFFFFD700),
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF1F4068),
                    border = BorderStroke(1.5.dp, Color(0xFFFFD700))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.MonetizationOn, contentDescription = null, tint = Color(0xFFFFD700), modifier = Modifier.size(18.dp))
                        Text(text = "$totalCoins", color = Color.White, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Mode Tabs: Skills vs Weapons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TabPill(
                    label = "CHARACTER SKILLS (7)",
                    selected = selectedTab == 0,
                    modifier = Modifier.weight(1f),
                    onClick = { selectedTab = 0; statusBanner = "" }
                )
                TabPill(
                    label = "WEAPON SHOP (${WeaponCatalog.allWeapons.size})",
                    selected = selectedTab == 1,
                    modifier = Modifier.weight(1f),
                    onClick = { selectedTab = 1; statusBanner = "" }
                )
            }

            if (statusBanner.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFF1B5E20).copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, Color(0xFF69F0AE)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = statusBanner,
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (selectedTab == 0) {
                Text(
                    text = "Upgrade Attack, Defence, Speed, Special Damage, Energy Capacity, Energy Recovery, and Health Capacity (Max Lv. 10).",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.LightGray
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(attributes, key = { it.id }) { attr ->
                        UpgradeCard(
                            attribute = attr,
                            canAfford = (totalCoins >= attr.cost) && (attr.currentLevel < attr.maxLevel),
                        ) {
                            if (statsRepo.upgradeAttribute(attr.id)) {
                                statusBanner = "${attr.name} upgraded to Lv.${attr.currentLevel + 1}!"
                                refresh()
                            }
                        }
                    }
                }
            } else {
                // Weapon Shop with Live 3D Hand-Attached Preview
                val previewLv = remember(inspectedWeapon.id, refreshCounter) {
                    val lv = weaponRepo.getWeaponLevel(inspectedWeapon.id)
                    if (lv > 0) lv else 1
                }
                val previewFighter = remember(inspectedWeapon.id, previewLv) {
                    baseHero.copy(
                        equippedWeaponId = inspectedWeapon.id,
                        equippedWeaponLevel = previewLv
                    )
                }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .pointerInput(Unit) {
                            detectHorizontalDragGestures { _, dragAmount ->
                                previewRotation += dragAmount * 0.55f
                            }
                        },
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF0E1326)),
                    border = BorderStroke(2.dp, inspectedWeapon.accentColor)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        CharacterPreviewGLView(
                            character = previewFighter,
                            rotationDegrees = previewRotation,
                            animState = CharacterAnimState.IDLE,
                            isCombatStance = true,
                            modifier = Modifier.fillMaxSize()
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.Black.copy(alpha = 0.72f),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(8.dp)
                        ) {
                            Text(
                                text = "${inspectedWeapon.name.uppercase()} • Lv.$previewLv (Drag to rotate)",
                                color = Color(0xFFFFD700),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(WeaponCatalog.allWeapons, key = { it.id }) { weapon ->
                        val owned = weapon.id in ownedWeapons
                        val lv = if (owned) weaponRepo.getWeaponLevel(weapon.id) else 0
                        val equipped = equippedWeaponId == weapon.id
                        val isInspected = inspectedWeapon.id == weapon.id
                        WeaponShopCard(
                            weapon = weapon,
                            isOwned = owned,
                            currentLevel = lv,
                            isEquipped = equipped,
                            isInspected = isInspected,
                            totalCoins = totalCoins,
                            onInspect = { inspectedWeapon = weapon },
                            onBuy = {
                                inspectedWeapon = weapon
                                pendingPurchase = weapon
                            },
                            onUpgrade = {
                                inspectedWeapon = weapon
                                pendingUpgrade = weapon to lv
                            },
                            onEquipToggle = {
                                if (equipped) {
                                    weaponRepo.equipWeapon(null)
                                    statusBanner = "Unequipped ${weapon.name}"
                                } else {
                                    weaponRepo.equipWeapon(weapon.id)
                                    statusBanner = "Equipped ${weapon.name} Lv.$lv!"
                                }
                                refresh()
                            }
                        )
                    }
                }
            }
        }

        // Purchase Confirmation Dialog
        pendingPurchase?.let { w ->
            val stats1 = w.getStatsForLevel(1)
            AlertDialog(
                onDismissRequest = { pendingPurchase = null },
                containerColor = Color(0xFF1A1E38),
                title = { Text("Purchase ${w.name}?", color = Color(0xFFFFD700), fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(w.description, color = Color.LightGray)
                        Text("Category: ${w.category.label}", color = Color.White, style = MaterialTheme.typography.bodySmall)
                        Text("Lv.1 Damage Bonus: +${stats1.damageBonus}  •  Reach: +${stats1.rangeBonus.toInt()}", color = Color(0xFF69F0AE), style = MaterialTheme.typography.bodySmall)
                        Text("Price: ${w.price} coins (Balance: $totalCoins)", color = Color(0xFFFFD700), fontWeight = FontWeight.Bold)
                    }
                },
                confirmButton = {
                    Button(
                        enabled = totalCoins >= w.price,
                        onClick = {
                            if (weaponRepo.purchaseWeapon(w.id)) {
                                statusBanner = "Purchased & unlocked ${w.name}!"
                                refresh()
                            }
                            pendingPurchase = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32))
                    ) { Text("CONFIRM BUY", fontWeight = FontWeight.Bold) }
                },
                dismissButton = {
                    TextButton(onClick = { pendingPurchase = null }) { Text("CANCEL", color = Color.LightGray) }
                }
            )
        }

        // Upgrade Confirmation Dialog
        pendingUpgrade?.let { (w, curLv) ->
            val nextLv = (curLv + 1).coerceAtMost(w.maxLevel)
            val curStats = w.getStatsForLevel(curLv)
            val nextStats = w.getStatsForLevel(nextLv)
            val cost = w.getUpgradeCost(curLv)
            AlertDialog(
                onDismissRequest = { pendingUpgrade = null },
                containerColor = Color(0xFF1A1E38),
                title = { Text("Upgrade ${w.name} → Lv.$nextLv?", color = Color(0xFFFFD700), fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Current Lv.$curLv: +${String.format("%.1f", curStats.damageBonus)} DMG, Speed ${String.format("%.2f", curStats.attackSpeedMult)}x", color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                        Text("Next Lv.$nextLv: +${String.format("%.1f", nextStats.damageBonus)} DMG, Speed ${String.format("%.2f", nextStats.attackSpeedMult)}x", color = Color(0xFF69F0AE), fontWeight = FontWeight.Bold)
                        Text("Bonus Effect: ${nextStats.effectLabel}", color = Color(0xFF80D8FF), style = MaterialTheme.typography.bodySmall)
                        Text("Upgrade Cost: $cost coins (Balance: $totalCoins)", color = Color(0xFFFFD700), fontWeight = FontWeight.Bold)
                    }
                },
                confirmButton = {
                    Button(
                        enabled = totalCoins >= cost,
                        onClick = {
                            if (weaponRepo.upgradeWeapon(w.id)) {
                                statusBanner = "${w.name} upgraded to Lv.$nextLv!"
                                refresh()
                            }
                            pendingUpgrade = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE94560))
                    ) { Text("CONFIRM UPGRADE", fontWeight = FontWeight.Bold) }
                },
                dismissButton = {
                    TextButton(onClick = { pendingUpgrade = null }) { Text("CANCEL", color = Color.LightGray) }
                }
            )
        }
    }
}

@Composable
private fun TabPill(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        modifier = modifier
            .height(42.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) Color(0xFFE94560) else Color(0xFF162040),
        border = BorderStroke(1.5.dp, if (selected) Color(0xFFFFD700) else Color.White.copy(alpha = 0.25f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

@Composable
private fun WeaponShopCard(
    weapon: WeaponDef,
    isOwned: Boolean,
    currentLevel: Int,
    isEquipped: Boolean,
    isInspected: Boolean,
    totalCoins: Int,
    onInspect: () -> Unit,
    onBuy: () -> Unit,
    onUpgrade: () -> Unit,
    onEquipToggle: () -> Unit
) {
    val shownLevel = if (isOwned) currentLevel else 1
    val curStats = weapon.getStatsForLevel(shownLevel)
    val isMax = isOwned && currentLevel >= weapon.maxLevel
    val upgradeCost = if (isOwned && !isMax) weapon.getUpgradeCost(currentLevel) else 0
    val nextStats = if (isOwned && !isMax) weapon.getStatsForLevel(currentLevel + 1) else null

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onInspect),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = if (isEquipped) Color(0xFF1A2F26) else Color(0xFF171B34)),
        border = BorderStroke(
            width = if (isInspected || isEquipped) 2.dp else 1.dp,
            color = when {
                isEquipped -> Color(0xFF69F0AE)
                isInspected -> Color(0xFFFFD700)
                else -> weapon.accentColor.copy(alpha = 0.45f)
            }
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${weapon.name} (${weapon.category.label})",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = weapon.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.LightGray
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isEquipped) Color(0xFF2E7D32) else if (isOwned) Color(0xFF1F4068) else Color(0xFF3A243B)
                ) {
                    Text(
                        text = when {
                            isEquipped -> "EQUIPPED • Lv.$currentLevel"
                            isOwned -> "OWNED • Lv.$currentLevel/${weapon.maxLevel}"
                            else -> "LOCKED"
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "DMG +${String.format("%.1f", curStats.damageBonus)}  •  SPD ${String.format("%.2f", curStats.attackSpeedMult)}x  •  Reach +${curStats.rangeBonus.toInt()}  •  ${curStats.effectLabel}",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFFFD700)
            )
            if (nextStats != null) {
                Text(
                    text = "Next Lv.${currentLevel + 1}: +${String.format("%.1f", nextStats.damageBonus)} DMG, ${String.format("%.2f", nextStats.attackSpeedMult)}x SPD (${nextStats.effectLabel})",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF80D8FF)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isOwned) {
                    val canBuy = totalCoins >= weapon.price
                    Button(
                        onClick = onBuy,
                        enabled = canBuy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF2E7D32),
                            disabledContainerColor = Color.DarkGray
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.ShoppingCart, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("BUY • ${weapon.price} COINS", fontWeight = FontWeight.Bold)
                    }
                } else {
                    Button(
                        onClick = onEquipToggle,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isEquipped) Color(0xFF455A64) else Color(0xFF0288D1)
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (isEquipped) "UNEQUIP" else "EQUIP 3D", fontWeight = FontWeight.Bold)
                    }

                    if (!isMax) {
                        val canUpgrade = totalCoins >= upgradeCost
                        Button(
                            onClick = onUpgrade,
                            enabled = canUpgrade,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFE94560),
                                disabledContainerColor = Color.DarkGray
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("UPGRADE • $upgradeCost", fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFFFD700).copy(alpha = 0.2f),
                            border = BorderStroke(1.dp, Color(0xFFFFD700))
                        ) {
                            Text(
                                text = "MAX LV.5",
                                color = Color(0xFFFFD700),
                                fontWeight = FontWeight.ExtraBold,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun UpgradeCard(
    attribute: UpgradeAttribute,
    canAfford: Boolean,
    onUpgrade: () -> Unit
) {
    val isMax = attribute.currentLevel >= attribute.maxLevel

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1a1a2e)),
        border = BorderStroke(1.dp, if (isMax) Color(0xFFFFD700) else Color(0xFFe94560).copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = attribute.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = attribute.statBonusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFFD700)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFF1f4068)
                ) {
                    Text(
                        text = "Lv. ${attribute.currentLevel} / ${attribute.maxLevel}",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = attribute.description,
                style = MaterialTheme.typography.bodySmall,
                color = Color.LightGray
            )

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isMax) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.MonetizationOn, contentDescription = null, tint = Color(0xFFFFD700), modifier = Modifier.size(16.dp))
                        Text(
                            text = "Cost: ${attribute.cost} Coins",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (canAfford) Color.White else Color.Red,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    Text(
                        text = "MAX LEVEL REACHED",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFFFD700),
                        fontWeight = FontWeight.Bold
                    )
                }

                if (!isMax) {
                    Button(
                        onClick = onUpgrade,
                        enabled = canAfford,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFe94560),
                            disabledContainerColor = Color.DarkGray
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("UPGRADE", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
