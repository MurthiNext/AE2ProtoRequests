#!/usr/bin/env python3
"""读取 ModMaterials 注册内容，生成材料指南的骨架文档并同步索引。

用法：
    python tools/generate_guide_materials.py
    python tools/generate_guide_materials.py --check
"""

from __future__ import annotations

import argparse
import json
import re
import sys
from dataclasses import dataclass, field
from pathlib import Path

HERE = Path(__file__).resolve().parent
PROJ = HERE.parent
REGISTRY_DIR = PROJ / "src/main/java/com/murthinext/ae2pr/core/registry"
GUIDE_DIR = PROJ / "src/main/resources/assets/ae2pr/ae2guide/materials"
LANG_FILE = PROJ / "src/main/resources/assets/ae2pr/lang/zh_cn.json"
ITEMS_JAVA = REGISTRY_DIR / "ModItems.java"
BLOCKS_JAVA = REGISTRY_DIR / "ModBlocks.java"
MATERIALS_JAVA = REGISTRY_DIR / "ModMaterials.java"
INDEX_FILE = GUIDE_DIR / "materials_index.md"
NEWLINE = "\r\n"

IGNORED_MATERIALS: frozenset[str] = frozenset()
MERGED_PAGES: dict[str, tuple[str, ...]] = {
    "knt_alloy": ("knt_19_antiresonance_alloy", "knt_1202_unstable_resonance_alloy"),
    "sculk_crystal": (
        "sculk_crystal",
        "deep_dark_sculk_crystal",
        "echo_crystal",
        "resonant_echo_crystal",
    ),
}
PAGE_TITLES: dict[str, str] = {
    "knt_alloy": "KNT 系列合金",
    "sculk_crystal": "幽匿系列水晶",
}
PENDING_SECTION = "待整理"
FORM_ORDER = {
    "ingot": 10,
    "gem": 20,
    "dust": 30,
    "plate": 40,
    "block": 50,
    "bucket": 60,
}


@dataclass
class MaterialDef:
    id: str
    forms: dict[str, str] = field(default_factory=dict)
    fluid_id: str | None = None


@dataclass
class PagePlan:
    slug: str
    title: str
    icon: str
    item_ids: list[str]
    position: int


def read_text(path: Path) -> str:
    return path.read_bytes().decode("utf-8")


def write_text(path: Path, text: str) -> None:
    path.write_bytes(text.replace("\r\n", "\n").replace("\n", NEWLINE).encode("utf-8"))


def load_lang() -> dict[str, str]:
    raw = json.loads(LANG_FILE.read_text(encoding="utf-8-sig"))
    return {str(key): str(value) for key, value in raw.items()}


def parse_registry_fields(path: Path, register_call: str) -> dict[str, str]:
    text = read_text(path)
    pattern = re.compile(
        rf'\b([A-Z][A-Z0-9_]+)\s*=\s*[^;]*?{register_call}\("([^"]+)"',
        re.S,
    )
    return {name: registry_id for name, registry_id in pattern.findall(text)}


def parse_materials(
    item_fields: dict[str, str],
    block_fields: dict[str, str],
) -> list[MaterialDef]:
    text = read_text(MATERIALS_JAVA)
    body = text.split("public static void register() {", 1)[1]
    body = body.split("ALL = MATERIALS.all();", 1)[0]
    defines = list(re.finditer(r'\.define\("([^"]+)"\)', body))
    materials: list[MaterialDef] = []
    for index, match in enumerate(defines):
        material_id = match.group(1)
        end = defines[index + 1].start() if index + 1 < len(defines) else len(body)
        chunk = body[match.start() : end]
        material = MaterialDef(material_id)

        for form_match in re.finditer(r"\.(ingot|plate|dust|gem)\(\s*\)", chunk):
            form = form_match.group(1)
            material.forms[form] = f"{material_id}_{form}"
        for form_match in re.finditer(
            r"\.(ingot|plate|dust|gem)\(ModItems\.(\w+)\)", chunk
        ):
            form, field_name = form_match.groups()
            material.forms[form] = item_fields[field_name]
        for block_match in re.finditer(
            r"\.storageBlock\(ModBlocks\.(\w+)\.itemHolder\(\)\)", chunk
        ):
            material.forms["block"] = block_fields[block_match.group(1)]

        fluid_match = re.search(r'\.fluid\(FluidSpec\.(?:water|lava)\("([^"]+)"', chunk)
        if fluid_match:
            material.fluid_id = fluid_match.group(1)

        materials.append(material)
    return materials


