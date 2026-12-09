package com.ksgbattle.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions

internal val Navy = Color(0xFF070D1B)
internal val CardBlue = Color(0xFF121E36)
internal val Pink = Color(0xFFFF174D)
internal val Gold = Color(0xFFFFC107)
internal val Muted = Color(0xFF8E9DB8)

internal data class Tournament(
    val id: String = "", val title: String = "", val game: String = "FREE FIRE",
    val mode: String = "Solo", val time: String = "", val prize: String = "₹500",
    val entryFee: String = "Free", val slots: String = "0/100 slots",
    val roomId: String = "Unlocks 15m before match", val roomPass: String = "Hidden",
    val status: String = "LIVE"
)

internal data class JoinedMatch(
    val id: String = "", val tournamentId: String = "", val tournamentTitle: String = "",
    val inGameId: String = "", val mode: String = "", val time: String = "", val prize: String = ""
)

internal data class UserProfile(
    val name: String = "Player", val email: String = "", val coins: Long = 0L,
    val deposit: Long = 0L, val winning: Long = 0L, val bonus: Long = 0L, val isAdmin: Boolean = false
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { KsgBattleApp() }
    }
}

private enum class Page(val label: String) {
    Home("Home"), Tournaments("Battles"), Matches("My Room"), Wallet("Wallet"), Profile("Profile")
}

