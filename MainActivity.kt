package com.ksgbattle.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions

private val Navy = Color(0xFF0B1224)
private val CardBlue = Color(0xFF182747)
private val Pink = Color(0xFFFF174D)
private val Muted = Color(0xFF9BA8C0)

private data class Tournament(
    val id: String = "",
    val title: String = "",
    val game: String = "FREE FIRE",
    val mode: String = "Solo",
    val time: String = "",
    val prize: String = "₹500",
    val entryFee: String = "Free",
    val slots: String = "0/100 slots",
    val roomId: String = "Releases 15m before match",
    val roomPass: String = "Hidden",
    val status: String = "LIVE"
)

private data class JoinedMatch(
    val id: String = "",
    val tournamentId: String = "",
    val tournamentTitle: String = "",
    val inGameId: String = "",
    val mode: String = "",
    val time: String = "",
    val prize: String = ""
)

private data class UserProfile(
    val name: String = "Player",
    val email: String = "",
    val coins: Long = 250L,
    val deposit: Long = 250L,
    val winning: Long = 0L,
    val bonus: Long = 100L
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { KsgBattleApp() }
    }
}

private enum class Page(val label: String) {
    Home("Home"), Tournaments("Tournaments"), Matches("My Matches"), Wallet("Wallet"), Profile("Profile")
}

