#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
"""Read-only repository regression checks and GitHub Actions reporting."""
import json
import os
from pathlib import Path
import re
import sys
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[2]
APP = ROOT / "app" / "src" / "main"
ANDROID = "{http://schemas.android.com/apk/res/android}"
SVG = "{http://www.w3.org/2000/svg}"
ERRORS = []


def check(condition, message):
    if not condition:
        ERRORS.append(message)
        safe = message.replace("%", "%25").replace("\r", "%0D").replace("\n", "%0A")
        print(f"::error::{safe}")


def summary(lines):
    report = "\n".join(lines) + "\n"
    print(report)
    path = os.getenv("GITHUB_STEP_SUMMARY")
    if path:
        with open(path, "a", encoding="utf-8") as stream:
            stream.write(report)


def static_checks():
    manifest = ET.parse(APP / "AndroidManifest.xml").getroot()
    network = {"android.permission.INTERNET", "android.permission.ACCESS_NETWORK_STATE",
               "android.permission.CHANGE_NETWORK_STATE", "android.permission.ACCESS_WIFI_STATE",
               "android.permission.CHANGE_WIFI_STATE", "android.permission.BLUETOOTH",
               "android.permission.BLUETOOTH_ADMIN", "android.permission.BLUETOOTH_CONNECT",
               "android.permission.BLUETOOTH_SCAN", "android.permission.BLUETOOTH_ADVERTISE",
               "android.permission.NEARBY_WIFI_DEVICES"}
    permissions = {node.get(ANDROID + "name") for node in manifest
                   if node.tag.startswith("uses-permission")}
    check(not network.intersection(permissions), "Offline policy: networking permission found")
    assets = APP / "assets" / "svg"
    catalog = json.loads((assets / "manifest.json").read_text(encoding="utf-8"))
    listed = catalog["existing"] + [entry["file"] for entry in catalog["assets"]]
    actual = {p.relative_to(assets).as_posix() for p in assets.rglob("*.svg")}
    check(len(listed) == len(set(listed)), "Duplicate SVG manifest entries")
    check(set(listed) == actual, "SVG manifest differs from packaged files")
    check(catalog["svgCount"] == len(actual), "SVG manifest count is wrong")
    for name in sorted(actual):
        try:
            element = ET.parse(assets / name).getroot()
            check(element.tag == SVG + "svg", f"Invalid SVG root: {name}")
        except ET.ParseError as exc:
            check(False, f"Malformed SVG {name}: {exc}")

    def geometry(path):
        # The color palettes may differ; shape attributes and tree order must not.
        tree = ET.parse(path).getroot()
        return [(e.tag, tuple(sorted((k, v) for k, v in e.attrib.items()
                                      if k not in {"fill", "stroke"}))) for e in tree.iter()]
    original = geometry(assets / "board/ludo_board.svg")
    for theme in ("dark", "wood", "felt", "ivory", "slate", "neon", "rosewood", "marble", "pastel", "vintage", "casino", "contrast"):
        check(geometry(assets / f"board/ludo_board_{theme}.svg") == original,
              f"Board geometry changed in {theme} theme")
    translations = {}
    for directory in (APP / "res").glob("values*"):
        strings = directory / "strings.xml"
        if strings.is_file():
            names = [x.attrib["name"] for x in ET.parse(strings).getroot()
                     if x.tag == "string"]
            check(len(names) == len(set(names)), f"Duplicate strings in {directory.name}")
            translations[directory.name] = set(names)
    expected = translations["values"]
    locale_root = ET.parse(APP / "res/xml/locales_config.xml").getroot()
    configured = {x.attrib[ANDROID + "name"] for x in locale_root}
    for locale in configured - {"en"}:
        check("values-" + locale in translations, f"Missing configured locale {locale}")
    for locale, keys in translations.items():
        check(keys == expected, f"String key mismatch: {locale}")
    for source in (APP / "java").rglob("*.kt"):
        refs = set(re.findall(r"\bR\.string\.([a-zA-Z0-9_]+)", source.read_text(encoding="utf-8")))
        check(refs <= expected, f"Missing strings referenced by {source.name}: {refs - expected}")
    summary(["## Regression bot — static checks",
             f"- Runtime SVGs checked: {len(actual)}",
             f"- Resource locales checked: {len(translations)}",
             f"- Static check errors: {len(ERRORS)}",
             *[f"- {e}" for e in ERRORS]])
    return bool(ERRORS)


def report_tests():
    files = sorted((ROOT / "app/build/test-results/testDebugUnitTest").glob("TEST-*.xml"))
    total = failed = skipped = 0
    failures = []
    for file in files:
        suite = ET.parse(file).getroot()
        for case in suite.iter("testcase"):
            total += 1
            problem = case.find("failure")
            if problem is None:
                problem = case.find("error")
            if problem is not None:
                failed += 1
                name = f"{case.get('classname')}.{case.get('name')}"
                failures.append(name)
                check(False, f"Regression failed: {name}")
            elif case.find("skipped") is not None:
                skipped += 1
    check(total > 0, "No JVM regression test results produced")
    check(total - skipped > 0, "All JVM regression tests skipped")
    summary(["## Regression bot — JVM results",
             f"- Executed: {total - skipped}", f"- Passed: {total - failed - skipped}",
             f"- Failed: {failed}", f"- Skipped: {skipped}",
             *[f"- Failed: {name}" for name in failures]])
    return bool(ERRORS)


if __name__ == "__main__":
    if len(sys.argv) != 2 or sys.argv[1] not in {"static", "report"}:
        sys.exit("Usage: regression_bot.py static|report")
    sys.exit(static_checks() if sys.argv[1] == "static" else report_tests())