@Composable
fun KsgBattleApp() {
    val auth = remember { FirebaseAuth.getInstance() }
    val db = remember { FirebaseFirestore.getInstance() }
    var user by remember { mutableStateOf(auth.currentUser) }
    var selected by remember { mutableStateOf(Page.Home) }
    var showAdmin by remember { mutableStateOf(false) }
    var profile by remember { mutableStateOf(UserProfile()) }
    var tournaments by remember { mutableStateOf<List<Tournament>>(emptyList()) }
    var matches by remember { mutableStateOf<List<JoinedMatch>>(emptyList()) }
    var joinTarget by remember { mutableStateOf<Tournament?>(null) }

    DisposableEffect(auth) {
        val l = FirebaseAuth.AuthStateListener { user = it.currentUser }
        auth.addAuthStateListener(l)
        onDispose { auth.removeAuthStateListener(l) }
    }

    DisposableEffect(user?.uid) {
        val uid = user?.uid ?: return@DisposableEffect onDispose {}
        val uReg = db.collection("users").document(uid).addSnapshotListener { s, _ ->
            if (s != null && s.exists()) {
                profile = UserProfile(
                    s.getString("name") ?: user?.email?.substringBefore("@") ?: "Player",
                    s.getString("email") ?: (user?.email ?: ""),
                    s.getLong("coins") ?: 0L, s.getLong("deposit") ?: 0L,
                    s.getLong("winning") ?: 0L, s.getLong("bonus") ?: 0L,
                    s.getBoolean("isAdmin") ?: false
                )
            } else {
                db.collection("users").document(uid).set(
                    mapOf("uid" to uid, "name" to (user?.email?.substringBefore("@") ?: "Player"), "email" to (user?.email ?: ""), "coins" to 0L, "deposit" to 0L, "winning" to 0L, "bonus" to 0L, "isAdmin" to false),
                    SetOptions.merge()
                )
            }
        }
        val tReg = db.collection("tournaments").addSnapshotListener { s, _ ->
            if (s != null) tournaments = s.documents.map { d ->
                Tournament(
                    d.id, d.getString("title") ?: "KSG Match", d.getString("game") ?: "FREE FIRE",
                    d.getString("mode") ?: "Solo", d.getString("time") ?: "Today, 8:00 PM",
                    d.getString("prize") ?: "₹500", d.getString("entryFee") ?: "Free",
                    d.getString("slots") ?: "0/100 slots", d.getString("roomId") ?: "Unlocks 15m before match",
                    d.getString("roomPass") ?: "Hidden", d.getString("status") ?: "LIVE"
                )
            }
        }
        val mReg = db.collection("registrations").whereEqualTo("userId", uid).addSnapshotListener { s, _ ->
            if (s != null) matches = s.documents.map { d ->
                JoinedMatch(
                    d.id, d.getString("tournamentId") ?: "", d.getString("tournamentTitle") ?: "Match",
                    d.getString("inGameId") ?: "", d.getString("mode") ?: "Solo",
                    d.getString("time") ?: "", d.getString("prize") ?: ""
                )
            }
        }
        onDispose { uReg.remove(); tReg.remove(); mReg.remove() }
    }

    MaterialTheme(colorScheme = darkColorScheme(primary = Pink, background = Navy, surface = CardBlue, onPrimary = Color.White, onBackground = Color.White, onSurface = Color.White)) {
        if (user == null) AuthScreen(auth, db)
        else if (showAdmin) AdminPanelScreen(db, tournaments) { showAdmin = false }
        else {
            val joinedIds = remember(matches) { matches.map { it.tournamentId }.toSet() }
            Scaffold(
                containerColor = Navy,
                bottomBar = {
                    NavigationBar(containerColor = Color(0xFF0C1528), tonalElevation = 0.dp) {
                        Page.values().forEach { p ->
                            NavigationBarItem(
                                selected = selected == p, onClick = { selected = p },
                                icon = {
                                    Icon(when (p) {
                                        Page.Home -> Icons.Default.Home
                                        Page.Tournaments -> Icons.Default.EmojiEvents
                                        Page.Matches -> Icons.Default.SportsEsports
                                        Page.Wallet -> Icons.Default.AccountBalanceWallet
                                        Page.Profile -> Icons.Default.Person
                                    }, p.label)
                                },
                                label = { Text(p.label, fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                                colors = NavigationBarItemDefaults.colors(selectedIconColor = Pink, selectedTextColor = Pink, indicatorColor = Color(0xFF331833), unselectedIconColor = Muted, unselectedTextColor = Muted)
                            )
                        }
                    }
                }
            ) { pad ->
                Box(Modifier.padding(pad)) {
                    when (selected) {
                        Page.Home -> HomePage(profile, tournaments, joinedIds, { selected = Page.Wallet }, { selected = Page.Tournaments }, { joinTarget = it }) {
                            user?.uid?.let { db.collection("users").document(it).update(mapOf("coins" to profile.coins + 50L, "bonus" to profile.bonus + 50L)) }
                        }
                        Page.Tournaments -> TournamentsPage(tournaments, joinedIds) { joinTarget = it }
                        Page.Matches -> MatchesPage(matches, tournaments)
                        Page.Wallet -> WalletPage(profile)
                        Page.Profile -> ProfilePage(profile, user?.uid ?: "", {
                            user?.uid?.let { db.collection("users").document(it).update("isAdmin", true) }
                            showAdmin = true
                        }) { auth.signOut() }
                    }
                }
            }
            joinTarget?.let { t ->
                JoinDialog(t, { joinTarget = null }) { gid ->
                    user?.uid?.let { uid ->
                        db.collection("registrations").add(mapOf("userId" to uid, "userName" to profile.name, "userEmail" to profile.email, "inGameId" to gid, "tournamentId" to t.id, "tournamentTitle" to t.title, "mode" to t.mode, "time" to t.time, "prize" to t.prize, "joinedAt" to System.currentTimeMillis()))
                    }
                    joinTarget = null; selected = Page.Matches
                }
            }
        }
    }
}

@Composable
private fun BrandLogo(size: Int = 56) {
    val ctx = LocalContext.current
    val resId = remember { ctx.resources.getIdentifier("ksg_logo", "drawable", ctx.packageName) }
    if (resId != 0) {
        Image(painterResource(resId), "KSG Battle", Modifier.size(size.dp).clip(RoundedCornerShape(14.dp)).border(1.5.dp, Pink, RoundedCornerShape(14.dp)))
    } else {
        Box(Modifier.size(size.dp).background(Brush.linearGradient(listOf(Pink, Color(0xFF7B1038))), RoundedCornerShape(14.dp)), Alignment.Center) {
            Text("KSG", color = Color.White, fontWeight = FontWeight.Black, fontSize = (size / 3).sp)
        }
    }
}

@Composable
internal fun ScreenColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().background(Navy).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp), content = content)
}

@Composable
internal fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(topStart = 6.dp, topEnd = 16.dp, bottomEnd = 6.dp, bottomStart = 16.dp)
    Column(
        modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFF172644), Color(0xFF0E172B))), shape)
            .border(1.dp, Brush.linearGradient(listOf(Pink.copy(alpha = 0.45f), Color(0xFF263B66))), shape).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp), content = content
    )
}

