#!/usr/bin/env python3
"""Losslessly optimize every PNG texture under resource directories."""

import argparse
import io
import pathlib
import sys
from dataclasses import dataclass

from PIL import Image

ROOT = pathlib.Path(__file__).resolve().parent.parent
DEFAULT_ROOTS = ("src/main/resources", "src/generated/resources")
PRESERVE_TRANSPARENT_RGB_DIRS = frozenset({"vfx", "particle"})

Rgba = tuple[int, int, int, int]
Rgb = tuple[int, int, int]


@dataclass(frozen=True)
class OptimizeResult:
    original_size: int
    optimized_size: int
    changed: bool


class PngOptimizer:
    def __init__(self, check_only: bool = False) -> None:
        self.check_only = check_only

    def optimize_file(self, path: pathlib.Path) -> OptimizeResult:
        original = path.read_bytes()
        preserve_transparent_rgb = self._should_preserve_transparent_rgb(path)
        optimized = self.optimize_bytes(original, preserve_transparent_rgb)
        if len(optimized) >= len(original):
            return OptimizeResult(len(original), len(original), False)
        if not self.check_only:
            path.write_bytes(optimized)
        return OptimizeResult(len(original), len(optimized), True)

    def optimize_bytes(
        self, original: bytes, preserve_transparent_rgb: bool = False
    ) -> bytes:
        with Image.open(io.BytesIO(original)) as image:
            size = image.size
            rgba = image.convert("RGBA")
            original_pixels = self._read_rgba(rgba)

        candidates: list[tuple[bytes, bool]] = [(original, True)]
        self._collect_candidates(candidates, size, original_pixels, True)

        if not preserve_transparent_rgb and any(
            a == 0 and (r != 0 or g != 0 or b != 0) for r, g, b, a in original_pixels
        ):
            cleaned_pixels: list[Rgba] = [
                (0, 0, 0, 0) if a == 0 else (r, g, b, a)
                for r, g, b, a in original_pixels
            ]
            self._collect_candidates(candidates, size, cleaned_pixels, False)

        best_bytes = original
        for candidate, strict_transparent in candidates[1:]:
            if len(candidate) < len(best_bytes) and self._verify_lossless(
                original_pixels, candidate, strict_transparent
            ):
                best_bytes = candidate
        return best_bytes

    def _collect_candidates(
        self,
        candidates: list[tuple[bytes, bool]],
        size: tuple[int, int],
        pixels: list[Rgba],
        strict_transparent: bool,
    ) -> None:
        has_transparency = any(a < 255 for _, _, _, a in pixels)
        if not has_transparency:
            rgb_pixels: list[Rgb] = [(r, g, b) for r, g, b, _ in pixels]
            rgb_image = Image.new("RGB", size)
            rgb_image.putdata(rgb_pixels)
            candidates.append((self._encode(rgb_image), strict_transparent))

            unique_rgb = set(rgb_pixels)
            if all(r == g == b for r, g, b in unique_rgb):
                candidates.append(
                    (self._encode(rgb_image.convert("L")), strict_transparent)
                )
            if len(unique_rgb) <= 256:
                palette = sorted(
                    unique_rgb, key=lambda c: (c[0] * 299 + c[1] * 587 + c[2] * 114, c)
                )
                candidates.append(
                    (
                        self._encode_indexed_rgb(size, rgb_pixels, palette),
                        strict_transparent,
                    )
                )
            return

        rgba_image = Image.new("RGBA", size)
        rgba_image.putdata(pixels)
        candidates.append((self._encode(rgba_image), strict_transparent))

        unique_rgba = set(pixels)
        if all(r == g == b for r, g, b, _ in unique_rgba):
            candidates.append(
                (self._encode(rgba_image.convert("LA")), strict_transparent)
            )
        if len(unique_rgba) <= 256:
            # 将完全不透明色排在调色板末尾以缩短 tRNS 块
            palette = sorted(
                unique_rgba,
                key=lambda c: (
                    c[3] == 255,
                    c[3],
                    c[0] * 299 + c[1] * 587 + c[2] * 114,
                    c,
                ),
            )
            candidates.append(
                (self._encode_indexed_rgba(size, pixels, palette), strict_transparent)
            )

    @staticmethod
    def _encode(image: Image.Image, transparency: bytes | None = None) -> bytes:
        buffer = io.BytesIO()
        if transparency is not None:
            image.save(
                buffer,
                format="PNG",
                optimize=True,
                compress_level=9,
                transparency=transparency,
            )
        else:
            image.save(buffer, format="PNG", optimize=True, compress_level=9)
        return buffer.getvalue()

    @classmethod
    def _encode_indexed_rgb(
        cls, size: tuple[int, int], pixels: list[Rgb], palette: list[Rgb]
    ) -> bytes:
        index_map = {color: idx for idx, color in enumerate(palette)}
        indexed = Image.new("P", size)
        indexed.putdata([index_map[color] for color in pixels])
        flat_palette: list[int] = []
        for r, g, b in palette:
            flat_palette.extend((r, g, b))
        indexed.putpalette(flat_palette)
        return cls._encode(indexed)

    @classmethod
    def _encode_indexed_rgba(
        cls, size: tuple[int, int], pixels: list[Rgba], palette: list[Rgba]
    ) -> bytes:
        index_map = {color: idx for idx, color in enumerate(palette)}
        indexed = Image.new("P", size)
        indexed.putdata([index_map[color] for color in pixels])
        flat_palette: list[int] = []
        alphas: list[int] = []
        for r, g, b, a in palette:
            flat_palette.extend((r, g, b))
            alphas.append(a)
        while alphas and alphas[-1] == 255:
            alphas.pop()
        indexed.putpalette(flat_palette)
        return cls._encode(indexed, transparency=bytes(alphas) if alphas else None)

    @classmethod
    def _verify_lossless(
        cls, expected: list[Rgba], candidate: bytes, strict_transparent: bool
    ) -> bool:
        with Image.open(io.BytesIO(candidate)) as decoded:
            actual = cls._read_rgba(decoded.convert("RGBA"))
        if len(actual) != len(expected):
            return False
        if strict_transparent:
            return actual == expected
        for orig, cur in zip(expected, actual):
            if orig[3] == 0:
                if cur[3] != 0:
                    return False
            elif cur != orig:
                return False
        return True

    @staticmethod
    def _read_rgba(image: Image.Image) -> list[Rgba]:
        if hasattr(image, "get_flattened_data"):
            return list(image.get_flattened_data())
        return list(image.getdata())

    @staticmethod
    def _should_preserve_transparent_rgb(path: pathlib.Path) -> bool:
        return any(part in PRESERVE_TRANSPARENT_RGB_DIRS for part in path.parts)


