import SwiftUI
import Observation

/// Session-scoped toggle state for controls the firmware exposes as separate
/// on/off (or open/close) opcodes — there is no readback from the car, so this
/// is shared in-memory between the Controls and Home screens and reset per run.
///
/// Ported from Android `ControlsState` (VehicleControls.kt). No persistence.
@Observable
final class ControlsState {
    static let shared = ControlsState()

    /// Command id -> on.
    var active: [String: Bool] = [:]

    private init() {}
}

/// Categories change presentation only; command IDs and gesture codes stay stable.
enum ControlCategory: String, CaseIterable, Identifiable {
    case doors, storage, mirrors, climate
    case batteryCharging = "battery_charging"

    var id: String { rawValue }
    var title: LocalizedStringKey {
        switch self {
        case .doors: return "Doors"
        case .storage: return "Storage"
        case .mirrors: return "Mirrors"
        case .climate: return "Climate"
        case .batteryCharging: return "Battery & charging"
        }
    }
    var icon: String {
        switch self {
        case .doors: return "door.left.hand.open"
        case .storage: return "tray.fill"
        case .mirrors: return "arrow.left.arrow.right"
        case .climate: return "wind"
        case .batteryCharging: return "bolt.car.fill"
        }
    }
}

/// A single vehicle control definition. `label` and `active` are read lazily so
/// they reflect the latest `ControlsState` on each render.
///
/// `gestureValue` is the action code sent to the firmware when this control is
/// bound to a multi-finger infotainment gesture (`gesture` in
/// dashkit-features.json).
struct ControlAction: Identifiable {
    let id: String
    let category: ControlCategory
    /// SF Symbol name.
    let icon: String
    let label: () -> String
    let active: () -> Bool
    let gestureValue: Int
    /// Sends the command over BLE. Nil manager (e.g. testing without a
    /// DashKit) simulates: toggle state still flips, momentary actions no-op.
    let perform: (DashKitBleManager?) -> Void
}

/// Shared registry of vehicle controls used by both Controls and Home screens:
/// the commands in dashkit-features.json.
let vehicleControls: [ControlAction] = DashKitFeatures.shared.commands.compactMap { command -> ControlAction? in
    guard let category = ControlCategory(rawValue: command.category) else { return nil }
    let opcode = DashKitFeatures.opcode(command.opcode)
    let value = command.value ?? 0
    let isOn = { ControlsState.shared.active[command.id] == true }
    return ControlAction(
        id: command.id,
        category: category,
        icon: command.icon.ios,
        label: { DashKitFeatures.text(isOn() ? command.active?.title ?? command.title : command.title) },
        active: isOn,
        gestureValue: command.gesture ?? VehicleControl.gestureActionNone,
        perform: { manager in
            let on = isOn()
            let sent = manager.map {
                VehicleControl.send(
                    $0,
                    opcode: on ? command.active?.opcode.map(DashKitFeatures.opcode) ?? opcode : opcode,
                    value: on ? command.active?.value ?? value : value
                )
            } ?? true
            if sent, command.active != nil {
                ControlsState.shared.active[command.id] = !on
            }
        }
    )
}

/// Looks up a control by id, or nil if unknown.
func controlById(_ id: String) -> ControlAction? {
    vehicleControls.first { $0.id == id }
}

/// Reusable control button shared by the Controls and Home screens. Tap fires
/// `onTap`; long-press fires `onLongPress` (pin toggle). Shows a pin badge
/// when `pinned` and dims when not `enabled`.
struct ControlActionButton: View {
    let action: ControlAction
    let pinned: Bool
    let enabled: Bool
    let onTap: () -> Void
    let onLongPress: () -> Void

    init(
        action: ControlAction,
        pinned: Bool = false,
        enabled: Bool = true,
        onTap: @escaping () -> Void,
        onLongPress: @escaping () -> Void
    ) {
        self.action = action
        self.pinned = pinned
        self.enabled = enabled
        self.onTap = onTap
        self.onLongPress = onLongPress
    }

    var body: some View {
        ZStack {
            HStack(spacing: 12) {
                IconChip(
                    systemName: action.icon,
                    background: Color.white.opacity(action.active() ? 0.18 : 0.08)
                )
                Text(action.label())
                    .font(.system(size: 16, weight: .semibold))
                    .foregroundColor(.white)
                    .lineLimit(1)
                Spacer(minLength: 0)
            }
            .padding(.horizontal, 16)

            if pinned {
                VStack {
                    HStack {
                        Spacer()
                        Image(systemName: "pin.fill")
                            .font(.system(size: 12))
                            .foregroundColor(.white)
                            .padding(.top, 6)
                            .padding(.trailing, 8)
                    }
                    Spacer()
                }
            }
        }
        .frame(maxWidth: .infinity)
        .frame(height: DashMetrics.buttonHeight)
        .background(action.active() ? Color.dashAccent : Color.dashSurface)
        .clipShape(RoundedRectangle(cornerRadius: DashMetrics.corner))
        .opacity(enabled ? 1.0 : 0.5)
        .contentShape(RoundedRectangle(cornerRadius: DashMetrics.corner))
        .onTapGesture {
            if enabled { onTap() }
        }
        // Long-press (pin toggle) stays available even when disabled so
        // pinning can be tested without a connection.
        .onLongPressGesture {
            onLongPress()
        }
    }
}
