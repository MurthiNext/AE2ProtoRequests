#!/usr/bin/env python3
"""Check ae2pr i18n JSON consistency, placeholders, and tracked Java references."""

import json
import pathlib
import re
import sys
from typing import Any

ROOT = pathlib.Path(__file__).resolve().parent.parent
LANG_DIR = ROOT / "src/main/resources/assets/ae2pr/lang"
JAVA_DIR = ROOT / "src/main/java"

PLACEHOLDER = re.compile(r"%(?:(\d+)\$)?([sd])")
# 仅追踪已统一命名空间的共享层键
TRACKED_PREFIX = (
    "gui.ae2pr.multiblock.",
    "jei.ae2pr.recipe.",
    "jei.ae2pr.multiblock.",
    "jei.ae2pr.high_reactivity_lava_smelter.",
)
LITERAL_KEY = re.compile(
    r'"((' + "|".join(re.escape(p) for p in TRACKED_PREFIX) + r')[^"]*)"'
)


def load_lang(path: pathlib.Path) -> tuple[dict[str, str], list[str], list[str]]:
    duplicates: list[str] = []
    invalid_values: list[str] = []

    def hook(pairs: list[tuple[str, Any]]) -> dict[str, Any]:
        result: dict[str, Any] = {}
        for key, value in pairs:
            if key in result:
                duplicates.append(key)
            result[key] = value
        return result

    with path.open("r", encoding="utf-8-sig") as handle:
        raw = json.load(handle, object_pairs_hook=hook)

    if not isinstance(raw, dict):
        raise ValueError(f"expected JSON object in {path.name}")

    data: dict[str, str] = {}
    for key, value in raw.items():
        if isinstance(value, str):
            data[key] = value
        else:
            invalid_values.append(key)
    return data, duplicates, invalid_values


def extract_placeholders(text: str) -> list[tuple[int, str]]:
    found: list[tuple[int, str]] = []
    for index, (position, kind) in enumerate(PLACEHOLDER.findall(text), start=1):
        found.append((int(position) if position else index, kind))
    return sorted(found)


def collect_code_keys() -> tuple[dict[str, list[pathlib.Path]], set[str]]:
    exact: dict[str, list[pathlib.Path]] = {}
    prefixes: set[str] = set()
    for path in JAVA_DIR.rglob("*.java"):
        text = path.read_text(encoding="utf-8")
        for match in LITERAL_KEY.finditer(text):
            key = match.group(1)
            if key.endswith("."):
                prefixes.add(key)
            else:
                exact.setdefault(key, []).append(path)
    return exact, prefixes


def main() -> int:
    errors: list[str] = []
    locales: dict[str, dict[str, str]] = {}

    for name in ("en_us", "zh_cn"):
        path = LANG_DIR / f"{name}.json"
        if not path.is_file():
            errors.append(f"missing lang file: {path.name}")
            continue
        try:
            data, dupes, invalid = load_lang(path)
        except (OSError, ValueError) as exc:
            errors.append(f"{path.name}: failed to parse ({exc})")
            continue
        locales[name] = data
        for key in sorted(set(dupes)):
            errors.append(f"{name}: duplicate key {key}")
        for key in sorted(set(invalid)):
            errors.append(f"{name}: non-string value for {key}")

    if "en_us" in locales and "zh_cn" in locales:
        en = locales["en_us"]
        zh = locales["zh_cn"]

        for key in sorted(set(en) - set(zh)):
            errors.append(f"missing zh_cn translation: {key}")
        for key in sorted(set(zh) - set(en)):
            errors.append(f"missing en_us translation: {key}")

        for key in sorted(set(en) & set(zh)):
            left = extract_placeholders(en[key])
            right = extract_placeholders(zh[key])
            if left != right:
                errors.append(f"placeholder mismatch {key}: en={left} zh={right}")

        used, prefixes = collect_code_keys()
        for key, paths in sorted(used.items()):
            if key not in en:
                errors.append(f"code references missing key {key} ({paths[0].name})")

        def is_referenced(key: str) -> bool:
            return key in used or any(key.startswith(prefix) for prefix in prefixes)

        tracked = {key for key in en if key.startswith(TRACKED_PREFIX)}
        for key in sorted(key for key in tracked if not is_referenced(key)):
            errors.append(f"unreferenced shared key {key}")
    else:
        en = {}
        tracked = set()

    if errors:
        for line in errors:
            print(f"ERROR: {line}")
        return 1

    print(
        f"OK: {len(en)} keys, locales consistent, "
        f"{len(tracked)} shared keys referenced"
    )
    return 0


if __name__ == "__main__":
    sys.exit(main())