def fluid_name(fluid_id: str, lang: dict[str, str]) -> str:
    key = f"fluid_type.ae2pr.{fluid_id}"
    if key in lang:
        return lang[key]
    raise KeyError(f"Missing translation for fluid: {key}")


def item_name(item_id: str, lang: dict[str, str]) -> str:
    namespace, path = item_id.split(":", 1)
    if namespace != "ae2pr":
        return item_id
    key = f"item.ae2pr.{path}"
    if key in lang:
        return lang[key]
    if path.endswith("_bucket"):
        fluid_id = path[: -len("_bucket")]
        format_key = "item.ae2pr.fluid_bucket"
        if format_key in lang:
            return lang[format_key].replace("%s", fluid_name(fluid_id, lang))
        return fluid_name(fluid_id, lang) + "桶"
    raise KeyError(f"Missing translation for item: {key}")


def material_item_ids(material: MaterialDef) -> list[str]:
    entries: list[tuple[int, str]] = []
    for form, item_path in material.forms.items():
        entries.append((FORM_ORDER[form], f"ae2pr:{item_path}"))
    if material.fluid_id is not None:
        entries.append((FORM_ORDER["bucket"], f"ae2pr:{material.fluid_id}_bucket"))
    entries.sort(key=lambda entry: (entry[0], entry[1]))
    return [item_id for _, item_id in entries]


def derive_title(material: MaterialDef, lang: dict[str, str]) -> str:
    if "ingot" in material.forms:
        name = item_name(f"ae2pr:{material.forms['ingot']}", lang)
        return name[:-1] if name.endswith("锭") else name
    if "gem" in material.forms:
        return item_name(f"ae2pr:{material.forms['gem']}", lang)
    if "dust" in material.forms:
        return item_name(f"ae2pr:{material.forms['dust']}", lang)
    if material.fluid_id is not None:
        return fluid_name(material.fluid_id, lang)
    return material.id


def page_order_key(materials: list[MaterialDef]) -> dict[str, int]:
    order: dict[str, int] = {}
    for material in materials:
        slug = material.id
        for merged_slug, merged_ids in MERGED_PAGES.items():
            if material.id in merged_ids:
                slug = merged_slug
                break
        order.setdefault(slug, len(order))
    return order


def parse_existing_frontmatter(path: Path) -> tuple[str | None, int | None]:
    if not path.exists():
        return None, None
    text = read_text(path)
    match = re.search(r"^---\r?\n(.*?)\r?\n---", text, re.S)
    if not match:
        return None, None
    front = match.group(1)
    title_match = re.search(r"^\s*title:\s*(.+?)\s*$", front, re.M)
    position_match = re.search(r"^\s*position:\s*(\d+)\s*$", front, re.M)
    title = title_match.group(1).strip().strip('"') if title_match else None
    position = int(position_match.group(1)) if position_match else None
    return title, position


def next_positions(count: int) -> list[int]:
    existing = []
    for path in GUIDE_DIR.glob("*.md"):
        _, position = parse_existing_frontmatter(path)
        if position is not None:
            existing.append(position)
    start = (max(existing) if existing else 0) + 10
    return [start + index * 10 for index in range(count)]