def collect_png_files(targets: list[pathlib.Path]) -> list[pathlib.Path]:
    files: list[pathlib.Path] = []
    for target in targets:
        if target.is_file() and target.suffix.lower() == ".png":
            files.append(target)
        elif target.is_dir():
            files.extend(
                path
                for path in sorted(target.rglob("*.png"))
                if ".cache" not in path.parts
            )
    return files


def parse_args(argv: list[str]) -> argparse.Namespace:
    parser = argparse.ArgumentParser(
        description="Losslessly optimize PNG textures under resource directories."
    )
    parser.add_argument(
        "paths",
        nargs="*",
        help="Optional PNG files or directories (defaults to mod resource roots).",
    )
    parser.add_argument(
        "--check",
        action="store_true",
        help="Report potential savings without modifying files.",
    )
    return parser.parse_args(argv)


def main(argv: list[str] | None = None) -> int:
    args = parse_args(sys.argv[1:] if argv is None else argv)
    targets = (
        [pathlib.Path(item).resolve() for item in args.paths]
        if args.paths
        else [ROOT / relative for relative in DEFAULT_ROOTS]
    )
    png_files = collect_png_files(targets)
    optimizer = PngOptimizer(check_only=args.check)

    changed = 0
    total_before = 0
    total_after = 0
    errors: list[str] = []

    for path in png_files:
        try:
            result = optimizer.optimize_file(path)
        except Exception as exc:
            errors.append(f"{path}: {exc}")
            continue
        total_before += result.original_size
        total_after += result.optimized_size
        if result.changed:
            changed += 1

    if errors:
        for line in errors:
            print(f"ERROR: {line}")
        return 1

    saved = total_before - total_after
    action = "would optimize" if args.check else "optimized"
    print(
        f"{action} {changed}/{len(png_files)} png files, "
        f"saved {saved:,} bytes ({total_before:,} -> {total_after:,})"
    )
    return 0


if __name__ == "__main__":
    sys.exit(main())
