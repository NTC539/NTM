package com.example.ntm.utils

import android.content.Context
import java.net.NetworkInterface
import java.util.Collections

object NetworkUtils {
    fun getLocalIpAddress(context: Context): String? {
        try {
            val interfaces = Collections.list(NetworkInterface.getNetworkInterfaces())

            // First pass: look for Wi-Fi / Ethernet interfaces with private IP ranges (192.168., 10., 172.16-31)
            for (networkInterface in interfaces) {
                val name = networkInterface.name.lowercase()
                if (name.contains("wlan") || name.contains("eth") || name.contains("wifi")) {
                    val addrs = Collections.list(networkInterface.inetAddresses)
                    for (addr in addrs) {
                        if (!addr.isLoopbackAddress) {
                            val sAddr = addr.hostAddress ?: continue
                            if (sAddr.indexOf(':') < 0 && isPrivateIp(sAddr)) {
                                return sAddr
                            }
                        }
                    }
                }
            }

            // Second pass: any private IP address across all interfaces (excluding VPN / tun / p2p)
            for (networkInterface in interfaces) {
                val name = networkInterface.name.lowercase()
                if (name.contains("tun") || name.contains("ppp") || name.contains("p2p") || name.contains("tailscale")) continue
                val addrs = Collections.list(networkInterface.inetAddresses)
                for (addr in addrs) {
                    if (!addr.isLoopbackAddress) {
                        val sAddr = addr.hostAddress ?: continue
                        if (sAddr.indexOf(':') < 0 && isPrivateIp(sAddr)) {
                            return sAddr
                        }
                    }
                }
            }

            // Fallback: any IPv4
            for (networkInterface in interfaces) {
                val addrs = Collections.list(networkInterface.inetAddresses)
                for (addr in addrs) {
                    if (!addr.isLoopbackAddress) {
                        val sAddr = addr.hostAddress ?: continue
                        if (sAddr.indexOf(':') < 0) {
                            return sAddr
                        }
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return "127.0.0.1"
    }

    private fun isPrivateIp(ip: String): Boolean {
        return ip.startsWith("192.168.") ||
               ip.startsWith("10.") ||
               (ip.startsWith("172.") && isBClassPrivate(ip))
    }

    private fun isBClassPrivate(ip: String): Boolean {
        val parts = ip.split(".")
        if (parts.size >= 2) {
            val second = parts[1].toIntOrNull() ?: return false
            return second in 16..31
        }
        return false
    }
}
