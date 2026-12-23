package app.candado.nfc

import android.content.Context

class Store(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("lock", Context.MODE_PRIVATE)

    var state: LockState
        get() = LockState(
            tagId = prefs.getString("tagId", null),
            tagOpensApp = prefs.getBoolean("tagOpensApp", false),
            blockedApps = prefs.getStringSet("blockedApps", null)?.toSet() ?: emptySet(),
            locked = prefs.getBoolean("locked", false),
            emergencyLeft = prefs.getInt("emergencyLeft", EMERGENCY_UNLOCKS),
        )
        set(value) = prefs.edit()
            .putString("tagId", value.tagId)
            .putBoolean("tagOpensApp", value.tagOpensApp)
            .putStringSet("blockedApps", value.blockedApps)
            .putBoolean("locked", value.locked)
            .putInt("emergencyLeft", value.emergencyLeft)
            .apply()
}
