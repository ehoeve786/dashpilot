/// Opcode 0x54 mode byte. Firmware NVS `ap_reengage` / `mode`.
enum ApReengageMode {
    static let off = 0
    static let single = 1
    static let double = 2

    static func clamp(_ raw: Int) -> Int {
        raw == single || raw == double ? raw : off
    }
}
