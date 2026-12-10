package dev.akshay.netmodetoggle

import android.content.Context
import android.content.pm.PackageManager
import android.os.IBinder
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import org.lsposed.hiddenapibypass.HiddenApiBypass
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuBinderWrapper
import rikka.shizuku.SystemServiceHelper
import java.lang.reflect.Method

enum class Mode(val label: String) { LTE("4G"), NR("5G") }

sealed interface Status {
    data class Ready(val subId: Int, val mode: Mode, val mask: Long) : Status
    data object ShizukuNotRunning : Status
    data object ShizukuNoPermission : Status
    data object NoDataSim : Status
    data class Error(val message: String) : Status
}

/**
 * Reads and changes the "user" allowed network types of the SIM that carries mobile data.
 *
 * The calls go to the hidden ITelephony binder through Shizuku, so they run with the shell
 * user's MODIFY_PHONE_STATE / READ_PRIVILEGED_PHONE_STATE permissions. This is the same
 * setting the "Preferred network type" menu in Settings changes.
 */
object NetworkModeController {

    /** TelephonyManager.ALLOWED_NETWORK_TYPES_REASON_USER */
    private const val REASON_USER = 0
    private const val NR = TelephonyManager.NETWORK_TYPE_BITMASK_NR
    private const val LTE = TelephonyManager.NETWORK_TYPE_BITMASK_LTE

    @Volatile private var telephony: Any? = null
    @Volatile private var exempted = false

    fun dataSubId(): Int = SubscriptionManager.getDefaultDataSubscriptionId()

    fun shizukuStatus(): Status? = when {
        !Shizuku.pingBinder() -> Status.ShizukuNotRunning
        Shizuku.isPreV11() -> Status.Error("Shizuku is too old, update it")
        Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED -> Status.ShizukuNoPermission
        else -> null
    }

    fun read(): Status {
        shizukuStatus()?.let { return it }
        val subId = dataSubId()
        if (subId == SubscriptionManager.INVALID_SUBSCRIPTION_ID) return Status.NoDataSim
        return runCatching {
            val mask = getAllowed(subId)
            Status.Ready(subId, if (mask and NR != 0L) Mode.NR else Mode.LTE, mask)
        }.getOrElse { Status.Error(it.rootMessage()) }
    }

    /** Switches the data SIM to [target]. Returns the new status. */
    fun set(target: Mode): Status {
        val current = read()
        if (current !is Status.Ready) return current
        val newMask = when (target) {
            Mode.NR -> current.mask or NR or LTE
            Mode.LTE -> (current.mask and NR.inv()) or LTE
        }
        return runCatching {
            if (newMask != current.mask) {
                val ok = setAllowed(current.subId, newMask)
                if (!ok) return Status.Error("Phone service refused the change")
            }
            read()
        }.getOrElse { Status.Error(it.rootMessage()) }
    }

    fun toggle(): Status {
        val current = read()
        if (current !is Status.Ready) return current
        return set(if (current.mode == Mode.NR) Mode.LTE else Mode.NR)
    }

    fun simLabel(context: Context, subId: Int): String {
        val slot = SubscriptionManager.getSlotIndex(subId)
        val carrier = runCatching {
            context.getSystemService(TelephonyManager::class.java)
                .createForSubscriptionId(subId).simOperatorName
        }.getOrNull().orEmpty()
        val sim = if (slot >= 0) "SIM ${slot + 1}" else "SIM"
        return if (carrier.isBlank()) sim else "$sim · $carrier"
    }

    // --- hidden API plumbing -------------------------------------------------------------

    private fun getAllowed(subId: Int): Long =
        call("getAllowedNetworkTypesForReason", subId, REASON_USER) as Long

    private fun setAllowed(subId: Int, mask: Long): Boolean =
        call("setAllowedNetworkTypesForReason", subId, REASON_USER, mask) as Boolean

    private fun call(name: String, vararg args: Any): Any? {
        val service = telephonyService()
        val method = findMethod(service.javaClass, name, args.size)
        return try {
            method.invoke(service, *args)
        } catch (e: Exception) {
            // Binder can die if Shizuku restarts; drop the cached proxy so the next call rebinds.
            telephony = null
            throw e
        }
    }

    private fun telephonyService(): Any {
        telephony?.let { return it }
        if (!exempted) {
            HiddenApiBypass.addHiddenApiExemptions("Lcom/android/internal/telephony/")
            exempted = true
        }
        val raw: IBinder = SystemServiceHelper.getSystemService("phone")
            ?: error("Phone service not found")
        val stub = Class.forName("com.android.internal.telephony.ITelephony\$Stub")
        val asInterface = stub.getMethod("asInterface", IBinder::class.java)
        return asInterface.invoke(null, ShizukuBinderWrapper(raw))!!.also { telephony = it }
    }

    private fun findMethod(cls: Class<*>, name: String, argCount: Int): Method =
        cls.methods.firstOrNull { it.name == name && it.parameterTypes.size == argCount }
            ?: error("$name not available on this Android build")

    private fun Throwable.rootMessage(): String {
        var t: Throwable = this
        while (t.cause != null && t.cause !== t) t = t.cause!!
        return t.message ?: t.javaClass.simpleName
    }
}
