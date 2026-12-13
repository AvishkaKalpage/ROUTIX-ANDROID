package com.routix.app

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Uri
import android.net.NetworkCapabilities
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.net.Inet4Address
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val EXTRA_CONNECTED_DEVICES_JSON = "com.routix.app.CONNECTED_DEVICES_JSON"
private const val EXTRA_ROUTER_SIGNAL_JSON = "com.routix.app.ROUTER_SIGNAL_JSON"

internal data class SignalHistorySample(val rsrp: Float?, val sinr: Float?)

internal object RouterSignalStore {
    var signal by mutableStateOf("")
        private set
    var history by mutableStateOf<List<SignalHistorySample>>(emptyList())
        private set
    var lastUpdated by mutableStateOf("Waiting for router data")
        private set
    var live by mutableStateOf(false)
        private set

    fun setLiveActive(active: Boolean) { live = active }

    fun update(payload: String) {
        val readout = parseRouterSignal(payload)
        signal = readout
        if (readout.isBlank()) return
        lastUpdated = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        val metrics = parseRouterSignalMetrics(readout)
        fun number(label: String): Float? {
            val value = metrics.firstOrNull { it.label.equals(label, ignoreCase = true) }?.value ?: return null
            return Regex("-?\\d+(?:\\.\\d+)?").find(value)?.value?.toFloatOrNull()
        }
        val rsrp = number("RSRP")
        val sinr = number("SINR")
        if (rsrp != null || sinr != null) {
            history = (history + SignalHistorySample(rsrp, sinr)).takeLast(60)
        }
    }
}

private val RoutixBackground = Color(0xFF090D14)
private val RoutixSurface = Color(0xFF121A26)
private val RoutixBlue = Color(0xFF3978F6)
private val RoutixMuted = Color(0xFF8B98AA)
private val RoutixText = Color(0xFFF3F6FC)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var connectedDevices by remember { mutableStateOf(emptyList<ConnectedDevice>()) }
            var devicesLoaded by remember { mutableStateOf(false) }
            val routerSignal = RouterSignalStore.signal
            val routerSignalHistory = RouterSignalStore.history
            val routerSignalLastUpdated = RouterSignalStore.lastUpdated
            val routerSignalLive = RouterSignalStore.live
            val routerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { activityResult ->
                if (activityResult.resultCode == RESULT_OK) {
                    val payload = activityResult.data?.getStringExtra(EXTRA_CONNECTED_DEVICES_JSON)
                    if (payload != null) {
                        connectedDevices = parseConnectedDevices(payload)
                        devicesLoaded = true
                    }
                    val signalPayload = activityResult.data?.getStringExtra(EXTRA_ROUTER_SIGNAL_JSON)
                    if (signalPayload != null) RouterSignalStore.update(signalPayload)
                }
            }
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = RoutixBlue,
                    background = RoutixBackground,
                    surface = RoutixSurface,
                    onPrimary = Color.White,
                    onBackground = RoutixText,
                    onSurface = RoutixText
                )
            ) {
                RoutixDashboard(
                    onCheckNetwork = { inspectLocalNetwork(this) },
                    onOpenRouter = { url -> openRouterAdminPage(this, url) },
                    onOpenRouterInApp = { gateway -> routerAdminIntent(this, gateway)?.let(routerLauncher::launch) },
                    connectedDevices = connectedDevices,
                    devicesLoaded = devicesLoaded,
                    routerSignal = routerSignal,
                    routerSignalHistory = routerSignalHistory,
                    routerSignalLastUpdated = routerSignalLastUpdated,
                    routerSignalLive = routerSignalLive,
                    onOpenPrivacyPolicy = { openPrivacyPolicy(this) }
                )
            }
        }
    }
}

private fun routerAdminIntent(context: Context, gateway: String): Intent? {
    val validUrl = routerAdminUrl(gateway) ?: return null
    return Intent(context, RouterAdminActivity::class.java)
        .putExtra(RouterAdminActivity.EXTRA_GATEWAY_URL, validUrl)
}

private fun openPrivacyPolicy(context: Context) {
    val policyUrl = "https://github.com/AvishkaKalpage/ROUTIX-ANDROID/blob/main/docs/PRIVACY_POLICY.md"
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(policyUrl)))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "No browser app is available.", Toast.LENGTH_SHORT).show()
    }
}

