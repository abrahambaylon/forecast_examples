package app.candado.nfc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LockStateTest {
    private val mine = "04a1b2c3d4e5f6"
    private val other = "04ffffffffffff"
    private val ready = LockState(tagId = mine, blockedApps = setOf("com.social"))

    private fun LockState.tap(id: String, pairing: Boolean = false, canBlock: Boolean = true) =
        onTag(id, pairing, canBlock)

    @Test fun `el tag cierra y vuelve a abrir`() {
        val (closed, r1) = ready.tap(mine)
        assertEquals(TagResult.LOCKED, r1)
        assertTrue(closed.blocks("com.social"))
        assertFalse(closed.blocks("com.maps"))
        val (open, r2) = closed.tap(mine)
        assertEquals(TagResult.UNLOCKED, r2)
        assertFalse(open.blocks("com.social"))
    }

    @Test fun `otro tag no abre ni se puede vincular estando cerrado`() {
        val closed = ready.copy(locked = true)
        assertEquals(closed to TagResult.WRONG_TAG, closed.tap(other))
        assertEquals(closed to TagResult.WRONG_TAG, closed.tap(other, pairing = true))
    }

    @Test fun `se puede abrir aunque falte el permiso`() {
        assertEquals(TagResult.UNLOCKED, ready.copy(locked = true).tap(mine, canBlock = false).second)
    }

    @Test fun `no cierra si no puede bloquear nada`() {
        assertEquals(TagResult.NOT_READY, ready.tap(mine, canBlock = false).second)
        assertEquals(TagResult.NOT_READY, ready.copy(blockedApps = emptySet()).tap(mine).second)
        assertEquals(TagResult.NOT_PAIRED, LockState().tap(mine).second)
        assertEquals(TagResult.WRONG_TAG, ready.tap(other).second)
    }

    @Test fun `vincular guarda el tag y rechaza identificadores aleatorios`() {
        assertEquals(mine, LockState().tap(mine, pairing = true).first.tagId)
        assertEquals(LockState() to TagResult.RANDOM_ID, LockState().tap("08a1b2c3", pairing = true))
        assertFalse(LockState.isRandomId("08a1b2c3d4e5f6"))
    }

    @Test fun `las aperturas de emergencia se agotan`() {
        var s = ready
        repeat(EMERGENCY_UNLOCKS) {
            s = s.copy(locked = true).emergencyUnlock()
            assertFalse(s.locked)
        }
        assertEquals(0, s.emergencyLeft)
        assertTrue(s.copy(locked = true).emergencyUnlock().locked)
        assertEquals(ready, ready.emergencyUnlock())
    }

    @Test fun `un mismo contacto cuenta una vez`() {
        val f = TapFilter(3000)
        assertTrue(f.accept(mine, 10_000))
        assertFalse(f.accept(mine, 10_800))
        assertTrue(f.accept(other, 11_000))
        assertTrue(f.accept(mine, 20_000))
    }
}
