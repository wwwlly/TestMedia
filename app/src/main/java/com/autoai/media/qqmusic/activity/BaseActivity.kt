package com.autoai.media.qqmusic.activity

import android.os.Build
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import com.autoai.media.qqmusic.BuildConfig

/** 统一处理车机窗口适配，由 Gradle flavor 的 BuildConfig 开关控制是否启用。 */
abstract class BaseActivity : AppCompatActivity() {
    override fun onResume() {
        super.onResume()
        if (!BuildConfig.HIDE_WIDGET_BAR) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // 与 Media 的 24MM/T2 适配保持一致，每次恢复页面时重新申请隐藏。
            window.clearFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
            window.insetsController?.hide(TYPE_INSETS_WIDGET_BAR)
            window.setDecorFitsSystemWindows(true)
        }
    }

    private companion object {
        // 24MM 车机扩展 Insets 类型，表示左侧 Widget Bar，不是标准 Android 系统栏。
        const val TYPE_INSETS_WIDGET_BAR = 0x200
    }
}
