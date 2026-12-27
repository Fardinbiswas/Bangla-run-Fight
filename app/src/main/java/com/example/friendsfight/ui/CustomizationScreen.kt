package com.example.friendsfight.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.friendsfight.R
import com.example.friendsfight.engine3d.CharacterAnimState
import com.example.friendsfight.engine3d.CharacterPreviewGLView
import com.example.friendsfight.game.*

/**
 * Full Bengali Character Customization Menu with interactive 3D rotatable preview,
 * 4 Hero/Villain Factions (31 original 3D suits with helmets, capes, visors, horns, shields & auras),
 * and showcase artwork banners. Preserves the original character's identity & multiplayer compatibility!
 */
@Composable
fun CustomizationScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val statsRepo = remember { PlayerStatsRepository(context) }
    val customRepo = remember { CustomizationRepository(context) }

    var activeCategory by remember { mutableStateOf(CustomCategory.SUIT) }
    var activeFaction by remember { mutableStateOf<SuitFaction?>(SuitFaction.COSMIC_HERO) }
    var outfit by remember { mutableStateOf(customRepo.getOutfit()) }
    var unlockedIds by remember { mutableStateOf(customRepo.getUnlockedIds()) }
    var coins by remember { mutableIntStateOf(customRepo.getTotalCoins()) }
    var rotation by remember { mutableFloatStateOf(16f) }
    var statusMsg by remember { mutableStateOf("") }
    var pendingBuyItem by remember { mutableStateOf<CustomItemDef?>(null) }

    val baseHero = remember {
        val id = statsRepo.getSelectedCharacterId()
        (getAllPlayableCharacters() + EnemyRoster300.bonusUnlockableHeroes).find { it.id == id }
            ?: createFardin(0f)
    }
    val previewHero = remember(baseHero, outfit) {
        CustomizationRepository.applyOutfitToFighter(baseHero, outfit)
    }

    fun refresh() {
        outfit = customRepo.getOutfit()
        unlockedIds = customRepo.getUnlockedIds()
        coins = customRepo.getTotalCoins()
    }

    pendingBuyItem?.let { item ->
        AlertDialog(
            onDismissRequest = { pendingBuyItem = null },
            containerColor = Color(0xFF132238),
            title = { Text("Confirm Purchase", color = Color(0xFFFFD700), fontWeight = FontWeight.Black) },
            text = {
                Text(
                    "Buy ${item.nameBn} for ${item.price} coins?\nShared on your same hero in BOTH Fight Mode & Run Mode.",
                    color = Color.White
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (customRepo.purchaseItem(item.id)) {
                            statusMsg = "${item.nameBn} কেনা ও পরা হয়েছে!"
                        } else {
                            statusMsg = "পর্যাপ্ত কয়েন নেই (${item.price} প্রয়োজন)"
                        }
                        pendingBuyItem = null
                        refresh()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32))
                ) { Text("BUY & EQUIP", color = Color.White, fontWeight = FontWeight.Black) }
            },
            dismissButton = {
                TextButton(onClick = { pendingBuyItem = null }) { Text("CANCEL", color = Color.LightGray) }
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF0D1B2A), Color(0xFF1B263B), Color(0xFF284B63))))
    ) {
        Column(
            modifier = Modifier.fillMaxSize().systemBarsPadding().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            // Header
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(onClick = onBack, modifier = Modifier.size(38.dp).background(Color(0xFF1F4068), CircleShape)) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                    Column {
                        Text("পোশাক ও কাস্টমাইজেশন", color = Color(0xFFFFD700), fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
                        Text("${baseHero.name} • 31 Original 3D Suits • Shared Run/Fight", color = Color(0xFF80D8FF), fontSize = 10.sp)
                    }
                }
                Surface(shape = RoundedCornerShape(14.dp), color = Color(0xAA0A1624), border = BorderStroke(1.2.dp, Color(0xFFFFD700))) {
                    Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.MonetizationOn, contentDescription = null, tint = Color(0xFFFFD700), modifier = Modifier.size(16.dp))
                        Text("$coins", color = Color.White, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            // Live 3D Rotatable Preview Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .background(Color(0xFF0A1424), RoundedCornerShape(18.dp))
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures { _, drag -> rotation = (rotation + drag * 0.6f) % 360f }
                    }
            ) {
                CharacterPreviewGLView(
                    character = previewHero,
                    rotationDegrees = rotation,
                    animState = CharacterAnimState.IDLE,
                    outfit = outfit,
                    modifier = Modifier.fillMaxSize()
                )
                Text(
                    text = "ড্র্যাগ করে ৩ডি দেখুন",
                    color = Color.White.copy(alpha = 0.72f),
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp)
                )
            }

            if (statusMsg.isNotEmpty()) {
                Surface(shape = RoundedCornerShape(10.dp), color = Color(0xCC1B5E20), border = BorderStroke(1.dp, Color(0xFF69F0AE))) {
                    Text(statusMsg, color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                }
            }

            // Category Pills
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(CustomCategory.entries) { cat ->
                    val selected = activeCategory == cat
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) Color(0xFFFFB300) else Color(0xFF132238),
                        border = BorderStroke(1.dp, if (selected) Color.White else Color.White.copy(alpha = 0.25f)),
                        modifier = Modifier.clickable { activeCategory = cat }
                    ) {
                        Text(
                            text = cat.labelBn,
                            color = if (selected) Color.Black else Color.White,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Faction Filter Tabs + Generated Showcase Banner when viewing SUIT category!
            if (activeCategory == CustomCategory.SUIT) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        val allSel = activeFaction == null
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (allSel) Color(0xFF69F0AE) else Color(0xFF1A2A42),
                            modifier = Modifier.clickable { activeFaction = null }
                        ) {
                            Text("All (31)", color = if (allSel) Color.Black else Color.White, fontSize = 10.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                        }
                    }
                    items(SuitFaction.entries) { fac ->
                        val sel = activeFaction == fac
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (sel) Color(fac.accentHex) else Color(0xFF1A2A42),
                            border = BorderStroke(1.dp, if (sel) Color.White else Color.Transparent),
                            modifier = Modifier.clickable { activeFaction = fac }
                        ) {
                            Text(fac.label, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                        }
                    }
                }
            }

            val equippedId = when (activeCategory) {
                CustomCategory.SUIT -> outfit.suitId
                CustomCategory.SHIRT -> outfit.shirtId
                CustomCategory.PANTS -> outfit.pantsId
                CustomCategory.SHOES -> outfit.shoesId
                CustomCategory.CAP -> outfit.capId
                CustomCategory.WATCH -> outfit.watchId
                CustomCategory.ACCESSORY -> outfit.accessoryId
            }

            val displayedItems = remember(activeCategory, activeFaction) {
                if (activeCategory == CustomCategory.SUIT) CustomizationCatalog.suitsFor(activeFaction)
                else CustomizationCatalog.itemsFor(activeCategory)
            }

            LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (activeCategory == CustomCategory.SUIT) {
                    val bannerRes = when (activeFaction) {
                        SuitFaction.GUARDIAN_HERO -> R.drawable.suit_banner_guardian_heroes
                        SuitFaction.CHAOS_VILLAIN, SuitFaction.GALACTIC_VILLAIN -> R.drawable.suit_banner_chaos_villains
                        else -> R.drawable.suit_banner_cosmic_heroes
                    }
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(104.dp)
                                .clip(RoundedCornerShape(14.dp))
                        ) {
                            Image(
                                painter = painterResource(id = bannerRes),
                                contentDescription = "Original Costume Lineup Preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Surface(
                                color = Color.Black.copy(alpha = 0.56f),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.align(Alignment.BottomStart).padding(6.dp)
                            ) {
                                Text(
                                    text = "Concept Art • Live 3D Suit Renders Above",
                                    color = Color(0xFFFFEB3B),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (equippedId == null) Color(0xFF1B5E20) else Color(0xFF132238),
                        border = BorderStroke(1.dp, if (equippedId == null) Color(0xFF69F0AE) else Color.White.copy(alpha = 0.2f)),
                        modifier = Modifier.fillMaxWidth().clickable {
                            customRepo.equipItem(activeCategory, null)
                            statusMsg = "ডিফল্ট ${activeCategory.labelBn} সেট করা হয়েছে"
                            refresh()
                        }
                    ) {
                        Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("আসল ডিফল্ট (${activeCategory.labelBn})", color = Color.White, fontWeight = FontWeight.Bold)
                            Text(if (equippedId == null) "EQUIPPED ✓" else "USE", color = Color(0xFF69F0AE), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
                items(displayedItems) { itemDef ->
                    val unlocked = itemDef.id in unlockedIds
                    val isEq = equippedId == itemDef.id
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF101C2C),
                        border = BorderStroke(1.5.dp, if (isEq) Color(0xFF69F0AE) else if (itemDef.isRare) Color(0xFFFFD700) else Color(0xFF3949AB))
                    ) {
                        Row(modifier = Modifier.fillMaxWidth().padding(11.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .background(Brush.linearGradient(listOf(Color(itemDef.colorArgb), Color(itemDef.accentArgb))), CircleShape)
                                )
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Text(itemDef.nameBn, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        if (itemDef.isRare) {
                                            Text("★", color = Color(0xFFFFD700), fontSize = 12.sp, fontWeight = FontWeight.Black)
                                        }
                                    }
                                    val traits = itemDef.suitStyle?.let { st ->
                                        buildList {
                                            if (st.hasFullMask) add("Mask")
                                            if (st.hasCape) add("Cape")
                                            if (st.hasHorns) add("Horns")
                                            if (st.hasBackShield) add("Shield")
                                            if (st.hasChestReactor) add("Core")
                                            if (st.hasEnergyRingAura) add("Aura")
                                        }.joinToString("•")
                                    } ?: ""
                                    Text(
                                        text = if (unlocked) ("আনলকড" + if (traits.isNotEmpty()) " • $traits" else "")
                                        else "${itemDef.price} কয়েন" + if (traits.isNotEmpty()) " • $traits" else "",
                                        color = if (unlocked) Color(0xFF69F0AE) else Color(0xFFFFE082),
                                        fontSize = 10.sp
                                    )
                                }
                            }
                            Button(
                                onClick = {
                                    if (isEq) {
                                        customRepo.equipItem(activeCategory, null)
                                        statusMsg = "${itemDef.nameBn} খোলা হয়েছে"
                                    } else if (unlocked) {
                                        customRepo.equipItem(activeCategory, itemDef.id)
                                        statusMsg = "${itemDef.nameBn} পরা হয়েছে!"
                                    } else {
                                        pendingBuyItem = itemDef
                                    }
                                    refresh()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = when {
                                        isEq -> Color(0xFF455A64)
                                        unlocked -> Color(0xFF2E7D32)
                                        else -> Color(0xFFFF9800)
                                    }
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = when {
                                        isEq -> "খুলুন"
                                        unlocked -> "পরুন"
                                        else -> "কিনুন"
                                    },
                                    color = if (!unlocked && !isEq) Color.Black else Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
