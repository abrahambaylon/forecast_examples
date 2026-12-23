import Combine
import FamilyControls
import Foundation
import ManagedSettings

@MainActor
final class LockModel: ObservableObject {
    @Published private(set) var state: LockState { didSet { save(state, "state") } }
    @Published var selection: FamilyActivitySelection { didSet { save(selection, "selection") } }
    @Published private(set) var authorized = false
    @Published var errorMessage: String?

    private let shieldStore = ManagedSettingsStore()
    private let reader = TagReader()
    private var subscriptions = Set<AnyCancellable>()

    init() {
        state = Self.load("state") ?? LockState()
        selection = Self.load("selection") ?? FamilyActivitySelection()
        refresh()
        // Al arrancar, iOS puede tardar un momento en informar del permiso.
        AuthorizationCenter.shared.$authorizationStatus
            .receive(on: DispatchQueue.main)
            .sink { [weak self] _ in self?.refresh() }
            .store(in: &subscriptions)
    }

    var chosenCount: Int {
        selection.applicationTokens.count + selection.categoryTokens.count + selection.webDomainTokens.count
    }

    /// Relee el permiso, que se puede quitar desde Ajustes, y vuelve a aplicar el bloqueo.
    func refresh() {
        let status = AuthorizationCenter.shared.authorizationStatus
        authorized = status != .notDetermined && status != .denied
        applyShield()
    }

    func requestAuthorization() async {
        do {
            try await AuthorizationCenter.shared.requestAuthorization(for: .individual)
        } catch {
            errorMessage = "No se pudo activar el permiso de Tiempo de uso. \(error.localizedDescription)"
        }
        refresh()
    }

    func scan(pairing: Bool) {
        guard TagReader.isAvailable else {
            errorMessage = "Este dispositivo no puede leer tags NFC."
            return
        }
        let prompt = pairing ? "Acerca el tag que quieres usar." : "Acerca el iPhone a tu tag."
        reader.scan(prompt: prompt) { [weak self] id in
            // TagReader entrega siempre en el hilo principal.
            MainActor.assumeIsolated {
                self?.handle(id, pairing: pairing) ?? .failure("Vuelve a intentarlo.")
            }
        }
    }

    func emergencyUnlock() {
        state.emergencyUnlock()
        applyShield()
    }

    private func handle(_ id: String, pairing: Bool) -> TagReader.Outcome {
        let result = state.onTag(id, pairing: pairing, canBlock: authorized && chosenCount > 0)
        applyShield()
        switch result {
        case .locked: return .success("Candado cerrado")
        case .unlocked: return .success("Candado abierto")
        case .paired: return .success("Tag vinculado")
        case .wrongTag: return .failure("Este no es tu tag.")
        case .notPaired: return .failure("Primero vincula un tag.")
        case .randomID: return .failure("Este tag cambia de identificador en cada lectura. Usa otro, por ejemplo un NTAG213.")
        case .notReady: return .failure("Activa el permiso y elige al menos una app.")
        }
    }

    /// iOS mantiene el bloqueo aunque se cierre la app o se reinicie el teléfono.
    private func applyShield() {
        guard state.locked else {
            shieldStore.clearAllSettings()
            return
        }
        let apps = selection.applicationTokens
        let categories = selection.categoryTokens
        let domains = selection.webDomainTokens
        shieldStore.shield.applications = apps.isEmpty ? nil : apps
        shieldStore.shield.applicationCategories = categories.isEmpty ? nil : .specific(categories)
        shieldStore.shield.webDomainCategories = categories.isEmpty ? nil : .specific(categories)
        shieldStore.shield.webDomains = domains.isEmpty ? nil : domains
    }

    private func save<T: Encodable>(_ value: T, _ key: String) {
        UserDefaults.standard.set(try? JSONEncoder().encode(value), forKey: key)
    }

    private static func load<T: Decodable>(_ key: String) -> T? {
        UserDefaults.standard.data(forKey: key).flatMap { try? JSONDecoder().decode(T.self, from: $0) }
    }
}