private fun openRouterAdminPage(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "No browser app is available.", Toast.LENGTH_SHORT).show()
    }
}

private fun inspectLocalNetwork(context: Context): NetworkCheckResult {
    val connectivity = context.getSystemService(ConnectivityManager::class.java)
        ?: return NetworkCheckResult("Network service unavailable", "Android could not provide network information.")

    val network = connectivity.activeNetwork
        ?: return NetworkCheckResult("No active connection", "Connect your phone to your home Wi-Fi and try again.")

    val capabilities = connectivity.getNetworkCapabilities(network)
    val isWifi = capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
    val linkProperties = connectivity.getLinkProperties(network)
        ?: return NetworkCheckResult("Network details unavailable", "Android has not provided local network details yet.")

    // Prefer the IPv4 default route: IPv6 link-local gateways are not the
    // router address most users need for the local admin interface.
    val gateway = linkProperties.routes
        .firstOrNull { it.isDefaultRoute && it.gateway is Inet4Address }
        ?.gateway?.hostAddress ?: "—"

    val localIp = linkProperties.linkAddresses
        .asSequence()
        .map { it.address }
        .filterIsInstance<Inet4Address>()
        .firstOrNull { !it.isLoopbackAddress }
        ?.hostAddress ?: "—"

    val interfaceName = linkProperties.interfaceName ?: "—"

    return buildNetworkCheckResult(isWifi, gateway, localIp, interfaceName)
}