@Composable
fun KsgBattleApp() {
    val auth = remember { FirebaseAuth.getInstance() }
    val db = remember { FirebaseFirestore.getInstance() }

    var user by remember { mutableStateOf(auth.currentUser) }
    var selected by remember { mutableStateOf(Page.Home) }
    var profile by remember { mutableStateOf(UserProfile()) }
    var tournaments by remember { mutableStateOf<List<Tournament>>(emptyList()) }
    var matches by remember { mutableStateOf<List<JoinedMatch>>(emptyList()) }
    var joinTarget by remember { mutableStateOf<Tournament?>(null) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { user = it.currentUser }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    DisposableEffect(user?.uid) {
        val uid = user?.uid
        if (uid == null) {
            onDispose { }
        } else {
            val uReg = db.collection("users").document(uid).addSnapshotListener { snap, _ ->
                if (snap != null && snap.exists()) {
                    profile = UserProfile(
                        name = snap.getString("name") ?: user?.email?.substringBefore("@") ?: "Player",
                        email = snap.getString("email") ?: (user?.email ?: ""),
                        coins = snap.getLong("coins") ?: 250L,
                        deposit = snap.getLong("deposit") ?: 250L,
                        winning = snap.getLong("winning") ?: 0L,
                        bonus = snap.getLong("bonus") ?: 100L
                    )
                } else {
                    val data = mapOf(
                        "uid" to uid,
                        "name" to (user?.email?.substringBefore("@") ?: "Player"),
                        "email" to (user?.email ?: ""),
                        "coins" to 250L, "deposit" to 250L, "winning" to 0L, "bonus" to 100L
                    )
                    db.collection("users").document(uid).set(data, SetOptions.merge())
                }
            }
            val tReg = db.collection("tournaments").addSnapshotListener { snap, _ ->
                if (snap != null) {
                    tournaments = snap.documents.map { d ->
                        Tournament(
                            id = d.id,
                            title = d.getString("title") ?: "KSG Battle Match",
                            game = d.getString("game") ?: "FREE FIRE",
                            mode = d.getString("mode") ?: "Solo",
                            time = d.getString("time") ?: "Today, 7:00 PM",
                            prize = d.getString("prize") ?: "₹500",
                            entryFee = d.getString("entryFee") ?: "Free",
                            slots = d.getString("slots") ?: "48/100 slots",
                            roomId = d.getString("roomId") ?: "Releases 15m before match",
                            roomPass = d.getString("roomPass") ?: "Hidden",
                            status = d.getString("status") ?: "LIVE"
                        )
                    }
                }
            }
            val mReg = db.collection("registrations").whereEqualTo("userId", uid)
                .addSnapshotListener { snap, _ ->
                    if (snap != null) {
                        matches = snap.documents.map { d ->
                            JoinedMatch(
                                id = d.id,
                                tournamentId = d.getString("tournamentId") ?: "",
                                tournamentTitle = d.getString("tournamentTitle") ?: "Tournament",
                                inGameId = d.getString("inGameId") ?: "",
                                mode = d.getString("mode") ?: "Solo",
                                time = d.getString("time") ?: "",
                                prize = d.getString("prize") ?: ""
                            )
                        }
                    }
                }
            onDispose { uReg.remove(); tReg.remove(); mReg.remove() }
        }
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Pink, background = Navy, surface = CardBlue,
            onPrimary = Color.White, onBackground = Color.White, onSurface = Color.White
        )
    ) {
        if (user == null) {
            AuthScreen(auth, db)
        } else {
            val joinedIds = remember(matches) { matches.map { it.tournamentId }.toSet() }
            Scaffold(
                containerColor = Navy,
                bottomBar = {
                    NavigationBar(containerColor = Color(0xFF101B32), tonalElevation = 0.dp) {
                        Page.values().forEach { page ->
                            NavigationBarItem(
                                selected = selected == page,
                                onClick = { selected = page },
                                icon = {
                                    Icon(
                                        when (page) {
                                            Page.Home -> Icons.Default.Home
                                            Page.Tournaments -> Icons.Default.EmojiEvents
                                            Page.Matches -> Icons.Default.SportsEsports
                                            Page.Wallet -> Icons.Default.AccountBalanceWallet
                                            Page.Profile -> Icons.Default.Person
                                        }, contentDescription = page.label
                                    )
                                },
                                label = { Text(page.label, fontSize = 10.sp) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = Pink, selectedTextColor = Pink,
                                    indicatorColor = Color(0xFF38203B),
                                    unselectedIconColor = Muted, unselectedTextColor = Muted
                                )
                            )
                        }
                    }
                }
            ) { padding ->
                Box(Modifier.padding(padding)) {
                    when (selected) {
                        Page.Home -> HomePage(
                            profile = profile,
                            tournaments = tournaments,
                            joinedIds = joinedIds,
                            onWallet = { selected = Page.Wallet },
                            onTournaments = { selected = Page.Tournaments },
                            onJoin = { joinTarget = it },
                            onClaim = {
                                user?.uid?.let { uid ->
                                    db.collection("users").document(uid)
                                        .update(mapOf("coins" to profile.coins + 50L, "bonus" to profile.bonus + 50L))
                                }
                            }
                        )
                        Page.Tournaments -> TournamentsPage(
                            tournaments = tournaments,
                            joinedIds = joinedIds,
                            onJoin = { joinTarget = it },
                            onSeed = {
                                listOf(
                                    mapOf("title" to "Free Fire Mega Cup", "game" to "FREE FIRE", "mode" to "Solo", "time" to "Today, 7:00 PM", "prize" to "₹1,000", "entryFee" to "Free", "slots" to "48/100 slots", "roomId" to "Unlocks 15m before match", "roomPass" to "KSG2026", "status" to "LIVE"),
                                    mapOf("title" to "Duo Night Battle", "game" to "FREE FIRE", "mode" to "Duo", "time" to "Tonight, 9:00 PM", "prize" to "₹750", "entryFee" to "Free", "slots" to "32/100 slots", "roomId" to "Unlocks 15m before match", "roomPass" to "DUO99", "status" to "UPCOMING"),
                                    mapOf("title" to "Squad Clash Series", "game" to "BGMI", "mode" to "Squad", "time" to "Tomorrow, 6:00 PM", "prize" to "₹2,000", "entryFee" to "Free", "slots" to "24/50 slots", "roomId" to "Unlocks 15m before match", "roomPass" to "SQUAD77", "status" to "UPCOMING")
                                ).forEach { db.collection("tournaments").add(it) }
                            }
                        )
                        Page.Matches -> MatchesPage(matches, tournaments)
                        Page.Wallet -> WalletPage(profile)
                        Page.Profile -> ProfilePage(profile, user?.uid ?: "") { auth.signOut() }
                    }
                }
            }
            joinTarget?.let { t ->
                JoinDialog(t, onDismiss = { joinTarget = null }) { gameId ->
                    user?.uid?.let { uid ->
                        db.collection("registrations").add(
                            mapOf(
                                "userId" to uid, "userName" to profile.name, "userEmail" to profile.email,
                                "inGameId" to gameId, "tournamentId" to t.id, "tournamentTitle" to t.title,
                                "mode" to t.mode, "time" to t.time, "prize" to t.prize,
                                "joinedAt" to System.currentTimeMillis()
                            )
                        )
                    }
                    joinTarget = null
                    selected = Page.Matches
                }
            }
        }
    }
}

@Composable
private fun ScreenColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().background(Navy).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        content = content
    )
}