def build_plans(materials: list[MaterialDef], lang: dict[str, str]) -> list[PagePlan]:
    covered_by_merge: dict[str, str] = {}
    for slug, ids in MERGED_PAGES.items():
        for material_id in ids:
            covered_by_merge[material_id] = slug

    grouped: dict[str, list[MaterialDef]] = {}
    for material in materials:
        if material.id in IGNORED_MATERIALS:
            continue
        slug = covered_by_merge.get(material.id, material.id)
        grouped.setdefault(slug, []).append(material)

    missing_slugs = [
        slug for slug in grouped if not (GUIDE_DIR / f"{slug}.md").exists()
    ]
    positions = iter(next_positions(len(missing_slugs)))

    plans: list[PagePlan] = []
    for slug, group in grouped.items():
        existing_title, existing_position = parse_existing_frontmatter(
            GUIDE_DIR / f"{slug}.md"
        )
        if existing_position is not None:
            position = existing_position
        else:
            position = next(positions)
        items: list[str] = []
        for material in group:
            for item_id in material_item_ids(material):
                if item_id not in items:
                    items.append(item_id)
        title = (
            existing_title
            if existing_title
            else PAGE_TITLES.get(slug, derive_title(group[0], lang))
        )
        icon = items[0]
        plans.append(
            PagePlan(
                slug=slug, title=title, icon=icon, item_ids=items, position=position
            )
        )
    return plans


def render_skeleton(plan: PagePlan) -> str:
    lines = [
        "---",
        "navigation:",
        f"  title: {plan.title}",
        "  parent: materials/materials_index.md",
        f"  icon: {plan.icon}",
        f"  position: {plan.position}",
        "item_ids:",
    ]
    lines.extend(f"  - {item_id}" for item_id in plan.item_ids)
    lines.extend(["---", "", f"# {plan.title}", "", "<ItemGrid>"])
    lines.extend(f'  <ItemIcon id="{item_id}" />' for item_id in plan.item_ids)
    lines.extend(
        [
            "</ItemGrid>",
            "",
            "**TODO 级材料**",
            "",
            "## 介绍",
            "",
            "{/* TODO: 介绍 */}",
            "",
        ]
    )
    return "\n".join(lines)


def parse_item_ids(path: Path) -> list[str]:
    text = read_text(path)
    match = re.search(r"^---\r?\n(.*?)\r?\n---", text, re.S)
    if not match:
        return []
    front = match.group(1)
    block = re.search(r"^item_ids:\r?\n((?:  - .*\r?\n?)+)", front, re.M)
    if not block:
        return []
    return re.findall(r"^  - (.+?)\s*$", block.group(1), re.M)


def parse_grid_ids(path: Path) -> list[str]:
    text = read_text(path)
    return re.findall(r'<Item(?:Icon|Image) id="([^"]+)"', text)


def is_known_item(item_id: str, lang: dict[str, str]) -> bool:
    namespace, path = item_id.split(":", 1)
    if namespace != "ae2pr":
        return True
    if f"item.ae2pr.{path}" in lang or f"block.ae2pr.{path}" in lang:
        return True
    if path.endswith("_bucket"):
        fluid_id = path[: -len("_bucket")]
        if f"fluid_type.ae2pr.{fluid_id}" in lang:
            return True
    return False