@Composable
private fun RoutixDashboard(
    onCheckNetwork: () -> NetworkCheckResult,
    onOpenRouter: (String) -> Unit,
    onOpenRouterInApp: (String) -> Unit,
    connectedDevices: List<ConnectedDevice>,
    devicesLoaded: Boolean,
    routerSignal: String,
    routerSignalHistory: List<SignalHistorySample>,
    routerSignalLastUpdated: String,
    routerSignalLive: Boolean,
    onOpenPrivacyPolicy: () -> Unit
) {
    var result by remember {
        mutableStateOf(NetworkCheckResult("Not checked", "Check your current connection to identify the local network gateway."))
    }
    var probeSummary by remember { mutableStateOf("Not tested") }
    var probing by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Surface(modifier = Modifier.fillMaxSize().safeDrawingPadding(), color = RoutixBackground) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("ROUTIX", color = RoutixText, fontSize = 25.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    Text("HOME ROUTER MONITOR", color = RoutixMuted, fontSize = 10.sp, letterSpacing = 1.5.sp)
                }
                Text(
                    "LOCAL",
                    color = Color(0xFF83B6FF),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.background(Color(0xFF172A46), RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = RoutixSurface)
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("ROUTER STATUS", color = RoutixMuted, fontSize = 11.sp, letterSpacing = 1.sp)
                    Text(result.headline, color = RoutixText, fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
                    Text(result.detail, color = RoutixMuted, fontSize = 13.sp, lineHeight = 19.sp)
                    Button(
                        onClick = {
                            result = try {
                                onCheckNetwork()
                            } catch (_: SecurityException) {
                                NetworkCheckResult("Network access unavailable", "Android did not allow ROUTIX to read local network details.")
                            } catch (_: RuntimeException) {
                                NetworkCheckResult("Network check failed", "Android could not read network details. Please try again.")
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(13.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RoutixBlue)
                    ) { Text("Check local network") }
                    Button(
                        onClick = {
                            routerAdminUrl(result.gateway)?.let(onOpenRouter)
                        },
                        enabled = routerAdminUrl(result.gateway) != null,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(13.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF24344D),
                            disabledContainerColor = Color(0xFF1A2330)
                        )
                    ) { Text("Open router admin page") }
                    Button(
                        onClick = { onOpenRouterInApp(result.gateway) },
                        enabled = routerAdminUrl(result.gateway) != null,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(13.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF24344D))
                    ) { Text("Open in-app router login") }
                    Text(
                        "The in-app page stays on your detected private router. Enter credentials only in the router page; ROUTIX does not read or store them.",
                        color = RoutixMuted,
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    )
                }
            }
            if (devicesLoaded) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = RoutixSurface)
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("CONNECTED DEVICES", color = RoutixMuted, fontSize = 11.sp, letterSpacing = 1.sp)
                            Text("${connectedDevices.size} found", color = Color(0xFF83B6FF), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        if (connectedDevices.isEmpty()) {
                            Text(
                                "No device rows were returned. Open Device Settings → Connected Devices in the router page and load again.",
                                color = RoutixMuted,
                                fontSize = 12.sp,
                                lineHeight = 18.sp
                            )
                        } else {
                            connectedDevices.forEachIndexed { index, device ->
                                ConnectedDeviceCard(index + 1, device)
                            }
                        }
                        Text(
                            "Read from the router's visible Connected Devices page. Open in-app router login to refresh this list.",
                            color = RoutixMuted,
                            fontSize = 11.sp,
                            lineHeight = 16.sp
                        )
                    }
                }
            }
            if (routerSignal.isNotBlank()) {
                val signalMetrics = parseRouterSignalMetrics(routerSignal)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = RoutixSurface)
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("LIVE SIGNAL METRICS", color = RoutixMuted, fontSize = 11.sp, letterSpacing = 1.sp)
                            Text(if (routerSignalLive) "● LIVE" else "○ LAST READING", color = if (routerSignalLive) Color(0xFF65D69A) else RoutixMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                        Text("Last router reading  •  $routerSignalLastUpdated", color = RoutixMuted, fontSize = 11.sp)
                        buildSignalHealthSummary(signalMetrics)?.let { summary ->
                            SignalHealthCard(summary)
                        }
                        if (signalMetrics.isNotEmpty()) {
                            signalMetrics.chunked(2).forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    pair.forEach { metric ->
                                        SignalMetricCard(metric, Modifier.weight(1f))
                                    }
                                    if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        } else {
                            Text("This router page has not exposed standard signal labels yet. The raw readout is shown below.", color = RoutixMuted, fontSize = 12.sp)
                        }
                        if (routerSignalHistory.isNotEmpty()) {
                            SignalTrendCard(routerSignalHistory)
                        }
                        Text("ROUTER READOUT", color = RoutixMuted, fontSize = 10.sp, letterSpacing = 1.sp)
                        Text(routerSignal, color = RoutixText, fontSize = 12.sp, lineHeight = 18.sp)
                        Text("Values refresh from the authenticated router page every 5 seconds while live refresh is running.", color = RoutixMuted, fontSize = 11.sp)
                    }
                }
            }
            Text("LOCAL NETWORK DETAILS", color = RoutixMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DetailCard("Router gateway", result.gateway)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DetailCard("Phone IP", result.localIp, Modifier.weight(1f))
                    DetailCard("Interface", result.interfaceName, Modifier.weight(1f))
                }
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = RoutixSurface)
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("ROUTER SERVICE CHECK", color = RoutixMuted, fontSize = 11.sp, letterSpacing = 1.sp)
                    Text(probeSummary, color = RoutixText, fontSize = 14.sp, lineHeight = 20.sp)
                    Button(
                        onClick = {
                            val target = result.gateway
                            probing = true
                            probeSummary = "Checking common router admin ports…"
                            scope.launch {
                                val ports = withContext(Dispatchers.IO) { probeRouterAdminPorts(target) }
                                val open = ports.filter { it.reachable }.map { it.port }
                                probeSummary = when {
                                    ports.isEmpty() -> "No valid private Wi-Fi gateway. Check the local network first."
                                    open.isEmpty() -> "No response on the tested admin ports (80, 443, 8080, 8443). The router may use another port or block local probes."
                                    else -> "TCP connection accepted on: " + open.joinToString(", ") + ". This confirms reachability only, not API compatibility."
                                }
                                probing = false
                            }
                        },
                        enabled = !probing && routerAdminUrl(result.gateway) != null,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(13.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RoutixBlue)
                    ) { Text(if (probing) "Checking…" else "Test router services") }
                    Text(
                        "Read-only TCP reachability test for common admin ports. No login, passwords, settings, or router data are accessed.",
                        color = RoutixMuted,
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    )
                }
            }
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                "Gateway detection and port checks are read-only. They do not log in to the router or change any settings.",
                color = RoutixMuted,
                fontSize = 12.sp,
                lineHeight = 18.sp
            )
            TextButton(onClick = { showPrivacyDialog = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Privacy & Safety", color = RoutixMuted)
            }
            Text("ROUTIX  •  Version 1.0.0", color = RoutixMuted, fontSize = 10.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
            if (showPrivacyDialog) {
                AlertDialog(
                    onDismissRequest = { showPrivacyDialog = false },
                    title = { Text("Privacy & Safety") },
                    text = {
                        Column(
                            modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("ROUTIX is designed to work locally with your own Wi-Fi router. It has no user account, advertising, analytics, or ROUTIX cloud service.")
                            Text("Network details such as your private gateway IP, phone local IP and Wi-Fi interface are read from Android and displayed on this device.")
                            Text("When you choose to load router information, ROUTIX reads only visible signal values and the visible connected-device table from the router page. This may include device names, local IP addresses, MAC addresses and Wi-Fi network names.")
                            Text("Router credentials are entered directly into the router login page. ROUTIX does not inspect or export password values, authentication tokens or session identifiers. Android WebView temporarily manages the router session cookies and storage so the page can function; ROUTIX clears that session data when the router screen is closed.")
                            Text("ROUTIX does not send the dashboard data to the developer or to an analytics service. Live readings and the short signal history are held in app memory.")
                            Text("The app needs network permissions to discover your local gateway and communicate with your router. Some routers use HTTP for their local admin page; use ROUTIX only on a trusted private Wi-Fi network.")
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showPrivacyDialog = false; onOpenPrivacyPolicy() }) { Text("Full privacy policy") }
                    },
                    dismissButton = {
                        TextButton(onClick = { showPrivacyDialog = false }) { Text("Close") }
                    }
                )
            }
        }
    }
}

