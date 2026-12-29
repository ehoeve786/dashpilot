#if os(Linux)
import Glibc
#else
import Darwin
#endif

@main
enum ApReengageModeTests {
    static func main() {
        expect(ApReengageMode.off == 0, "off")
        expect(ApReengageMode.single == 1, "single")
        expect(ApReengageMode.double == 2, "double")
        for raw in [0, 1, 2, -1, 3, 99] {
            let expected = (raw == 1 || raw == 2) ? raw : 0
            expect(ApReengageMode.clamp(raw) == expected, "clamp(\(raw))")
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
