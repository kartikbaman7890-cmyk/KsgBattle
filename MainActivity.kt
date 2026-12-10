package com.ksgbattle.app

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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

internal val Navy = Color(0xFF09090D)
internal val CardBlue = Color(0xFF1E1235)
internal val NavBarDark = Color(0xFF110D1B)
internal val DividerPurple = Color(0xFF382461)
internal val Pink = Color(0xFFE5192B)
internal val Gold = Color(0xFFFFC107)
internal val VerifiedGreen = Color(0xFF2ECC71)
internal val Muted = Color(0xFFA098B5)

internal data class Tournament(
    val id: String = "",
    val title: String = "",
    val game: String = "FREE FIRE",
    val mode: String = "Solo",
    val time: String = "",
    val prize: String = "₹500",
    val entryFee: String = "Free",
    val slots: String = "0/100 slots",
    val roomId: String = "Unlocks 15m before match",
    val roomPass: String = "Hidden",
    val status: String = "LIVE"
)

internal data class JoinedMatch(
    val id: String = "",
    val tournamentId: String = "",
    val tournamentTitle: String = "",
    val inGameId: String = "",
    val mode: String = "Solo",
    val time: String = "",
    val prize: String = ""
)

internal data class UserProfile(
    val name: String = "Player",
    val email: String = "",
    val coins: Long = 0L,
    val deposit: Long = 0L,
    val winning: Long = 0L,
    val bonus: Long = 0L,
    val kills: Long = 0L,
    val isAdmin: Boolean = false
)

internal data class WalletRequest(
    val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val type: String = "DEPOSIT",
    val amount: Long = 0L,
    val details: String = "",
    val status: String = "PENDING"
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { KsgBattleApp() }
    }
}

private enum class MainTab(val label: String) {
    Earn("Earn"),
    Play("Play"),
    Account("Account")
}

private enum class SubScreen {
    None, Wallet, Matches, Transactions, Statistics, Rewards,
    Referrals, Announcement, TopPlayers, Leaderboard,
    Tutorial, About, Support, Terms
}

