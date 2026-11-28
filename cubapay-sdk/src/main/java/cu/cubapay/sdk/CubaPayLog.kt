package cu.cubapay.sdk

import android.content.Context
import android.content.pm.ApplicationInfo
import android.util.Log

internal object CubaPayLog {
    private const val TAG = "CubaPay"
    private fun enabled(context: Context): Boolean =
        (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
    fun d(context: Context, message: String) { if (enabled(context)) Log.d(TAG, message) }
    fun w(context: Context, message: String, error: Throwable? = null) { if (enabled(context)) Log.w(TAG, message, error) }
}
