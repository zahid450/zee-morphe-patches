#!/usr/bin/env python3
"""Validate generated Morphe patch catalogues and keep source metadata consistent."""
from __future__ import annotations

import argparse
import json
from pathlib import Path
from typing import Any


def validate_catalogue(data: dict[str, Any], expected_version: str | None = None) -> dict[str, int | str]:
    if not isinstance(data, dict):
        raise ValueError("Catalogue root must be a JSON object.")

    version = data.get("version")
    if not isinstance(version, str) or not version.strip():
        raise ValueError("Catalogue version must be a non-empty string.")
    if expected_version is not None and version != expected_version:
        raise ValueError(f"Catalogue version {version!r} does not match expected {expected_version!r}.")

    patches = data.get("patches")
    if not isinstance(patches, list) or not patches:
        raise ValueError("Catalogue must contain a non-empty patches array.")

    default_on = 0
    universal = 0
    app_labels: set[str] = set()
    package_ids: set[str] = set()

    for index, patch in enumerate(patches):
        where = f"patches[{index}]"
        if not isinstance(patch, dict):
            raise ValueError(f"{where} must be an object.")
        if not isinstance(patch.get("name"), str) or not patch["name"].strip():
            raise ValueError(f"{where}.name must be a non-empty string.")
        if not isinstance(patch.get("default"), bool):
            raise ValueError(f"{where}.default must be a boolean.")

        if patch["default"]:
            default_on += 1

        compatible = patch.get("compatiblePackages")
        if compatible is None or compatible == []:
            universal += 1
            if patch["default"]:
                raise ValueError(
                    f"{where} is universal but enabled by default; universal patches must default OFF."
                )
            continue
        if not isinstance(compatible, list):
            raise ValueError(f"{where}.compatiblePackages must be null or an array.")
        for app_index, app in enumerate(compatible):
            app_where = f"{where}.compatiblePackages[{app_index}]"
            if not isinstance(app, dict):
                raise ValueError(f"{app_where} must be an object.")
            package_name = app.get("packageName")
            if not isinstance(package_name, str) or not package_name.strip():
                raise ValueError(f"{app_where}.packageName must be a non-empty string.")
            package_ids.add(package_name)
            app_name = app.get("name")
            if isinstance(app_name, str) and app_name.strip():
                app_labels.add(app_name)

    return {
        "version": version,
        "patch_count": len(patches),
        "default_on_count": default_on,
        "default_off_count": len(patches) - default_on,
        "universal_count": universal,
        "app_label_count": len(app_labels),
        "package_id_count": len(package_ids),
    }


def update_manifest(
    manifest: dict[str, Any], version: str, repository: str, stats: dict[str, int | str]
) -> dict[str, Any]:
    if not isinstance(manifest, dict):
        raise ValueError("Morphe source manifest root must be a JSON object.")
    created_at = manifest.get("created_at")
    signature_url = manifest.get("signature_download_url")
    if not isinstance(created_at, str) or not created_at.strip():
        raise ValueError("Morphe source manifest must retain a non-empty created_at value.")
    if not isinstance(signature_url, str):
        raise ValueError("Morphe source manifest signature_download_url must be a string.")

    expected_url = (
        f"https://github.com/{repository}/releases/download/v{version}/patches-{version}.mpp"
    )
    patch_count = int(stats["patch_count"])
    default_on = int(stats["default_on_count"])
    default_off = int(stats["default_off_count"])
    universal = int(stats["universal_count"])
    app_labels = int(stats["app_label_count"])
    package_ids = int(stats["package_id_count"])

    updated = dict(manifest)
    updated["version"] = version
    updated["download_url"] = expected_url
    updated["description"] = (
        f"# Zee Morphe Patches v{version}\n\n"
        f"One integrated Morphe Manager bundle with {patch_count} patches "
        f"({default_on} enabled by default, {default_off} disabled), including "
        f"{universal} universal patches (all OFF), across {app_labels} app labels and "
        f"{package_ids} Android package IDs. Includes browser, downloader, media, messaging, "
        "utility and productivity app patches. Built by GitHub Actions; classes.dex and the "
        "e171 DEX audit passed. Compatibility is version-specific; a successful build does "
        "not mean every patch has been runtime-tested."
    )

    if updated["version"] != version:
        raise ValueError("Morphe source manifest version failed validation.")
    if updated["download_url"] != expected_url:
        raise ValueError("Morphe source manifest download URL failed validation.")
    for expected_text in (f"v{version}", f"{patch_count} patches", f"{universal} universal patches (all OFF)"):
        if expected_text not in updated["description"]:
            raise ValueError(f"Morphe source manifest description is missing {expected_text!r}.")
    return updated


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("catalogue", type=Path)
    parser.add_argument("--expected-version")
    args = parser.parse_args()
    try:
        data = json.loads(args.catalogue.read_text(encoding="utf-8"))
        stats = validate_catalogue(data, args.expected_version)
    except (OSError, json.JSONDecodeError, ValueError) as exc:
        parser.exit(1, f"Catalogue validation failed: {exc}\n")
    print(
        "Catalogue valid: "
        f"{stats['version']} | {stats['patch_count']} patches | "
        f"{stats['default_on_count']} ON / {stats['default_off_count']} OFF | "
        f"{stats['universal_count']} universal OFF | "
        f"{stats['app_label_count']} app labels / {stats['package_id_count']} package IDs"
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
