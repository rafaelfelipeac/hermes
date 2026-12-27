"""Compare Android string catalogs, preserving argument positions across translations."""

import re
import subprocess
import sys
from pathlib import Path
from xml.etree import ElementTree as ET

RES = Path("app/src/main/res")
DEFAULT = RES / "values/strings.xml"
FORMAT = re.compile(r"%(?:[%n]|(?:([1-9]\d*)\$)?[-#+ 0,(]*\d*(?:\.\d+)?([bBhHsScCdoxXeEfgGaA]|[tT][a-zA-Z]))")
QUANTITIES = {"zero", "one", "two", "few", "many", "other"}
ARABIC_WORDS = {
    ("personal_records_family_entry_count", "zero"),
    ("personal_records_family_entry_count", "one"),
    ("personal_records_family_entry_count", "two"),
    ("progress_readout_items_left", "zero"),
}


def arguments(text):
    result = []
    implicit = 0
    for marker in re.finditer("%", text.replace("%%", "  ")):
        match = FORMAT.match(text, marker.start())
        if not match:
            raise ValueError(f"invalid format at character {marker.start() + 1}")
        index, kind = match.groups()
        if not kind:
            continue
        if not index:
            implicit += 1
        result.append((int(index or implicit), kind))
    if implicit and len(result) > 1:
        raise ValueError("multiple arguments need explicit indexes")
    return sorted(result)


def catalog(data, path):
    try:
        root = ET.fromstring(data)
    except ET.ParseError as error:
        raise ValueError(f"{path} {error}") from error
    entries = {}
    for node in root:
        name = node.get("name")
        if not name or name in entries or node.tag not in ("string", "plurals", "string-array"):
            raise ValueError(f"{path} invalid or duplicate {node.tag} {name}")
        values = {}
        items = [node] if node.tag == "string" else node
        for index, item in enumerate(items):
            key = item.get("quantity") if node.tag == "plurals" else str(index)
            if key in values or (node.tag == "plurals" and key not in QUANTITIES):
                raise ValueError(f"{path} {name} invalid or duplicate quantity {key}")
            values[key] = "".join(item.itertext()).strip()
        if node.tag == "plurals" and "other" not in values:
            raise ValueError(f"{path} {name} missing other quantity")
        entries[name] = (node.tag, node.get("translatable") != "false", node.get("formatted") != "false", values)
    if root.tag != "resources" or not entries:
        raise ValueError(f"{path} missing string resources")
    return entries


def compare(base, translated, path, old_base=None, old_translated=None):
    errors, warnings = [], []
    for name in sorted(translated.keys() - base.keys()):
        errors.append(f"{path} unexpected key {name}")
    for name, entry in base.items():
        tag, translatable, formatted, values = entry
        location = f"{path} {name}"
        if name not in translated:
            if translatable:
                errors.append(f"{location} missing translation")
            continue
        if translated[name][:3] != entry[:3]:
            errors.append(f"{location} resource type or attributes differ")
            continue
        actual = translated[name][3]
        if tag == "plurals":
            required = {"values-ar": QUANTITIES, "values-ja": {"other"}}.get(path.parent.name, {"one", "other"})
            for quantity in sorted(required - actual.keys()):
                errors.append(f"{location} missing quantity {quantity}")
        if tag == "string-array" and len(actual) != len(values):
            errors.append(f"{location} array length differs")
        for key, text in actual.items():
            source = values.get(key, values.get("other", ""))
            where = f"{location}[{key}]"
            if source and not text:
                errors.append(f"{where} empty translation")
                continue
            if formatted:
                try:
                    expected, found = arguments(source), arguments(text)
                except ValueError as exc:
                    errors.append(f"{where} {exc}")
                    continue
                words = (path.parent.name == "values-ar" and (name, key) in ARABIC_WORDS
                         and expected == [(1, "d")] and not found)
                if expected != found and not words:
                    errors.append(f"{where} expected {expected}, got {found}")
            changed = (old_base or {}).get(name) != entry or (old_translated or {}).get(name) != translated[name]
            if translatable and changed and source == text and re.search("[A-Za-z]{2}", FORMAT.sub("", text)):
                warnings.append(f"{where} matches default copy")
    return errors, warnings


def scan(revision):
    current = set(RES.glob("values-*/strings.xml"))
    previous = subprocess.check_output(["git", "ls-tree", "-r", "--name-only", revision, "--", str(RES)])
    tracked = {Path(name) for name in previous.decode().splitlines() if name.endswith("/strings.xml")}
    missing = {p for p in tracked if p.match("values-*/strings.xml")} - current
    if missing or not current:
        raise ValueError(f"missing localized catalogs: {sorted(str(p) for p in missing) or 'all'}")

    def old(path):
        if path in tracked:
            return catalog(subprocess.check_output(["git", "show", f"{revision}:{path}"]), path)
        return {}

    base = catalog(DEFAULT.read_bytes(), DEFAULT)
    old_base = old(DEFAULT)
    errors = []
    for path in sorted(current):
        problems, warnings = compare(base, catalog(path.read_bytes(), path), path, old_base, old(path))
        errors.extend(problems)
        for warning in warnings:
            print("Review translation:", warning)
    if errors:
        raise ValueError("\n".join(errors))
    print(f"Localization passed for {len(base)} keys across {len(current)} locales")


if __name__ == "__main__":
    try:
        scan(sys.argv[1])
    except (ValueError, ET.ParseError, OSError, subprocess.CalledProcessError) as error:
        sys.exit(f"error {error}")