internal data class ConnectedDevice(
    val host: String,
    val ip: String,
    val mac: String,
    val ssid: String
)

internal fun parseRouterSignal(payload: String): String {
    return try {
        val array = org.json.JSONArray(payload)
        (0 until minOf(array.length(), 16)).mapNotNull { i ->
            array.optString(i).trim().takeIf { it.isNotBlank() }
        }.distinct().joinToString("\n").take(1800)
    } catch (_: Exception) { "" }
}

internal data class RouterSignalMetric(val label: String, val value: String)

// Conservative LTE signal-quality guidance. Unknown/missing values stay unclassified.
internal fun signalQuality(label: String, value: String): String? {
    val numeric = Regex("-?\\d+(?:\\.\\d+)?").find(value)?.value?.toDoubleOrNull() ?: return null
    return when (label.uppercase()) {
        "RSRP", "RSCP" -> when {
            numeric >= -80 -> "Excellent"
            numeric >= -90 -> "Good"
            numeric >= -100 -> "Fair"
            else -> "Weak"
        }
        "RSRQ" -> when {
            numeric >= -10 -> "Excellent"
            numeric >= -15 -> "Good"
            numeric >= -20 -> "Fair"
            else -> "Weak"
        }
        "SINR" -> when {
            numeric >= 20 -> "Excellent"
            numeric >= 13 -> "Good"
            numeric >= 0 -> "Fair"
            else -> "Weak"
        }
        "RSSI" -> when {
            numeric >= -65 -> "Excellent"
            numeric >= -75 -> "Good"
            numeric >= -85 -> "Fair"
            else -> "Weak"
        }
        else -> null
    }
}

internal data class SignalHealthSummary(val level: String, val detail: String, val metricsUsed: Int)

internal fun buildSignalHealthSummary(metrics: List<RouterSignalMetric>): SignalHealthSummary? {
    val scores = metrics.mapNotNull { metric ->
        when (signalQuality(metric.label, metric.value)) {
            "Excellent" -> 4
            "Good" -> 3
            "Fair" -> 2
            "Weak" -> 1
            else -> null
        }
    }
    if (scores.isEmpty()) return null
    val average = scores.average()
    val level = when {
        average >= 3.5 -> "Excellent"
        average >= 2.5 -> "Good"
        average >= 1.5 -> "Fair"
        else -> "Weak"
    }
    val detail = when (level) {
        "Excellent" -> "Radio signal is strong. Keep the router in its current position."
        "Good" -> "Signal is good. Small placement changes may improve consistency."
        "Fair" -> "Signal is moderate. Try placing the router higher and near a window."
        else -> "Signal is weak. Move the router near a window and away from obstructions."
    }
    return SignalHealthSummary(level, detail, scores.size)
}

