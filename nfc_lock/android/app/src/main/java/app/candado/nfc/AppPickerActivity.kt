package app.candado.nfc

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.provider.Settings
import android.telecom.TelecomManager
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.ArrayAdapter
import android.widget.CheckedTextView
import android.widget.ListView
import java.text.Collator
import kotlin.concurrent.thread

class AppPickerActivity : Activity() {
    private class Entry(val pkg: String, val name: String, val icon: Drawable)

    private lateinit var store: Store

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = Store(this)
        setContentView(R.layout.activity_picker)
        thread {
            val apps = loadApps()
            runOnUiThread { if (!isDestroyed) show(apps) }
        }
    }

    override fun onResume() {
        super.onResume()
        // Con el candado cerrado la lista no se toca.
        if (store.state.locked) finish()
    }

    private fun show(apps: List<Entry>) {
        findViewById<View>(R.id.loading).visibility = View.GONE
        val list = findViewById<ListView>(R.id.list)
        val iconSize = (36 * resources.displayMetrics.density).toInt()
        val gap = (16 * resources.displayMetrics.density).toInt()

        list.adapter = object : ArrayAdapter<Entry>(this, android.R.layout.simple_list_item_multiple_choice, apps) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val row = super.getView(position, convertView, parent) as CheckedTextView
                val app = apps[position]
                app.icon.setBounds(0, 0, iconSize, iconSize)
                row.text = app.name
                row.setCompoundDrawablesRelative(app.icon, null, null, null)
                row.compoundDrawablePadding = gap
                return row
            }
        }
        val chosen = store.state.blockedApps
        apps.forEachIndexed { i, app -> list.setItemChecked(i, app.pkg in chosen) }
        list.setOnItemClickListener { _, _, _, _ ->
            val state = store.state
            if (state.locked) return@setOnItemClickListener
            val checked = apps.filterIndexed { i, _ -> list.isItemChecked(i) }.map { it.pkg }.toSet()
            store.state = state.copy(blockedApps = checked)
        }
    }

    private fun loadApps(): List<Entry> {
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val essential = essentialPackages()
        val byName = Collator.getInstance()
        return packageManager.queryIntentActivities(launcher, 0)
            .distinctBy { it.activityInfo.packageName }
            .filter { it.activityInfo.packageName !in essential }
            .map { Entry(it.activityInfo.packageName, it.loadLabel(packageManager).toString(), it.loadIcon(packageManager)) }
            .sortedWith { a, b -> byName.compare(a.name, b.name) }
    }

    /** Lo que nunca se ofrece bloquear: dejaría el teléfono inservible o sin llamadas. */
    private fun essentialPackages(): Set<String> = buildSet {
        add(packageName)
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        packageManager.queryIntentActivities(home, PackageManager.MATCH_DEFAULT_ONLY)
            .forEach { add(it.activityInfo.packageName) }
        Intent(Settings.ACTION_SETTINGS).resolveActivity(packageManager)?.let { add(it.packageName) }
        getSystemService(TelecomManager::class.java)?.defaultDialerPackage?.let { add(it) }
        getSystemService(InputMethodManager::class.java)?.enabledInputMethodList?.forEach { add(it.packageName) }
    }
}
