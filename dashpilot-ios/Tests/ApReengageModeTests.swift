#if os(Linux)
import Glibc
#else
import Darwin
#endif

// From this directory:
// swiftc -parse-as-library ../dashpilot/BLE/ApReengageMode.swift ApReengageModeTests.swift -o /tmp/ap-reengage-tests && /tmp/ap-reengage-tests

@main
enum ApReengageModeTests {
    static func main() {
        expect(ApReengageMode.opcode == 0x54, "opcode")
        expect(ApReengageMode.preferenceKey == "ap_reengage_mode", "preference key")

        let samples = [0, 1, 2, -1, 3, 99]
        for raw in samples {
            let mode = ApReengageMode.clamp(raw)
            let expected = (raw == ApReengageMode.single || raw == ApReengageMode.double) ? raw : ApReengageMode.off
            expect(mode == expected, "clamp(\(raw))")
            // VehicleControl.payload lays this out as [opcode, mode, 0].
            let value = mode & 0xFFFF
            let packet = [UInt8(ApReengageMode.opcode & 0xFF), UInt8(value & 0xFF), UInt8((value >> 8) & 0xFF)]
            expect(packet == [0x54, UInt8(expected), 0], "packet(\(raw))")
        }

        print("ok")
    }

    private static func expect(_ condition: @autoclosure () -> Bool, _ message: String) {
        if !condition() {
            fputs("FAIL \(message)\n", stderr)
            exit(1)
        }
    }
}
