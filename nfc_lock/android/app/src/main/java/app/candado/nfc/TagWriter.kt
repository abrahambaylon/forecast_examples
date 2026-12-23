package app.candado.nfc

import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.Tag
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable

/** Escribe en el tag el registro que hace que Android abra Candado al acercarlo. */
object TagWriter {
    private val message =
        NdefMessage(NdefRecord.createExternal("candado.nfc", "lock", byteArrayOf(1)))

    /** Devuelve si el tag abre la app. Nunca sobrescribe un tag que ya tenga otro contenido. */
    fun prepare(tag: Tag): Boolean = try {
        val ndef = Ndef.get(tag)
        if (ndef != null) {
            val current = ndef.cachedNdefMessage
            when {
                current == message -> true
                !isEmpty(current) || !ndef.isWritable -> false
                else -> ndef.use { it.connect(); it.writeNdefMessage(message); true }
            }
        } else {
            NdefFormatable.get(tag)?.use { it.connect(); it.format(message); true } ?: false
        }
    } catch (e: Exception) { // tag retirado antes de tiempo, protegido o sin espacio
        false
    }

    private fun isEmpty(m: NdefMessage?) =
        m == null || m.records.all { it.tnf == NdefRecord.TNF_EMPTY }
}
