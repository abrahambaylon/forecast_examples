package app.candado.nfc

const val EMERGENCY_UNLOCKS = 5

enum class TagResult { LOCKED, UNLOCKED, PAIRED, WRONG_TAG, NOT_PAIRED, RANDOM_ID, NOT_READY }

/** Reglas del candado, sin dependencias de Android para poder probarlas. */
data class LockState(
    val tagId: String? = null,
    val tagOpensApp: Boolean = false,
    val blockedApps: Set<String> = emptySet(),
    val locked: Boolean = false,
    val emergencyLeft: Int = EMERGENCY_UNLOCKS,
) {
    /** [canBlock]: el permiso que hace efectivo el bloqueo está activo. */
    fun onTag(id: String, pairing: Boolean, canBlock: Boolean): Pair<LockState, TagResult> = when {
        // Cerrado, lo único que se puede hacer con un tag es abrir con el correcto.
        locked -> if (id == tagId) copy(locked = false) to TagResult.UNLOCKED else this to TagResult.WRONG_TAG
        pairing -> if (isRandomId(id)) this to TagResult.RANDOM_ID else copy(tagId = id, tagOpensApp = false) to TagResult.PAIRED
        tagId == null -> this to TagResult.NOT_PAIRED
        id != tagId -> this to TagResult.WRONG_TAG
        !canBlock || blockedApps.isEmpty() -> this to TagResult.NOT_READY
        else -> copy(locked = true) to TagResult.LOCKED
    }

    fun emergencyUnlock(): LockState =
        if (locked && emergencyLeft > 0) copy(locked = false, emergencyLeft = emergencyLeft - 1) else this

    fun blocks(packageName: String) = locked && packageName in blockedApps

    companion object {
        /** ISO 14443-3: un UID de 4 bytes que empieza por 08 se genera al azar en cada lectura. */
        fun isRandomId(id: String) = id.length == 8 && id.startsWith("08")
    }
}

/** Descarta la segunda lectura del mismo contacto, que volvería a abrir lo recién cerrado. */
class TapFilter(private val windowMs: Long = 3000) {
    private var lastId: String? = null
    private var lastAt = 0L

    @Synchronized
    fun accept(id: String, nowMs: Long): Boolean {
        val repeated = id == lastId && nowMs - lastAt < windowMs
        lastId = id
        lastAt = nowMs
        return !repeated
    }
}