internal fun parseRouterSignalMetrics(readout: String): List<RouterSignalMetric> {
    val lines = readout.lines().map { it.trim() }.filter { it.isNotBlank() }
    val specs = listOf(
        Triple("RSRP", Regex("\\bRSRP\\b", RegexOption.IGNORE_CASE), true),
        Triple("RSRQ", Regex("\\bRSRQ\\b", RegexOption.IGNORE_CASE), true),
        Triple("SINR", Regex("\\bSINR\\b", RegexOption.IGNORE_CASE), true),
        Triple("RSSI", Regex("\\bRSSI\\b", RegexOption.IGNORE_CASE), true),
        Triple("RSCP", Regex("\\bRSCP\\b", RegexOption.IGNORE_CASE), true),
        Triple("Ec/Io", Regex("\\bECIO\\b", RegexOption.IGNORE_CASE), true),
        Triple("Network", Regex("\\bNetwork\\s*(?:Type|Mode)\\b", RegexOption.IGNORE_CASE), false),
        Triple("Band", Regex("\\bBand\\b", RegexOption.IGNORE_CASE), false),
        Triple("Cell ID", Regex("\\bCell\\s*ID\\b", RegexOption.IGNORE_CASE), false),
        Triple("PCI", Regex("\\bPCI\\b", RegexOption.IGNORE_CASE), false),
        Triple("EARFCN", Regex("\\bEARFCN\\b", RegexOption.IGNORE_CASE), true),
        Triple("Operator", Regex("\\bOperator\\b", RegexOption.IGNORE_CASE), false)
    )
    val metrics = mutableListOf<RouterSignalMetric>()
    for ((label, labelPattern, numeric) in specs) {
        var found: String? = null
        for (index in lines.indices) {
            val line = lines[index]
            val match = labelPattern.find(line) ?: continue
            val afterLabel = line.substring(match.range.last + 1).trim().trimStart(':', '=', '：', ' ')
            val candidates = listOf(afterLabel, lines.getOrNull(index + 1).orEmpty())
            found = candidates.firstNotNullOfOrNull { candidate ->
                if (candidate.isBlank()) return@firstNotNullOfOrNull null
                if (numeric) {
                    Regex("^-?\\d+(?:\\.\\d+)?\\s*(?:dBm|dB|MHz|kHz)?", RegexOption.IGNORE_CASE)
                        .find(candidate)?.value?.trim()?.takeIf { it.isNotBlank() }
                } else {
                    candidate.takeIf {
                        it.length <= 80 &&
                            !specs.any { other -> other.second.containsMatchIn(it) } &&
                            !it.matches(Regex("(?i)^(signal|network status|status)$"))
                    }
                }
            }
            if (found != null) break
        }
        if (found != null && metrics.none { it.label == label }) {
            metrics.add(RouterSignalMetric(label, found))
        }
    }
    return metrics
}

@Composable
private fun SignalHealthCard(summary: SignalHealthSummary) {
    val color = when (summary.level) {
        "Excellent" -> Color(0xFF65D69A)
        "Good" -> Color(0xFF83B6FF)
        "Fair" -> Color(0xFFFFC66D)
        else -> Color(0xFFFF7777)
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(15.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF172437))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("RADIO SIGNAL HEALTH", color = RoutixMuted, fontSize = 10.sp, letterSpacing = 0.9.sp)
                Text(summary.level.uppercase(), color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Text(summary.detail, color = RoutixText, fontSize = 12.sp, lineHeight = 17.sp)
            Text("Based on " + summary.metricsUsed + " available radio metric(s) • not a speed test", color = RoutixMuted, fontSize = 10.sp)
        }
    }
}

@Composable
private fun SignalTrendCard(history: List<SignalHistorySample>) {
    val rsrp = history.mapNotNull { it.rsrp }
    val sinr = history.mapNotNull { it.sinr }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF101D2C))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("SIGNAL HISTORY", color = RoutixMuted, fontSize = 10.sp, letterSpacing = 1.sp)
                Text(history.size.toString() + "/60 samples", color = RoutixMuted, fontSize = 10.sp)
            }
            if (rsrp.isNotEmpty()) SignalTrendChart("RSRP", "dBm", rsrp, Color(0xFF68A7FF))
            if (sinr.isNotEmpty()) SignalTrendChart("SINR", "dB", sinr, Color(0xFF65D69A))
            Text("Rolling history • last 5 minutes • sampled every 5 seconds", color = RoutixMuted, fontSize = 10.sp)
        }
    }
}

