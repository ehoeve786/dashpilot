/// Stock Autosteer re-engage. The values are the mode byte of opcode 0x54.
/// Firmware stores them in NVS (`ap_reengage` / `mode`) and defaults to off.
enum ApReengageMode {
    static let off = 0
    static let single = 1
    static let double = 2
    static let opcode = 0x54
    static let preferenceKey = "ap_reengage_mode"

    /// Single and double down-pull are the only armed modes.
    static func clamp(_ raw: Int) -> Int {
        raw == single || raw == double ? raw : off
    }
}