@Composable
fun KsgBattleApp() {
    val auth = remember { FirebaseAuth.getInstance() }
    val db = remember { FirebaseFirestore.getInstance() }
    val context = LocalContext.current

    var user by remember { mutableStateOf(auth.currentUser) }
    var selectedTab by remember { mutableStateOf(MainTab.Account) }
    var activeSubScreen by remember { mutableStateOf(SubScreen.None) }
    var showAdmin by remember { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var isHinglish by remember { mutableStateOf(false) }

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
        val uid = user?.uid ?: return@DisposableEffect onDispose {}
        val uReg = db.collection("users").document(uid).addSnapshotListener { s, _ ->
            if (s != null && s.exists()) {
                profile = UserProfile(
                    name = s.getString("name") ?: user?.email?.substringBefore("@") ?: "Player",
                    email = user?.email ?: "",
                    coins = s.getLong("coins") ?: 0L,
                    deposit = s.getLong("deposit") ?: 0L,
                    winning = s.getLong("winning") ?: 0L,
                    bonus = s.getLong("bonus") ?: 0L,
                    kills = s.getLong("kills") ?: 0L,
                    isAdmin = s.getBoolean("isAdmin") ?: false
                )
            } else {
                db.collection("users").document(uid).set(
                    mapOf(
                        "uid" to uid,
                        "name" to (user?.email?.substringBefore("@") ?: "Player"),
                        "email" to (user?.email ?: ""),
                        "coins" to 0L,
                        "deposit" to 0L,
                        "winning" to 0L,
                        "bonus" to 0L,
                        "kills" to 0L
                    ),
                    SetOptions.merge()
                )
            }
        }

        val tReg = db.collection("tournaments").addSnapshotListener { s, _ ->
            if (s != null) {
                tournaments = s.documents.map { d ->
                    Tournament(
                        id = d.id,
                        title = d.getString("title") ?: "KSG Match",
                        game = d.getString("game") ?: "FREE FIRE",
                        mode = d.getString("mode") ?: "Solo",
                        time = d.getString("time") ?: "Today, 8:00 PM",
                        prize = d.getString("prize") ?: "₹500",
                        entryFee = d.getString("entryFee") ?: "Free",
                        slots = d.getString("slots") ?: "0/100 slots",
                        roomId = d.getString("roomId") ?: "Unlocks 15m before match",
                        roomPass = d.getString("roomPass") ?: "Hidden",
                        status = d.getString("status") ?: "LIVE"
                    )
                }
            }
        }

        val mReg = db.collection("registrations").whereEqualTo("userId", uid).addSnapshotListener { s, _ ->
            if (s != null) {
                matches = s.documents.map { d ->
                    JoinedMatch(
                        id = d.id,
                        tournamentId = d.getString("tournamentId") ?: "",
                        tournamentTitle = d.getString("tournamentTitle") ?: "Match",
                        inGameId = d.getString("inGameId") ?: "",
                        mode = d.getString("mode") ?: "Solo",
                        time = d.getString("time") ?: "",
                        prize = d.getString("prize") ?: ""
                    )
                }
            }
        }

        onDispose {
            uReg.remove()
            tReg.remove()
            mReg.remove()
        }
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Pink,
            background = Navy,
            surface = CardBlue,
            onPrimary = Color.White,
            onBackground = Color.White,
            onSurface = Color.White
        )
    ) {
        when {
            user == null -> AuthScreen(auth, db)
            showAdmin -> AdminPanelScreen(db, tournaments) { showAdmin = false }
            else -> {
                val joinedIds = remember(matches) { matches.map { it.tournamentId }.toSet() }
                Scaffold(
                    containerColor = Navy,
                    topBar = {
                        PrimexTopBar(
                            balance = profile.coins,
                            onSupportClick = { activeSubScreen = SubScreen.Support },
                            onWalletClick = { activeSubScreen = SubScreen.Wallet }
                        )
                    },
                    bottomBar = {
                        NavigationBar(containerColor = NavBarDark, tonalElevation = 0.dp) {
                            MainTab.values().forEach { tab ->
                                val isSelected = selectedTab == tab && activeSubScreen == SubScreen.None
                                val iconTint = when {
                                    tab == MainTab.Earn && isSelected -> Gold
                                    isSelected -> Color.White
                                    else -> Muted
                                }
                                NavigationBarItem(
                                    selected = isSelected,
                                    onClick = {
                                        activeSubScreen = SubScreen.None
                                        selectedTab = tab
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = when (tab) {
                                                MainTab.Earn -> Icons.Default.MonetizationOn
                                                MainTab.Play -> Icons.Default.SportsEsports
                                                MainTab.Account -> Icons.Default.Person
                                            },
                                            contentDescription = tab.label,
                                            tint = iconTint,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            fontSize = 11.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isSelected) Color.White else Muted
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(indicatorColor = Color.Transparent)
                                )
                            }
                        }
                    }
                ) { pad ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Navy)
                            .padding(pad)
                    ) {
                        if (activeSubScreen != SubScreen.None) {
                            SubScreenHost(
                                screen = activeSubScreen,
                                profile = profile,
                                uid = user?.uid ?: "",
                                db = db,
                                matches = matches,
                                tournaments = tournaments,
                                onBack = { activeSubScreen = SubScreen.None }
                            )
                        } else {
                            when (selectedTab) {
                                MainTab.Earn -> EarnScreen(
                                    profile = profile,
                                    uid = user?.uid ?: "",
                                    onClaimDaily = {
                                        user?.uid?.let { uid ->
                                            db.collection("users").document(uid).update(
                                                mapOf("coins" to profile.coins + 50L, "bonus" to profile.bonus + 50L)
                                            )
                                            Toast.makeText(context, "+50 Bonus Coins Added!", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                )
                                MainTab.Play -> PlayScreen(
                                    tournaments = tournaments,
                                    joinedIds = joinedIds,
                                    onJoin = { joinTarget = it },
                                    onMyMatches = { activeSubScreen = SubScreen.Matches }
                                )
                                MainTab.Account -> AccountScreen(
                                    profile = profile,
                                    matchesCount = matches.size,
                                    isHinglish = isHinglish,
                                    onNavigate = { target -> activeSubScreen = target },
                                    onLanguageClick = { showLanguageDialog = true },
                                    onShareClick = {
                                        val refCode = "KSG-${(user?.uid ?: "PLAYER").take(6).uppercase()}"
                                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, "Join KSG BATTLE Esports Tournaments! Use Referral Code: $refCode")
                                        }
                                        context.startActivity(Intent.createChooser(sendIntent, "Share KSG Battle"))
                                    },
                                    onAdminClick = {
                                        if (profile.isAdmin) showAdmin = true else showPinDialog = true
                                    },
                                    onLogout = { auth.signOut() }
                                )
                            }
                        }
                    }
                }

                joinTarget?.let { target ->
                    JoinDialog(target, onDismiss = { joinTarget = null }) { gid ->
                        user?.uid?.let { uid ->
                            db.collection("registrations").add(
                                mapOf(
                                    "userId" to uid,
                                    "userName" to profile.name,
                                    "tournamentId" to target.id,
                                    "tournamentTitle" to target.title,
                                    "inGameId" to gid,
                                    "mode" to target.mode,
                                    "time" to target.time,
                                    "prize" to target.prize
                                )
                            )
                            Toast.makeText(context, "Match Joined!", Toast.LENGTH_SHORT).show()
                        }
                        joinTarget = null
                        activeSubScreen = SubScreen.Matches
                    }
                }

                if (showPinDialog) {
                    AdminPinDialog(
                        onDismiss = { showPinDialog = false },
                        onSuccess = {
                            showPinDialog = false
                            user?.uid?.let { db.collection("users").document(it).update("isAdmin", true) }
                            showAdmin = true
                        }
                    )
                }

                if (showLanguageDialog) {
                    AlertDialog(
                        onDismissRequest = { showLanguageDialog = false },
                        containerColor = CardBlue,
                        title = { Text("Select Language", color = Color.White, fontWeight = FontWeight.Bold) },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = { isHinglish = false; showLanguageDialog = false },
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(containerColor = if (!isHinglish) Pink else DividerPurple)
                                ) { Text("English", color = Color.White, fontWeight = FontWeight.Bold) }
                                Button(
                                    onClick = { isHinglish = true; showLanguageDialog = false },
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(containerColor = if (isHinglish) Pink else DividerPurple)
                                ) { Text("Hinglish (हिंदी + English)", color = Color.White, fontWeight = FontWeight.Bold) }
                            }
                        },
                        confirmButton = {}
                    )
                }
            }
        }
    }
}
@Composable
private fun PrimexTopBar(
    balance: Long,
    onSupportClick: () -> Unit,
    onWalletClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Navy)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(CardBlue)
                .border(1.5.dp, Pink, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            BrandLogo(size = 36, circular = true)
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 10.dp)
        ) {
            Text("Welcome Back,", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Text("KSG Battle", color = Pink, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
        }

        IconButton(onClick = onSupportClick, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Default.HeadsetMic, contentDescription = "Support", tint = Color.White, modifier = Modifier.size(22.dp))
        }

        Spacer(modifier = Modifier.width(6.dp))

        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(Pink)
                .clickable { onWalletClick() }
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(Gold),
                contentAlignment = Alignment.Center
            ) {
                Text("₹", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Black)
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text("$balance.0", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.width(6.dp))
            Icon(Icons.Default.Add, contentDescription = "Add Coins", tint = Color.White, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun BrandLogo(size: Int = 96, circular: Boolean = true) {
    val ctx = LocalContext.current
    val resId = remember { ctx.resources.getIdentifier("ksg_logo", "drawable", ctx.packageName) }
    val shape = if (circular) CircleShape else RoundedCornerShape(16.dp)
    if (resId != 0) {
        Image(
            painter = painterResource(resId),
            contentDescription = "KSG Battle",
            modifier = Modifier.size(size.dp).clip(shape)
        )
    } else {
        Box(
            modifier = Modifier
                .size(size.dp)
                .clip(shape)
                .background(Brush.radialGradient(listOf(Color(0xFF0A3D7A), Color(0xFF06152D)))),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("KSG", color = Color(0xFF38BDF8), fontWeight = FontWeight.Black, fontSize = (size / 3.4).sp)
                if (size >= 60) {
                    Text("BATTLE", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = (size / 8.5).sp, letterSpacing = 1.sp)
                }
            }
        }
    }
}

@Composable
private fun AccountScreen(
    profile: UserProfile,
    matchesCount: Int,
    isHinglish: Boolean,
    onNavigate: (SubScreen) -> Unit,
    onLanguageClick: () -> Unit,
    onShareClick: () -> Unit,
    onAdminClick: () -> Unit,
    onLogout: () -> Unit
) {
    var pushEnabled by remember { mutableStateOf(true) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Navy)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .size(104.dp)
                .clip(CircleShape)
                .border(2.dp, Color(0xFF38BDF8).copy(alpha = 0.75f), CircleShape)
                .padding(3.dp),
            contentAlignment = Alignment.Center
        ) {
            BrandLogo(size = 96, circular = true)
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(profile.name, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(4.dp))
        Text(if (isHinglish) "Verified अकाउंट" else "Verified", color = VerifiedGreen, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Spacer(modifier = Modifier.height(18.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(CardBlue)
                .padding(vertical = 18.dp, horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("$matchesCount", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Text("Matches", color = Muted, fontSize = 12.sp)
                Text("Played", color = Muted, fontSize = 12.sp)
            }
            Box(modifier = Modifier.width(1.dp).height(44.dp).background(DividerPurple))
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${profile.kills}", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Text("Total", color = Muted, fontSize = 12.sp)
                Text("Killed", color = Muted, fontSize = 12.sp)
            }
            Box(modifier = Modifier.width(1.dp).height(44.dp).background(DividerPurple))
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(16.dp).clip(CircleShape).background(Gold), contentAlignment = Alignment.Center) {
                        Text("₹", color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.Black)
                    }
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("${profile.winning}", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text("Amount", color = Muted, fontSize = 12.sp)
                Text("Won", color = Muted, fontSize = 12.sp)
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(CardBlue)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Notifications, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(16.dp))
            Text("Push Notification", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            Switch(
                checked = pushEnabled,
                onCheckedChange = { pushEnabled = it },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Pink,
                    checkedTrackColor = Pink.copy(alpha = 0.35f),
                    uncheckedThumbColor = Color.LightGray,
                    uncheckedTrackColor = DividerPurple
                )
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        AccountMenuCard(Icons.Default.AccountCircle, "My Profile") { onNavigate(SubScreen.Statistics) }
        AccountMenuCard(Icons.Default.AccountBalanceWallet, "My Wallet") { onNavigate(SubScreen.Wallet) }
        AccountMenuCard(Icons.Default.SportsEsports, "My Matches") { onNavigate(SubScreen.Matches) }
        AccountMenuCard(Icons.Default.History, "Transaction History") { onNavigate(SubScreen.Transactions) }
        AccountMenuCard(Icons.Default.BarChart, "My Statistics") { onNavigate(SubScreen.Statistics) }
        AccountMenuCard(Icons.Default.CardGiftcard, "My Rewards") { onNavigate(SubScreen.Rewards) }
        AccountMenuCard(Icons.Default.Group, "My Referrals") { onNavigate(SubScreen.Referrals) }
        AccountMenuCard(Icons.Default.Flag, "Announcement") { onNavigate(SubScreen.Announcement) }
        AccountMenuCard(Icons.Default.Star, "Top Players") { onNavigate(SubScreen.TopPlayers) }
        AccountMenuCard(Icons.Default.Leaderboard, "Leaderboard") { onNavigate(SubScreen.Leaderboard) }
        AccountMenuCard(Icons.Default.Help, "App Tutorial") { onNavigate(SubScreen.Tutorial) }
        AccountMenuCard(Icons.Default.Info, "About us") { onNavigate(SubScreen.About) }
        AccountMenuCard(Icons.Default.HeadsetMic, "Customer Support") { onNavigate(SubScreen.Support) }
        AccountMenuCard(Icons.Default.Share, "Share App") { onShareClick() }
        AccountMenuCard(Icons.Default.Description, "Terms & Conditions") { onNavigate(SubScreen.Terms) }
        AccountMenuCard(Icons.Default.Language, "Change Language") { onLanguageClick() }
        AccountMenuCard(Icons.Default.Code, "Admin Panel", badgeText = "ADMIN 7890", onClick = onAdminClick)
        AccountMenuCard(Icons.Default.PowerSettingsNew, "Logout") { onLogout() }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(CardBlue)
                .padding(vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("Version : 4", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }

        Spacer(modifier = Modifier.height(20.dp))
    }
}

@Composable
private fun AccountMenuCard(icon: ImageVector, title: String, badgeText: String? = null, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(CardBlue)
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = title, tint = Color.White, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(16.dp))
        Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
        if (badgeText != null) {
            Box(modifier = Modifier.clip(CircleShape).background(Gold).padding(horizontal = 10.dp, vertical = 4.dp)) {
                Text(badgeText, color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.Black)
            }
            Spacer(modifier = Modifier.width(8.dp))
        }
        Icon(Icons.Default.KeyboardArrowRight, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
    }
}
 @Composable
private fun PlayScreen(
    tournaments: List<Tournament>,
    joinedIds: Set<String>,
    onJoin: (Tournament) -> Unit,
    onMyMatches: () -> Unit
) {
    var selectedGame by remember { mutableStateOf("ALL") }
    val games = listOf("ALL", "FREE FIRE", "BGMI", "COD")
    val filtered = remember(tournaments, selectedGame) {
        if (selectedGame == "ALL") tournaments
        else tournaments.filter { it.game.equals(selectedGame, ignoreCase = true) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Navy)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Spacer(modifier = Modifier.height(4.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF331559), CardBlue)))
                .border(1.dp, Pink.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                .padding(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("SEASON 1 ESPORTS", color = Gold, fontWeight = FontWeight.Black, fontSize = 11.sp)
                Text("DOMINATE THE ARENA", color = Color.White, fontWeight = FontWeight.Black, fontSize = 22.sp)
                Text("Daily Free Fire, BGMI & COD Custom Rooms • Instant Room ID", color = Muted, fontSize = 12.sp)
                Button(
                    onClick = onMyMatches,
                    colors = ButtonDefaults.buttonColors(containerColor = Pink),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("MY ROOM ID & PASS", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            games.forEach { g ->
                val active = selectedGame == g
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (active) Pink else CardBlue)
                        .clickable { selectedGame = g }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(g, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Text("LIVE TOURNAMENTS (${filtered.size})", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(CardBlue).padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("No live matches in this category yet.", color = Muted, fontSize = 13.sp)
            }
        } else {
            filtered.forEach { t ->
                TournamentItemCard(t = t, joined = joinedIds.contains(t.id), onJoin = { onJoin(t) })
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun TournamentItemCard(t: Tournament, joined: Boolean, onJoin: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CardBlue)
            .border(1.dp, DividerPurple, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(Pink.copy(alpha = 0.2f)).padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(t.game, color = Pink, fontSize = 10.sp, fontWeight = FontWeight.Black)
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text("• ${t.mode}", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.weight(1f))
            Text(t.status, color = VerifiedGreen, fontSize = 11.sp, fontWeight = FontWeight.Black)
        }

        Text(t.title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Text("Time: ${t.time}", color = Muted, fontSize = 12.sp)

        Row(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Navy).padding(10.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("PRIZE POOL", color = Muted, fontSize = 10.sp)
                Text(t.prize, color = Gold, fontWeight = FontWeight.Black, fontSize = 14.sp)
            }
            Column {
                Text("ENTRY FEE", color = Muted, fontSize = 10.sp)
                Text(t.entryFee, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
            Column {
                Text("SLOTS", color = Muted, fontSize = 10.sp)
                Text(t.slots, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }

        Button(
            onClick = onJoin,
            enabled = !joined,
            modifier = Modifier.fillMaxWidth().height(44.dp),
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Pink, disabledContainerColor = DividerPurple)
        ) {
            Text(
                text = if (joined) "JOINED ✓ (CHECK MY MATCHES)" else "JOIN TOURNAMENT",
                color = Color.White,
                fontWeight = FontWeight.Black,
                fontSize = 13.sp
            )
        }
    }
}

@Composable
private fun EarnScreen(profile: UserProfile, uid: String, onClaimDaily: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var claimed by remember { mutableStateOf(false) }
    val refCode = "KSG-${uid.ifEmpty { "PLAYER" }.take(6).uppercase()}"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Navy)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Spacer(modifier = Modifier.height(4.dp))

        Column(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(CardBlue).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("DAILY CHECK-IN BONUS", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Black)
            Text("Claim +50 free bonus coins every day to join matches!", color = Color.White, fontSize = 14.sp)
            Button(
                onClick = { claimed = true; onClaimDaily() },
                enabled = !claimed,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Pink, disabledContainerColor = DividerPurple),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(if (claimed) "CLAIMED TODAY ✓" else "CLAIM +50 COINS", color = Color.White, fontWeight = FontWeight.Black)
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(CardBlue).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("REFER & EARN COINS", color = Pink, fontSize = 12.sp, fontWeight = FontWeight.Black)
            Text("Share your invite code with squadmates & earn 20 Coins per signup.", color = Muted, fontSize = 13.sp)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Navy)
                    .border(1.dp, DividerPurple, RoundedCornerShape(10.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(refCode, color = Gold, fontSize = 16.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
                IconButton(onClick = {
                    clipboard.setText(AnnotatedString(refCode))
                    Toast.makeText(context, "Referral Code Copied!", Toast.LENGTH_SHORT).show()
                }) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy", tint = Color.White)
                }
            }

            Button(
                onClick = {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, "Join KSG BATTLE Esports App! My Referral Code: $refCode")
                    }
                    context.startActivity(Intent.createChooser(intent, "Share Code"))
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Pink),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Default.Share, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("INVITE FRIENDS", color = Color.White, fontWeight = FontWeight.Black)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(CardBlue).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Total Bonus Earned", color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
            Text("🪙 ${profile.bonus}", color = Gold, fontSize = 16.sp, fontWeight = FontWeight.Black)
        }
    }
}

@Composable
private fun SubScreenHost(
    screen: SubScreen,
    profile: UserProfile,
    uid: String,
    db: FirebaseFirestore,
    matches: List<JoinedMatch>,
    tournaments: List<Tournament>,
    onBack: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().background(Navy).padding(horizontal = 16.dp)) {
        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Text(
                text = when (screen) {
                    SubScreen.Wallet -> "My Wallet"
                    SubScreen.Matches -> "My Matches"
                    SubScreen.Transactions -> "Transaction History"
                    SubScreen.Statistics -> "My Statistics"
                    SubScreen.Rewards -> "My Rewards"
                    SubScreen.Referrals -> "My Referrals"
                    SubScreen.Announcement -> "Announcements"
                    SubScreen.TopPlayers -> "Top Players"
                    SubScreen.Leaderboard -> "Leaderboard"
                    SubScreen.Tutorial -> "App Tutorial"
                    SubScreen.About -> "About KSG Battle"
                    SubScreen.Support -> "Customer Support"
                    SubScreen.Terms -> "Terms & Conditions"
                    else -> ""
                },
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        }

        when (screen) {
            SubScreen.Wallet -> WalletPage(profile, uid, db)
            SubScreen.Matches -> MatchesPage(matches, tournaments)
            SubScreen.Referrals -> EarnScreen(profile, uid) {}
            SubScreen.Statistics -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                InfoPurpleCard("Player Name", profile.name)
                InfoPurpleCard("Email", profile.email)
                InfoPurpleCard("Total Matches Played", "${matches.size}")
                InfoPurpleCard("Total Kills", "${profile.kills}")
                InfoPurpleCard("Total Amount Won", "₹${profile.winning}")
            }
            SubScreen.Rewards -> InfoPurpleCard("Bonus Coins Available", "🪙 ${profile.bonus} Coins")
            SubScreen.Transactions -> InfoPurpleCard("Wallet Summary", "Deposit: ₹${profile.deposit} • Winnings: ₹${profile.winning} • Bonus: ₹${profile.bonus}")
            SubScreen.Announcement -> InfoPurpleCard("Season 1 Mega Tournament", "Daily Free Fire & BGMI Custom Rooms live at 8:00 PM IST. Room ID & Password unlock 15 minutes before start!")
            SubScreen.TopPlayers, SubScreen.Leaderboard -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                InfoPurpleCard("#1 ${profile.name}", "Kills: ${profile.kills} • Won: ₹${profile.winning}")
                InfoPurpleCard("#2 KSG_PRO_GAMER", "Kills: 42 • Won: ₹850")
                InfoPurpleCard("#3 ARENA_KING", "Kills: 35 • Won: ₹620")
            }
            SubScreen.Tutorial -> InfoPurpleCard("How to Play", "1. Add coins in My Wallet.\n2. Join a tournament in Play tab.\n3. Open My Matches 15 mins before match for Room ID & Password.")
            SubScreen.About -> InfoPurpleCard("KSG BATTLE ARENA", "Official esports tournament platform for Free Fire, BGMI & COD mobile players.")
            SubScreen.Support -> InfoPurpleCard("24/7 Player Support", "Contact Admin with your registered email: ${profile.email}")
            SubScreen.Terms -> InfoPurpleCard("Fair Play Policy", "Teaming, hacking, or emulator abuse in mobile-only rooms leads to permanent account ban.")
            else -> {}
        }
    }
}

@Composable
private fun InfoPurpleCard(title: String, body: String) {
    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(CardBlue).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(title, color = Gold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Text(body, color = Color.White, fontSize = 13.sp, lineHeight = 19.sp)
    }
}
@Composable
private fun WalletPage(profile: UserProfile, uid: String, db: FirebaseFirestore) {
    val context = LocalContext.current
    var amountInput by remember { mutableStateOf("") }
    var utrOrUpiInput by remember { mutableStateOf("") }
    var isWithdrawMode by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(CardBlue).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("TOTAL WALLET BALANCE", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text("🪙 ${profile.coins} Coins", color = Gold, fontSize = 26.sp, fontWeight = FontWeight.Black)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Deposit: ₹${profile.deposit}", color = Color.White, fontSize = 12.sp)
                Text("Winning: ₹${profile.winning}", color = VerifiedGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("Bonus: ₹${profile.bonus}", color = Gold, fontSize = 12.sp)
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { isWithdrawMode = false },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = if (!isWithdrawMode) Pink else CardBlue),
                shape = RoundedCornerShape(10.dp)
            ) { Text("ADD COINS", color = Color.White, fontWeight = FontWeight.Bold) }

            Button(
                onClick = { isWithdrawMode = true },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = if (isWithdrawMode) Pink else CardBlue),
                shape = RoundedCornerShape(10.dp)
            ) { Text("WITHDRAW", color = Color.White, fontWeight = FontWeight.Bold) }
        }

        Column(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(CardBlue).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                if (isWithdrawMode) "WITHDRAW WINNINGS (MIN ₹50)" else "UPI DEPOSIT REQUEST",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )

            OutlinedTextField(
                value = amountInput,
                onValueChange = { amountInput = it },
                label = { Text("Enter Amount (₹)", color = Muted) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Pink,
                    unfocusedBorderColor = DividerPurple,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                )
            )

            OutlinedTextField(
                value = utrOrUpiInput,
                onValueChange = { utrOrUpiInput = it },
                label =
                                OutlinedTextField(
                value = utrOrUpiInput,
                onValueChange = { utrOrUpiInput = it },
                label = { Text(if (isWithdrawMode) "Your UPI ID (e.g. name@upi)" else "12-Digit UPI UTR / Ref No.", color = Muted) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Pink,
                    unfocusedBorderColor = DividerPurple,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                )
            )

            Button(
                onClick = {
                    val amt = amountInput.toLongOrNull() ?: 0L
                    if (amt <= 0L || utrOrUpiInput.isBlank()) {
                        Toast.makeText(context, "Enter valid amount and details", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    if (isWithdrawMode && amt > profile.winning) {
                        Toast.makeText(context, "Insufficient Winning Balance", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    db.collection("wallet_requests").add(
                        mapOf(
                            "userId" to uid,
                            "userName" to profile.name,
                            "type" to if (isWithdrawMode) "WITHDRAW" else "DEPOSIT",
                            "amount" to amt,
                            "details" to utrOrUpiInput.trim(),
                            "status" to "PENDING"
                        )
                    )
                    amountInput = ""
                    utrOrUpiInput = ""
                    Toast.makeText(context, "Request Sent to Admin!", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.fillMaxWidth().height(46.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Pink),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(if (isWithdrawMode) "SUBMIT WITHDRAWAL" else "SUBMIT DEPOSIT REQUEST", color = Color.White, fontWeight = FontWeight.Black)
            }
        }
    }
}

@Composable
private fun MatchesPage(matches: List<JoinedMatch>, tournaments: List<Tournament>) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (matches.isEmpty()) {
            InfoPurpleCard("No Joined Matches", "Go to Play tab and join a tournament to see Room ID & Password here.")
        } else {
            matches.forEach { m ->
                val live = tournaments.find { it.id == m.tournamentId }
                val roomId = live?.roomId ?: "Unlocks 15m before match"
                val roomPass = live?.roomPass ?: "Hidden"

                Column(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(CardBlue).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(m.tournamentTitle, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text("In-Game UID: ${m.inGameId} • ${m.mode}", color = Gold, fontSize = 12.sp)
                    Text("Time: ${m.time} • Prize: ${m.prize}", color = Muted, fontSize = 12.sp)

                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Navy).padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Room ID: $roomId", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text("Password: $roomPass", color = VerifiedGreen, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        IconButton(onClick = {
                            clipboard.setText(AnnotatedString("ID: $roomId | Pass: $roomPass"))
                            Toast.makeText(context, "Room Details Copied!", Toast.LENGTH_SHORT).show()
                        }) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy", tint = Pink)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun JoinDialog(t: Tournament, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var gameUid by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardBlue,
        title = { Text("Join ${t.title}", color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Enter your ${t.game} Character UID / Name:", color = Muted, fontSize = 13.sp)
                OutlinedTextField(
                    value = gameUid,
                    onValueChange = { gameUid = it },
                    label = { Text("In-Game UID / Name", color = Muted) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Pink,
                        unfocusedBorderColor = DividerPurple,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    )
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (gameUid.isNotBlank()) onConfirm(gameUid.trim()) },
                colors = ButtonDefaults.buttonColors(containerColor = Pink)
            ) { Text("CONFIRM JOIN", color = Color.White, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = Muted) } }
    )
}

@Composable
private fun AdminPinDialog(onDismiss: () -> Unit, onSuccess: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardBlue,
        title = { Text("Admin Panel Access", color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Enter 4-Digit Admin PIN:", color = Muted, fontSize = 13.sp)
                OutlinedTextField(
                    value = pin,
                    onValueChange = { pin = it; error = false },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Pink,
                        unfocusedBorderColor = DividerPurple,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    )
                )
                if (error) Text("Wrong PIN! Try again.", color = Pink, fontSize = 12.sp)
            }
        },
        confirmButton = {
            Button(
                onClick = { if (pin == "7890") onSuccess() else error = true },
                colors = ButtonDefaults.buttonColors(containerColor = Pink)
            ) { Text("UNLOCK", color = Color.White, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = Muted) } }
    )
}
@Composable
private fun AuthScreen(auth: FirebaseAuth, db: FirebaseFirestore) {
    val context = LocalContext.current
    var isLogin by remember { mutableStateOf(true) }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }

    Column(
        modifier = Modifier.fillMaxSize().background(Navy).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        BrandLogo(size = 90, circular = true)
        Spacer(modifier = Modifier.height(14.dp))
        Text("KSG BATTLE", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black)
        Text(if (isLogin) "Login to your Esports Account" else "Create New Player Account", color = Muted, fontSize = 13.sp)
        Spacer(modifier = Modifier.height(20.dp))

        if (!isLogin) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Username", color = Muted) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Pink, unfocusedBorderColor = DividerPurple, focusedTextColor = Color.White, unfocusedTextColor = Color.White)
            )
            Spacer(modifier = Modifier.height(10.dp))
        }

        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email", color = Muted) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Pink, unfocusedBorderColor = DividerPurple, focusedTextColor = Color.White, unfocusedTextColor = Color.White)
        )
        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
            value = pass,
            onValueChange = { pass = it },
            label = { Text("Password", color = Muted) },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Pink, unfocusedBorderColor = DividerPurple, focusedTextColor = Color.White, unfocusedTextColor = Color.White)
        )
        Spacer(modifier = Modifier.height(18.dp))

        Button(
            onClick = {
                if (email.isBlank() || pass.length < 6) {
                    Toast.makeText(context, "Enter valid email & 6+ char password", Toast.LENGTH_SHORT).show()
                    return@Button
                }
                if (isLogin) {
                    auth.signInWithEmailAndPassword(email.trim(), pass)
                        .addOnFailureListener { Toast.makeText(context, it.message ?: "Login Failed", Toast.LENGTH_SHORT).show() }
                } else {
                    auth.createUserWithEmailAndPassword(email.trim(), pass)
                        .addOnSuccessListener { res ->
                            res.user?.uid?.let { uid ->
                                db.collection("users").document(uid).set(
                                    mapOf(
                                        "uid" to uid,
                                        "name" to name.ifBlank { email.substringBefore("@") },
                                        "email" to email.trim(),
                                        "coins" to 0L,
                                        "deposit" to 0L,
                                        "winning" to 0L,
                                        "bonus" to 0L,
                                        "kills" to 0L
                                    ),
                                    SetOptions.merge()
                                )
                            }
                        }
                        .addOnFailureListener { Toast.makeText(context, it.message ?: "Signup Failed", Toast.LENGTH_SHORT).show() }
                }
            },
            modifier = Modifier.fillMaxWidth().height(48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Pink),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(if (isLogin) "LOGIN" else "REGISTER", color = Color.White, fontWeight = FontWeight.Black)
        }

        TextButton(onClick = { isLogin = !isLogin }) {
            Text(if (isLogin) "New player? Create Account" else "Already have an account? Login", color = Gold)
        }
    }
}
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
                        Text("Room ID: ${t.roomId} \vert{} Pass:${t.roomPass}", color = VerifiedGreen, fontSize = 12.sp)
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
                    InfoPurpleCard("No Pending Requests", "All deposit and withdrawal requests are cleared.")
                } else {
                    requests.forEach { r ->
                        Column(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(CardBlue).padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("${r.type}: ₹${r.amount} —${r.userName}", color = Gold, fontWeight = FontWeight.Bold)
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
            
