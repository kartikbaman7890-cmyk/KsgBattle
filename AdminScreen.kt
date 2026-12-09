package com.ksgbattle.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FirebaseFirestore

private data class AdminReg(
    val id: String = "",
    val tournamentTitle: String = "",
    val userName: String = "",
    val userEmail: String = "",
    val inGameId: String = "",
    val mode: String = ""
)

@Composable
internal fun AdminPanelScreen(
    db: FirebaseFirestore,
    tournaments: List<Tournament>,
    onBack: () -> Unit
) {
    var tab by remember { mutableStateOf(0) }
    var regs by remember { mutableStateOf<List<AdminReg>>(emptyList()) }
    var editTarget by remember { mutableStateOf<Tournament?>(null) }
    var deleteTarget by remember { mutableStateOf<Tournament?>(null) }

    DisposableEffect(Unit) {
        val listener = db.collection("registrations").addSnapshotListener { snap, _ ->
            if (snap != null) {
                regs = snap.documents.map { d ->
                    AdminReg(
                        id = d.id,
                        tournamentTitle = d.getString("tournamentTitle") ?: "Match",
                        userName = d.getString("userName") ?: "Player",
                        userEmail = d.getString("userEmail") ?: "",
                        inGameId = d.getString("inGameId") ?: "",
                        mode = d.getString("mode") ?: ""
                    )
                }
            }
        }
        onDispose { listener.remove() }
    }

    ScreenColumn {
        Row(
            Modifier.fillMaxWidth().padding(top = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("Admin Panel", fontSize = 24.sp, fontWeight = FontWeight.Black, color = Color.White)
                Text("Manage matches, Room ID & players", color = Muted, fontSize = 12.sp)
            }
            OutlinedButton(onClick = onBack) { Text("EXIT", color = Pink, fontWeight = FontWeight.Bold) }
        }
AdminWalletRequestsSection()
AdminSendWinningSection()

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Create Match", "Manage (${tournaments.size})", "Players (${regs.size})").forEachIndexed { idx, label ->
                val active = tab == idx
                Box(
                    Modifier
                        .background(if (active) Pink else CardBlue, RoundedCornerShape(20.dp))
                        .clickable { tab = idx }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }

        when (tab) {
            0 -> CreateMatchSection(db)
            1 -> ManageMatchesSection(
                tournaments = tournaments,
                onEdit = { editTarget = it },
                onDelete = { deleteTarget = it }
            )
            2 -> PlayersListSection(regs)
        }
        Spacer(Modifier.height(20.dp))
    }

    editTarget?.let { t ->
        EditRoomDialog(
            tournament = t,
            onDismiss = { editTarget = null },
            onSave = { rId, rPass, slots, status ->
                db.collection("tournaments").document(t.id).update(
                    mapOf("roomId" to rId, "roomPass" to rPass, "slots" to slots, "status" to status)
                )
                editTarget = null
            }
        )
    }

    deleteTarget?.let { t ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete Tournament?") },
            text = { Text("Remove '${t.title}' permanently?") },
            confirmButton = {
                TextButton(onClick = {
                    db.collection("tournaments").document(t.id).delete()
                    deleteTarget = null
                }) { Text("DELETE", color = Pink, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("CANCEL") } }
        )
    }
}