def check_pages(plans: list[PagePlan], lang: dict[str, str]) -> list[str]:
    issues: list[str] = []
    for plan in plans:
        path = GUIDE_DIR / f"{plan.slug}.md"
        if not path.exists():
            issues.append(f"missing page: {path.name}")
            continue
        declared = parse_item_ids(path)
        if not declared:
            issues.append(f"{path.name}: missing frontmatter item_ids")
        for item_id in sorted(set(plan.item_ids) - set(declared)):
            issues.append(f"{path.name}: frontmatter item_ids missing {item_id}")
        grid = parse_grid_ids(path)
        for item_id in sorted(set(plan.item_ids) - set(grid)):
            issues.append(f"{path.name}: ItemGrid missing {item_id}")
        for item_id in sorted(set(declared) | set(grid)):
            if not is_known_item(item_id, lang):
                issues.append(f"{path.name}: unknown item id {item_id}")
        text = read_text(path)
        if "<!--" in text:
            issues.append(
                f"{path.name}: HTML comment is invalid in MDX, use {{/* ... */}}"
            )
        if re.search(r"^## 获取来源\s*$", text, re.M):
            issues.append(f"{path.name}: obsolete 获取来源 section")
        title, position = parse_existing_frontmatter(path)
        if not title or position is None:
            issues.append(f"{path.name}: incomplete navigation frontmatter")

    index_text = read_text(INDEX_FILE)
    linked = {Path(link).name for link in re.findall(r"\]\(([^)]+\.md)\)", index_text)}
    for path in sorted(GUIDE_DIR.glob("*.md")):
        if path.name == INDEX_FILE.name:
            continue
        if path.name not in linked:
            issues.append(f"materials_index.md: missing link to {path.name}")
    return issues


def page_title(path: Path) -> str:
    title, _ = parse_existing_frontmatter(path)
    return title if title else path.stem


def sync_index(order: dict[str, int]) -> bool:
    text = read_text(INDEX_FILE).replace("\r\n", "\n")
    linked = {Path(link).name for link in re.findall(r"\]\(([^)]+\.md)\)", text)}
    files = [
        path
        for path in GUIDE_DIR.glob("*.md")
        if path.name != INDEX_FILE.name and path.name not in linked
    ]
    if not files:
        return False
    files.sort(key=lambda path: (order.get(path.stem, 999), path.name))
    bullets = [f"- [{page_title(path)}]({path.name})" for path in files]
    lines = text.split("\n")
    header = f"## {PENDING_SECTION}"
    header_index = next(
        (i for i, line in enumerate(lines) if line.strip() == header), None
    )
    if header_index is None:
        while lines and lines[-1] == "":
            lines.pop()
        lines.extend(["", header, "", *bullets, ""])
    else:
        end = next(
            (
                i
                for i in range(header_index + 1, len(lines))
                if lines[i].startswith("## ")
            ),
            len(lines),
        )
        insert_at = None
        for i in range(header_index + 1, end):
            if lines[i].startswith("- "):
                insert_at = i + 1
        if insert_at is None:
            insert_at = header_index + 1
            if insert_at >= len(lines) or lines[insert_at].strip() != "":
                bullets = ["", *bullets]
            else:
                insert_at += 1
        lines[insert_at:insert_at] = bullets
    result = "\n".join(lines)
    if not result.endswith("\n"):
        result += "\n"
    write_text(INDEX_FILE, result)
    return True


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true", help="只检查不生成")
    args = parser.parse_args()

    lang = load_lang()
    item_fields = parse_registry_fields(ITEMS_JAVA, "ITEMS.register")
    block_fields = parse_registry_fields(BLOCKS_JAVA, "REGISTRY.define")
    materials = parse_materials(item_fields, block_fields)
    plans = build_plans(materials, lang)

    if args.check:
        issues = check_pages(plans, lang)
        for issue in issues:
            print(issue)
        print(f"{len(issues)} issue(s) across {len(plans)} material page(s)")
        return 1 if issues else 0

    created = 0
    for plan in plans:
        path = GUIDE_DIR / f"{plan.slug}.md"
        if path.exists():
            continue
        write_text(path, render_skeleton(plan))
        created += 1
        print(f"created {path.name}")

    if sync_index(page_order_key(materials)):
        print("updated materials_index.md")

    issues = check_pages(plans, lang)
    for issue in issues:
        print(issue)
    print(f"created {created} page(s); {len(issues)} remaining issue(s)")
    return 1 if issues else 0


if __name__ == "__main__":
    sys.exit(main())
