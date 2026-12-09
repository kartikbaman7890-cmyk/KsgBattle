package com.ksgbattle.app

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter

// YAHAN APNI ASLI NAVI UPI ID DALEIN:
private const val ADMIN_UPI_ID = "9671299168-1@nyes"
private const val ADMIN_UPI_NAME = "KSG BATTLE"
private const val MIN_WITHDRAW_AMOUNT = 50

data class WalletRequestItem(
    val id: String = "",
    val uid: String = "",
    val playerName: String = "",
    val type: String = "deposit", // "deposit" ya "withdraw"
    val amount: Int = 0,
    val reference: String = "", // UTR number ya Player ki UPI ID
    val status: String = "pending" // "pending", "approved", "rejected"
)

private fun generateUpiQrBitmap(upiUri: String, size: Int = 512): Bitmap? {
    return try {
        val matrix = QRCodeWriter().encode(upiUri, BarcodeFormat.QR_CODE, size, size)
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.RGB_565)
        for (x in 0 until size) {
            for (y in 0 until size) {
                bmp.setPixel(
                    x,
                    y,
                    if (matrix.get(x, y)) android.graphics.Color.BLACK else android.graphics.Color.WHITE
                )
            }
        }
        bmp
    } catch (_: Exception) {
        null
    }
}