@Composable
private fun CreateMatchSection(db: FirebaseFirestore) {
    var title by remember { mutableStateOf("") }
    var game by remember { mutableStateOf("FREE FIRE") }
    var mode by remember { mutableStateOf("Solo") }
    var time by remember { mutableStateOf("Today, 8:00 PM") }
    var prize by remember { mutableStateOf("₹1,000") }
    var entryFee by remember { mutableStateOf("Free") }
    var slots by remember { mutableStateOf("0/100 slots") }
    var msg by remember { mutableStateOf<String?>(null) }

    Panel {
        Text("NEW TOURNAMENT DETAILS", color = Pink, fontWeight = FontWeight.Black, fontSize = 11.sp)
        OutlinedTextField(title, { title = it; msg = null }, label = { Text("Match Title (e.g. Sunday Mega Cup)") }, singleLine = true, modifier = Modifier.fillMaxWidth())

        Text("Game", color = Muted, fontSize = 11.sp)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("FREE FIRE", "BGMI", "CALL OF DUTY").forEach { g ->
                Box(
                    Modifier.background(if (game == g) Pink else Color(0xFF0E1A31), RoundedCornerShape(8.dp))
                        .clickable { game = g }.padding(horizontal = 12.dp, vertical = 7.dp)
                ) { Text(g, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
            }
        }

        Text("Mode", color = Muted, fontSize = 11.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Solo", "Duo", "Squad").forEach { m ->
                Box(
                    Modifier.background(if (mode == m) Pink else Color(0xFF0E1A31), RoundedCornerShape(8.dp))
                        .clickable { mode = m }.padding(horizontal = 14.dp, vertical = 7.dp)
                ) { Text(m, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
            }
        }

        OutlinedTextField(time, { time = it }, label = { Text("Match Time") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(prize, { prize = it }, label = { Text("Prize Pool (e.g. ₹1,000)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(entryFee, { entryFee = it }, label = { Text("Entry Fee (e.g. Free or ₹20)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(slots, { slots = it }, label = { Text("Slots (e.g. 0/100 slots)") }, singleLine = true, modifier = Modifier.fillMaxWidth())

        if (msg != null) Text(msg!!, color = Color(0xFF64D98B), fontWeight = FontWeight.Bold, fontSize = 12.sp)

        ActionButton("PUBLISH TOURNAMENT LIVE") {
            if (title.isBlank()) {
                msg = "Please enter a match title first."
                return@ActionButton
            }
            val data = mapOf(
                "title" to title.trim(),
                "game" to game,
                "mode" to mode,
                "time" to time.trim(),
                "prize" to prize.trim(),
                "entryFee" to entryFee.trim(),
                "slots" to slots.trim(),
                "roomId" to "Unlocks 15m before match",
                "roomPass" to "Hidden",
                "status" to "LIVE"
            )
            db.collection("tournaments").add(data)
            title = ""
            msg = "Tournament published! Players can see it now."
        }
    }
}

@Composable
private fun ManageMatchesSection(
    tournaments: List<Tournament>,
    onEdit: (Tournament) -> Unit,
    onDelete: (Tournament) -> Unit
) {
    if (tournaments.isEmpty()) {
        Panel { Text("No active tournaments found.", color = Muted) }
    } else {
        tournaments.forEach { t ->
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(t.title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text("${t.game} • ${t.mode} •${t.time}", color = Muted, fontSize = 12.sp)
                    }
                    Text(t.status, color = Color(0xFF64D98B), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
                Text("Room ID: ${t.roomId}", color = Pink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("Password: ${t.roomPass}  •  Slots: ${t.slots}", color = Muted, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onEdit(t) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Pink),
                        shape = RoundedCornerShape(7.dp)
                    ) { Text("UPDATE ROOM / STATUS", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    OutlinedButton(onClick = { onDelete(t) }) { Text("DELETE", color = Pink, fontSize = 11.sp) }
                }
            }
        }
    }
}

@Composable
private fun EditRoomDialog(
    tournament: Tournament,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit
) {
    var rId by remember { mutableStateOf(tournament.roomId) }
    var rPass by remember { mutableStateOf(tournament.roomPass) }
    var slots by remember { mutableStateOf(tournament.slots) }
    var status by remember { mutableStateOf(tournament.status) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Update ${tournament.title}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(rId, { rId = it }, label = { Text("Room ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(rPass, { rPass = it }, label = { Text("Room Password") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(slots, { slots = it }, label = { Text("Slots (e.g. 64/100 slots)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("LIVE", "UPCOMING", "COMPLETED").forEach { st ->
                        Box(
                            Modifier.background(if (status == st) Pink else CardBlue, RoundedCornerShape(6.dp))
                                .clickable { status = st }.padding(horizontal = 8.dp, vertical = 6.dp)
                        ) { Text(st, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(rId.trim(), rPass.trim(), slots.trim(), status) }) {
                Text("SAVE LIVE", color = Pink, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("CANCEL") } }
    )
}

@Composable
private fun PlayersListSection(regs: List<AdminReg>) {
    if (regs.isEmpty()) {
        Panel { Text("Abhi tak kisi player ne match join nahi kiya hai.", color = Muted) }
    } else {
        regs.forEach { r ->
            Panel {
                Text(r.tournamentTitle, color = Pink, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text("Game UID: ${r.inGameId}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text("Player: ${r.userName} (${r.userEmail})", color = Muted, fontSize = 11.sp)
            }
        }
    }
}
