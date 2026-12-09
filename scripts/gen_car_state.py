#!/usr/bin/env python3
"""Writes the Kotlin and Swift CarState field lists from bridge/car/car_state_fields.h.

Each list sits in an existing source file between
    // BEGIN GENERATED car_state_fields: <region>
    // END GENERATED car_state_fields: <region>
and is replaced whole; everything outside the markers is hand-written and left alone.

    python3 scripts/gen_car_state.py           rewrite the regions
    python3 scripts/gen_car_state.py --check   exit 1 if any region is out of date (CI)
"""
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
TABLE = ROOT / "bridge/car/car_state_fields.h"
ANDROID = ROOT / "dashpilot-android/app/src/main/java/com/softwiredtech/dashpilot"
IOS = ROOT / "dashpilot-ios/dashpilot"
VIN_DOUBLES = 3  # CarState::VIN_DOUBLE_COUNT


class Field:
    def __init__(self, name, default, kind, comment):
        self.name, self.default, self.kind, self.comment = name, default, kind, comment

    @property
    def exposed(self):  # in the dash values and the JS API
        return self.kind in ("NUM", "FLAG")


def read_table():
    text = TABLE.read_text()
    lists = {}
    for macro in ("CAR_STATE_FIELDS_BEFORE_VIN", "CAR_STATE_FIELDS_AFTER_VIN"):
        m = re.search(r"#define " + macro + r"\(X\) \\\n(.*?)(?:\n\n|\Z)", text, re.S)
        if not m:
            sys.exit(f"{TABLE}: no {macro}")
        fields, comment = [], []
        for line in m.group(1).split("\n"):
            line = line.rstrip("\\").strip()
            c = re.match(r"^/?\*+\s?(.*?)\s*(\*/)?$", line)
            x = re.match(r"^X\((\w+), (-?[\d.]+), \w+, (NUM|FLAG|COUNT|RGB)\)$", line)
            if x:
                fields.append(Field(x.group(1), x.group(2), x.group(3), " ".join(comment)))
                comment = []
            elif c and line:
                comment.append(c.group(1))
            elif line:
                sys.exit(f"{TABLE}: cannot read {line!r}")
        lists[macro] = fields
    return lists["CAR_STATE_FIELDS_BEFORE_VIN"], lists["CAR_STATE_FIELDS_AFTER_VIN"]


def cap(name):
    return name[0].upper() + name[1:]


def wrap_comment(text, indent, width=116):
    out, line = [], ""
    for word in text.split():
        if line and len(indent) + 3 + len(line) + 1 + len(word) > width:
            out.append(f"{indent}// {line}")
            line = word
        else:
            line = f"{line} {word}" if line else word
    if line:
        out.append(f"{indent}// {line}")
    return out


def num(default, suffix=""):
    v = default[:-2] if default.endswith(".0") else default
    return v + suffix


# --- Kotlin ---------------------------------------------------------------------------------------------------------

KOTLIN_TYPE = {"NUM": "Float", "FLAG": "Boolean", "COUNT": "Int", "RGB": "Int"}


def kotlin_default(f):
    return {"NUM": num(f.default, "f"), "FLAG": "false", "COUNT": num(f.default), "RGB": num(f.default)}[f.kind]


def kotlin_fields(fields, indent):
    out = []
    for f in fields:
        if f.comment:
            out += wrap_comment(f.comment, indent)
        out.append(f"{indent}val {f.name}: {KOTLIN_TYPE[f.kind]} = {kotlin_default(f)},")
    return out


def kotlin_from_array(before, after, indent):
    def conv(f, i):
        return {"NUM": f"values[{i}].toFloat()", "FLAG": f"values[{i}] > 0", "COUNT": f"values[{i}].toInt()",
                "RGB": f"values[{i}].toInt()"}[f.kind]
    out = [f"{indent}{f.name} = {conv(f, i)}," for i, f in enumerate(before)]
    out.append(f"{indent}vin = decodeVin(values, offset = {len(before)}),")
    start = len(before) + VIN_DOUBLES
    out += [f"{indent}{f.name} = {conv(f, start + i)}," for i, f in enumerate(after)]
    return out


def kotlin_dash_values(fields, indent):
    return [f'{indent}"{f.name}" to c.{f.name},' for f in fields if f.exposed]


