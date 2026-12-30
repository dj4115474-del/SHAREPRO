package com.sharepro.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

private val Navy = Color(0xFF0B1224)
private val Panel = Color(0xFF151F36)
private val Blue = Color(0xFF4B8DFF)
private val Cyan = Color(0xFF55D6E8)
private val Muted = Color(0xFF9EABC4)

class MainActivity : ComponentActivity() {
    private lateinit var transferServer: ShareServer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        transferServer = ShareServer(this)
        setContent {
            ShareProTheme {
                ShareProApp(
                    server = transferServer,
                    onPickFiles = { launcher ->
                        // File selection is handled by the Activity Result launcher in Compose.
                    }
                )
            }
        }
    }

    override fun onDestroy() {
        if (::transferServer.isInitialized) transferServer.stop()
        super.onDestroy()
    }
}

@Composable
private fun ShareProTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Blue,
            secondary = Cyan,
            background = Navy,
            surface = Panel,
            onBackground = Color.White,
            onSurface = Color.White
        ),
        content = content
    )
}

@Composable
private fun ShareProApp(server: ShareServer, onPickFiles: (Any?) -> Unit) {
    var selected by remember { mutableStateOf("Home") }
    var chosenFiles by remember { mutableStateOf<List<ShareFile>>(emptyList()) }
    var serverState by remember { mutableStateOf(server.status) }
    var address by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            chosenFiles = uris.map { ShareFile(it, displayName(it), it.lastPathSegment ?: "file") }
            notice = "${uris.size} file(s) selected"
        }
    }

    Scaffold(
        containerColor = Navy,
        bottomBar = {
            NavigationBar(containerColor = Panel, contentColor = Color.White) {
                listOf(
                    Triple("Home", Icons.Default.Home, "Home"),
                    Triple("Send", Icons.Default.Send, "Send"),
                    Triple("Receive", Icons.Default.Download, "Receive"),
                    Triple("History", Icons.Default.History, "History"),
                    Triple("Settings", Icons.Default.Settings, "Settings")
                ).forEach { (label, icon, route) ->
                    NavigationBarItem(
                        selected = selected == route,
                        onClick = { selected = route },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label, fontSize = 10.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Cyan,
                            selectedTextColor = Cyan,
                            indicatorColor = Blue.copy(alpha = 0.18f),
                            unselectedIconColor = Muted,
                            unselectedTextColor = Muted
                        )
                    )
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding)
                .background(Brush.verticalGradient(listOf(Navy, Color(0xFF101D39))))
                .padding(horizontal = 18.dp)
        ) {
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(42.dp).background(Blue, CircleShape),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Default.SwapHoriz, null, tint = Color.White, modifier = Modifier.size(27.dp)) }
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Text("SHAREPRO", fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, letterSpacing = 1.2.sp)
                    Text("SHARE WITHOUT LIMITS", color = Muted, fontSize = 9.sp, letterSpacing = 1.6.sp)
                }
                Icon(Icons.Default.Wifi, contentDescription = "Network", tint = Cyan)
            }
            Spacer(Modifier.height(20.dp))

            when (selected) {
                "Home" -> HomeScreen(
                    onSend = { selected = "Send" },
                    onReceive = { selected = "Receive" },
                    onBrowse = { picker.launch(arrayOf("*/*")) },
                    chosenCount = chosenFiles.size
                )
                "Send" -> SendScreen(
                    files = chosenFiles,
                    onChoose = { picker.launch(arrayOf("*/*")) },
                    onStart = {
                        if (chosenFiles.isEmpty()) notice = "Choose files before starting a share session."
                        else {
                            server.start(chosenFiles)
                            serverState = server.status
                            address = server.localAddress()
                            notice = "Sharing session started. Keep SHAREPRO open while sharing."
                        }
                    },
                    onRemove = { chosenFiles = emptyList() },
                    serverState = serverState,
                    address = address
                )
                "Receive" -> ReceiveScreen(
                    onConnect = { host ->
                        notice = "Connection request prepared for $host. Receiving from another SHAREPRO device is being added to the next transfer module."
                    }
                )
                "History" -> HistoryScreen()
                "Settings" -> SettingsScreen()
            }
            notice?.let {
                Spacer(Modifier.height(12.dp))
                Card(colors = CardDefaults.cardColors(containerColor = Blue.copy(alpha = .18f))) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Info, null, tint = Cyan)
                        Spacer(Modifier.width(8.dp))
                        Text(it, fontSize = 12.sp, color = Color.White)
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = { notice = null }) { Icon(Icons.Default.Close, null, tint = Muted) }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(onSend: () -> Unit, onReceive: () -> Unit, onBrowse: () -> Unit, chosenCount: Int) {
    Text("Transfer anything.", fontSize = 29.sp, fontWeight = FontWeight.Bold)
    Text("Fast sharing with devices around you.", color = Muted, fontSize = 14.sp)
    Spacer(Modifier.height(22.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        ActionTile("Send", "Share files", Icons.Default.NorthEast, Blue, Modifier.weight(1f), onSend)
        ActionTile("Receive", "Get files", Icons.Default.SouthWest, Color(0xFF167F82), Modifier.weight(1f), onReceive)
    }
    Spacer(Modifier.height(18.dp))
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Panel),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(18.dp)) {
            Text("SHAREPRO QUICK ACCESS", color = Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
            Spacer(Modifier.height(12.dp))
            QuickRow(Icons.Default.Image, "Photos & videos", "JPG, PNG, MP4 and more")
            QuickRow(Icons.Default.MusicNote, "Music & audio", "MP3, M4A, WAV and more")
            QuickRow(Icons.Default.Description, "Documents & files", "PDF, DOCX, ZIP and more")
            QuickRow(Icons.Default.Android, "Android apps", "Share APK files you can access")
            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = onBrowse, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.FolderOpen, null)
                Spacer(Modifier.width(8.dp))
                Text(if (chosenCount == 0) "Browse files" else "$chosenCount file(s) selected")
            }
        }
    }
    Spacer(Modifier.height(16.dp))
    Card(colors = CardDefaults.cardColors(containerColor = Blue.copy(alpha = .14f))) {
        Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.OfflineBolt, null, tint = Cyan, modifier = Modifier.size(30.dp))
            Spacer(Modifier.width(12.dp))
            Column {
                Text("No mobile data needed", fontWeight = FontWeight.SemiBold)
                Text("Use a shared local Wi-Fi network or hotspot.", color = Muted, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun ActionTile(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector,
                       color: Color, modifier: Modifier, onClick: () -> Unit) {
    Card(
        modifier = modifier.height(142.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = color)
    ) {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(31.dp))
            Column {
                Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(subtitle, color = Color.White.copy(alpha = .8f), fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun QuickRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(38.dp).background(Color.White.copy(alpha = .06f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Cyan)
        }
        Spacer(Modifier.width(11.dp))
        Column {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(sub, color = Muted, fontSize = 11.sp)
        }
    }
}

@Composable
private fun SendScreen(
    files: List<ShareFile>, onChoose: () -> Unit, onStart: () -> Unit,
    onRemove: () -> Unit, serverState: String, address: String
) {
    ScreenHeading("Send files", "Choose content to share with nearby devices.")
    Button(onClick = onChoose, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Default.Add, null); Spacer(Modifier.width(8.dp)); Text("Select files")
    }
    Spacer(Modifier.height(12.dp))
    if (files.isEmpty()) EmptyPanel(Icons.Default.FolderOpen, "No files selected", "Select photos, videos, music or documents.")
    else {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${files.size} selected", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TextButton(onClick = onRemove) { Text("Clear") }
        }
        LazyColumn(Modifier.weight(1f, fill = false).heightIn(max = 270.dp)) {
            items(files) { file ->
                Card(Modifier.fillMaxWidth().padding(vertical = 4.dp), colors = CardDefaults.cardColors(containerColor = Panel)) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.InsertDriveFile, null, tint = Cyan)
                        Spacer(Modifier.width(10.dp))
                        Text(file.name, maxLines = 1, modifier = Modifier.weight(1f), fontSize = 13.sp)
                    }
                }
            }
        }
    }
    Spacer(Modifier.height(16.dp))
    Button(onClick = onStart, modifier = Modifier.fillMaxWidth(), enabled = files.isNotEmpty()) {
        Icon(Icons.Default.WifiTethering, null); Spacer(Modifier.width(8.dp)); Text("Start sharing session")
    }
    if (serverState == "running") {
        Spacer(Modifier.height(12.dp))
        Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
            Column(Modifier.padding(14.dp)) {
                Text("Local sharing server is running", color = Cyan, fontWeight = FontWeight.Bold)
                Text(address, color = Color.White, fontSize = 13.sp)
                Text("Devices must be on the same local network. Keep this screen open.", color = Muted, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun ReceiveScreen(onConnect: (String) -> Unit) {
    var host by remember { mutableStateOf("") }
    ScreenHeading("Receive files", "Connect to a SHAREPRO sender on your local network.")
    Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
        Column(Modifier.padding(18.dp)) {
            Icon(Icons.Default.QrCodeScanner, null, tint = Cyan, modifier = Modifier.size(42.dp))
            Spacer(Modifier.height(8.dp))
            Text("Connect to sender", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text("Enter the sender's local address. QR scanning will be enabled in the next integration step.", color = Muted, fontSize = 12.sp)
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = host, onValueChange = { host = it },
                label = { Text("Example: http://192.168.1.5:8765") },
                modifier = Modifier.fillMaxWidth(), singleLine = true
            )
            Spacer(Modifier.height(12.dp))
            Button(onClick = { onConnect(host.trim()) }, enabled = host.startsWith("http://") || host.startsWith("https://"), modifier = Modifier.fillMaxWidth()) {
                Text("Connect")
            }
        }
    }
    Spacer(Modifier.height(14.dp))
    EmptyPanel(Icons.Default.Security, "Accept files safely", "Only accept transfers from people and devices you trust.")
}

@Composable
private fun HistoryScreen() {
    ScreenHeading("Transfer history", "Your recent SHAREPRO activity.")
    EmptyPanel(Icons.Default.History, "No transfers yet", "Completed and received transfers will appear here when transfer history is connected.")
}

@Composable
private fun SettingsScreen() {
    ScreenHeading("Settings", "Customize your SHAREPRO experience.")
    var dark by remember { mutableStateOf(true) }
    var notifications by remember { mutableStateOf(true) }
    Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.DarkMode, null, tint = Cyan)
                Spacer(Modifier.width(12.dp)); Text("Dark appearance", Modifier.weight(1f))
                Switch(checked = dark, onCheckedChange = { dark = it })
            }
            HorizontalDivider(color = Color.White.copy(alpha = .08f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Notifications, null, tint = Cyan)
                Spacer(Modifier.width(12.dp)); Text("Notifications", Modifier.weight(1f))
                Switch(checked = notifications, onCheckedChange = { notifications = it })
            }
            HorizontalDivider(color = Color.White.copy(alpha = .08f))
            Row(Modifier.padding(vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Info, null, tint = Cyan)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("SHAREPRO 1.0.0")
                    Text("Local file-sharing project", color = Muted, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun ScreenHeading(title: String, subtitle: String) {
    Text(title, fontSize = 27.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(4.dp))
    Text(subtitle, color = Muted, fontSize = 13.sp)
    Spacer(Modifier.height(20.dp))
}

@Composable
private fun EmptyPanel(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, tint = Cyan, modifier = Modifier.size(38.dp))
            Spacer(Modifier.height(10.dp))
            Text(title, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(subtitle, color = Muted, fontSize = 12.sp)
        }
    }
}

private fun displayName(uri: Uri): String = uri.lastPathSegment?.substringAfterLast('/') ?: "Selected file"