@Composable
private fun SignalTrendChart(label: String, unit: String, values: List<Float>, lineColor: Color) {
    val latest = values.last()
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = RoutixText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Text(String.format("%.1f %s", latest, unit), color = lineColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Canvas(modifier = Modifier.fillMaxWidth().height(58.dp)) {
            val top = 5.dp.toPx()
            val bottom = size.height - 5.dp.toPx()
            val left = 2.dp.toPx()
            val right = size.width - 2.dp.toPx()
            for (fraction in listOf(0.25f, 0.5f, 0.75f)) {
                val y = top + (bottom - top) * fraction
                drawLine(Color(0xFF29384B), Offset(left, y), Offset(right, y), strokeWidth = 1.dp.toPx())
            }
            val min = values.minOrNull() ?: latest
            val max = values.maxOrNull() ?: latest
            val range = (max - min).takeIf { it > 0.001f } ?: 1f
            val points = values.mapIndexed { index, value ->
                val x = if (values.size == 1) (left + right) / 2f
                    else left + (right - left) * index / (values.size - 1).toFloat()
                val y = bottom - ((value - min) / range) * (bottom - top)
                Offset(x, y)
            }
            if (points.size > 1) {
                val path = Path().apply {
                    moveTo(points.first().x, points.first().y)
                    points.drop(1).forEach { lineTo(it.x, it.y) }
                }
                drawPath(path, lineColor, style = Stroke(width = 2.5.dp.toPx()))
            }
            points.lastOrNull()?.let { drawCircle(lineColor, radius = 4.dp.toPx(), center = it) }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("MIN " + String.format("%.1f", values.minOrNull() ?: latest), color = RoutixMuted, fontSize = 9.sp)
            Text("MAX " + String.format("%.1f", values.maxOrNull() ?: latest), color = RoutixMuted, fontSize = 9.sp)
        }
    }
}

@Composable
private fun SignalMetricCard(metric: RouterSignalMetric, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF192638))
    ) {
        Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(metric.label.uppercase(), color = RoutixMuted, fontSize = 10.sp, letterSpacing = 0.8.sp)
            Text(metric.value, color = RoutixText, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            signalQuality(metric.label, metric.value)?.let { quality ->
                val qualityColor = when (quality) {
                    "Excellent" -> Color(0xFF65D69A)
                    "Good" -> Color(0xFF83B6FF)
                    "Fair" -> Color(0xFFFFC66D)
                    else -> Color(0xFFFF7777)
                }
                Text(quality.uppercase(), color = qualityColor, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp)
            }
        }
    }
}

internal fun parseConnectedDevices(payload: String): List<ConnectedDevice> {
    return try {
        val array = org.json.JSONArray(payload)
        (0 until minOf(array.length(), 64)).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            val device = ConnectedDevice(
                host = item.optString("host", "Unknown device").take(80),
                ip = item.optString("ip", "").take(45),
                mac = item.optString("mac", "").take(24),
                ssid = item.optString("ssid", "").take(80)
            )
            if (device.host.isBlank() && device.ip.isBlank() && device.mac.isBlank()) null else device
        }
    } catch (_: Exception) {
        emptyList()
    }
}

@Composable
private fun ConnectedDeviceCard(number: Int, device: ConnectedDevice) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF192638))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("$number. ${device.host.ifBlank { "Unknown device" }}", color = RoutixText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            if (device.ip.isNotBlank()) Text("IP  •  ${device.ip}", color = Color(0xFFB8C7DB), fontSize = 12.sp)
            if (device.mac.isNotBlank()) Text("MAC  •  ${device.mac}", color = RoutixMuted, fontSize = 11.sp)
            if (device.ssid.isNotBlank()) Text("Wi-Fi  •  ${device.ssid}", color = RoutixMuted, fontSize = 11.sp)
        }
    }
}

@Composable
private fun DetailCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = RoutixSurface)) {
        Column(modifier = Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(title, color = RoutixMuted, fontSize = 11.sp)
            Text(value, color = RoutixText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}
