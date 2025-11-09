package com.example.wifiscannerapp

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.wifi.ScanResult
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.wifiscannerapp.ui.theme.WifiScannerAppTheme

class MainActivity : ComponentActivity() {

    private lateinit var wifiManager: WifiManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        wifiManager = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager

        // Activer le Wi-Fi si désactivé
        if (!wifiManager.isWifiEnabled) {
            wifiManager.isWifiEnabled = true
        }

        // Permissions launcher
        val permissionsLauncher =
            registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { perms ->
                val fine = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true
                val coarse = perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
                if (!fine || !coarse) {
                    Toast.makeText(
                        this,
                        "Permissions de localisation nécessaires pour scanner le Wi-Fi",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }

        // Demander permissions si non accordées
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val needPermissions =
                checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED ||
                        checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED
            if (needPermissions) {
                permissionsLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            }
        }

        setContent {
            WifiScannerAppTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    WifiScreen(wifiManager)
                }
            }
        }
    }
}

@Composable
fun WifiScreen(wifiManager: WifiManager) {
    val context = LocalContext.current
    var wifiList by remember { mutableStateOf(listOf<ScanResult>()) }
    var lastScanTime by remember { mutableStateOf(0L) }

    // BroadcastReceiver pour obtenir les résultats du scan
    val wifiReceiver = remember {
        object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                try {
                    val success = intent?.getBooleanExtra(WifiManager.EXTRA_RESULTS_UPDATED, false) ?: true
                    if (success) {
                        val results = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
                            (context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                                    context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED)
                        ) {
                            wifiManager.scanResults
                        } else {
                            emptyList()
                        }
                        wifiList = results.sortedByDescending { it.level }
                        lastScanTime = System.currentTimeMillis()
                    } else {
                        Toast.makeText(context, "Échec du scan Wi-Fi", Toast.LENGTH_SHORT).show()
                    }
                } catch (e: SecurityException) {
                    Toast.makeText(context, "Permissions manquantes pour scanner le Wi-Fi", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // Enregistrer/désenregistrer le receiver
    DisposableEffect(context) {
        val filter = IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION)
        context.registerReceiver(wifiReceiver, filter)
        onDispose { context.unregisterReceiver(wifiReceiver) }
    }

    Column(modifier = Modifier
        .fillMaxSize()
        .padding(16.dp)) {

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(modifier = Modifier.weight(1f), onClick = {
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
                        (context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                                context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED)
                    ) {
                        val ok = wifiManager.startScan()
                        if (!ok) {
                            Toast.makeText(context, "Échec du lancement du scan", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "Scan en cours...", Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        Toast.makeText(context, "Permissions manquantes pour scanner le Wi-Fi", Toast.LENGTH_SHORT).show()
                    }
                } catch (e: SecurityException) {
                    Toast.makeText(context, "Erreur de permission", Toast.LENGTH_SHORT).show()
                }
            }) {
                Text("Scanner Wi‑Fi")
            }

            Button(modifier = Modifier.weight(1f), onClick = {
                wifiList = try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
                        (context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                                context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED)
                    ) {
                        wifiManager.scanResults.sortedByDescending { it.level }
                    } else emptyList()
                } catch (e: SecurityException) {
                    emptyList()
                }
                lastScanTime = System.currentTimeMillis()
                Toast.makeText(context, "Liste rafraîchie localement", Toast.LENGTH_SHORT).show()
            }) {
                Text("Rafraîchir")
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (wifiList.isEmpty()) {
            Text(text = "Aucun réseau détecté ou permissions non accordées.", modifier = Modifier.padding(8.dp))
        } else {
            Text(
                text = "Dernier scan: ${
                    if (lastScanTime == 0L) "—" else android.text.format.DateFormat.format(
                        "HH:mm:ss",
                        lastScanTime
                    )
                }",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(wifiList) { result ->
                    WifiRow(result = result) {
                        Toast.makeText(context, "${result.SSID} sélectionné", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }
}

@Composable
fun WifiRow(result: ScanResult, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(8.dp)
    ) {
        val ssid = if (result.SSID.isNullOrBlank()) "<Hidden SSID>" else result.SSID
        Text(text = ssid, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold))
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = "BSSID: ${result.BSSID} • ${result.level} dBm", style = MaterialTheme.typography.bodySmall)
        Text(text = "Sécurité: ${capabilitiesToSecurity(result.capabilities)}", style = MaterialTheme.typography.bodySmall)
    }
}

fun capabilitiesToSecurity(cap: String): String {
    val c = cap.uppercase()
    return when {
        c.contains("WPA3") -> "WPA3"
        c.contains("WPA2") -> "WPA2"
        c.contains("WPA") -> "WPA"
        c.contains("WEP") -> "WEP"
        c.contains("EAP") -> "EAP"
        c.isBlank() -> "Open"
        else -> "Open"
    }
}
