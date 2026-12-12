package com.routix.app

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.net.Inet4Address

private val RoutixBackground = Color(0xFF090D14)
private val RoutixSurface = Color(0xFF121A26)
private val RoutixBlue = Color(0xFF3978F6)
private val RoutixMuted = Color(0xFF8B98AA)
private val RoutixText = Color(0xFFF3F6FC)

private data class NetworkCheckResult(
    val headline: String,
    val detail: String,
    val gateway: String = "—",
    val localIp: String = "—",
    val interfaceName: String = "—"
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = RoutixBlue,
                    background = RoutixBackground,
                    surface = RoutixSurface,
                    onPrimary = Color.White,
                    onBackground = RoutixText,
                    onSurface = RoutixText
                )
            ) { RoutixDashboard(onCheckNetwork = { inspectLocalNetwork(this) }) }
        }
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

    val gateway = linkProperties.routes
        .firstOrNull { it.isDefaultRoute && it.gateway != null }
        ?.gateway?.hostAddress ?: "—"

    val localIp = linkProperties.linkAddresses
        .asSequence()
        .map { it.address }
        .filterIsInstance<Inet4Address>()
        .firstOrNull { !it.isLoopbackAddress }
        ?.hostAddress ?: "—"

    val interfaceName = linkProperties.interfaceName ?: "—"

    return when {
        !isWifi -> NetworkCheckResult(
            "Wi-Fi not connected",
            "A network connection is active, but it is not Wi-Fi. Connect to your home router's Wi-Fi to continue.",
            gateway, localIp, interfaceName
        )
        gateway == "—" -> NetworkCheckResult(
            "Wi-Fi found; gateway unavailable",
            "Your phone is on Wi-Fi, but Android did not report a default gateway.",
            gateway, localIp, interfaceName
        )
        else -> NetworkCheckResult(
            "Local router gateway detected",
            "Gateway reported by Android for this Wi-Fi connection. Router login/API compatibility has not been tested yet.",
            gateway, localIp, interfaceName
        )
    }
}

@Composable
private fun RoutixDashboard(onCheckNetwork: () -> NetworkCheckResult) {
    var result by remember {
        mutableStateOf(NetworkCheckResult("Not checked", "Check your current connection to identify the local network gateway."))
    }

    Surface(modifier = Modifier.fillMaxSize(), color = RoutixBackground) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("ROUTIX", color = RoutixText, fontSize = 25.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    Text("HOME NETWORK CONTROL", color = RoutixMuted, fontSize = 10.sp, letterSpacing = 1.5.sp)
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
                        onClick = { result = onCheckNetwork() },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(13.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RoutixBlue)
                    ) { Text("Check local network") }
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
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                "Gateway detection is read-only. It does not log in to the router or change any settings.",
                color = RoutixMuted,
                fontSize = 12.sp,
                lineHeight = 18.sp
            )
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
