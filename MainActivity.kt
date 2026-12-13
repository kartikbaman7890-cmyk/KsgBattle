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
        val headerContext = androidx.compose.ui.platform.LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Navy)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clickable {
                    val siteUri = android.net.Uri.parse("https://ksgbattleofficial.github.io/KsgBattle/")
                    
                    val chromeIntent = android.content.Intent(android.content.Intent.ACTION_VIEW, siteUri).apply {
                        setPackage("com.android.chrome")
                        addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    try {
                        headerContext.startActivity(chromeIntent)
                    } catch (_: android.content.ActivityNotFoundException) {
                        val fallbackIntent = android.content.Intent(android.content.Intent.ACTION_VIEW, siteUri).apply {
                            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        headerContext.startActivity(fallbackIntent)
                    }
                },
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
                modifier = Modifier.padding(start = 10.dp)
            ) {
                Text("Welcome Back,", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Text("KSG Battle", color = Pink, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
            }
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
                val currentUserEmail = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.email?.trim()?.lowercase()
        val isOwnerAdmin = currentUserEmail == "veerff56789@gmail.com"

        if (isOwnerAdmin) {
            AccountMenuCard(
                Icons.Default.Code,
                "Admin Panel",
                badgeText = "ADMIN",
                onClick = onAdminClick
            )
        }
        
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
    var openedCategory by remember { mutableStateOf<String?>(null) }
    var selectedTab by remember { mutableStateOf("UPCOMING") }
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(15_000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    val gridCategories = listOf(
        Triple("FULL MAP", "BR Classic", Color(0xFFFF4B6E)),
        Triple("CS 1V1", "Clash Squad", Color(0xFF00C853)),
        Triple("LW 1V1", "Lone Wolf", Color(0xFFFFB300)),
        Triple("FF SQUAD", "4v4 Squad", Color(0xFF448AFF)),
        Triple("CS 1V1 HEAD", "Only Headshot", Color(0xFFE040FB)),
        Triple("LW HEAD", "Lone Wolf HS", Color(0xFFFF6D00)),
        Triple("BR SURVIVAL", "Rank Push", Color(0xFF00E5FF)),
        Triple("CS 2V2", "Duo Clash", Color(0xFF69F0AE)),
        Triple("LW 2V2", "Duo Wolf", Color(0xFFFFD740)),
        Triple("SUNDAY SPECIAL", "Mega Prize", Color(0xFFFF1744)),
        Triple("CS 2V2 HEAD", "Duo Headshot", Color(0xFF7C4DFF)),
        Triple("CS 4V4", "Custom 4v4", Color(0xFF1DE9B6))
    )

    fun effectiveTab(t: Tournament): String {
        val raw = t.status.uppercase()
        if (raw == "RESULTS" || raw == "COMPLETED" || raw == "ENDED") return "RESULTS"
        if (raw == "ONGOING" || raw == "LIVE") return "ONGOING"
        val parsedMillis = try {
            java.text.SimpleDateFormat("dd-MM-yyyy hh:mm:ss a", java.util.Locale.US)
                .parse(t.time.trim())?.time ?: 0L
        } catch (_: Exception) {
            0L
        }
        return if (parsedMillis in 1..nowMillis) "ONGOING" else "UPCOMING"
    }

    if (openedCategory == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Navy)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "ESPORT GAMES",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black
                )
                Text(
                    "My Matches →",
                    color = Gold,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { onMyMatches() }
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                gridCategories.chunked(3).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowItems.forEach { (catName, subTag, accent) ->
                            val activeMatches = tournaments.count {
                                it.game.equals(catName, ignoreCase = true) && effectiveTab(it) != "RESULTS"
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(CardBlue)
                                    .border(1.dp, DividerPurple, RoundedCornerShape(14.dp))
                                    .clickable {
                                        selectedTab = "UPCOMING"
                                        openedCategory = catName
                                    }
                                    .padding(vertical = 14.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(accent.copy(alpha = 0.2f))
                                        .border(1.5.dp, accent, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        catName.take(2),
                                        color = accent,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                                Text(
                                    catName,
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1
                                )
                                Text(
                                    if (activeMatches > 0) "$activeMatches Matches" else subTag,
                                    color = if (activeMatches > 0) VerifiedGreen else Muted,
                                    fontSize = 9.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    } else {
        val activeCat = openedCategory!!
        val catTournaments = remember(tournaments, activeCat) {
            tournaments.filter { it.game.equals(activeCat, ignoreCase = true) }
        }
        val filtered = remember(catTournaments, selectedTab, nowMillis) {
private data class ModeVisual(
    val title: String,
    val subTag: String,
    val accent: Color,
    val drawableRes: Int,
    val matchKey: String
)

@Composable
private fun PlayScreen(
    tournaments: List<Tournament>,
    joinedIds: Set<String>,
    onJoin: (Tournament) -> Unit,
    onMyMatches: () -> Unit
) {
    var openedCategory by remember { mutableStateOf<String?>(null) }
    var selectedTab by remember { mutableStateOf("UPCOMING") }
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(15_000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    val gridCategories = remember {
        listOf(
            ModeVisual("FULL MAP", "BR Classic", Color(0xFFFF4081), R.drawable.img_full_map, "full map"),
            ModeVisual("CS 1V1", "Clash Squad", Color(0xFFFF9800), R.drawable.img_cs_1v1, "1v1"),
            ModeVisual("LW 1V1", "Lone Wolf", Color(0xFFFFB300), R.drawable.img_lw_1v1, "lone"),
            ModeVisual("FF SQUAD", "4v4 Squad", Color(0xFF448AFF), R.drawable.img_ff_squad, "squad"),
            ModeVisual("CS 1V1 HEAD", "Only Headshot", Color(0xFFE040FB), R.drawable.img_cs_1v1_head, "head"),
            ModeVisual("LW HEAD", "Lone Wolf HS", Color(0xFFFF5252), R.drawable.img_lw_head, "lw head"),
            ModeVisual("BR SURVIVAL", "Rank Push", Color(0xFF00E5FF), R.drawable.img_br_survival, "br"),
            ModeVisual("CS 2V2", "Duo Clash", Color(0xFF69F0AE), R.drawable.img_cs_2v2, "2v2"),
            ModeVisual("LW 2V2", "Duo Wolf", Color(0xFFFFD740), R.drawable.img_lw_2v2, "lw 2v2"),
            ModeVisual("SUNDAY SPECIAL", "Mega Prize", Color(0xFFFF1744), R.drawable.img_sunday_special, "sunday"),
            ModeVisual("CS 2V2 HEAD", "Duo Headshot", Color(0xFF7C4DFF), R.drawable.img_cs_2v2_head, "2v2 head"),
            ModeVisual("CS 4V4", "Custom 4v4", Color(0xFF1DE9B6), R.drawable.img_cs_4v4, "4v4")
        )
    }

    fun effectiveTab(t: Tournament): String {
        val raw = t.status.uppercase()
        if (raw == "RESULTS" || raw == "COMPLETED" || raw == "ENDED") return "RESULTS"
        if (raw == "ONGOING" || raw == "LIVE") return "ONGOING"
        val parsedMillis = try {
            java.text.SimpleDateFormat("dd-MM-yyyy hh:mm:ss a", java.util.Locale.US)
                .parse(t.time.trim())?.time ?: 0L
        } catch (_: Exception) {
            0L
        }
        return if (parsedMillis in 1..nowMillis) "ONGOING" else "UPCOMING"
    }

    if (openedCategory == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Navy)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("ESPORT GAMES", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Black)
                Text(
                    "My Matches →",
                    color = Gold,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { onMyMatches() }
                )
            }

            // Solo & Duo Full-Width Clash Banners
            listOf(
                Triple("SOLO BATTLE", "SOLO" to R.drawable.banner_solo, "solo"),
                Triple("DUO CLASH", "DUO" to R.drawable.banner_duo, "duo")
            ).forEach { (bannerTitle, meta, key) ->
                val count = tournaments.count {
                    (it.mode.contains(key, ignoreCase = true) || it.title.contains(key, ignoreCase = true)) &&
                        effectiveTab(it) != "RESULTS"
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(94.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(CardBlue)
                        .border(1.dp, DividerPurple, RoundedCornerShape(14.dp))
                        .clickable {
                            selectedTab = "UPCOMING"
                            openedCategory = bannerTitle
                        }
                ) {
                    Image(
                        painter = painterResource(id = meta.second),
                        contentDescription = bannerTitle,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(Color.Black.copy(alpha = 0.78f), Color.Black.copy(alpha = 0.22f))
                                )
                            )
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(Pink)
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(meta.first, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Black)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(bannerTitle, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Black)
                        }
                        Text(
                            if (count > 0) "$count Matches" else "Explore",
                            color = if (count > 0) VerifiedGreen else Gold,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            // 3x4 Tournament Grid with Drawables & Live Match Count
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                gridCategories.chunked(3).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowItems.forEach { item ->
                            val activeMatches = tournaments.count {
                                val hay = "${it.game} ${it.mode} ${it.title}".lowercase()
                                (it.game.equals(item.title, ignoreCase = true) || item.matchKey in hay) &&
                                    effectiveTab(it) != "RESULTS"
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(CardBlue)
                                    .border(1.dp, DividerPurple, RoundedCornerShape(14.dp))
                                    .clickable {
                                        selectedTab = "UPCOMING"
                                        openedCategory = item.title
                                    }
                                    .padding(vertical = 10.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = item.drawableRes),
                                    contentDescription = item.title,
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .border(1.5.dp, item.accent, CircleShape),
                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop
                                )
                                Text(
                                    text = item.title,
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1
                                )
                                Text(
                                    text = if (activeMatches > 0) "$activeMatches Matches" else item.subTag,
                                    color = if (activeMatches > 0) VerifiedGreen else Muted,
                                    fontSize = 9.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    } else {
        val activeCat = openedCategory!!
        val catTournaments = remember(tournaments, activeCat) {
            val key = activeCat.lowercase()
            tournaments.filter {
                val hay = "${it.game} ${it.mode} ${it.title}".lowercase()
                it.game.equals(activeCat, ignoreCase = true) ||
                    it.mode.equals(activeCat, ignoreCase = true) ||
                    key in hay
            }
        }
        val filtered = remember(catTournaments, selectedTab, nowMillis) {
            catTournaments.filter { effectiveTab(it) == selectedTab }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Navy)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF141022))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(CardBlue)
                        .clickable { openedCategory = null },
                    contentAlignment = Alignment.Center
                ) {
                    Text("←", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(activeCat, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Black)
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF141022))
            ) {
                listOf("UPCOMING", "ONGOING", "RESULTS").forEach { tab ->
                    val isSelected = selectedTab == tab
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { selectedTab = tab }
                            .padding(top = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            tab,
                            color = if (isSelected) Gold else Color.White.copy(alpha = 0.6f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                                .background(if (isSelected) Gold else Color.Transparent)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (filtered.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(CardBlue)
                            .border(1.dp, DividerPurple, RoundedCornerShape(14.dp))
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "No $selectedTab matches in $activeCat yet.",
                            color = Muted,
                            fontSize = 13.sp
                        )
                    }
                } else {
                    filtered.forEach { t ->
                        ClashStyleTournamentCard(
                            t = t,
                            tab = selectedTab,
                            joined = joinedIds.contains(t.id),
                            onJoin = { onJoin(t) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun ClashStyleTournamentCard(
    t: Tournament,
    tab: String,
    joined: Boolean,
    onJoin: () -> Unit
) {
    val cardArtRes = remember(t.mode, t.title) {
        val text = "${t.mode} ${t.title}".lowercase()
        when {
            "1v1" in text && "head" in text -> R.drawable.img_cs_1v1_head
            "2v2" in text && "head" in text -> R.drawable.img_cs_2v2_head
            "1v1" in text && ("lone" in text || "lw" in text) -> R.drawable.img_lw_1v1
            "2v2" in text && ("lone" in text || "lw" in text) -> R.drawable.img_lw_2v2
            "lone" in text || "lw" in text -> R.drawable.img_lw_head
            "2v2" in text -> R.drawable.img_cs_2v2
            "1v1" in text -> R.drawable.img_cs_1v1
            "4v4" in text -> R.drawable.img_cs_4v4
            "squad" in text -> R.drawable.img_ff_squad
            "sunday" in text -> R.drawable.img_sunday_special
            "br" in text || "survival" in text -> R.drawable.img_br_survival
            "duo" in text -> R.drawable.banner_duo
            "solo" in text -> R.drawable.banner_solo
            else -> R.drawable.img_full_map
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CardBlue)
            .border(1.dp, DividerPurple, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
                painter = painterResource(id = cardArtRes),
                contentDescription = t.title,
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(10.dp)),
                contentScale = androidx.compose.ui.layout.ContentScale.Crop
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(t.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text("${t.game} • ${t.mode}", color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(t.time, color = Muted, fontSize = 11.sp)
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(VerifiedGreen.copy(alpha = 0.18f))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(tab, color = VerifiedGreen, fontSize = 10.sp, fontWeight = FontWeight.Black)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Navy.copy(alpha = 0.65f))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("PRIZE POOL", color = Muted, fontSize = 10.sp)
                Text(t.prize, color = Gold, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("ENTRY FEE", color = Muted, fontSize = 10.sp)
                Text(t.entryFee, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("SLOTS", color = Muted, fontSize = 10.sp)
                Text(t.slots, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        Button(
            onClick = onJoin,
            enabled = !joined && tab != "RESULTS",
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (joined) DividerPurple else Pink,
                disabledContainerColor = DividerPurple
            )
        ) {
            Text(
                text = when {
                    joined -> "ALREADY JOINED"
                    tab == "RESULTS" -> "MATCH ENDED"
                    else -> "JOIN MATCH"
                },
                color = Color.White,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

}



                        
                         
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

                val clipboardManager = androidx.compose.ui.platform.LocalClipboardManager.current
        val myUpiId = "9671299168-1@nyes"
        var myRequests by remember { mutableStateOf<List<WalletRequest>>(emptyList()) }

        androidx.compose.runtime.DisposableEffect(uid) {
            val reg = db.collection("wallet_requests").whereEqualTo("userId", uid)
                .addSnapshotListener { s, _ ->
                    if (s != null) {
                        myRequests = s.documents.map { d ->
                            WalletRequest(
                                id = d.id,
                                userId = d.getString("userId") ?: "",
                                userName = d.getString("userName") ?: "",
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
                        var selectedPackAmt by remember { mutableStateOf<Long?>(null) }

                var selectedWithdrawPack by remember { mutableStateOf<Triple<String, Long, Long>?>(null) }

        if (isWithdrawMode) {
            val withdrawPacks = listOf(
                Triple("UPI PAY", 50L, 49L),
                Triple("UPI PAY", 100L, 98L),
                Triple("UPI PAY", 120L, 117L),
                Triple("UPI PAY", 150L, 146L),
                Triple("UPI PAY", 180L, 175L),
                Triple("UPI PAY", 200L, 194L),
                Triple("UPI PAY", 250L, 243L),
                Triple("UPI PAY", 300L, 292L),
                Triple("UPI PAY", 400L, 390L),
                Triple("REDEEM CODE", 50L, 50L),
                Triple("REDEEM CODE", 100L, 100L),
                Triple("REDEEM CODE", 150L, 150L),
                Triple("REDEEM CODE", 200L, 200L),
                Triple("REDEEM CODE", 300L, 300L),
                Triple("REDEEM CODE", 400L, 400L),
                Triple("REDEEM CODE", 800L, 800L)
            )

            Text(
                text = "Select Withdrawal Method",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )

            withdrawPacks.forEach { (method, coinsReq, inrVal) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White)
                        .clickable {
                            if (profile.winning < coinsReq) {
                                Toast.makeText(context, "Insufficient Winning Balance ($coinsReq Coins required)", Toast.LENGTH_SHORT).show()
                            } else {
                                utrOrUpiInput = ""
                                selectedWithdrawPack = Triple(method, coinsReq, inrVal)
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (method == "UPI PAY") {
                        Box(
                            modifier = Modifier.size(44.dp).clip(CircleShape).background(Color.White),
                            contentAlignment = Alignment.Center
                        ) {
                            androidx.compose.foundation.Canvas(modifier = Modifier.size(28.dp)) {
                                val w = size.width
                                val h = size.height
                                val orangePath = androidx.compose.ui.graphics.Path().apply {
                                    moveTo(w * 0.26f, h * 0.14f)
                                    lineTo(w * 0.64f, h * 0.50f)
                                    lineTo(w * 0.22f, h * 0.86f)
                                    close()
                                }
                                val greenPath = androidx.compose.ui.graphics.Path().apply {
                                    moveTo(w * 0.44f, h * 0.14f)
                                    lineTo(w * 0.82f, h * 0.50f)
                                    lineTo(w * 0.40f, h * 0.86f)
                                    close()
                                }
                                drawPath(orangePath, color = Color(0xFFF57C00))
                                drawPath(greenPath, color = Color(0xFF1B8A3D))
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier.size(44.dp).clip(CircleShape).background(Color(0xFFFFEBEE)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = androidx.compose.material.icons.Icons.Default.CardGiftcard,
                                contentDescription = null,
                                tint = Color(0xFFD32F2F),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = method,
                            color = Color(0xFF1A1A1A),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "$coinsReq COINS = $inrVal INR",
                            color = Color(0xFF757575),
                            fontSize = 12.sp
                        )
                    }

                    Button(
                        onClick = {
                            if (profile.winning < coinsReq) {
                                Toast.makeText(context, "Insufficient Winning Balance ($coinsReq Coins required)", Toast.LENGTH_SHORT).show()
                            } else {
                                utrOrUpiInput = ""
                                selectedWithdrawPack = Triple(method, coinsReq, inrVal)
                            }
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6200EE)),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "$inrVal INR",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
                        Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFFFFF59D))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = androidx.compose.material.icons.Icons.Default.Info,
                    contentDescription = null,
                    tint = Color(0xFF1A1A1A),
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "You can only withdraw win money.",
                    color = Color(0xFF1A1A1A),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            selectedWithdrawPack?.let { (method, coinsReq, inrVal) ->
                AlertDialog(
                    onDismissRequest = { selectedWithdrawPack = null },
                    containerColor = CardBlue,
                    title = {
                        Text(
                            text = "$method • $coinsReq Coins = ₹$inrVal",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = if (method == "UPI PAY") "Apni UPI ID daalein jis par ₹$inrVal bhejna hai:" else "Apni Gmail / Email ID daalein jis par ₹$inrVal ka Redeem Code bhejna hai:",
                                color = Muted,
                                fontSize = 12.sp
                            )
                            OutlinedTextField(
                                value = utrOrUpiInput,
                                onValueChange = { utrOrUpiInput = it },
                                label = { Text(if (method == "UPI PAY") "Your UPI ID (e.g. name@upi)" else "Your Gmail / Email ID", color = Muted) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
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
                            onClick = {
                                if (utrOrUpiInput.isBlank()) {
                                    Toast.makeText(context, if (method == "UPI PAY") "Enter your UPI ID" else "Enter your Email ID", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                if (profile.winning < coinsReq) {
                                    Toast.makeText(context, "Insufficient Winning Balance", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                db.collection("wallet_requests").add(
                                    mapOf(
                                        "userId" to uid,
                                        "userName" to profile.name,
                                        "type" to "WITHDRAW",
                                        "amount" to coinsReq,
                                        "details" to "$method: ${utrOrUpiInput.trim()} (Payout ₹$inrVal)",
                                        "status" to "PENDING"
                                    )
                                ).addOnSuccessListener {
                                    utrOrUpiInput = ""
                                    selectedWithdrawPack = null
                                    Toast.makeText(context, "Withdrawal Request Sent!", Toast.LENGTH_SHORT).show()
                                }.addOnFailureListener { e ->
                                    Toast.makeText(context, "Error: ${e.message}", Toast.LENGTH_LONG).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Pink)
                        ) {
                            Text("SUBMIT", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { selectedWithdrawPack = null }) {
                            Text("CANCEL", color = Muted)
                        }
                    }
                )
            }
            
        } else {
            val rechargePacks = listOf(
                Triple(20L, "20 INR = 20 Coins", false),
                Triple(30L, "30 INR = 30 Coins", false),
                Triple(40L, "40 INR = 40 Coins", false),
                Triple(50L, "50 INR = 50 Coins", false),
                Triple(70L, "70 INR = 70 Coins", false),
                Triple(80L, "80 INR = 80 Coins", false),
                Triple(100L, "100 INR = 100 Coins", false),
                Triple(120L, "120 INR = 120 Coins", false),
                Triple(150L, "150 INR = 150 Coins", false),
                Triple(180L, "Get 180 Coins", false),
                Triple(200L, "200 INR = 200 Coins", true),
                Triple(250L, "250 INR = 250 Coins", true),
                Triple(300L, "300 INR = 300 Coins", true),
                Triple(350L, "350 INR = 350 Coins", true),
                Triple(400L, "400 INR = 400 Coins", true),
                Triple(450L, "450 INR = 450 Coins", true),
                Triple(500L, "Get 500 Coins + VIP Bonus", true)
            )
                        Text(
                text = "Select Recharge Amount",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )

            rechargePacks.forEach { (amt, subtitle, hasGoldRing) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White)
                        .clickable {
                            selectedPackAmt = amt
                            val uriStr = "upi://pay?pa=$myUpiId&pn=KSG%20Battle&am=$amt&cu=INR"
                            try {
                                val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(uriStr))
                                context.startActivity(android.content.Intent.createChooser(intent, "Pay ₹$amt via UPI"))
                            } catch (_: Exception) {
                                Toast.makeText(context, "UPI App nahi mila, popup se UPI ID copy karke pay karein", Toast.LENGTH_LONG).show()
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .then(
                                if (hasGoldRing) Modifier.border(2.dp, Color(0xFFFFD600), CircleShape)
                                else Modifier
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        androidx.compose.foundation.Canvas(modifier = Modifier.size(28.dp)) {
                            val w = size.width
                            val h = size.height
                            val orangePath = androidx.compose.ui.graphics.Path().apply {
                                moveTo(w * 0.26f, h * 0.14f)
                                lineTo(w * 0.64f, h * 0.50f)
                                lineTo(w * 0.22f, h * 0.86f)
                                close()
                            }
                            val greenPath = androidx.compose.ui.graphics.Path().apply {
                                moveTo(w * 0.44f, h * 0.14f)
                                lineTo(w * 0.82f, h * 0.50f)
                                lineTo(w * 0.40f, h * 0.86f)
                                close()
                            }
                            drawPath(orangePath, color = Color(0xFFF57C00))
                            drawPath(greenPath, color = Color(0xFF1B8A3D))
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "UPI PAY",
                            color = if (amt == 500L) Color(0xFFD32F2F) else Color(0xFF1A1A1A),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = subtitle,
                            color = if (hasGoldRing) Color(0xFF2E7D32) else Color(0xFF757575),
                            fontSize = 12.sp,
                            fontWeight = if (hasGoldRing) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }

                    Button(
                        onClick = {
                            selectedPackAmt = amt
                            val uriStr = "upi://pay?pa=$myUpiId&pn=KSG%20Battle&am=$amt&cu=INR"
                            try {
                                val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(uriStr))
                                context.startActivity(android.content.Intent.createChooser(intent, "Pay ₹$amt via UPI"))
                            } catch (_: Exception) {
                                Toast.makeText(context, "UPI App nahi mila, popup se UPI ID copy karke pay karein", Toast.LENGTH_LONG).show()
                            }
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6200EE)),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "₹$amt",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
                        Box(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFFE8F5E9))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = androidx.compose.material.icons.Icons.Default.Lock,
                        contentDescription = null,
                        tint = Color(0xFF1B8A3D),
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "100% Secure UPI Payment",
                        color = Color(0xFF1B8A3D),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        selectedPackAmt?.let { packAmt ->
            AlertDialog(
                onDismissRequest = { selectedPackAmt = null },
                containerColor = CardBlue,
                title = {
                    Text(
                        text = "Submit ₹$packAmt Payment UTR",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "UPI ID: $myUpiId",
                            color = Gold,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable {
                                clipboardManager.setText(androidx.compose.ui.text.AnnotatedString(myUpiId))
                                Toast.makeText(context, "UPI ID Copied!", Toast.LENGTH_SHORT).show()
                            }
                        )
                        Text(
                            text = "Payment karne ke baad 12-digit UTR / Ref No. neeche daalein (UPI ID tap karke copy kar sakte hain):",
                            color = Muted,
                            fontSize = 12.sp
                                                                            )
                        OutlinedTextField(
                            
                            value = utrOrUpiInput,
                            onValueChange = { utrOrUpiInput = it },
                            label = { Text("12-Digit UPI UTR / Ref No.", color = Muted) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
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
                        onClick = {
                            if (utrOrUpiInput.isBlank()) {
                                Toast.makeText(context, "Enter 12-Digit UTR Number", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            db.collection("wallet_requests").add(
                                mapOf(
                                    "userId" to uid,
                                    "userName" to profile.name,
                                    "type" to "DEPOSIT",
                                    "amount" to packAmt,
                                    "details" to utrOrUpiInput.trim(),
                                    "status" to "PENDING"
                                )
                            ).addOnSuccessListener {
                                utrOrUpiInput = ""
                                selectedPackAmt = null
                                Toast.makeText(context, "₹$packAmt Request Sent! Admin approval ke baad coins add honge.", Toast.LENGTH_LONG).show()
                            }.addOnFailureListener { e ->
                                Toast.makeText(context, "Error: ${e.message}", Toast.LENGTH_LONG).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Pink)
                    ) {
                        Text("SUBMIT", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { selectedPackAmt = null }) {
                        Text("CANCEL", color = Muted)
                    }
                }
            )
                    }
                    
                        if (myRequests.isNotEmpty()) {
            Text("MY WALLET REQUESTS", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            myRequests.forEach { r ->
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(CardBlue).padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${r.type} • ₹${r.amount}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("Ref: ${r.details}", color = Muted, fontSize = 11.sp)
                    }
                    val statusColor = when (r.status) {
                        "APPROVED" -> VerifiedGreen
                        "REJECTED" -> Pink
                        else -> Gold
                    }
                    Text(r.status, color = statusColor, fontWeight = FontWeight.Black, fontSize = 11.sp)
                }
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
    var firstName by remember { mutableStateOf("") }
    var lastName by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var mobile by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var referralCode by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0B0D))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (isLogin) "Log" else "Regis",
                color = Color.White,
                fontSize = 34.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = if (isLogin) "in" else "ter",
                color = Pink,
                fontSize = 34.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (isLogin) "Welcome back! Please login to continue." else "Create your account to get started.",
            color = Color(0xFF9E9E9E),
            fontSize = 13.sp
        )

        Spacer(modifier = Modifier.height(26.dp))

        if (!isLogin) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                WhitePillField(
                    value = firstName,
                    onValueChange = { firstName = it },
                    placeholder = "First Name",
                    iconType = "person",
                    modifier = Modifier.weight(1f)
                )
                WhitePillField(
                    value = lastName,
                    onValueChange = { lastName = it },
                    placeholder = "Last Name",
                    iconType = "person",
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

                WhitePillField(
            value = username,
            onValueChange = { username = it },
            placeholder = "Username *",
            iconType = "person",
            modifier = Modifier.fillMaxWidth()
        )

        if (!isLogin) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFF3F3F5))
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AuthFieldIcon("phone")
                Spacer(modifier = Modifier.width(8.dp))
                Text("+91", color = Pink, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(modifier = Modifier.width(10.dp))
                Box(modifier = Modifier.width(1.dp).height(22.dp).background(Color(0xFFCCCCCC)))
                TextField(
                    value = mobile,
                    onValueChange = { mobile = it },
                    placeholder = { Text("Mobile Number", color = Color(0xFF8E8E93), fontSize = 14.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        focusedTextColor = Color(0xFF1A1A1A),
                        unfocusedTextColor = Color(0xFF1A1A1A),
                        cursorColor = Pink
                    )
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            WhitePillField(
                value = email,
                onValueChange = { email = it },
                placeholder = "Email",
                iconType = "email",
                modifier = Modifier.fillMaxWidth()
            )
        }
                Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(CircleShape)
                .background(Color(0xFFF3F3F5))
                .padding(start = 16.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AuthFieldIcon("lock")
            TextField(
                value = pass,
                onValueChange = { pass = it },
                placeholder = { Text("Password *", color = Color(0xFF8E8E93), fontSize = 14.sp) },
                visualTransformation = if (passwordVisible) androidx.compose.ui.text.input.VisualTransformation.None else PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.weight(1f),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    focusedTextColor = Color(0xFF1A1A1A),
                    unfocusedTextColor = Color(0xFF1A1A1A),
                    cursorColor = Pink
                )
            )
            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                AuthFieldIcon(if (passwordVisible) "eye_on" else "eye_off")
            }
        }

        if (!isLogin) {
            Spacer(modifier = Modifier.height(12.dp))
            WhitePillField(
                value = referralCode,
                onValueChange = { referralCode = it },
                placeholder = "Referral Code (Optional)",
                iconType = "group",
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Text("Forgot Password? ", color = Color(0xFF9E9E9E), fontSize = 12.sp)
                Text(
                    text = "Reset Now",
                    color = Pink,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable {
                        val target = username.trim()
                        if (target.contains("@")) {
                            auth.sendPasswordResetEmail(target)
                            Toast.makeText(context, "Reset link sent to $target", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "Enter your Email in Username box first", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(22.dp))
                        Button(
            onClick = {
                val cleanUser = username.trim()
                val cleanEmail = email.trim()
                if (cleanUser.isBlank() || pass.length < 6) {
                    Toast.makeText(context, "Enter valid username/email & 6+ char password", Toast.LENGTH_SHORT).show()
                    return@Button
                }
                if (isLogin) {
                    if (cleanUser.contains("@")) {
                        auth.signInWithEmailAndPassword(cleanUser, pass)
                            .addOnSuccessListener {
                                Toast.makeText(context, "Login Successful!", Toast.LENGTH_SHORT).show()
                            }
                            .addOnFailureListener {
                                Toast.makeText(context, it.message ?: "Login Failed", Toast.LENGTH_LONG).show()
                            }
                    } else {
                        db.collection("users").whereEqualTo("username", cleanUser).get()
                            .addOnSuccessListener { snap ->
                                val foundEmail = snap.documents.firstOrNull()?.getString("email")
                                if (!foundEmail.isNullOrBlank()) {
                                    auth.signInWithEmailAndPassword(foundEmail, pass)
                                        .addOnSuccessListener {
                                            Toast.makeText(context, "Login Successful!", Toast.LENGTH_SHORT).show()
                                        }
                                        .addOnFailureListener {
                                            Toast.makeText(context, it.message ?: "Invalid Username or Password", Toast.LENGTH_LONG).show()
                                        }
                                } else {
                                    Toast.makeText(context, "Username not found. Create an account or login with Email.", Toast.LENGTH_LONG).show()
                                }
                            }
                            .addOnFailureListener {
                                Toast.makeText(context, it.message ?: "Login Failed", Toast.LENGTH_LONG).show()
                            }
                    }
                } else {
                    if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
                        Toast.makeText(context, "Enter a valid Email address", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    val fullName = listOf(firstName.trim(), lastName.trim()).filter { it.isNotEmpty() }.joinToString(" ").ifBlank { cleanUser }
                    auth.createUserWithEmailAndPassword(cleanEmail, pass)
                        .addOnSuccessListener { res ->
                            res.user?.uid?.let { uid ->
                                db.collection("users").document(uid).set(
                                    mapOf(
                                        "uid" to uid,
                                        "name" to fullName,
                                        "username" to cleanUser,
                                        "mobile" to mobile.trim(),
                                        "email" to cleanEmail,
                                        "referralUsed" to referralCode.trim(),
                                        "coins" to 0L,
                                        "deposit" to 0L,
                                        "winning" to 0L,
                                        "bonus" to 0L,
                                        "kills" to 0L
                                    ),
                                    SetOptions.merge()
                                )
                            }
                            Toast.makeText(context, "Account Created!", Toast.LENGTH_SHORT).show()
                        }
                        .addOnFailureListener {
                            Toast.makeText(context, it.message ?: "Signup Failed", Toast.LENGTH_LONG).show()
                        }
                }
            },
                            
            modifier = Modifier.fillMaxWidth().height(50.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Pink),
            shape = CircleShape
        ) {
            Text(
                text = if (isLogin) "Login" else "Sign Up",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.weight(1f).height(1.dp).background(Color(0xFF262629)))
            Text("  OR  ", color = Color(0xFF8E8E93), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Box(modifier = Modifier.weight(1f).height(1.dp).background(Color(0xFF262629)))
        }

        Spacer(modifier = Modifier.height(18.dp))

        OutlinedButton(
            onClick = { isLogin = !isLogin },
            modifier = Modifier.fillMaxWidth().height(50.dp),
            shape = CircleShape,
            border = androidx.compose.foundation.BorderStroke(1.5.dp, Pink),
            colors = ButtonDefaults.outlinedButtonColors(containerColor = Color(0xFF141115))
        ) {
            if (isLogin) {
                Text("Create new account", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            } else {
                Text("Already have an account? ", color = Color.White, fontSize = 14.sp)
                Text("Login", color = Pink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
@Composable
private fun WhitePillField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    iconType: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(52.dp)
            .clip(CircleShape)
            .background(Color(0xFFF3F3F5))
            .padding(start = 16.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AuthFieldIcon(iconType)
        TextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = { Text(placeholder, color = Color(0xFF8E8E93), fontSize = 14.sp) },
            singleLine = true,
            modifier = Modifier.weight(1f),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                focusedTextColor = Color(0xFF1A1A1A),
                unfocusedTextColor = Color(0xFF1A1A1A),
                cursorColor = Pink
            )
        )
    }
}

@Composable
private fun AuthFieldIcon(type: String) {
    val tint = Color(0xFF333333)
    when (type) {
        "person" -> Icon(androidx.compose.material.icons.Icons.Default.Person, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        "phone" -> Icon(androidx.compose.material.icons.Icons.Default.Phone, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        "email" -> Icon(androidx.compose.material.icons.Icons.Default.Email, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        "lock" -> Icon(androidx.compose.material.icons.Icons.Default.Lock, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        "group" -> Icon(androidx.compose.material.icons.Icons.Default.Share, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        else -> androidx.compose.foundation.Canvas(modifier = Modifier.size(20.dp)) {
            val w = size.width
            val h = size.height
            drawArc(tint, 200f, 140f, false, topLeft = androidx.compose.ui.geometry.Offset(w * 0.08f, h * 0.25f), size = androidx.compose.ui.geometry.Size(w * 0.84f, h * 0.5f), style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
            drawArc(tint, 20f, 140f, false, topLeft = androidx.compose.ui.geometry.Offset(w * 0.08f, h * 0.25f), size = androidx.compose.ui.geometry.Size(w * 0.84f, h * 0.5f), style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
            drawCircle(tint, radius = w * 0.13f)
            if (type == "eye_off") {
                drawLine(tint, androidx.compose.ui.geometry.Offset(w * 0.15f, h * 0.85f), androidx.compose.ui.geometry.Offset(w * 0.85f, h * 0.15f), strokeWidth = 2.dp.toPx())
            }
        }
    }
}