@Composable
internal fun ActionButton(text: String, enabled: Boolean = true, onClick: () -> Unit = {}) {
    Button(onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().height(46.dp), colors = ButtonDefaults.buttonColors(containerColor = Pink), shape = RoundedCornerShape(8.dp)) {
        Text(text, fontWeight = FontWeight.Black, letterSpacing = 0.8.sp)
    }
}

@Composable
private fun HomePage(profile: UserProfile, tournaments: List<Tournament>, joinedIds: Set<String>, onWallet: () -> Unit, onTournaments: () -> Unit, onJoin: (Tournament) -> Unit, onClaim: () -> Unit) {
    var claimed by remember { mutableStateOf(false) }
    ScreenColumn {
        Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            BrandLogo(46)
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text("KSG BATTLE ARENA", color = Pink, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                Text(profile.name, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
            Row(Modifier.background(CardBlue, CircleShape).border(1.dp, Gold.copy(0.5f), CircleShape).clickable { onWallet() }.padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("🪙 ${profile.coins}", color = Gold, fontWeight = FontWeight.Black, fontSize = 13.sp)
            }
        }
        Box(
            Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFF5C1139), Color(0xFF1A2B56), Color(0xFF0C1428))), RoundedCornerShape(16.dp))
                .border(1.dp, Pink.copy(0.6f), RoundedCornerShape(16.dp)).padding(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("🔥 SEASON 1 ESPORTS", color = Gold, fontWeight = FontWeight.Black, fontSize = 11.sp)
                Text("DOMINATE THE ARENA", fontSize = 24.sp, fontWeight = FontWeight.Black, color = Color.White)
                Text("Daily Free Fire, BGMI & COD Custom Rooms • Instant Room ID", color = Muted, fontSize = 12.sp)
                ActionButton("JOIN LIVE BATTLES", onClick = onTournaments)
            }
        }
        Text("LIVE TOURNAMENTS", color = Color.White, fontWeight = FontWeight.Black, fontSize = 16.sp, letterSpacing = 0.6.sp)
        tournaments.take(3).forEach { t -> TournamentItemCard(t, joinedIds.contains(t.id)) { onJoin(t) } }
        Panel {
            Text("🎁 DAILY REWARD", color = Gold, fontWeight = FontWeight.Black, fontSize = 12.sp)
            Text("Claim +50 bonus coins to your KSG Wallet.", color = Muted, fontSize = 12.sp)
            ActionButton(if (claimed) "CLAIMED (+50 COINS) ✓" else "CLAIM +50 COINS", !claimed) { claimed = true; onClaim() }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun TournamentItemCard(t: Tournament, joined: Boolean, onJoin: () -> Unit) {
    val accent = when (t.game.uppercase()) {
        "BGMI" -> Color(0xFF29B6F6)
        "CALL OF DUTY" -> Gold
        else -> Pink
    }
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.background(accent.copy(0.2f), RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 3.dp)) {
                Text(t.game, color = accent, fontSize = 10.sp, fontWeight = FontWeight.Black)
            }
            Spacer(Modifier.width(6.dp))
            Text("• ${t.mode}", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text("● ${t.status}", color = Color(0xFF4ADE80), fontSize = 10.sp, fontWeight = FontWeight.Black)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(t.title, fontWeight = FontWeight.Black, fontSize = 17.sp)
                Text("⏰ ${t.time}", color = Muted, fontSize = 12.sp)
            }
            Box(Modifier.background(Gold.copy(0.15f), RoundedCornerShape(8.dp)).border(1.dp, Gold.copy(0.5f), RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 6.dp)) {
                Text("🏆 ${t.prize}", color = Gold, fontWeight = FontWeight.Black, fontSize = 14.sp)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("👥 ${t.slots}", color = Color.White, fontSize = 11.sp)
            Text("🎟 Entry: ${t.entryFee}", color = Pink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        ActionButton(if (joined) "REGISTERED ✓" else "JOIN BATTLE", !joined, onJoin)
    }
}

@Composable
private fun TournamentsPage(tournaments: List<Tournament>, joinedIds: Set<String>, onJoin: (Tournament) -> Unit) {
    var filter by remember { mutableStateOf("All") }
    val list = remember(tournaments, filter) { if (filter == "All") tournaments else tournaments.filter { it.mode.equals(filter, true) } }
    ScreenColumn {
        Text("Live Battles", fontSize = 25.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 18.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("All", "Solo", "Duo", "Squad").forEach { m ->
                Box(Modifier.background(if (filter == m) Pink else CardBlue, CircleShape).clickable { filter = m }.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text(m, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }
        if (list.isEmpty()) Panel { Text("No $filter matches live right now.", color = Muted) }
        else list.forEach { t -> TournamentItemCard(t, joinedIds.contains(t.id)) { onJoin(t) } }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun JoinDialog(t: Tournament, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var gid by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text("Join ${t.title}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${t.game} • ${t.mode} • Prize ${t.prize}", color = Muted, fontSize = 12.sp)
                OutlinedTextField(gid, { gid = it; err = null }, label = { Text("In-Game Name / UID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (err != null) Text(err!!, color = Pink, fontSize = 12.sp)
            }
        },
        confirmButton = { TextButton({ if (gid.isBlank()) err = "Enter UID" else onConfirm(gid.trim()) }) { Text("CONFIRM", color = Pink, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onDismiss) { Text("CANCEL") } }
    )
}

@Composable
private fun MatchesPage(matches: List<JoinedMatch>, tournaments: List<Tournament>) {
    val map = remember(tournaments) { tournaments.associateBy { it.id } }
    val clip = LocalClipboardManager.current
    var copiedMsg by remember { mutableStateOf<String?>(null) }

    ScreenColumn {
        Text("My Room ID", fontSize = 25.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 18.dp))
        if (copiedMsg != null) Text("✓ $copiedMsg copied!", color = Color(0xFF4ADE80), fontSize = 12.sp, fontWeight = FontWeight.Bold)
        if (matches.isEmpty()) {
            Panel {
                Text("NO BATTLES JOINED YET", color = Pink, fontWeight = FontWeight.Black, fontSize = 11.sp)
                Text("Battles tab se match join karein—Room ID aur Password yahan live milega.", color = Muted, fontSize = 12.sp)
            }
        } else {
            matches.forEach { m ->
                val live = map[m.tournamentId]
                val rId = live?.roomId ?: "Check soon"
                val rPass = live?.roomPass ?: "Hidden"
                Panel {
                    Text("✓ REGISTERED • ${m.mode}", color = Color(0xFF4ADE80), fontWeight = FontWeight.Black, fontSize = 11.sp)
                    Text(m.tournamentTitle, fontWeight = FontWeight.Black, fontSize = 18.sp)
                    Text("Player UID: ${m.inGameId}  •  ${m.time}", color = Muted, fontSize = 12.sp)
                    Row(Modifier.fillMaxWidth().background(Color(0xFF0A1224), RoundedCornerShape(8.dp)).padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("ROOM ID: $rId", color = Gold, fontWeight = FontWeight.Black, fontSize = 13.sp)
                            Text("PASSWORD: $rPass", color = Pink, fontWeight = FontWeight.Black, fontSize = 13.sp)
                        }
                        IconButton({ clip.setText(AnnotatedString("$rId / $rPass")); copiedMsg = "Room ID & Password" }) {
                            Icon(Icons.Default.ContentCopy, "Copy", tint = Color.White)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun WalletPage(profile: UserProfile) {
    val total = profile.deposit + profile.winning + profile.bonus
    ScreenColumn {
        Text("KSG Wallet", fontSize = 25.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 18.dp))
        Panel {
                        Text("TOTAL BALANCE", color = Muted, fontSize = 11.sp)
            Text("₹$total", fontSize = 32.sp, fontWeight = FontWeight.Black, color = Gold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("Deposit" to "₹${profile.deposit}", "Winning" to "₹${profile.winning}", "Bonus" to "₹${profile.bonus}").forEach { (k, v) ->
                    Column(Modifier.background(Color(0xFF0A1224), RoundedCornerShape(8.dp)).padding(10.dp)) {
                        Text(k, color = Muted, fontSize = 10.sp); Text(v, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        WalletActionSection(playerName = profile.name, winningBalance = profile.winning.toInt())
        
        
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun ProfilePage(profile: UserProfile, uid: String, onOpenAdmin: () -> Unit, onLogout: () -> Unit) {
    var askPin by remember { mutableStateOf(false) }
    var pin by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }

    ScreenColumn {
        Text("My Profile", fontSize = 25.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 18.dp))
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BrandLogo(56)
                Column(Modifier.padding(start = 12.dp)) {
                    Text(profile.name, fontSize = 18.sp, fontWeight = FontWeight.Black)
                    Text(profile.email, color = Muted, fontSize = 12.sp)
                    Text("ID: KSG-${uid.take(6).uppercase()}", color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Panel {
            Text("ORGANIZER ADMIN PANEL", color = Pink, fontWeight = FontWeight.Black, fontSize = 11.sp)
            ActionButton("OPEN ADMIN PANEL") { if (profile.isAdmin) onOpenAdmin() else { pin = ""; err = null; askPin = true } }
        }
        OutlinedButton(onLogout, modifier = Modifier.fillMaxWidth()) { Text("LOG OUT", color = Pink, fontWeight = FontWeight.Bold) }
        Spacer(Modifier.height(16.dp))
    }

    if (askPin) AlertDialog(
        onDismissRequest = { askPin = false }, title = { Text("Admin PIN") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(pin, { pin = it; err = null }, label = { Text("Enter Admin PIN") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
                if (err != null) Text(err!!, color = Pink, fontSize = 12.sp)
            }
        },
        confirmButton = { TextButton({ if (pin.trim() == "7890") { askPin = false; onOpenAdmin() } else err = "Wrong PIN" }) { Text("UNLOCK", color = Pink) } },
        dismissButton = { TextButton({ askPin = false }) { Text("CANCEL") } }
    )
}

@Composable
private fun DarkAuthInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    isPassword: Boolean = false,
    showPassword: Boolean = false,
    onTogglePassword: (() -> Unit)? = null,
    isPhone: Boolean = false,
    keyboardType: androidx.compose.ui.text.input.KeyboardType = androidx.compose.ui.text.input.KeyboardType.Text
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFFF2F2F4))
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = leadingIcon,
            contentDescription = null,
            tint = Color(0xFF4B5563),
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(10.dp))

        if (isPhone) {
            Text(
                text = "+91",
                color = Color(0xFFEA1D24),
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(22.dp)
                    .background(Color(0xFFD1D5DB))
            )
            Spacer(Modifier.width(10.dp))
        }

        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    color = Color(0xFF8E8E93),
                    fontSize = 14.sp,
                    maxLines = 1
                )
            }
            androidx.compose.foundation.text.BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = androidx.compose.ui.text.TextStyle(
                    color = Color(0xFF111827),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                ),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(Color(0xFFEA1D24)),
                visualTransformation = if (isPassword && !showPassword) {
                    PasswordVisualTransformation()
                } else {
                    androidx.compose.ui.text.input.VisualTransformation.None
                },
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = keyboardType),
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (isPassword && onTogglePassword != null) {
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .clickable { onTogglePassword() },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(20.dp)) {
                    val w = size.width
                    val h = size.height
                    val eyeColor = Color(0xFF374151)
                    val path = androidx.compose.ui.graphics.Path().apply {
                        moveTo(w * 0.08f, h * 0.5f)
                        quadraticBezierTo(w * 0.5f, h * 0.12f, w * 0.92f, h * 0.5f)
                        quadraticBezierTo(w * 0.5f, h * 0.88f, w * 0.08f, h * 0.5f)
                        close()
                    }
                    drawPath(
                        path = path,
                        color = eyeColor,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.2f)
                    )
                    drawCircle(
                        color = eyeColor,
                        radius = w * 0.14f,
                        center = androidx.compose.ui.geometry.Offset(w * 0.5f, h * 0.5f)
                    )
                    if (!showPassword) {
                        drawLine(
                            color = eyeColor,
                            start = androidx.compose.ui.geometry.Offset(w * 0.18f, h * 0.82f),
                            end = androidx.compose.ui.geometry.Offset(w * 0.82f, h * 0.18f),
                            strokeWidth = 3.2f
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthScreen(auth: FirebaseAuth, db: FirebaseFirestore) {
    val bgBlack = Color(0xFF09090B)
    val accentRed = Color(0xFFEA1D24)
    val mutedGray = Color(0xFFA1A1AA)

    var signUp by remember { mutableStateOf(false) }
    var firstName by remember { mutableStateOf("") }
    var lastName by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var mobile by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var referral by remember { mutableStateOf("") }
    var showPass by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }

    var showResetDialog by remember { mutableStateOf(false) }
    var resetEmail by remember { mutableStateOf("") }
    var resetMsg by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBlack)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.Center
    ) {
        if (!signUp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Log", color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Black)
                Text("in", color = accentRed, fontSize = 36.sp, fontWeight = FontWeight.Black)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "Welcome back! Please login to continue.",
                color = mutedGray,
                fontSize = 14.sp
            )
            Spacer(Modifier.height(32.dp))

            DarkAuthInput(
                value = username,
                onValueChange = { username = it },
                placeholder = "Username *",
                leadingIcon = Icons.Default.Person
            )
            Spacer(Modifier.height(14.dp))

            DarkAuthInput(
                value = pass,
                onValueChange = { pass = it },
                placeholder = "Password *",
                leadingIcon = Icons.Default.Lock,
                isPassword = true,
                showPassword = showPass,
                onTogglePassword = { showPass = !showPass },
                keyboardType = androidx.compose.ui.text.input.KeyboardType.Password
            )
            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Forgot Password? ", color = mutedGray, fontSize = 12.sp)
                Text(
                    "Reset Now",
                    color = accentRed,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable {
                        resetEmail = if (username.contains("@")) username.trim() else ""
                        resetMsg = null
                        showResetDialog = true
                    }
                )
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Regist", color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Black)
                Text("er", color = accentRed, fontSize = 36.sp, fontWeight = FontWeight.Black)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "Create your account to get started.",
                color = mutedGray,
                fontSize = 14.sp
            )
            Spacer(Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DarkAuthInput(
                    value = firstName,
                    onValueChange = { firstName = it },
                    placeholder = "First Name",
                    leadingIcon = Icons.Default.Person,
                    modifier = Modifier.weight(1f)
                )
                DarkAuthInput(
                    value = lastName,
                    onValueChange = { lastName = it },
                    placeholder = "Last Name",
                    leadingIcon = Icons.Default.Person,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(12.dp))

            DarkAuthInput(
                value = username,
                onValueChange = { username = it },
                placeholder = "Username *",
                leadingIcon = Icons.Default.Person
            )
            Spacer(Modifier.height(12.dp))

            DarkAuthInput(
                value = mobile,
                onValueChange = { mobile = it.filter { ch -> ch.isDigit() }.take(10) },
                placeholder = "Mobile Number",
                leadingIcon = Icons.Default.Call,
                isPhone = true,
                keyboardType = androidx.compose.ui.text.input.KeyboardType.Phone
            )
            Spacer(Modifier.height(12.dp))

            DarkAuthInput(
                value = email,
                onValueChange = { email = it },
                placeholder = "Email",
                leadingIcon = Icons.Default.Email,
                keyboardType = androidx.compose.ui.text.input.KeyboardType.Email
            )
            Spacer(Modifier.height(12.dp))

            DarkAuthInput(
                value = pass,
                onValueChange = { pass = it },
                placeholder = "Password *",
                leadingIcon = Icons.Default.Lock,
                isPassword = true,
                showPassword = showPass,
                onTogglePassword = { showPass = !showPass },
                keyboardType = androidx.compose.ui.text.input.KeyboardType.Password
            )
            Spacer(Modifier.height(12.dp))

            DarkAuthInput(
                value = referral,
                onValueChange = { referral = it },
                placeholder = "Referral Code (Optional)",
                leadingIcon = Icons.Default.Share
            )
        }

        if (err != null) {
            Spacer(Modifier.height(12.dp))
            Text(err!!, color = accentRed, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }

        Spacer(Modifier.height(24.dp))

        if (loading) {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = accentRed)
            }
        } else {
            Button(
                onClick = {
                    err = null
                    val p = pass.trim()
                    if (signUp) {
                        val u = username.trim()
                        val e = email.trim()
                        if (u.isEmpty()) {
                            err = "Username zaroori hai."
                            return@Button
                        }
                        if (!e.contains("@")) {
                            err = "Valid Email dalein."
                            return@Button
                        }
                        if (p.length < 6) {
                            err = "Password kam se kam 6 akshar ka hona chahiye."
                            return@Button
                        }
                        loading = true
                        val fullName = "${firstName.trim()} ${lastName.trim()}".trim().ifEmpty { u }
                        auth.createUserWithEmailAndPassword(e, p)
                            .addOnSuccessListener { r ->
                                r.user?.uid?.let { uid ->
                                    db.collection("users").document(uid).set(
                                        mapOf(
                                            "uid" to uid,
                                            "firstName" to firstName.trim(),
                                            "lastName" to lastName.trim(),
                                            "name" to fullName,
                                            "username" to u,
                                            "usernameLower" to u.lowercase(),
                                            "phone" to mobile.trim(),
                                            "email" to e,
                                            "referralCode" to referral.trim(),
                                            "coins" to 0L,
                                            "deposit" to 0L,
                                            "winning" to 0L,
                                            "bonus" to 0L,
                                            "isAdmin" to false
                                        )
                                    )
                                }
                                loading = false
                            }
                            .addOnFailureListener {
                                loading = false
                                err = it.localizedMessage
                            }
                    } else {
                        val uInput = username.trim()
                        if (uInput.isEmpty() || p.length < 6) {
                            err = "Sahi Username/Email aur 6+ akshar ka Password dalein."
                            return@Button
                        }
                        loading = true
                        if (uInput.contains("@")) {
                            auth.signInWithEmailAndPassword(uInput, p)
                                .addOnSuccessListener { loading = false }
                                .addOnFailureListener {
                                    loading = false
                                    err = it.localizedMessage
                                }
                        } else {
                            db.collection("users")
                                .whereEqualTo("usernameLower", uInput.lowercase())
                                .limit(1)
                                .get()
                                .addOnSuccessListener { snap ->
                                    val foundEmail = snap.documents.firstOrNull()?.getString("email")
                                    if (foundEmail.isNullOrEmpty()) {
                                        loading = false
                                        err = "Username nahi mila. Apna Username ya Email check karein."
                                    } else {
                                        auth.signInWithEmailAndPassword(foundEmail, p)
                                            .addOnSuccessListener { loading = false }
                                            .addOnFailureListener {
                                                loading = false
                                                err = it.localizedMessage
                                            }
                                    }
                                }
                                .addOnFailureListener {
                                    loading = false
                                    err = "Login mein dikkat aayi, apna Email daal kar try karein."
                                }
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = accentRed)
            ) {
                Text(
                    text = if (signUp) "Sign Up" else "Login",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(Modifier.height(18.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(1.dp)
                    .background(Color(0xFF27272A))
            )
            Text(
                "  OR  ",
                color = Color(0xFF71717A),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(1.dp)
                    .background(Color(0xFF27272A))
            )
        }

        Spacer(Modifier.height(18.dp))

        OutlinedButton(
            onClick = {
                signUp = !signUp
                err = null
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = CircleShape,
            border = BorderStroke(1.5.dp, accentRed),
            colors = ButtonDefaults.outlinedButtonColors(containerColor = bgBlack)
        ) {
            if (!signUp) {
                Text(
                    "Create new account",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            } else {
                Text("Already have an account? ", color = Color.White, fontSize = 14.sp)
                Text(
                    "Login",
                    color = accentRed,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = Color(0xFF141417),
            title = { Text("Reset Password", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(
                        "Apna registered Email dalein, reset link aapki Gmail par bhej diya jayega:",
                        color = mutedGray,
                        fontSize = 13.sp
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = resetEmail,
                        onValueChange = { resetEmail = it },
                        label = { Text("Registered Email") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (resetMsg != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(resetMsg!!, color = Color(0xFF22C55E), fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val re = resetEmail.trim()
                        if (re.contains("@")) {
                            auth.sendPasswordResetEmail(re)
                                .addOnSuccessListener {
                                    resetMsg = "Password reset link bhej diya gaya hai! Apna Gmail check karein."
                                }
                                .addOnFailureListener {
                                                            resetMsg = it.localizedMessage
                                }
                        } else {
                            resetMsg = "Sahi Email dalein."
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = accentRed)
                ) {
                    Text("SEND LINK", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("CLOSE", color = mutedGray)
                }
            }
        )
    }
}
