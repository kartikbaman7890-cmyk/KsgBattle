package com.ksgbattle.app

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

val ESPORT_CATEGORIES = listOf(
    "FULL MAP",
    "CS 1V1",
    "LW 1V1",
    "FF SQUAD",
    "CS 1V1 HEAD",
    "LW HEAD",
    "BR SURVIVAL",
    "CS 2V2",
    "LW 2V2",
    "SUNDAY SPECIAL",
    "CS 2V2 HEAD",
    "CS 4V4"
)

private val DEFAULT_TOURNAMENT_RULES = """🔥 FREE FIRE TOURNAMENT RULES & GUIDELINES
━━━━━━━━━━━━━━━━━━━━

⚔️ MATCH RESTRICTIONS
❌ Double Vector is NOT allowed (Single Vector allowed)
❌ M79 Launcher is strictly banned
✅ Gun Attributes must be ON
━━━━━━━━━━━━━━━━━━━━

🚫 VIOLATIONS
• Any rule violation will result in immediate action
• Account ban
• Disqualification
• Rewards forfeited
━━━━━━━━━━━━━━━━━━━━

📋 ENTRY REQUIREMENTS
• Minimum Level 40+
• Enter only your In Game Username (NOT UID)
• Entry fee is per individual (not per squad or duo)
━━━━━━━━━━━━━━━━━━━━

🎮 MATCH PROCESS
• Room ID and Password will be shared 10 minutes before match
• Match starts 10 minutes after sharing
• Join on time — No refund for late entry
• First Come First Serve basis
━━━━━━━━━━━━━━━━━━━━

🕹️ GAMEPLAY RULES
• Teaming and griefing strictly prohibited
• Do NOT change position after joining room
• Only mobile devices allowed (No emulator or hacks)
• Hackers will be permanently banned
━━━━━━━━━━━━━━━━━━━━

🏆 REWARDS
• Rewards given per kill
• Check app for full reward details
━━━━━━━━━━━━━━━━━━━━

🎥 FAIR PLAY
• Record your gameplay
• If Room Full or kick issue happens:
  - Start screen recording before joining
  - Record till match starts
  - Send proof to Telegram Support for refund
━━━━━━━━━━━━━━━━━━━━

⚠️ HACKER REPORTING
• Report with screenshot or video proof
• Hacker will be banned and refund given
━━━━━━━━━━━━━━━━━━━━

🙏 PLAYER BEHAVIOR
• Respect admins and players
• No abusive language
• Violators will lose winnings and account
━━━━━━━━━━━━━━━━━━━━

👥 SQUAD RULE
• Squad leader is responsible for team behavior
• No bullying or toxic behavior
━━━━━━━━━━━━━━━━━━━━

📌 GENERAL RULES
• Contact Telegram Support for issues
• Matches may be rescheduled if players are less
• Do NOT share Room ID or Password
• This is a paid match (entry fee required)
• Players are responsible for their own technical issues
• No match restart for personal problems
━━━━━━━━━━━━━━━━━━━━

📱 IN GAME RULES
• Latest Free Fire version required
• Standard game rules apply
• Teaming will result in instant disqualification
━━━━━━━━━━━━━━━━━━━━

🔥 Play Fair. Play Hard. Good Luck! 🔥"""

