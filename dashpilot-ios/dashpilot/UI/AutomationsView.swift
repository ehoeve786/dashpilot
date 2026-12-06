import SwiftUI

private let sections: [(id: String, title: LocalizedStringKey)] = [
    ("wipers", "Wipers"), ("lights", "Lights"), ("climate", "Climate"), ("driving", "Driving")
]

struct AutomationsView: View {
    var isRoot = false
    @Environment(\.dismiss) private var dismiss

    /// The setting whose wheel is open.
    @State private var expandedSetting: String?

    var body: some View {
        ZStack {
            Color.dashBackground
                .ignoresSafeArea()

            ScrollView {
                VStack(alignment: .leading, spacing: 0) {
                    if !isRoot {
                        ScreenHeader { dismiss() }
                        Spacer().frame(height: 24)
                    }

                    ForEach(sections, id: \.id) { section in
                        if section.id != sections[0].id {
                            Spacer().frame(height: 28)
                        }
                        SectionLabel(section.title)
                        FeatureAutomationRows(section: section.id, expanded: $expandedSetting)
                    }
                }
                .padding(DashMetrics.screenPadding)
            }
        }
        // Only sees taps on empty space; collapses open wheels.
        .contentShape(Rectangle())
        .onTapGesture {
            withAnimation { expandedSetting = nil }
        }
        .navigationBarHidden(true)
    }
}

struct SectionLabel: View {
    let text: LocalizedStringKey

    init(_ text: LocalizedStringKey) {
        self.text = text
    }

    var body: some View {
        Text(text)
            .foregroundColor(.dashTextMuted)
            .font(.system(size: 13, weight: .semibold))
            .padding(.leading, 4)
    }
}

struct AutomationRow<Footer: View>: View {
    let icon: String
    let title: LocalizedStringKey
    let subtitle: LocalizedStringKey?
    let isOn: Binding<Bool>?
    let footer: Footer

    init(
        icon: String,
        title: LocalizedStringKey,
        subtitle: LocalizedStringKey?,
        isOn: Binding<Bool>?,
        @ViewBuilder footer: () -> Footer
    ) {
        self.icon = icon
        self.title = title
        self.subtitle = subtitle
        self.isOn = isOn
        self.footer = footer()
    }

    private var checked: Bool { isOn?.wrappedValue ?? false }

    var body: some View {
        VStack(spacing: 0) {
            HStack(spacing: 12) {
                IconChip(
                    systemName: icon,
                    tint: checked ? .dashAccent : .white,
                    background: checked ? Color.dashAccent.opacity(0.16) : Color.white.opacity(0.08)
                )

                VStack(alignment: .leading, spacing: 2) {
                    Text(title)
                        .foregroundColor(.white)
                        .font(.system(size: 16, weight: .semibold))
                    if let subtitle {
                        Text(subtitle)
                            .foregroundColor(.dashTextMuted)
                            .font(.system(size: 13))
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)

                if let isOn {
                    Toggle("", isOn: isOn)
                        .labelsHidden()
                        .tint(.dashAccent)
                }
            }
            .contentShape(Rectangle())
            .onTapGesture {
                isOn?.wrappedValue.toggle()
            }

            footer
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 12)
        .background(Color.dashSurface)
        .clipShape(RoundedRectangle(cornerRadius: DashMetrics.corner))
    }
}

extension AutomationRow where Footer == EmptyView {
    init(icon: String, title: LocalizedStringKey, subtitle: LocalizedStringKey?, isOn: Binding<Bool>) {
        self.init(icon: icon, title: title, subtitle: subtitle, isOn: isOn) { EmptyView() }
    }
}

/// The automations of `section` in dashkit-features.json, 8pt above each.
struct FeatureAutomationRows: View {
    let section: String
    @Binding var expanded: String?

    var body: some View {
        ForEach(DashKitFeatures.shared.automations.filter { $0.section == section }) { feature in
            Spacer().frame(height: 8)
            FeatureAutomationRow(feature: feature, expanded: $expanded)
        }
    }
}

private struct FeatureAutomationRow: View {
    @Environment(ConnectionViewModel.self) private var connectionVM
    let feature: DashKitFeatures.Automation
    @Binding var expanded: String?
    @AppStorage private var isOn: Bool

    init(feature: DashKitFeatures.Automation, expanded: Binding<String?>) {
        self.feature = feature
        _expanded = expanded
        _isOn = AppStorage(wrappedValue: false, feature.prefKey)
    }

