package app.candado.nfc

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private lateinit var store: Store
    private var nfc: NfcAdapter? = null

    @Volatile
    private var pairing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = Store(this)
        nfc = NfcAdapter.getDefaultAdapter(this)
        setContentView(R.layout.activity_main)

        button(R.id.nfcSettings).setOnClickListener { startActivity(Intent(Settings.ACTION_NFC_SETTINGS)) }
        button(R.id.permission).setOnClickListener { askPermission() }
        button(R.id.apps).setOnClickListener { startActivity(Intent(this, AppPickerActivity::class.java)) }
        button(R.id.tag).setOnClickListener { pairing = !pairing; render() }
        button(R.id.emergency).setOnClickListener { confirmEmergency() }

        // Android vuelve a entregar el intent original al girar la pantalla o al volver
        // desde recientes. Sin este filtro, eso abriría el candado sin tener el tag.
        val replayed = savedInstanceState != null ||
            intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (!replayed) handleIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        val flags = NfcAdapter.FLAG_READER_NFC_A or NfcAdapter.FLAG_READER_NFC_B or
            NfcAdapter.FLAG_READER_NFC_F or NfcAdapter.FLAG_READER_NFC_V
        nfc?.enableReaderMode(this, ::onTag, flags, null)
        render()
    }

    override fun onPause() {
        nfc?.disableReaderMode(this)
        pairing = false
        super.onPause()
    }

    private fun handleIntent(intent: Intent) {
        if (intent.action != NfcAdapter.ACTION_NDEF_DISCOVERED) return
        val tag = if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra(NfcAdapter.EXTRA_TAG, Tag::class.java)
        } else {
            @Suppress("DEPRECATION") intent.getParcelableExtra(NfcAdapter.EXTRA_TAG)
        }
        tag?.let(::onTag)
    }

    /** Llega del hilo del lector NFC o del principal, según cómo se haya leído el tag. */
    private fun onTag(tag: Tag) {
        val id = tag.id.joinToString("") { "%02x".format(it) }
        if (!taps.accept(id, SystemClock.elapsedRealtime())) return

        val (next, result) = store.state.onTag(id, pairing, BlockerService.isEnabled(this))
        store.state = if (result == TagResult.PAIRED) {
            pairing = false
            next.copy(tagOpensApp = TagWriter.prepare(tag))
        } else {
            next
        }
        runOnUiThread {
            Toast.makeText(this, message(result), Toast.LENGTH_LONG).show()
            render()
        }
    }

    private fun message(result: TagResult) = when (result) {
        TagResult.LOCKED -> R.string.msg_locked
        TagResult.UNLOCKED -> R.string.msg_unlocked
        TagResult.PAIRED -> if (store.state.tagOpensApp) R.string.msg_paired else R.string.msg_paired_not_written
        TagResult.WRONG_TAG -> R.string.msg_wrong_tag
        TagResult.NOT_PAIRED -> R.string.msg_not_paired
        TagResult.RANDOM_ID -> R.string.msg_random_id
        TagResult.NOT_READY -> R.string.msg_not_ready
    }

    private fun render() {
        val s = store.state
        val permission = BlockerService.isEnabled(this)
        val nfcOff = nfc?.isEnabled == false

        text(R.id.state).setText(if (s.locked) R.string.state_locked else R.string.state_unlocked)
        text(R.id.hint).setText(
            when {
                nfc == null -> R.string.hint_no_nfc
                nfcOff -> R.string.hint_nfc_off
                pairing -> R.string.hint_pairing
                s.locked && !permission -> R.string.hint_locked_no_service
                s.locked -> R.string.hint_locked
                !permission || s.blockedApps.isEmpty() || s.tagId == null -> R.string.hint_setup
                else -> R.string.hint_unlocked
            }
        )

        button(R.id.nfcSettings).visibility = visibleIf(nfcOff)
        button(R.id.permission).apply {
            setText(if (permission) R.string.step_permission_done else R.string.step_permission)
            isEnabled = !permission
        }
        button(R.id.apps).apply {
            val n = s.blockedApps.size
            text = if (n == 0) getString(R.string.step_apps) else resources.getQuantityString(R.plurals.step_apps_done, n, n)
            isEnabled = !s.locked
        }
        button(R.id.tag).apply {
            setText(
                when {
                    pairing -> R.string.cancel_pairing
                    s.tagId == null -> R.string.step_tag
                    else -> R.string.step_tag_done
                }
            )
            isEnabled = !s.locked && nfc?.isEnabled == true
        }
        button(R.id.emergency).apply {
            visibility = visibleIf(s.locked)
            text = resources.getQuantityString(R.plurals.emergency, s.emergencyLeft, s.emergencyLeft)
            isEnabled = s.emergencyLeft > 0
        }
    }

    private fun askPermission() {
        AlertDialog.Builder(this)
            .setTitle(R.string.permission_title)
            .setMessage(R.string.permission_body)
            .setPositiveButton(R.string.go_to_settings) { _, _ ->
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun confirmEmergency() {
        AlertDialog.Builder(this)
            .setTitle(R.string.emergency_title)
            .setMessage(R.string.emergency_body)
            .setPositiveButton(R.string.emergency_confirm) { _, _ ->
                store.state = store.state.emergencyUnlock()
                render()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun button(id: Int): Button = findViewById(id)
    private fun text(id: Int): TextView = findViewById(id)
    private fun visibleIf(condition: Boolean) = if (condition) View.VISIBLE else View.GONE

    private companion object {
        /** Compartido por el proceso: el intent y el modo lector pueden ver el mismo contacto. */
        val taps = TapFilter()
    }
}