def kotlin_js_getters(fields, indent):
    out = []
    for f in fields:
        if f.exposed:
            prefix, typ = ("is", "Boolean") if f.kind == "FLAG" else ("get", "Float")
            out.append(f"{indent}@JavascriptInterface fun {prefix}{cap(f.name)}(): {typ} = car.{f.name}")
    return out


# --- Swift ----------------------------------------------------------------------------------------------------------

SWIFT_TYPE = {"NUM": "Float", "FLAG": "Bool", "COUNT": "Int", "RGB": "UInt32"}


def swift_default(f):
    return "false" if f.kind == "FLAG" else num(f.default)


def swift_fields(fields, indent):
    out = []
    for f in fields:
        if f.comment:
            out += wrap_comment(f.comment, indent)
        out.append(f"{indent}var {f.name}: {SWIFT_TYPE[f.kind]} = {swift_default(f)}")
    return out


def swift_from_bridge(fields, indent):
    def conv(f):
        b = f"bridge.{f.name}"
        return {"NUM": f"Float({b})", "FLAG": f"{b} > 0", "COUNT": f"Int({b})", "RGB": b}[f.kind]
    return [f"{indent}{f.name} = {conv(f)}" for f in fields]


def swift_decode(fields, indent):
    return [f"{indent}{f.name} = try c.decodeIfPresent({SWIFT_TYPE[f.kind]}.self, forKey: .{f.name}) ?? "
            f"{swift_default(f)}" for f in fields]


def swift_dash_values(fields, indent):
    return [f'{indent}("{f.name}", .{"bool" if f.kind == "FLAG" else "number"}(c.{f.name})),'
            for f in fields if f.exposed]


def swift_json(fields, indent):
    return [f'{indent}"\\"{f.name}\\":\\(cs.{f.name})",' for f in fields if f.exposed]


# --- regions --------------------------------------------------------------------------------------------------------

def regions(before, after):
    every = before + after
    return {
        ANDROID / "datamodel/dash/CarState.kt": {
            "kotlin-fields": lambda i: kotlin_fields(every, i),
            "kotlin-field-count": lambda i: [f"{i}const val FIELD_COUNT = {len(every) + VIN_DOUBLES}"],
        },
        ANDROID / "vehicle/CanFrameDecoder.kt": {"kotlin-from-array": lambda i: kotlin_from_array(before, after, i)},
        ANDROID / "datamodel/dash/DashValues.kt": {"kotlin-dash-values": lambda i: kotlin_dash_values(every, i)},
        ANDROID / "js/CarStateBridge.kt": {"kotlin-js-getters": lambda i: kotlin_js_getters(every, i)},
        IOS / "Models/CarState.swift": {
            "swift-fields": lambda i: swift_fields(every, i),
            "swift-from-bridge": lambda i: swift_from_bridge(every, i),
            "swift-decode": lambda i: swift_decode(every, i),
        },
        IOS / "Models/DashValues.swift": {"swift-dash-values": lambda i: swift_dash_values(every, i)},
        IOS / "JS/CarStateBridge.swift": {"swift-json": lambda i: swift_json(every, i)},
    }


MARK = r"^([ \t]*)// BEGIN GENERATED car_state_fields: (\S+)\n(.*?)^[ \t]*// END GENERATED car_state_fields: \2\n"


def render(path, gens):
    text = path.read_text()
    seen = set()

    def fill(m):
        indent, name = m.group(1), m.group(2)
        if name not in gens:
            sys.exit(f"{path}: unknown region {name}")
        seen.add(name)
        body = "".join(line + "\n" for line in gens[name](indent))
        return (f"{indent}// BEGIN GENERATED car_state_fields: {name}\n{body}"
                f"{indent}// END GENERATED car_state_fields: {name}\n")

    new = re.sub(MARK, fill, text, flags=re.S | re.M)
    missing = set(gens) - seen
    if missing:
        sys.exit(f"{path}: missing region(s) {', '.join(sorted(missing))}")
    return text, new


def main():
    check = sys.argv[1:] == ["--check"]
    before, after = read_table()
    stale = []
    for path, gens in regions(before, after).items():
        old, new = render(path, gens)
        if old != new:
            stale.append(path.relative_to(ROOT))
            if not check:
                path.write_text(new)
    if check and stale:
        print("Out of date (run python3 scripts/gen_car_state.py):", *stale, sep="\n  ")
        return 1
    print(("Up to date" if check else "Written") + f": {len(before) + len(after)} fields")
    return 0


if __name__ == "__main__":
    sys.exit(main())