@Composable
private fun Header(title: String, subtitle: String? = null) {
    Column(Modifier.padding(top = 18.dp)) {
        Text(title, fontSize = 25.sp, fontWeight = FontWeight.Black, color = Color.White)
        if (subtitle != null) Text(subtitle, color = Muted, fontSize = 13.sp)
    }
}

@Composable
private fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().background(
            Brush.linearGradient(listOf(CardBlue, Color(0xFF14213B))),
            RoundedCornerShape(topStart = 4.dp, topEnd = 14.dp, bottomEnd = 4.dp, bottomStart = 14.dp)
        ).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content
    )
}

@Composable
private fun ActionButton(text: String, enabled: Boolean = true, onClick: () -> Unit = {}) {
    Button(
        onClick = onClick, enabled = enabled,
        modifier = Modifier.fillMaxWidth().height(46.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Pink),
        shape = RoundedCornerShape(7.dp)
    ) { Text(text, fontWeight = FontWeight.Bold) }
}

@Composable
private fun HomePage(
    profile: UserProfile, tournaments: List<Tournament>, joinedIds: Set<String>,
    onWallet: () -> Unit, onTournaments: () -> Unit, onJoin: (Tournament) -> Unit, onClaim: () -> Unit
) {
    var claimed by remember { mutableStateOf(false) }
    ScreenColumn {
        Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).background(Pink, RoundedCornerShape(50)), Alignment.Center) {
                Text(profile.name.take(1).uppercase(), fontWeight = FontWeight.Black, fontSize = 22.sp)
            }
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text("WELCOME BACK", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text(profile.name, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
            Column(Modifier.clickable { onWallet() }, horizontalAlignment = Alignment.End) {
                Text("🪙  ${profile.coins}", color = Color.White, fontWeight = FontWeight.Bold)
                Text("Wallet balance", color = Muted, fontSize = 10.sp)
            }
        }
        Panel {
            Text("📢  GRAND FREE FIRE TOURNAMENT IS LIVE!", color = Color.White, fontWeight = FontWeight.Bold)
            Text("Join the battle • Live updates via Firebase", color = Muted, fontSize = 12.sp)
        }
        Panel {
            Text("FEATURED BATTLE", color = Pink, fontWeight = FontWeight.Black, fontSize = 11.sp)
            Box(
                Modifier.fillMaxWidth().height(155.dp).background(
                    Brush.linearGradient(listOf(Color(0xFF4D1648), Color(0xFF152D5A), Color(0xFF091020))),
                    RoundedCornerShape(5.dp)
                ).padding(14.dp),
                contentAlignment = Alignment.BottomStart
            ) {
                Column {
                    Text("FREE FIRE", fontSize = 27.sp, fontWeight = FontWeight.Black)
                    Text("MEGA CUP  •  PRIZE POOL ₹10,000", color = Color.White, fontSize = 11.sp)
                }
            }
            ActionButton("EXPLORE TOURNAMENTS", onClick = onTournaments)
        }
        Text("FEATURED GAMES", color = Color.White, fontWeight = FontWeight.Black, fontSize = 17.sp)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf("FREE FIRE", "BGMI", "CALL OF DUTY").forEachIndexed { i, game ->
                val bg = when (i) {
                    0 -> listOf(Color(0xFF6B1948), Color(0xFF172B55))
                    1 -> listOf(Color(0xFF254D73), Color(0xFF111A30))
                    else -> listOf(Color(0xFF65502B), Color(0xFF111A30))
                }
                Box(
                    Modifier.width(145.dp).height(90.dp).background(Brush.linearGradient(bg), RoundedCornerShape(6.dp)).padding(10.dp),
                    Alignment.BottomStart
                ) { Text(game, fontWeight = FontWeight.Black) }
            }
        }
        Text("LIVE TOURNAMENTS", color = Color.White, fontWeight = FontWeight.Black, fontSize = 17.sp)
        if (tournaments.isEmpty()) {
            Panel {
                Text("No live tournaments yet.", fontWeight = FontWeight.Bold)
                Text("Tap Explore Tournaments to load sample matches.", color = Muted, fontSize = 12.sp)
                ActionButton("GO TO TOURNAMENTS", onClick = onTournaments)
            }
        } else {
            tournaments.take(3).forEach { t ->
                TournamentItemCard(t, joinedIds.contains(t.id)) { onJoin(t) }
            }
        }
        Panel {
            Text("DAILY CHECK-IN", fontWeight = FontWeight.Bold)
            Text("Claim +50 bonus coins to your Firebase wallet.", color = Muted, fontSize = 12.sp)
            ActionButton(if (claimed) "CLAIMED (+50 COINS)" else "CLAIM DAILY REWARD (+50)", !claimed) {
                claimed = true; onClaim()
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun TournamentItemCard(t: Tournament, joined: Boolean, onJoin: () -> Unit) {
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(t.title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text("${t.game} • ${t.mode} • ${t.time}", color = Muted, fontSize = 12.sp)
            }
            Text(t.prize, color = Pink, fontWeight = FontWeight.Black, fontSize = 17.sp)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("${t.slots} • Entry: ${t.entryFee}", color = Muted, fontSize = 11.sp)
            Text(t.status, color = Color(0xFF64D98B), fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
        ActionButton(if (joined) "JOINED ✓" else "JOIN TOURNAMENT", !joined, onJoin)
    }
}

@Composable
private fun TournamentsPage(
    tournaments: List<Tournament>, joinedIds: Set<String>,
    onJoin: (Tournament) -> Unit, onSeed: () -> Unit
) {
    var filter by remember { mutableStateOf("All") }
    val list = remember(tournaments, filter) {
        if (filter == "All") tournaments else tournaments.filter { it.mode.equals(filter, true) }
    }
    ScreenColumn {
        Header("Tournaments", "Live matches synced from Firebase")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("All", "Solo", "Duo", "Squad").forEach { mode ->
                val active = filter == mode
                Box(
                    Modifier.background(if (active) Pink else CardBlue, RoundedCornerShape(20.dp))
                        .clickable { filter = mode }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(mode, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }
        if (tournaments.isEmpty()) {
            Panel {
                Text("Firebase Database is Ready!", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text("Neeche button dabakar 3 sample tournaments add karein:", color = Muted, fontSize = 12.sp)
                ActionButton("LOAD SAMPLE TOURNAMENTS", onClick = onSeed)
            }
        } else if (list.isEmpty()) {
            Panel { Text("No $filter tournaments available right now.", color = Muted) }
        } else {
                list.forEach { t -> TournamentItemCard(t, joinedIds.contains(t.id)) { onJoin(t) } }
    }
    Spacer(Modifier.height(16.dp))
}
}

@Composable
private fun JoinDialog(t: Tournament, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var gameId by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Join ${t.title}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${t.mode} • ${t.time} • Prize: ${t.prize}", color = Muted, fontSize = 12.sp)
                OutlinedTextField(
                    value = gameId, onValueChange = { gameId = it; err = null },
                    label = { Text("In-Game Name / Game UID") }, singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                if (err != null) Text(err!!, color = Pink, fontSize = 12.sp)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (gameId.isBlank()) err = "Enter your Game UID or Name" else onConfirm(gameId.trim())
            }) { Text("CONFIRM JOIN", color = Pink, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("CANCEL") } }
    )
}

@Composable
private fun MatchesPage(matches: List<JoinedMatch>, tournaments: List<Tournament>) {
    val map = remember(tournaments) { tournaments.associateBy { it.id } }
    ScreenColumn {
        Header("My Matches", "Your joined battles & live Room ID")
        if (matches.isEmpty()) {
            Panel {
                Text("NO MATCHES JOINED YET", color = Pink, fontWeight = FontWeight.Black, fontSize = 11.sp)
                Text("Tournaments tab se match join karein—Room ID aur Password yahan live dikhega.", color = Muted, fontSize = 12.sp)
            }
        } else {
            matches.forEach { m ->
                val live = map[m.tournamentId]
                Panel {
                    Text("REGISTERED", color = Color(0xFF64D98B), fontWeight = FontWeight.Black, fontSize = 11.sp)
                    Text(m.tournamentTitle, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text("${m.time} • ${m.mode} • Prize: ${m.prize}", color = Muted, fontSize = 12.sp)
                    Text("Player ID: ${m.inGameId}", color = Color.White, fontSize = 12.sp)
                    Text("Room ID: ${live?.roomId ?: "Check soon"}", color = Pink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("Password: ${live?.roomPass ?: "Hidden"}", color = Pink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Panel {
            Text("LEADERBOARD PREVIEW", fontWeight = FontWeight.Black)
            listOf("1. ShadowX  •  18 pts", "2. KSG Warrior  •  15 pts", "3. Phantom  •  12 pts").forEach { Text(it, color = Muted) }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun WalletPage(profile: UserProfile) {
    val total = profile.deposit + profile.winning + profile.bonus
    ScreenColumn {
        Header("My Wallet", "Synced with Firebase account")
        Panel {
            Text("TOTAL BALANCE", color = Muted, fontSize = 11.sp)
            Text("₹$total", fontSize = 31.sp, fontWeight = FontWeight.Black)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                BalanceTile("Deposit", "₹${profile.deposit}")
                BalanceTile("Winning", "₹${profile.winning}")
                BalanceTile("Bonus", "₹${profile.bonus}")
            }
        }
        ActionButton("ADD MONEY (COMING SOON)", enabled = false)
        OutlinedButton(onClick = {}, modifier = Modifier.fillMaxWidth()) { Text("WITHDRAW (COMING SOON)", color = Color.White) }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun BalanceTile(label: String, amount: String) {
    Column(Modifier.background(Color(0xFF0E1A31), RoundedCornerShape(6.dp)).padding(9.dp)) {
        Text(label, color = Muted, fontSize = 10.sp)
        Text(amount, color = Color.White, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ProfilePage(profile: UserProfile, uid: String, onLogout: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    ScreenColumn {
        Header("My Profile", "Manage your KSG BATTLE account")
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(58.dp).background(Pink, RoundedCornerShape(50)), Alignment.Center) {
                    Text(profile.name.take(1).uppercase(), fontSize = 25.sp, fontWeight = FontWeight.Black)
                }
                Column(Modifier.padding(start = 12.dp)) {
                    Text(profile.name, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(profile.email, color = Muted, fontSize = 12.sp)
                    Text("UID: KSG-${uid.take(6).uppercase()}", color = Pink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        listOf("My Teams & Statistics", "Notifications & Settings", "Privacy Policy", "Terms & Conditions", "Help Centre").forEach {
            Panel {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(it, fontWeight = FontWeight.Medium)
                    Text("›", color = Pink, fontSize = 20.sp)
                }
            }
        }
        OutlinedButton(onClick = { confirm = true }, modifier = Modifier.fillMaxWidth()) { Text("LOG OUT", color = Pink) }
        Spacer(Modifier.height(16.dp))
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Log out?") },
        text = { Text("Are you sure you want to log out?") },
        confirmButton = { TextButton(onClick = { confirm = false; onLogout() }) { Text("LOG OUT", color = Pink) } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("CANCEL") } }
    )
}

@Composable
private fun AuthScreen(auth: FirebaseAuth, db: FirebaseFirestore) {
    var signUp by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }

    Column(
        Modifier.fillMaxSize().background(Navy).verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text("KSG", color = Color.White, fontSize = 46.sp, fontWeight = FontWeight.Black)
        Text("BATTLE", color = Pink, fontSize = 42.sp, fontWeight = FontWeight.Black)
        Text("PLAY • COMPETE • WIN", color = Muted)
        Spacer(Modifier.height(24.dp))
        if (signUp) {
            OutlinedTextField(name, { name = it; err = null }, label = { Text("Player Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
        }
        OutlinedTextField(email, { email = it; err = null }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(pass, { pass = it; err = null }, label = { Text("Password (min 6 chars)") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
        if (err != null) { Spacer(Modifier.height(8.dp)); Text(err!!, color = Pink, fontSize = 12.sp) }
        Spacer(Modifier.height(16.dp))
        if (loading) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Pink) }
        } else {
            ActionButton(if (signUp) "CREATE ACCOUNT" else "LOGIN") {
                val e = email.trim(); val p = pass.trim()
                if (e.isEmpty() || p.length < 6) { err = "Valid email aur 6+ akshar ka password dalein."; return@ActionButton }
                loading = true; err = null
                if (signUp) {
                    auth.createUserWithEmailAndPassword(e, p).addOnSuccessListener { res ->
                        res.user?.uid?.let { uid ->
                            db.collection("users").document(uid).set(
                                mapOf("uid" to uid, "name" to name.trim().ifEmpty { e.substringBefore("@") }, "email" to e, "coins" to 250L, "deposit" to 250L, "winning" to 0L, "bonus" to 100L)
                            )
                        }
                        loading = false
                    }.addOnFailureListener { loading = false; err = it.localizedMessage ?: "Signup failed" }
                } else {
                    auth.signInWithEmailAndPassword(e, p).addOnSuccessListener { loading = false }
                        .addOnFailureListener { loading = false; err = it.localizedMessage ?: "Login failed" }
                }
            }
        }
        TextButton(onClick = { signUp = !signUp; err = null }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text(if (signUp) "Already have an account? Login" else "New player? Create account", color = Pink)
        }
    }
}

