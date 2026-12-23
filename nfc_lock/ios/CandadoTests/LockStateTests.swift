import XCTest
#if canImport(CandadoCore)
@testable import CandadoCore
#endif

final class LockStateTests: XCTestCase {
    private let mine = "04a1b2c3d4e5f6"
    private let other = "04ffffffffffff"

    func testTagLocksAndUnlocks() {
        var s = LockState(tagID: mine)
        XCTAssertEqual(s.onTag(mine, pairing: false, canBlock: true), .locked)
        XCTAssertTrue(s.locked)
        // Se puede abrir aunque se haya quitado el permiso.
        XCTAssertEqual(s.onTag(mine, pairing: false, canBlock: false), .unlocked)
        XCTAssertFalse(s.locked)
    }

    func testOtherTagCannotUnlockNorReplaceWhileLocked() {
        var s = LockState(tagID: mine, locked: true)
        XCTAssertEqual(s.onTag(other, pairing: false, canBlock: true), .wrongTag)
        XCTAssertEqual(s.onTag(other, pairing: true, canBlock: true), .wrongTag)
        XCTAssertEqual(s, LockState(tagID: mine, locked: true))
    }

    func testDoesNotLockWhenNotReady() {
        var s = LockState()
        XCTAssertEqual(s.onTag(mine, pairing: false, canBlock: true), .notPaired)
        XCTAssertEqual(s.onTag("08a1b2c3", pairing: true, canBlock: true), .randomID)
        XCTAssertEqual(s.onTag(mine, pairing: true, canBlock: false), .paired)
        XCTAssertEqual(s.onTag(mine, pairing: false, canBlock: false), .notReady)
        XCTAssertEqual(s.onTag(other, pairing: false, canBlock: true), .wrongTag)
        XCTAssertFalse(s.locked)
    }

    func testEmergencyUnlocksRunOut() {
        var s = LockState(tagID: mine)
        s.emergencyUnlock()
        XCTAssertEqual(s.emergencyLeft, LockState.emergencyUnlocks)
        for _ in 0..<LockState.emergencyUnlocks {
            s.locked = true
            s.emergencyUnlock()
            XCTAssertFalse(s.locked)
        }
        s.locked = true
        s.emergencyUnlock()
        XCTAssertTrue(s.locked)
    }
}
