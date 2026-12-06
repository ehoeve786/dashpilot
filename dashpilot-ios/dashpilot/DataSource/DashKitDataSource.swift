import Foundation
import CoreBluetooth

/// Streams `CarState` decoded from the raw CAN frames DashKit notifies over
/// BLE. Port of the Android `DashKitDataSource`: subscribes to the CAN
/// characteristic once services are ready and feeds each frame through the
/// native Tesla DBC decoder.
final class DashKitDataSource: IDataSource {

    /// Emit at most one state per interval — the firmware notifies far faster
    /// than the UI needs (Android samples the same stream at 40 ms).
    private static let emitInterval: TimeInterval = 0.04

    private let manager: DashKitBleManager
    private let vehicleType: String
    private let dbcResource: String

    private var continuation: AsyncStream<CarState>.Continuation?
    let incomingMessages: AsyncStream<CarState>

    /// Native VehicleDecoder handle; created on connect, freed on disconnect.
    /// Guarded by `decoderLock`: decode runs on the manager's BLE queue while
    /// disconnect() may destroy the decoder from the main thread.
    private var decoder: UnsafeMutableRawPointer?
    private let decoderLock = NSLock()
    private var lastEmit: TimeInterval = 0
    /// The DashKit's preheat report last sent to the main thread, and when (BLE queue only).
    private var lastPreheat: Bool?
    private var lastPreheatSync: TimeInterval = 0

    init(manager: DashKitBleManager, vehicleType: String = "dashkit", dbcResource: String = "bus_1_tesla_vehicle") {
        self.manager = manager
        self.vehicleType = vehicleType
        self.dbcResource = dbcResource
        var capturedContinuation: AsyncStream<CarState>.Continuation?
        incomingMessages = AsyncStream(bufferingPolicy: .bufferingNewest(1)) { continuation in
            capturedContinuation = continuation
        }
        self.continuation = capturedContinuation
    }

    /// `address` is unused — DashKit is found by BLE scan, not by IP.
    func connect(address: String) {
        // Both DashKit buses share one DBC (config_dashkit.json /
        // config_juniper.json on Android); the mapper reads buses 0 and 1. Buses 2 and 3
        // (the comma 3X's, forwarded by the DashKit) have no DBC since upstream removed
        // bus_2_tesla_party.dbc; the mapper reads nothing on them.
        // One file for both buses: read it once (the bridge parses identical text once too).
        var dbcContents: [String] = []
        var busIndices: [CInt] = []
        if let url = Bundle.main.url(forResource: dbcResource, withExtension: "dbc"),
           let content = try? String(contentsOf: url) {
            dbcContents = [content, content]
            busIndices = [0, 1]
        } else {
            print("[DashKitDataSource] failed to load \(dbcResource).dbc")
        }
        decoder = dbcContents.withCStringArray { dbcPtrs in
            busIndices.withUnsafeBufferPointer { busBuf in
                bridge_create_vehicle_decoder(dbcPtrs, busBuf.baseAddress, Int32(dbcContents.count), vehicleType)
            }
        }

        manager.addGattListener(self)
        manager.connect()
    }

    func disconnect() {
        manager.removeGattListener(self)
        continuation?.finish()
        decoderLock.lock()
        if let decoder {
            bridge_destroy_vehicle_decoder(decoder)
            self.decoder = nil
        }
        decoderLock.unlock()
    }

    // Wire formats from firmware (ble_stream.h):
    //   original: [count : 1] then per frame [timestamp_us : LE32][bus : 1][addr : LE32][len : 1][data]
    //   compact:  [0x80] then per frame [id | bus << 11 : LE16][len : 1][data]   (after cmdCompact; no timestamp)
    // The original format's count is below 0x80, so the first byte tells them apart.
    private static let compactMark: UInt8 = 0x80

    private func parseAndEmit(_ payload: Data) {
        decoderLock.lock()
        defer { decoderLock.unlock() }
        guard let decoder, !payload.isEmpty else { return }
        var state = BridgeCarState()
        let decodedAny: Bool = payload.withUnsafeBytes { (raw: UnsafeRawBufferPointer) -> Bool in
            let bytes = raw.bindMemory(to: UInt8.self)
            guard let base = bytes.baseAddress else { return false }
            let size = bytes.count
            var any = false
            if bytes[0] == Self.compactMark {
                var offset = 1
                while offset + 3 <= size {
                    let h = Int(bytes[offset]) | (Int(bytes[offset + 1]) << 8)
                    let len = Int(bytes[offset + 2])
                    offset += 3
                    guard len <= 8, offset + len <= size else { break }
                    bridge_add_can_frame(decoder, Int32(h >> 11), UInt32(h & 0x7FF), base + offset, Int32(len))
                    any = true
                    offset += len
                }
                return any
            }
            let count = Int(bytes[0])
            var offset = 1
            for _ in 0..<count {
                // Timestamp is unused by the decoder; skip it.
                guard offset + 4 + 1 + 4 + 1 <= size else { break }
                offset += 4
                let bus = Int(bytes[offset])
                offset += 1
                let addr = UInt32(bytes[offset])
                    | (UInt32(bytes[offset + 1]) << 8)
                    | (UInt32(bytes[offset + 2]) << 16)
                    | (UInt32(bytes[offset + 3]) << 24)
                offset += 4
                let len = Int(bytes[offset])
                offset += 1
                guard offset + len <= size else { break }
                bridge_add_can_frame(decoder, Int32(bus), addr, base + offset, Int32(len))
                any = true
                offset += len
            }
            return any
        }
        guard decodedAny else { return }
        bridge_finish_can_packet(decoder, &state)

        let now = ProcessInfo.processInfo.systemUptime
        guard now - lastEmit >= Self.emitInterval else { return }
        lastEmit = now
        let carState = CarState(from: state)
        // The Preheat button follows the DashKit when it reports its state (reconnect, app restart, gesture). Only
        // hop to the main thread when the report changes, or once a second to correct a toggle the DashKit refused.
        if carState.dashkitPreheat >= 0 {
            let on = carState.dashkitPreheat > 0
            if on != lastPreheat || now - lastPreheatSync >= 1 {
                lastPreheat = on
                lastPreheatSync = now
                DispatchQueue.main.async { if ControlsState.shared.preheatOn != on { ControlsState.shared.preheatOn = on } }
            }
        }
        continuation?.yield(carState)
    }
}

