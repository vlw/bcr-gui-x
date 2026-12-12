package com.github.vlw.bcrgui.data.sim

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.telephony.SubscriptionManager
import androidx.core.content.ContextCompat
import com.github.vlw.bcrgui.data.diagnostics.AppDiagnosticsLog

class SimSlotManager(private val context: Context) {

    fun hasReadPhoneStatePermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE,
        ) == PackageManager.PERMISSION_GRANTED

    /**
     * Returns a map of 1-based SIM slot number (matching BCR's sim_slot) to carrier/display name.
     */
    @SuppressLint("MissingPermission")
    fun getSimSlotNames(): Map<Int, String> {
        if (!hasReadPhoneStatePermission()) {
            AppDiagnosticsLog.i("SIM", "READ_PHONE_STATE not granted; using generic SIM labels")
            return emptyMap()
        }
        val subManager = context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as? SubscriptionManager
            ?: return emptyMap()

        return runCatching {
            val active = subManager.activeSubscriptionInfoList.orEmpty()
            val result = LinkedHashMap<Int, String>(active.size)
            for (info in active) {
                if (info.simSlotIndex < 0) continue
                val slotNumber = info.simSlotIndex + 1
                val display = info.displayName?.toString()?.trim().orEmpty()
                val carrier = info.carrierName?.toString()?.trim().orEmpty()
                val label = when {
                    display.isNotBlank() && !GENERIC_SIM_NAME.matches(display) -> display
                    carrier.isNotBlank() && !GENERIC_SIM_NAME.matches(carrier) -> carrier
                    display.isNotBlank() -> display
                    carrier.isNotBlank() -> carrier
                    else -> null
                }
                if (label != null) {
                    result[slotNumber] = label
                }
            }
            AppDiagnosticsLog.i("SIM", "Active subscriptions=${active.size}, resolved=$result")
            result
        }.onFailure { e ->
            AppDiagnosticsLog.w("SIM", "Failed reading active SIM subscriptions", e)
        }.getOrDefault(emptyMap())
    }

    companion object {
        private val GENERIC_SIM_NAME = Regex("""^(SIM|CARD|SLOT)\s*\d+$""", RegexOption.IGNORE_CASE)
    }
}
