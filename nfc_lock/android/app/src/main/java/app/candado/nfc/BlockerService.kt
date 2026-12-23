package app.candado.nfc

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent

/** Tapa las apps bloqueadas en cuanto pasan a primer plano. */
class BlockerService : AccessibilityService() {
    private lateinit var store: Store

    override fun onCreate() {
        super.onCreate()
        store = Store(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val opened = event.packageName?.toString() ?: return
        if (!store.state.blocks(opened)) return
        startActivity(
            Intent(this, BlockedActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
                .putExtra(BlockedActivity.EXTRA_PACKAGE, opened)
        )
    }

    override fun onInterrupt() = Unit

    companion object {
        fun isEnabled(context: Context): Boolean {
            val me = ComponentName(context, BlockerService::class.java)
            return Settings.Secure
                .getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
                .orEmpty()
                .split(':')
                .any { ComponentName.unflattenFromString(it) == me }
        }
    }
}
