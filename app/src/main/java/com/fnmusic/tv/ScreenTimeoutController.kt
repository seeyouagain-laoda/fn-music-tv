package com.fnmusic.tv

import android.content.Context
import android.os.Build
import android.provider.Settings
import com.fnmusic.tv.core.model.preferences.AutoScreenOffTimeout

internal object ScreenTimeoutController {
    /**
     * 将系统自动息屏超时时间同步为应用设置值。
     * 小米音箱重启后桌面可能会将 screen_off_timeout 重置为 2147483647（永不息屏），
     * 在应用回到前台或用户更改息屏设置时重新校正，保证无操作可自动息屏。
     */
    fun syncSystemTimeout(context: Context, timeout: AutoScreenOffTimeout) {
        val targetMs = timeout.timeoutMs ?: Int.MAX_VALUE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.System.canWrite(context)) {
            return
        }
        runCatching {
            val current = Settings.System.getInt(
                context.contentResolver,
                Settings.System.SCREEN_OFF_TIMEOUT,
                -1,
            )
            if (current != targetMs) {
                Settings.System.putInt(
                    context.contentResolver,
                    Settings.System.SCREEN_OFF_TIMEOUT,
                    targetMs,
                )
            }
        }
    }
}
