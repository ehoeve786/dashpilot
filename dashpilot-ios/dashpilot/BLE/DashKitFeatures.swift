import Foundation

/// Every DashKit automation and command: dashkit-features.json (repo root,
/// copied into the app bundle by scripts/sync-to-ios.sh).
struct DashKitFeatures: Decodable {
    struct Icon: Decodable {
        let ios: String
    }

    /// A value under an automation, sent with its own opcode: a choice if
    /// `options` is set, else a number.
    struct Setting: Decodable, Identifiable {
        /// Also the name the value is saved under.
        let id: String
        let opcode: String
        let label: [String: String]
        let `default`: Int
        let options: [[String: String]]?
        let min: Int?
        let max: Int?
        let step: Int?
        let unit: [String: String]?
    }

    /// A card on the Automations screen.
    struct Automation: Decodable, Identifiable {
        let id: String
        /// Nil: no switch.
        let opcode: String?
        let section: String
        let icon: Icon
        let title: [String: String]
        let subtitle: [String: String]?
        let settings: [Setting]?

        var prefKey: String { "\(id)_automation" }
    }

    /// What a toggle command shows and sends while it is on.
    struct Active: Decodable {
        let opcode: String?
        let value: Int?
        let title: [String: String]
    }

    /// A button on the Controls screen. With `active` it is a toggle.
    struct Command: Decodable {
        let id: String
        let category: String
        let icon: Icon
        /// The firmware's multi-finger tap code.
        let gesture: Int?
        let opcode: String
        let value: Int?
        let title: [String: String]
        let active: Active?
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
