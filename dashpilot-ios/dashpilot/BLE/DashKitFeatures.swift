import Foundation

/// The automations and commands in dashkit-features.json (repo root, copied
/// into the app bundle by scripts/sync-to-ios.sh).
struct DashKitFeatures: Decodable {
    /// A switch on the Automations screen.
    struct Automation: Decodable, Identifiable {
        let id: String
        let opcode: String
        let section: String
        let title: [String: String]
        let subtitle: [String: String]?

        var prefKey: String { "feature_\(id)" }
    }

    /// A button on the Controls screen.
    struct Command: Decodable {
        let id: String
        let opcode: String
        let value: Int?
        let category: String
        let title: [String: String]
    }

    let automations: [Automation]
    let commands: [Command]

    static let shared: DashKitFeatures = {
        guard let url = Bundle.main.url(forResource: "dashkit-features", withExtension: "json"),
              let data = try? Data(contentsOf: url),
              let features = try? JSONDecoder().decode(DashKitFeatures.self, from: data) else {
            print("[DashKitFeatures] dashkit-features.json not loaded")
            return DashKitFeatures(automations: [], commands: [])
        }
        return features
    }()

    /// "0x53" or "83".
    static func opcode(_ text: String) -> Int {
        (text.hasPrefix("0x") ? Int(text.dropFirst(2), radix: 16) : Int(text)) ?? 0
    }

    static func text(_ byLanguage: [String: String]) -> String {
        byLanguage[Bundle.main.preferredLocalizations.first ?? "en"] ?? byLanguage["en"] ?? ""
    }
}
