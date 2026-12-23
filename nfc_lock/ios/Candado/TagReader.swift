import CoreNFC

/// Lee el identificador de un tag con la hoja NFC del sistema.
final class TagReader: NSObject, NFCTagReaderSessionDelegate {
    enum Outcome {
        case success(String)
        case failure(String)
    }

    private var session: NFCTagReaderSession?
    private var onRead: ((String) -> Outcome)?

    static var isAvailable: Bool { NFCTagReaderSession.readingAvailable }

    /// `onRead` se llama en el hilo principal y devuelve el texto que muestra la hoja.
    func scan(prompt: String, onRead: @escaping (String) -> Outcome) {
        guard session == nil,
              let session = NFCTagReaderSession(pollingOption: [.iso14443, .iso15693], delegate: self, queue: .main)
        else { return }
        self.onRead = onRead
        self.session = session
        session.alertMessage = prompt
        session.begin()
    }

    func tagReaderSessionDidBecomeActive(_ session: NFCTagReaderSession) {}

    func tagReaderSession(_ session: NFCTagReaderSession, didInvalidateWithError error: Error) {
        self.session = nil
        onRead = nil
    }

    func tagReaderSession(_ session: NFCTagReaderSession, didDetect tags: [NFCTag]) {
        guard tags.count == 1, let id = Self.identifier(of: tags[0]) else {
            session.invalidate(errorMessage: "Acerca un solo tag, por ejemplo un NTAG213.")
            return
        }
        // Un contacto se atiende una sola vez.
        guard let onRead else { return }
        self.onRead = nil
        switch onRead(id.map { String(format: "%02x", $0) }.joined()) {
        case .success(let text):
            session.alertMessage = text
            session.invalidate()
        case .failure(let text):
            session.invalidate(errorMessage: text)
        }
    }

    private static func identifier(of tag: NFCTag) -> Data? {
        switch tag {
        case .miFare(let t): return t.identifier
        case .iso7816(let t): return t.identifier
        case .iso15693(let t): return t.identifier
        case .feliCa(let t): return t.currentIDm
        @unknown default: return nil
        }
    }
}
