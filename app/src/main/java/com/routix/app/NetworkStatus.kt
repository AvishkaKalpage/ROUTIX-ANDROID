package com.routix.app

internal data class NetworkCheckResult(
    val headline: String,
    val detail: String,
    val gateway: String = "—",
    val localIp: String = "—",
    val interfaceName: String = "—"
)

internal fun buildNetworkCheckResult(
    isWifi: Boolean,
    gateway: String,
    localIp: String,
    interfaceName: String
): NetworkCheckResult = when {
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
