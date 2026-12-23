package app.candado.nfc

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Button
import android.widget.TextView

class BlockedActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_blocked)
        findViewById<Button>(R.id.home).setOnClickListener { goHome() }
        show()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        show()
    }

    override fun onResume() {
        super.onResume()
        if (!Store(this).state.locked) finish()
    }

    private fun show() {
        val pkg = intent.getStringExtra(EXTRA_PACKAGE).orEmpty()
        val name = try {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0))
        } catch (e: PackageManager.NameNotFoundException) {
            pkg
        }
        val body = if (Store(this).state.tagOpensApp) R.string.blocked_body else R.string.blocked_body_open_app
        findViewById<TextView>(R.id.body).text = getString(body, name)
    }

    private fun goHome() {
        startActivity(
            Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        finish()
    }

    companion object {
        const val EXTRA_PACKAGE = "package"
    }
}
