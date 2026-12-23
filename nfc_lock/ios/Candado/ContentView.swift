import FamilyControls
import SwiftUI

struct ContentView: View {
    @StateObject private var model = LockModel()
    @Environment(\.scenePhase) private var scenePhase
    @State private var choosingApps = false
    @State private var confirmingEmergency = false

    private var locked: Bool { model.state.locked }
    private var ready: Bool { model.authorized && model.chosenCount > 0 && model.state.tagID != nil }

    var body: some View {
        NavigationStack {
            List {
                Section {
                    VStack(alignment: .leading, spacing: 8) {
                        Text(locked ? "Cerrado" : "Abierto")
                            .font(.system(.largeTitle, weight: .bold))
                        Text(hint).foregroundStyle(.secondary)
                    }
                    .padding(.vertical, 8)
                    Button(locked ? "Abrir con el tag" : "Cerrar con el tag") {
                        model.scan(pairing: false)
                    }
                    .bold()
                    .disabled(!locked && !ready)
                }

                Section("Preparación") {
                    Button(model.authorized ? "1. Permiso activado" : "1. Activar el permiso de Tiempo de uso") {
                        Task { await model.requestAuthorization() }
                    }
                    .disabled(model.authorized)

                    Button(model.chosenCount == 0 ? "2. Elegir apps" : "2. Apps y categorías elegidas: \(model.chosenCount)") {
                        choosingApps = true
                    }
                    .disabled(locked || !model.authorized)

                    Button(model.state.tagID == nil ? "3. Vincular tag" : "3. Tag vinculado (tocar para cambiarlo)") {
                        model.scan(pairing: true)
                    }
                    .disabled(locked)
                }

                if locked {
                    Section {
                        Button("Abrir sin el tag (restantes: \(model.state.emergencyLeft))", role: .destructive) {
                            confirmingEmergency = true
                        }
                        .disabled(model.state.emergencyLeft == 0)
                    } footer: {
                        Text("Para cuando no tengas el tag. No se recuperan.")
                    }
                }
            }
            .navigationTitle("Candado")
        }
        .familyActivityPicker(isPresented: $choosingApps, selection: $model.selection)
        .confirmationDialog("¿Abrir sin el tag?", isPresented: $confirmingEmergency, titleVisibility: .visible) {
            Button("Abrir", role: .destructive) { model.emergencyUnlock() }
            Button("Cancelar", role: .cancel) {}
        } message: {
            Text("Gasta una apertura de emergencia.")
        }
        .alert("Candado", isPresented: Binding(
            get: { model.errorMessage != nil },
            set: { if !$0 { model.errorMessage = nil } }
        )) {
            Button("Aceptar", role: .cancel) {}
        } message: {
            Text(model.errorMessage ?? "")
        }
        .onChange(of: scenePhase) { phase in
            if phase == .active { model.refresh() }
        }
    }

    private var hint: String {
        if locked && !model.authorized { return "El permiso está desactivado: las apps no se están bloqueando." }
        if locked { return "Tus apps están bloqueadas hasta que acerques el tag." }
        return ready ? "Acerca el tag para bloquear tus apps." : "Completa los tres pasos para empezar."
    }
}
