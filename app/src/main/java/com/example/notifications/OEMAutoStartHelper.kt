package com.example.notifications

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight

object OEMAutoStartHelper {

    private const val PREFS_NAME = "oem_battery_opt_prefs"
    private const val KEY_DISMISSED = "has_dismissed_auto_start_prompt"

    enum class OEMBrand(val displayName: String) {
        XIAOMI("Xiaomi / MIUI"),
        OPPO("Oppo / ColorOS"),
        VIVO("Vivo / Funtouch OS"),
        HUAWEI("Huawei / EMUI"),
        SAMSUNG("Samsung / OneUI"),
        ONEPLUS("OnePlus / OxygenOS"),
        GENERIC("Android")
    }

    fun detectBrand(): OEMBrand {
        val manufacturer = Build.MANUFACTURER.lowercase()
        val brand = Build.BRAND.lowercase()
        return when {
            manufacturer.contains("xiaomi") || brand.contains("redmi") || brand.contains("poco") -> OEMBrand.XIAOMI
            manufacturer.contains("oppo") || brand.contains("realme") -> OEMBrand.OPPO
            manufacturer.contains("vivo") || brand.contains("iqoo") -> OEMBrand.VIVO
            manufacturer.contains("huawei") || brand.contains("honor") -> OEMBrand.HUAWEI
            manufacturer.contains("samsung") -> OEMBrand.SAMSUNG
            manufacturer.contains("oneplus") -> OEMBrand.ONEPLUS
            else -> OEMBrand.GENERIC
        }
    }

    /**
     * Checks whether the app is currently exempt from Android system battery optimizations.
     */
    fun isBatteryOptimizationIgnored(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    /**
     * Determines whether the user should be prompted to configure battery / auto-start settings.
     */
    fun shouldShowPrompt(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val hasDismissed = prefs.getBoolean(KEY_DISMISSED, false)
        if (hasDismissed) return false
        val brand = detectBrand()
        // Aggressive OEMs kill background tasks even with standard push; prompt if not whitelisted or on aggressive OEM
        val isAggressiveOem = brand in listOf(OEMBrand.XIAOMI, OEMBrand.OPPO, OEMBrand.VIVO, OEMBrand.HUAWEI)
        return !isBatteryOptimizationIgnored(context) || isAggressiveOem
    }

    fun markPromptDismissed(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_DISMISSED, true)
            .apply()
    }

    /**
     * Attempts to open the OEM auto-start / background power management settings screen.
     * Falls back to standard Android battery optimization or application details settings.
     */
    @SuppressLint("BatteryLife")
    fun openAutoStartSettings(context: Context) {
        val pkg = context.packageName
        val intentList = mutableListOf<Intent>()

        when (detectBrand()) {
            OEMBrand.XIAOMI -> {
                intentList.add(Intent().setComponent(ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")))
                intentList.add(Intent("miui.intent.action.OP_AUTO_START").addCategory(Intent.CATEGORY_DEFAULT))
            }
            OEMBrand.OPPO -> {
                intentList.add(Intent().setComponent(ComponentName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity")))
                intentList.add(Intent().setComponent(ComponentName("com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity")))
                intentList.add(Intent().setComponent(ComponentName("com.coloros.safecenter", "com.coloros.safecenter.sysfloatwindow.FloatWindowListActivity")))
            }
            OEMBrand.VIVO -> {
                intentList.add(Intent().setComponent(ComponentName("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity")))
                intentList.add(Intent().setComponent(ComponentName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity")))
                intentList.add(Intent().setComponent(ComponentName("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager")))
            }
            OEMBrand.HUAWEI -> {
                intentList.add(Intent().setComponent(ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity")))
                intentList.add(Intent().setComponent(ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.optimize.bootstart.BootStartActivity")))
            }
            OEMBrand.SAMSUNG -> {
                intentList.add(Intent().setComponent(ComponentName("com.samsung.android.lool", "com.samsung.android.sm.battery.ui.BatteryActivity")))
                intentList.add(Intent().setComponent(ComponentName("com.samsung.android.sm", "com.samsung.android.sm.ui.battery.BatteryActivity")))
            }
            else -> {}
        }

        // Standard Android Battery Optimization request
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !isBatteryOptimizationIgnored(context)) {
            intentList.add(
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.parse("package:$pkg")
                }
            )
        }

        // App Details fallback
        intentList.add(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", pkg, null)
            }
        )

        for (intent in intentList) {
            try {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                return
            } catch (_: Throwable) {
                // Try next intent in sequence
            }
        }
    }
}

/**
 * Reusable Compose Dialog informing users on Xiaomi, Oppo, Vivo, Samsung etc.
 * to enable Auto-start and disable Battery Restrictions for reliable message notifications.
 */
@Composable
fun OEMBatteryOptimizationDialog(
    onDismissRequest: () -> Unit = {}
) {
    val context = LocalContext.current
    var showDialog by remember { mutableStateOf(OEMAutoStartHelper.shouldShowPrompt(context)) }

    if (showDialog) {
        val brand = remember { OEMAutoStartHelper.detectBrand() }
        AlertDialog(
            onDismissRequest = {
                OEMAutoStartHelper.markPromptDismissed(context)
                showDialog = false
                onDismissRequest()
            },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.BatteryAlert,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = {
                Text(
                    text = "Ensure Instant Notifications",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "${brand.displayName} devices aggressively stop background services. " +
                        "To ensure you receive message and call alerts instantly when the app is closed, " +
                        "please allow Auto-start and set Battery Optimization to 'No restrictions'."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        OEMAutoStartHelper.markPromptDismissed(context)
                        showDialog = false
                        OEMAutoStartHelper.openAutoStartSettings(context)
                        onDismissRequest()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Text("Open Settings")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        OEMAutoStartHelper.markPromptDismissed(context)
                        showDialog = false
                        onDismissRequest()
                    }
                ) {
                    Text("Later")
                }
            }
        )
    }
}