    var body: some View {
        AutomationRow(
            icon: feature.icon.ios,
            title: LocalizedStringKey(DashKitFeatures.text(feature.title)),
            subtitle: feature.subtitle.map { LocalizedStringKey(DashKitFeatures.text($0)) },
            isOn: feature.opcode == nil ? nil : $isOn
        ) {
            if isOn || feature.opcode == nil {
                ForEach(feature.settings ?? []) { setting in
                    FeatureSettingFooter(setting: setting, expanded: $expanded)
                }
            }
        }
        .onChange(of: isOn) { _, newValue in
            if !newValue {
                expanded = nil
            }
            if let manager = connectionVM.bleManager, let opcode = feature.opcode {
                VehicleControl.send(manager, opcode: DashKitFeatures.opcode(opcode), value: newValue ? 1 : 0)
            }
        }
    }
}

private struct FeatureSettingFooter: View {
    @Environment(ConnectionViewModel.self) private var connectionVM
    let setting: DashKitFeatures.Setting
    @Binding var expanded: String?
    @AppStorage private var value: Int
    @State private var pushTask: Task<Void, Never>?

    init(setting: DashKitFeatures.Setting, expanded: Binding<String?>) {
        self.setting = setting
        _expanded = expanded
        _value = AppStorage(wrappedValue: setting.default, setting.id)
    }

    var body: some View {
        Group {
            if let options = setting.options {
                ChoiceFooter(
                    label: LocalizedStringKey(DashKitFeatures.text(setting.label)),
                    options: options.map { LocalizedStringKey(DashKitFeatures.text($0)) },
                    selection: $value
                )
            } else {
                ValuePickerFooter(
                    label: LocalizedStringKey(DashKitFeatures.text(setting.label)),
                    unit: setting.unit.map(DashKitFeatures.text) ?? "",
                    options: Array(stride(from: setting.min ?? 0, through: setting.max ?? 0, by: setting.step ?? 1)),
                    value: $value,
                    expanded: Binding(
                        get: { expanded == setting.id },
                        set: { expanded = $0 ? setting.id : nil }
                    )
                )
            }
        }
        .onChange(of: value) { _, newValue in
            // Debounced: the wheel fires once per detent.
            pushTask?.cancel()
            pushTask = Task {
                try? await Task.sleep(for: .milliseconds(400))
                guard !Task.isCancelled else { return }
                if let manager = connectionVM.bleManager {
                    VehicleControl.send(manager, opcode: DashKitFeatures.opcode(setting.opcode), value: newValue)
                }
            }
        }
    }
}

struct ChoiceFooter: View {
    let label: LocalizedStringKey
    let options: [LocalizedStringKey]
    @Binding var selection: Int

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(label)
                .foregroundColor(.dashTextMuted)
                .font(.system(size: 14))

            SegmentedSelector(options: options, selection: $selection)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.top, 12)
    }
}

struct SegmentedSelector: View {
    let options: [LocalizedStringKey]
    @Binding var selection: Int
    var background: Color = .dashBackground

    var body: some View {
        HStack(spacing: 3) {
            ForEach(options.indices, id: \.self) { index in
                let isSelected = index == selection
                Button {
                    selection = index
                } label: {
                    Text(options[index])
                        .font(.system(size: 14, weight: isSelected ? .semibold : .regular))
                        .foregroundColor(isSelected ? .white : .dashTextMuted)
                        .lineLimit(1)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 8)
                        .background(isSelected ? Color.dashAccent : Color.clear)
                        .clipShape(RoundedRectangle(cornerRadius: 8))
                }
                .buttonStyle(.plain)
            }
        }
        .padding(3)
        .background(background)
        .clipShape(RoundedRectangle(cornerRadius: DashMetrics.smallCorner))
    }
}

struct ValuePickerFooter: View {
    let label: LocalizedStringKey
    let unit: String
    let options: [Int]
    @Binding var value: Int
    @Binding var expanded: Bool

    var body: some View {
        VStack(spacing: 0) {
            HStack {
                Text(label)
                    .foregroundColor(.dashTextMuted)
                    .font(.system(size: 14))
                    .frame(maxWidth: .infinity, alignment: .leading)

                Button {
                    withAnimation { expanded.toggle() }
                } label: {
                    HStack(spacing: 2) {
                        Text("\(value) \(unit)")
                            .foregroundColor(.white)
                            .font(.system(size: 15))
                        Image(systemName: "chevron.down")
                            .font(.system(size: 11, weight: .semibold))
                            .foregroundColor(.dashTextMuted)
                            .rotationEffect(.degrees(expanded ? 180 : 0))
                    }
                    .padding(.leading, 12)
                    .padding(.trailing, 8)
                    .padding(.vertical, 8)
                    .background(Color.dashBackground)
                    .clipShape(RoundedRectangle(cornerRadius: DashMetrics.smallCorner))
                }
            }
            .padding(.top, 10)

            if expanded {
                Picker("", selection: $value) {
                    ForEach(options, id: \.self) { option in
                        Text("\(option) \(unit)").tag(option)
                    }
                }
                .pickerStyle(.wheel)
                .frame(height: 120)
                .frame(maxWidth: .infinity)
                .environment(\.colorScheme, .dark)
            }
        }
    }
}

#Preview {
    NavigationStack {
        AutomationsView()
    }
    .environment(ConnectionViewModel())
}
