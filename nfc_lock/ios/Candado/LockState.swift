import Foundation

enum TagResult: Equatable {
    case locked, unlocked, paired, wrongTag, notPaired, randomID, notReady
}

/// Reglas del candado, sin dependencias de iOS para poder probarlas.
struct LockState: Codable, Equatable {
    static let emergencyUnlocks = 5

    var tagID: String?
    var locked = false
    var emergencyLeft = LockState.emergencyUnlocks

    /// `canBlock`: hay permiso de Tiempo de uso y al menos una app elegida.
    mutating func onTag(_ id: String, pairing: Bool, canBlock: Bool) -> TagResult {
        // Cerrado, lo único que se puede hacer con un tag es abrir con el correcto.
        if locked {
            guard id == tagID else { return .wrongTag }
            locked = false
            return .unlocked
        }
        if pairing {
            guard !Self.isRandomID(id) else { return .randomID }
            tagID = id
            return .paired
        }
        guard let tagID else { return .notPaired }
        guard id == tagID else { return .wrongTag }
        guard canBlock else { return .notReady }
        locked = true
        return .locked
    }

    mutating func emergencyUnlock() {
        guard locked, emergencyLeft > 0 else { return }
        locked = false
        emergencyLeft -= 1
    }

    /// ISO 14443-3: un UID de 4 bytes que empieza por 08 se genera al azar en cada lectura.
    static func isRandomID(_ id: String) -> Bool {
        id.count == 8 && id.hasPrefix("08")
    }
}