// MARK: - DashKitGattListener

extension DashKitDataSource: DashKitGattListener {

    func onServicesReady(_ peripheral: CBPeripheral) {
        guard let characteristic = peripheral.services?
            .first(where: { $0.uuid == DashKitGatt.canService })?
            .characteristics?
            .first(where: { $0.uuid == DashKitGatt.canCharacteristic }) else {
            print("[DashKitDataSource] CAN BLE characteristic not found")
            return
        }
        // Triggers the system pairing dialog on first connect — the CAN
        // characteristic requires an encrypted link.
        peripheral.setNotifyValue(true, for: characteristic)
        print("[DashKitDataSource] subscribed to CAN notifications")
    }

    func onCharacteristicChanged(_ characteristic: CBCharacteristic, value: Data) {
        guard characteristic.uuid == DashKitGatt.canCharacteristic else { return }
        parseAndEmit(value)
    }

    // Once notifications are on, tell the DashKit which CAN ids this vehicle's
    // decoder reads. Firmware that receives the whole bus forwards exactly those
    // (any id, no manifest change needed); older firmware forwards the ones its
    // hardware filters accept, as before. The DashKit clears the list when the
    // last phone disconnects.
    func onNotificationStateUpdated(_ characteristic: CBCharacteristic, error: Error?) {
        // Looked up through the characteristic itself: this runs on the manager's
        // BLE queue, where the manager's own synchronous accessors would deadlock.
        guard characteristic.uuid == DashKitGatt.canCharacteristic, error == nil,
              characteristic.isNotifying,
              let service = characteristic.service,
              let peripheral = service.peripheral,
              let filter = service.characteristics?
                  .first(where: { $0.uuid == DashKitGatt.filterCharacteristic }) else { return }
        // Which phone sends the commands when two are connected. Firmware
        // without it rejects the write.
        if let control = service.characteristics?
            .first(where: { $0.uuid == DashKitGatt.controlCharacteristic }) {
            let controls = UserDefaults.standard.object(forKey: VehicleControl.keyDashKitControl) as? Bool ?? true
            let role = UInt8(controls ? 0 : 1)
            peripheral.writeValue(Data([UInt8(VehicleControl.cmdBleRole), role, 0]), for: control, type: .withResponse)
        }
        var buffer = [UInt8](repeating: 0, count: 512)
        let capacity = Int32(buffer.count)
        var length = 0
        decoderLock.lock()
        if let decoder {
            length = Int(bridge_can_filter_payload(decoder, &buffer, capacity))
        }
        decoderLock.unlock()
        guard length > 0 else {
            // No mapper for this vehicle, or more ids than one write carries.
            print("[DashKitDataSource] no CAN filter for this vehicle; the DashKit sends its default set")
            return
        }
        print("[DashKitDataSource] writing the CAN filter (\(length) bytes)")
        peripheral.writeValue(Data(buffer[0..<length]), for: filter, type: .withResponse)
        // Compact packets: 11 bytes a frame instead of 18 (no timestamp). Firmware without it rejects the write and
        // keeps the original format, which parseAndEmit still reads.
        if let control = service.characteristics?
            .first(where: { $0.uuid == DashKitGatt.controlCharacteristic }) {
            peripheral.writeValue(Data([UInt8(VehicleControl.cmdCompact), 1, 0]), for: control, type: .withResponse)
        }
    }
}

// MARK: - C string array helper

private extension Array where Element == String {
    func withCStringArray<R>(_ body: (UnsafeMutablePointer<UnsafePointer<CChar>?>) -> R) -> R {
        var cStrings = self.map { strdup($0) }
        defer { cStrings.forEach { free($0) } }
        return cStrings.withUnsafeMutableBufferPointer { buffer in
            let bound = buffer.baseAddress!.withMemoryRebound(to: UnsafePointer<CChar>?.self, capacity: buffer.count) { $0 }
            return body(bound)
        }
    }
}
