package com.ksgbattle.app

import android.widget.Toast
import androidx.compose.foundation.background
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

@Composable
internal fun AdminPanelScreen(db: FirebaseFirestore, tournaments: List<Tournament>, onClose: () -> Unit) {
    val context = LocalContext.current
    var adminTab by remember { mutableStateOf(0) }
    var title by remember { mutableStateOf("") }
    var game by remember { mutableStateOf("FREE FIRE") }
    var mode by remember { mutableStateOf("Solo") }
    var time by remember { mutableStateOf("Today, 8:00 PM") }
    var prize by remember { mutableStateOf("₹500") }
    var entryFee by remember { mutableStateOf("Free") }

    var requests by remember { mutableStateOf<List<WalletRequest>>(emptyList()) }
    var editingRoomFor by remember { mutableStateOf<Tournament?>(null) }
    var newRoomId by remember { mutableStateOf("") }
    var newRoomPass by remember { mutableStateOf("") }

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

    Column(modifier = Modifier.fillMaxSize().background(Navy).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White) }
            Text("KSG ADMIN PANEL (7890)", color = Gold, fontSize = 18.sp, fontWeight = FontWeight.Black)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { adminTab = 0 },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = if (adminTab == 0) Pink else CardBlue)
            ) { Text("MATCHES (${tournaments.size})", color = Color.White, fontSize = 12.sp) }

            Button(
                onClick = { adminTab = 1 },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = if (adminTab == 1) Pink else CardBlue)
            ) { Text("WALLET (${requests.size})", color = Color.White, fontSize = 12.sp) }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (adminTab == 0) {
                Column(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(CardBlue).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("PUBLISH NEW TOURNAMENT", color = Gold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Match Title", color = Muted) }, singleLine = true, modifier = Modifier.fillMaxWidth(), colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = Pink, unfocusedBorderColor = DividerPurple))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = game, onValueChange = { game = it }, label = { Text("Game", color = Muted) }, singleLine = true, modifier = Modifier.weight(1f), colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = Pink, unfocusedBorderColor = DividerPurple))
                        OutlinedTextField(value = mode, onValueChange = { mode = it }, label = { Text("Mode", color = Muted) }, singleLine = true, modifier = Modifier.weight(1f), colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = Pink, unfocusedBorderColor = DividerPurple))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = prize, onValueChange = { prize = it }, label = { Text("Prize", color = Muted) }, singleLine = true, modifier = Modifier.weight(1f), colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = Pink, unfocusedBorderColor = DividerPurple))
                        OutlinedTextField(value = entryFee, onValueChange = { entryFee = it }, label = { Text("Entry", color = Muted) }, singleLine = true, modifier = Modifier.weight(1f), colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = Pink, unfocusedBorderColor = DividerPurple))
                    }
                    OutlinedTextField(value = time, onValueChange = { time = it }, label = { Text("Match Time", color = Muted) }, singleLine = true, modifier = Modifier.fillMaxWidth(), colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = Pink, unfocusedBorderColor = DividerPurple))

                    Button(
                        onClick = {
                            if (title.isBlank()) return@Button
                            db.collection("tournaments").add(
                                mapOf(
                                    "title" to title.trim(),
                                    "game" to game.trim().uppercase(),
                                    "mode" to mode.trim(),
                                    "time" to time.trim(),
                                    "prize" to prize.trim(),
                                    "entryFee" to entryFee.trim(),
                                    "slots" to "0/48 slots",
                                    "roomId" to "Unlocks 15m before match",
                                    "roomPass" to "Hidden",
                                    "status" to "LIVE"
                                )
                            )
                            title = ""
                            Toast.makeText(context, "Tournament Published!", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Pink)
                    ) { Text("PUBLISH MATCH", color = Color.White, fontWeight = FontWeight.Black) }
                }

                tournaments.forEach { t ->
                    Column(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(CardBlue).padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("${t.title} (${t.game})", color = Color.White, fontWeight = FontWeight.Bold)
                        Text("Room ID: ${t.roomId} | Pass: ${t.roomPass}", color = VerifiedGreen, fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { editingRoomFor = t; newRoomId = t.roomId; newRoomPass = t.roomPass },
                                colors = ButtonDefaults.buttonColors(containerColor = DividerPurple),
                                modifier = Modifier.weight(1f)
                            ) { Text("SET ROOM ID/PASS", color = Color.White, fontSize = 11.sp) }

                            IconButton(onClick = { db.collection("tournaments").document(t.id).delete() }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Pink)
                            }
                        }
                    }
                }
            } else {
                if (requests.isEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(CardBlue).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("No Pending Requests", color = Gold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text("All deposit and withdrawal requests are cleared.", color = Color.White, fontSize = 13.sp)
                    }
                } else {
                    requests.forEach { r ->
                        Column(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(CardBlue).padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("${r.type}: ₹${r.amount} — ${r.userName}", color = Gold, fontWeight = FontWeight.Bold)
                            Text("Details: ${r.details}", color = Color.White, fontSize = 12.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        val userRef = db.collection("users").document(r.userId)
                                        db.runTransaction { tx ->
                                            val snap = tx.get(userRef)
                                            val curCoins = snap.getLong("coins") ?: 0L
                                            val curDep = snap.getLong("deposit") ?: 0L
                                            val curWin = snap.getLong("winning") ?: 0L
                                            if (r.type == "DEPOSIT") {
                                                tx.update(userRef, mapOf("coins" to curCoins + r.amount, "deposit" to curDep + r.amount))
                                            } else {
                                                tx.update(userRef, mapOf("coins" to (curCoins - r.amount).coerceAtLeast(0L), "winning" to (curWin - r.amount).coerceAtLeast(0L)))
                                            }
                                            tx.update(db.collection("wallet_requests").document(r.id), "status", "APPROVED")
                                        }
                                        Toast.makeText(context, "Approved!", Toast.LENGTH_SHORT).show()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = VerifiedGreen),
                                    modifier = Modifier.weight(1f)
                                ) { Text("APPROVE", color = Color.Black, fontWeight = FontWeight.Bold) }

                                Button(
                                    onClick = { db.collection("wallet_requests").document(r.id).update("status", "REJECTED") },
                                    colors = ButtonDefaults.buttonColors(containerColor = Pink),
                                    modifier = Modifier.weight(1f)
                                ) { Text("REJECT", color = Color.White, fontWeight = FontWeight.Bold) }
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
                    OutlinedTextField(value = newRoomId, onValueChange = { newRoomId = it }, label = { Text("Room ID", color = Muted) }, singleLine = true, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = Pink, unfocusedBorderColor = DividerPurple))
                    OutlinedTextField(value = newRoomPass, onValueChange = { newRoomPass = it }, label = { Text("Room Password", color = Muted) }, singleLine = true, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = Pink, unfocusedBorderColor = DividerPurple))
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        db.collection("tournaments").document(target.id).update(mapOf("roomId" to newRoomId.trim(), "roomPass" to newRoomPass.trim()))
                        editingRoomFor = null
                        Toast.makeText(context, "Room ID & Password Updated!", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Pink)
                ) { Text("SAVE", color = Color.White, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { editingRoomFor = null }) { Text("Cancel", color = Muted) } }
        )
    }
}