@Composable
internal fun AdminPanelScreen(
    db: FirebaseFirestore,
    tournaments: List<Tournament>,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    var adminTab by remember { mutableStateOf(0) }
    var title by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("FULL MAP") }
    var mode by remember { mutableStateOf("Solo") }
    var mapName by remember { mutableStateOf("BERMUDA") }
    var version by remember { mutableStateOf("TPP") }
    val defaultTime = remember {
        SimpleDateFormat("dd-MM-yyyy hh:mm:ss a", Locale.US).format(Date(System.currentTimeMillis() + 3600_000L))
    }
    var time by remember { mutableStateOf(defaultTime) }
    var prize by remember { mutableStateOf("500") }
    var perKill by remember { mutableStateOf("10") }
    var entryFee by remember { mutableStateOf("15") }
    var maxSlots by remember { mutableStateOf("48") }
    var description by remember { mutableStateOf(DEFAULT_TOURNAMENT_RULES) }
    var matchStatus by remember { mutableStateOf("UPCOMING") }

    var requests by remember { mutableStateOf<List<WalletRequest>>(emptyList()) }
    var editingRoomFor by remember { mutableStateOf<Tournament?>(null) }
    var newRoomId by remember { mutableStateOf("") }
    var newRoomPass by remember { mutableStateOf("") }

    var editingResultFor by remember { mutableStateOf<Tournament?>(null) }
    var winnerName by remember { mutableStateOf("") }
    var watchUrl by remember { mutableStateOf("") }

    DisposableEffect(Unit) {
        val reg = db.collection("wallet_requests").whereEqualTo("status", "PENDING")
            .addSnapshotListener { s, _ ->
                if (s != null) {
                    requests = s.documents.map { d ->
                        WalletRequest(
                            id = d.id,
                            userId = d.getString("userId") ?: "",
                            userName = d.getString("userName") ?: "Player",
                            type = d.getString("type") ?: "DEPOSIT",
                            amount = d.getLong("amount") ?: 0L,
                            details = d.getString("details") ?: "",
                            status = d.getString("status") ?: "PENDING"
                        )
                    }
                }
            }
        onDispose { reg.remove() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Navy)
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Text("KSG ADMIN PANEL (7890)", color = Gold, fontSize = 18.sp, fontWeight = FontWeight.Black)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { adminTab = 0 },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = if (adminTab == 0) Pink else CardBlue)
            ) {
                Text("MATCHES (${tournaments.size})", color = Color.White, fontSize = 12.sp)
            }
            Button(
                onClick = { adminTab = 1 },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = if (adminTab == 1) Pink else CardBlue)
            ) {
                Text("WALLET (${requests.size})", color = Color.White, fontSize = 12.sp)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (adminTab == 0) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(CardBlue)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("PUBLISH NEW TOURNAMENT", color = Gold, fontWeight = FontWeight.Bold, fontSize = 13.sp)

                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Match Title (e.g. FULL MAP | SOLO | #101)", color = Muted) },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Select Esport Category:", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ESPORT_CATEGORIES.forEach { cat ->
                            val isSelected = selectedCategory == cat
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) Pink else Navy)
                                    .border(
                                        1.dp,
                                        if (isSelected) Gold else DividerPurple,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .clickable { selectedCategory = cat }
                                    .padding(horizontal = 10.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    cat,
                                    color = if (isSelected) Color.White else Muted,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = prize,
                            onValueChange = { prize = it },
                            label = { Text("Prize Pool", color = Muted) },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = perKill,
                            onValueChange = { perKill = it },
                            label = { Text("Per Kill", color = Muted) },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = entryFee,
                            onValueChange = { entryFee = it },
                            label = { Text("Entry Fee", color = Muted) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = mode,
                            onValueChange = { mode = it },
                            label = { Text("Type (Solo/Duo)", color = Muted) },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = mapName,
                            onValueChange = { mapName = it },
                            label = { Text("Map (BERMUDA)", color = Muted) },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = maxSlots,
                            onValueChange = { maxSlots = it },
                            label = { Text("Slots", color = Muted) },
                            modifier = Modifier.weight(0.8f)
                        )
                    }

                    OutlinedTextField(
                        value = time,
                        onValueChange = { time = it },
                        label = { Text("Time (dd-MM-yyyy hh:mm:ss a)", color = Muted) },
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Description / Rules", color = Muted) },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Initial Status:", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("UPCOMING", "ONGOING", "RESULTS").forEach { st ->
                            val active = matchStatus == st
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) VerifiedGreen else Navy)
                                    .clickable { matchStatus = st }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    st,
                                    color = if (active) Color.Black else Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            if (title.isBlank()) {
                                Toast.makeText(context, "Enter Match Title", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            val parsedStartMillis = try {
                                SimpleDateFormat("dd-MM-yyyy hh:mm:ss a", Locale.US).parse(time.trim())?.time ?: 0L
                            } catch (_: Exception) {
                                0L
                            }
                            val totalS = maxSlots.trim().ifBlank { "48" }
                            db.collection("tournaments").add(
                                mapOf(
                                    "title" to title.trim(),
                                    "game" to selectedCategory,
                                    "mode" to mode.trim(),
                                    "mapName" to mapName.trim().uppercase(),
                                    "version" to version.trim().uppercase(),
                                    "time" to time.trim(),
                                    "startTimeMillis" to parsedStartMillis,
                                    "prize" to prize.trim(),
                                    "perKill" to perKill.trim(),
                                    "entryFee" to entryFee.trim(),
                                    "slots" to "0/$totalS",
                                    "joinedCount" to 0L,
                                    "maxSlots" to (totalS.toLongOrNull() ?: 48L),
                                    "roomId" to "Unlocks 15m before match",
                                    "roomPass" to "Hidden",
                                    "winner" to "",
                                    "watchUrl" to "",
                                    "description" to description.trim().ifEmpty { DEFAULT_TOURNAMENT_RULES },
                                    "status" to matchStatus
                                )
                            )
                            title = ""
                            description = DEFAULT_TOURNAMENT_RULES
                            Toast.makeText(context, "Published in $selectedCategory!", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Pink)
                    ) {
                        Text("PUBLISH MATCH", color = Color.White, fontWeight = FontWeight.Black)
                    }
                }

                tournaments.forEach { t ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(CardBlue)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${t.title} [${t.game}]", color = Color.White, fontWeight = FontWeight.Bold)
                            Text(t.status, color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        Text("Entry: ${t.entryFee} | Prize: ${t.prize} | ${t.time}", color = Muted, fontSize = 11.sp)
                        Text("Room ID: ${t.roomId} | Pass: ${t.roomPass}", color = VerifiedGreen, fontSize = 12.sp)

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("UPCOMING", "ONGOING", "RESULTS").forEach { st ->
                                val isCur = t.status.equals(st, ignoreCase = true)
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (isCur) VerifiedGreen else Navy)
                                        .clickable {
                                            db.collection("tournaments").document(t.id).update("status", st)
                                            Toast.makeText(context, "Moved to $st", Toast.LENGTH_SHORT).show()
                                        }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        st,
                                        color = if (isCur) Color.Black else Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = {
                                    editingRoomFor = t
                                    newRoomId = t.roomId
                                    newRoomPass = t.roomPass
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = DividerPurple),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("ROOM ID/PASS", color = Color.White, fontSize = 10.sp)
                            }
                            Button(
                                onClick = {
                                    editingResultFor = t
                                    winnerName = ""
                                    watchUrl = ""
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = VerifiedGreen),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("SET WINNER", color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                            IconButton(onClick = { db.collection("tournaments").document(t.id).delete() }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Pink)
                            }
                        }
                    }
                }
            } else {
                if (requests.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(CardBlue)
                            .padding(16.dp)
                    ) {
                        Text("No Pending Requests", color = Gold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text("All deposit and withdrawal requests are cleared.", color = Color.White, fontSize = 12.sp)
                    }
                } else {
                    requests.forEach { r ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(CardBlue)
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("${r.type}: ₹${r.amount} • ${r.userName}", color = Gold, fontWeight = FontWeight.Bold)
                            Text("Details: ${r.details}", color = Color.White, fontSize = 12.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        val userRef = db.collection("users").document(r.userId)
                                        db.runTransaction { tx ->
                                            val snap = tx.get(userRef)
                                            val curCoins = snap.getLong("coins") ?: 0L
                                            val curDep = snap.getLong("deposit") ?: 0L
                                            if (r.type == "DEPOSIT") {
                                                tx.update(
                                                    userRef,
                                                    mapOf("coins" to curCoins + r.amount, "deposit" to curDep + r.amount)
                                                )
                                            } else {
                                                tx.update(
                                                    userRef,
                                                    mapOf("coins" to (curCoins - r.amount).coerceAtLeast(0L))
                                                )
                                            }
                                            tx.update(
                                                db.collection("wallet_requests").document(r.id),
                                                "status",
                                                "APPROVED"
                                            )
                                        }
                                        Toast.makeText(context, "Approved!", Toast.LENGTH_SHORT).show()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = VerifiedGreen),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("APPROVE", color = Color.Black, fontWeight = FontWeight.Bold)
                                }
                                Button(
                                    onClick = {
                                        db.collection("wallet_requests").document(r.id).update("status", "REJECTED")
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Pink),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("REJECT", color = Color.White, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingRoomFor?.let { target ->
        AlertDialog(
            onDismissRequest = { editingRoomFor = null },
            containerColor = CardBlue,
            title = { Text("Update Room Details", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newRoomId,
                        onValueChange = { newRoomId = it },
                        label = { Text("Room ID", color = Muted) }
                    )
                    OutlinedTextField(
                        value = newRoomPass,
                        onValueChange = { newRoomPass = it },
                        label = { Text("Room Password", color = Muted) }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        db.collection("tournaments").document(target.id).update(
                            mapOf("roomId" to newRoomId.trim(), "roomPass" to newRoomPass.trim())
                        )
                        editingRoomFor = null
                        Toast.makeText(context, "Room ID & Password Updated!", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Pink)
                ) {
                    Text("SAVE", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingRoomFor = null }) {
                    Text("Cancel", color = Muted)
                }
            }
        )
    }

    editingResultFor?.let { target ->
        AlertDialog(
            onDismissRequest = { editingResultFor = null },
            containerColor = CardBlue,
            title = { Text("Declare Match Result", color = Gold, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = winnerName,
                        onValueChange = { winnerName = it },
                        label = { Text("Winner Name / UID", color = Muted) }
                    )
                    OutlinedTextField(
                        value = watchUrl,
                        onValueChange = { watchUrl = it },
                        label = { Text("YouTube Video Link (Optional)", color = Muted) }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        db.collection("tournaments").document(target.id).update(
                            mapOf(
                                "winner" to winnerName.trim(),
                                "watchUrl" to watchUrl.trim(),
                                "status" to "RESULTS"
                            )
                        )
                        editingResultFor = null
                        Toast.makeText(context, "Moved to RESULTS!", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VerifiedGreen)
                ) {
                    Text("PUBLISH RESULT", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingResultFor = null }) {
                    Text("Cancel", color = Muted)
                }
            }
        )
    }
}