@Composable
fun WalletActionSection(
    playerName: String,
    winningBalance: Int
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
    val db = remember { FirebaseFirestore.getInstance() }

    var showDepositDialog by remember { mutableStateOf(false) }
    var showWithdrawDialog by remember { mutableStateOf(false) }
    var myRequests by remember { mutableStateOf<List<WalletRequestItem>>(emptyList()) }

    DisposableEffect(uid) {
        val reg = db.collection("wallet_requests")
            .whereEqualTo("uid", uid)
            .addSnapshotListener { snap, _ ->
                if (snap != null) {
                    myRequests = snap.documents.map { d ->
                        WalletRequestItem(
                            id = d.id,
                            uid = d.getString("uid") ?: "",
                            playerName = d.getString("playerName") ?: "",
                            type = d.getString("type") ?: "deposit",
                            amount = (d.getLong("amount") ?: 0L).toInt(),
                            reference = d.getString("reference") ?: "",
                            status = d.getString("status") ?: "pending"
                        )
                    }.reversed()
                }
            }
        onDispose { reg.remove() }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = { showDepositDialog = true },
                modifier = Modifier.weight(1f).height(48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00C853)),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("+ ADD MONEY", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 13.sp)
            }

            Button(
                onClick = { showWithdrawDialog = true },
                modifier = Modifier.weight(1f).height(48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF174D)),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("WITHDRAW", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 13.sp)
            }
        }

        Spacer(Modifier.height(16.dp))
        Text("RECENT TRANSACTIONS", color = Color(0xFF94A3B8), fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))

        if (myRequests.isEmpty()) {
            Text("Abhi koi deposit ya withdrawal request nahi hai.", color = Color(0xFF64748B), fontSize = 12.sp)
        } else {
            myRequests.take(10).forEach { item ->
                val isDeposit = item.type == "deposit"
                val statusColor = when (item.status) {
                    "approved" -> Color(0xFF00E676)
                    "rejected" -> Color(0xFFFF174D)
                    else -> Color(0xFFFFD54F)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF101A30))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (isDeposit) "UPI Deposit" else "Winning Withdraw",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Text(
                            if (isDeposit) "UTR: ${item.reference}" else "To: ${item.reference}",
                            color = Color(0xFF94A3B8),
                            fontSize = 11.sp
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            "${if (isDeposit) "+" else "-"}₹${item.amount}",
                            color = if (isDeposit) Color(0xFF00E676) else Color.White,
                            fontWeight = FontWeight.Black,
                            fontSize = 14.sp
                        )
                        Text(
                            item.status.uppercase(),
                            color = statusColor,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        )
                    }
                }
            }
        }
    }

    if (showDepositDialog) {
        var amountText by remember { mutableStateOf("50") }
        var utrText by remember { mutableStateOf("") }
        var loading by remember { mutableStateOf(false) }

        val amtInt = amountText.toIntOrNull() ?: 0
        val upiLink = "upi://pay?pa=$ADMIN_UPI_ID&pn=${Uri.encode(ADMIN_UPI_NAME)}&am=${if (amtInt > 0) amtInt else 50}&cu=INR"
        val qrBitmap = remember(upiLink) { generateUpiQrBitmap(upiLink) }

        AlertDialog(
            onDismissRequest = { if (!loading) showDepositDialog = false },
            containerColor = Color(0xFF0F172A),
            title = { Text("Add Money via UPI", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (qrBitmap != null) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "UPI QR Code",
                            modifier = Modifier
                                .size(170.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White)
                                .padding(8.dp)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(ADMIN_UPI_ID, color = Color(0xFFFFD54F), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        TextButton(onClick = {
                            clipboard.setText(AnnotatedString(ADMIN_UPI_ID))
                            Toast.makeText(context, "UPI ID Copied!", Toast.LENGTH_SHORT).show()
                        }) {
                            Text("COPY", color = Color(0xFF38BDF8), fontSize = 12.sp)
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            try {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(upiLink)))
                            } catch (_: Exception) {
                                Toast.makeText(context, "Phone mein koi UPI app nahi mila, QR scan karein", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("OPEN UPI APP (NAVI / GPAY / PHONEPE)", color = Color.White, fontSize = 11.sp)
                    }

                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Amount (₹)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = utrText,
                        onValueChange = { utrText = it.trim() },
                        label = { Text("12-Digit UTR / Ref No.") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !loading,
                    onClick = {
                        val amt = amountText.toIntOrNull() ?: 0
                        if (amt < 10 || utrText.length < 6) {
                            Toast.makeText(context, "Kam se kam ₹10 aur sahi UTR dalein", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        loading = true
                        val req = hashMapOf(
                            "uid" to uid,
                            "playerName" to playerName,
                            "type" to "deposit",
                            "amount" to amt,
                            "reference" to utrText,
                            "status" to "pending",
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                        db.collection("wallet_requests").add(req)
                            .addOnSuccessListener {
                                loading = false
                                showDepositDialog = false
                                Toast.makeText(context, "Deposit request bhej di gayi! Admin verify karke add karega.", Toast.LENGTH_LONG).show()
                            }
                            .addOnFailureListener {
                                loading = false
                                Toast.makeText(context, "Error: ${it.localizedMessage}", Toast.LENGTH_SHORT).show()
                            }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00C853))
                ) {
                    Text(if (loading) "SENDING..." else "SUBMIT", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { if (!loading) showDepositDialog = false }) {
                    Text("CANCEL", color = Color(0xFF94A3B8))
                }
            }
        )
    }

    if (showWithdrawDialog) {
        var amountText by remember { mutableStateOf("") }
        var userUpiText by remember { mutableStateOf("") }
        var loading by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { if (!loading) showWithdrawDialog = false },
            containerColor = Color(0xFF0F172A),
            title = { Text("Withdraw Winnings", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text("Available Winning: ₹$winningBalance (Min ₹$MIN_WITHDRAW_AMOUNT)", color = Color(0xFFFFD54F), fontSize = 12.sp)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Withdraw Amount (₹)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = userUpiText,
                        onValueChange = { userUpiText = it.trim() },
                        label = { Text("Apni UPI ID (e.g. name@ybl)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !loading,
                    onClick = {
                        val amt = amountText.toIntOrNull() ?: 0
                        if (amt < MIN_WITHDRAW_AMOUNT) {
                            Toast.makeText(context, "Minimum withdrawal ₹$MIN_WITHDRAW_AMOUNT hai", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        if (amt > winningBalance) {
                            Toast.makeText(context, "Winning balance kam hai!", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        if (!userUpiText.contains("@")) {
                            Toast.makeText(context, "Sahi UPI ID dalein", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        loading = true
                        val userRef = db.collection("users").document(uid)
                        val reqRef = db.collection("wallet_requests").document()
                        db.runBatch { batch ->
                            batch.update(userRef, "winning", FieldValue.increment(-amt.toLong()))
                            batch.set(
                                reqRef,
                                hashMapOf(
                                    "uid" to uid,
                                    "playerName" to playerName,
                                    "type" to "withdraw",
                                    "amount" to amt,
                                    "reference" to userUpiText,
                                    "status" to "pending",
                                    "createdAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }.addOnSuccessListener {
                            loading = false
                            showWithdrawDialog = false
                            Toast.makeText(context, "Withdrawal request submit ho gayi!", Toast.LENGTH_LONG).show()
                        }.addOnFailureListener {
                            loading = false
                            Toast.makeText(context, "Error: ${it.localizedMessage}", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF174D))
                ) {
                    Text(if (loading) "SENDING..." else "WITHDRAW", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { if (!loading) showWithdrawDialog = false }) {
                    Text("CANCEL", color = Color(0xFF94A3B8))
                }
            }
        )
    }
}

@Composable
fun AdminWalletRequestsSection() {
    val context = LocalContext.current
    val db = remember { FirebaseFirestore.getInstance() }
    var pendingList by remember { mutableStateOf<List<WalletRequestItem>>(emptyList()) }

    DisposableEffect(Unit) {
        val reg = db.collection("wallet_requests")
            .whereEqualTo("status", "pending")
            .addSnapshotListener { snap, _ ->
                if (snap != null) {
                    pendingList = snap.documents.map { d ->
                        WalletRequestItem(
                            id = d.id,
                            uid = d.getString("uid") ?: "",
                            playerName = d.getString("playerName") ?: "Player",
                            type = d.getString("type") ?: "deposit",
                            amount = (d.getLong("amount") ?: 0L).toInt(),
                            reference = d.getString("reference") ?: "",
                            status = d.getString("status") ?: "pending"
                        )
                    }
                }
            }
        onDispose { reg.remove() }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF101A30))
            .border(1.dp, Color(0xFFFF174D), RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        Text(
            "WALLET REQUESTS (${pendingList.size} PENDING)",
            color = Color(0xFFFFD54F),
            fontWeight = FontWeight.Black,
            fontSize = 13.sp
        )
        Spacer(Modifier.height(8.dp))

        if (pendingList.isEmpty()) {
            Text("Koi pending deposit ya withdrawal request nahi hai.", color = Color(0xFF94A3B8), fontSize = 12.sp)
        } else {
            pendingList.forEach { req ->
                val isDeposit = req.type == "deposit"
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF070D1B))
                        .padding(10.dp)
                ) {
                    Text(
                        "${if (isDeposit) "DEPOSIT" else "WITHDRAW"} • ₹${req.amount} (${req.playerName})",
                        color = if (isDeposit) Color(0xFF00E676) else Color(0xFFFF174D),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                                          )
                    Text(
                        if (isDeposit) "UTR: ${req.reference}" else "UPI ID: ${req.reference}",
                        color = Color.White,
                        fontSize = 12.sp
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val reqRef = db.collection("wallet_requests").document(req.id)
                                val userRef = db.collection("users").document(req.uid)
                                db.runBatch { b ->
                                    b.update(reqRef, "status", "approved")
                                    if (isDeposit) {
                                        b.update(userRef, "deposit", FieldValue.increment(req.amount.toLong()))
                                    }
                                }.addOnSuccessListener {
                                    Toast.makeText(context, "Approved!", Toast.LENGTH_SHORT).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00C853)),
                            modifier = Modifier.weight(1f).height(36.dp)
                        ) {
                            Text("APPROVE", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = {
                                val reqRef = db.collection("wallet_requests").document(req.id)
                                val userRef = db.collection("users").document(req.uid)
                                db.runBatch { b ->
                                    b.update(reqRef, "status", "rejected")
                                    if (!isDeposit) {
                                        b.update(userRef, "winning", FieldValue.increment(req.amount.toLong()))
                                    }
                                }.addOnSuccessListener {
                                    Toast.makeText(context, "Rejected!", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.weight(1f).height(36.dp)
                        ) {
                            Text("REJECT", fontSize = 11.sp, color = Color(0xFFFF174D), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
private data class WinningPlayerItem(
    val uid: String = "",
    val name: String = "",
    val email: String = "",
    val inGameId: String = "",
    val winning: Int = 0
)

@Composable
fun AdminSendWinningSection() {
    val context = LocalContext.current
    val db = remember { FirebaseFirestore.getInstance() }
    var showDialog by remember { mutableStateOf(false) }
    var players by remember { mutableStateOf<List<WinningPlayerItem>>(emptyList()) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedUid by remember { mutableStateOf("") }
    var prizeText by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }

    LaunchedEffect(showDialog) {
        if (showDialog) {
            db.collection("registrations").get().addOnSuccessListener { regSnap ->
                val uidMap = mutableMapOf<String, String>()
                regSnap.documents.forEach { r ->
                    val em = (r.getString("userEmail") ?: "").lowercase()
                    val gid = r.getString("inGameId") ?: ""
                    if (em.isNotEmpty() && gid.isNotEmpty()) {
                        uidMap[em] = gid
                    }
                }
                db.collection("users").get().addOnSuccessListener { userSnap ->
                    players = userSnap.documents.map { d ->
                        val em = d.getString("email") ?: ""
                        val directGid = d.getString("inGameId") ?: ""
                        WinningPlayerItem(
                            uid = d.id,
                            name = d.getString("name") ?: "Player",
                            email = em,
                            inGameId = if (directGid.isNotEmpty()) directGid else (uidMap[em.lowercase()] ?: ""),
                            winning = (d.getLong("winning") ?: 0L).toInt()
                        )
                    }
                }
            }
        }
    }

    Button(
        onClick = {
            searchQuery = ""
            selectedUid = ""
            prizeText = ""
            showDialog = true
        },
        modifier = Modifier.fillMaxWidth().height(44.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00C853)),
        shape = RoundedCornerShape(10.dp)
    ) {
        Text("+ SEND WINNING PRIZE TO PLAYER", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
    }

    if (showDialog) {
        val q = searchQuery.trim().lowercase()
        val filtered = if (q.isEmpty()) {
            players
        } else {
            players.filter {
                it.name.lowercase().contains(q) ||
                    it.email.lowercase().contains(q) ||
                    it.inGameId.lowercase().contains(q)
            }
        }
        val selectedPlayer = players.find { it.uid == selectedUid }

        AlertDialog(
            onDismissRequest = { if (!sending) showDialog = false },
            containerColor = Color(0xFF0F172A),
            title = { Text("Send Winning Prize", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("Search Name / FF UID / Email") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))

                    filtered.take(4).forEach { p ->
                        val isSel = p.uid == selectedUid
                        OutlinedButton(
                            onClick = { selectedUid = p.uid },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                "${if (isSel) "✓ " else ""}${p.name} (${if (p.inGameId.isNotEmpty()) p.inGameId else p.email}) • ₹${p.winning}",
                                color = if (isSel) Color(0xFF00E676) else Color.White,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(6, 20, 40).forEach { quickAmt ->
                            OutlinedButton(
                                onClick = {
                                    val cur = prizeText.toIntOrNull() ?: 0
                                    prizeText = (cur + quickAmt).toString()
                                },
                                modifier = Modifier.weight(1f).height(34.dp)
                            ) {
                                Text("+₹$quickAmt", color = Color(0xFFFFD54F), fontSize = 11.sp)
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = prizeText,
                        onValueChange = { prizeText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Winning Amount (₹)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !sending,
                    onClick = {
                        val amt = prizeText.toIntOrNull() ?: 0
                        if (selectedPlayer == null) {
                            Toast.makeText(context, "Pehle upar se player select karein", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        if (amt <= 0) {
                            Toast.makeText(context, "Sahi prize amount dalein", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        sending = true
                        db.collection("users").document(selectedPlayer.uid)
                            .update("winning", FieldValue.increment(amt.toLong()))
                            .addOnSuccessListener {
                                sending = false
                                showDialog = false
                                Toast.makeText(context, "₹$amt winning ${selectedPlayer.name} ke wallet mein add ho gayi!", Toast.LENGTH_LONG).show()
                            }
                            .addOnFailureListener {
                                sending = false
                                Toast.makeText(context, "Error: ${it.localizedMessage}", Toast.LENGTH_SHORT).show()
                            }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00C853))
                ) {
                    Text(if (sending) "SENDING..." else "SEND ₹", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { if (!sending) showDialog = false }) {
                    Text("CANCEL", color = Color(0xFF94A3B8))
                }
            }
        )
    }
}

                      
