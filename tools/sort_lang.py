#!/usr/bin/env python3
"""Sort every ae2pr language JSON file alphabetically by key."""

import json
import pathlib
import sys
from typing import Any

ROOT = pathlib.Path(__file__).resolve().parent.parent
LANG_DIR = ROOT / "src/main/resources/assets/ae2pr/lang"


def reject_duplicates(pairs: list[tuple[str, Any]]) -> dict[str, Any]:
    result: dict[str, Any] = {}
    for key, value in pairs:
        if key in result:
            raise ValueError(f"duplicate key: {key}")
        result[key] = value
    return result


def sort_file(path: pathlib.Path) -> bool:
    with path.open("r", encoding="utf-8-sig") as handle:
        original = handle.read()
    data = json.loads(original, object_pairs_hook=reject_duplicates)
    if not isinstance(data, dict):
        raise ValueError(f"expected JSON object in {path.name}")
    formatted = (
        json.dumps(data, indent=4, sort_keys=True, ensure_ascii=False, allow_nan=False)
        + "\n"
    )
    if original == formatted:
        return False
    with path.open("w", encoding="utf-8", newline="\n") as handle:
        handle.write(formatted)
    return True


def main() -> int:
    if not LANG_DIR.is_dir():
        print(f"ERROR: missing lang directory: {LANG_DIR}")
        return 1
    files = sorted(LANG_DIR.glob("*.json"))
    changed = 0
    errors: list[str] = []
    for path in files:
        try:
            if sort_file(path):
                changed += 1
        except (OSError, ValueError) as exc:
            errors.append(f"{path.name}: {exc}")
    if errors:
        for line in errors:
            print(f"ERROR: {line}")
        return 1
    print(f"sorted {changed}/{len(files)} lang files")
    return 0


if __name__ == "__main__":
    sys.exit(main())
