#!/usr/bin/env python3
"""Fail-closed provenance verification for the release workflow.

Checks the provenance JSON downloaded from the exact CI artifact against
independently verified values (GitHub API run data, tag commit, recomputed
bundle hash). Any mismatch exits non-zero; nothing is released.
"""
import argparse
import hashlib
import json
import sys
import zipfile


def fail(msg):
    print(f"::error::Provenance verification failed: {msg}")
    sys.exit(1)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--provenance", required=True)
    ap.add_argument("--asset", required=True)
    ap.add_argument("--version", required=True)
    ap.add_argument("--ci-run-id", required=True)
    ap.add_argument("--head-sha", required=True, help="head SHA from GitHub API run")
    ap.add_argument("--tag-sha", required=True, help="commit the release tag points to")
    ap.add_argument("--repository", required=True)
    args = ap.parse_args()

    try:
        prov = json.load(open(args.provenance))
    except Exception as e:
        fail(f"cannot read provenance JSON: {e}")

    expected_bundle = f"patches-{args.version}.mpp"
    checks = [
        ("version", prov.get("version"), args.version),
        ("bundle", prov.get("bundle"), expected_bundle),
        ("ci_run_id", str(prov.get("ci_run_id", "")), str(args.ci_run_id)),
        ("head_sha", prov.get("head_sha"), args.head_sha),
        ("repository", prov.get("repository"), args.repository),
    ]
    for name, got, want in checks:
        if got != want:
            fail(f"{name} mismatch: provenance={got!r} expected={want!r}")

    if args.tag_sha != args.head_sha:
        fail(f"tag commit {args.tag_sha} != CI run head {args.head_sha}")

    try:
        digest = hashlib.sha256(open(args.asset, "rb").read()).hexdigest()
    except Exception as e:
        fail(f"cannot read asset: {e}")
    if prov.get("mpp_sha256") != digest:
        fail("bundle sha256 does not match provenance (not the exact CI artifact)")

    try:
        names = zipfile.ZipFile(args.asset).namelist()
    except Exception as e:
        fail(f"asset is not a valid zip/mpp: {e}")
    if "classes.dex" not in names:
        fail("asset has NO classes.dex - Morphe Manager cannot load it")

    print(f"provenance OK: CI run {args.ci_run_id} head {args.head_sha} "
          f"tag commit {args.tag_sha} sha256 {digest}")


if __name__ == "__main__":
    main()
