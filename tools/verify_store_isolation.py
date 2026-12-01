#!/usr/bin/env python3
"""Fail CI if a store-specific APK contains the other store's billing SDK/config."""
from __future__ import annotations

import argparse
import os
import subprocess
import sys
from pathlib import Path
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
STORES = {
    "myket": {
        "application_id": "com.parsaapps.nichmarket",
        "sdk": b"ir/myket/billingclient",
        "forbidden_sdk": b"ir/cafebazaar/poolakey",
        "permission": "ir.mservices.market.BILLING",
        "forbidden_permission": "com.farsitel.bazaar.permission.PAY_THROUGH_BAZAAR",
        "bind_action": "ir.mservices.market.InAppBillingService.BIND",
        "forbidden_bind_action": "ir.cafebazaar.pardakht.InAppBillingService.BIND",
        "key_file": ROOT / "config/myket-public-key.txt",
        "forbidden_key_file": ROOT / "config/bazaar-public-key.txt",
    },
    "bazaar": {
        "application_id": "com.parsaapps.nichmarket.bazaar",
        "sdk": b"ir/cafebazaar/poolakey",
        "forbidden_sdk": b"ir/myket/billingclient",
        "permission": "com.farsitel.bazaar.permission.PAY_THROUGH_BAZAAR",
        "forbidden_permission": "ir.mservices.market.BILLING",
        "bind_action": "ir.cafebazaar.pardakht.InAppBillingService.BIND",
        "forbidden_bind_action": "ir.mservices.market.InAppBillingService.BIND",
        "key_file": ROOT / "config/bazaar-public-key.txt",
        "forbidden_key_file": ROOT / "config/myket-public-key.txt",
    },
}


def fail(message: str) -> None:
    raise SystemExit(f"STORE ISOLATION FAILED: {message}")


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--apk", required=True, type=Path)
    parser.add_argument("--store", required=True, choices=STORES)
    args = parser.parse_args()
    apk = args.apk.resolve()
    if not apk.is_file():
        fail(f"APK not found: {apk}")

    cfg = STORES[args.store]
    with ZipFile(apk) as archive:
        dex_names = [n for n in archive.namelist() if n == "classes.dex" or
                     (n.startswith("classes") and n.endswith(".dex"))]
        if not dex_names:
            fail("APK contains no DEX files")
        dex = b"".join(archive.read(n) for n in dex_names)

    if cfg["sdk"] not in dex:
        fail(f"{args.store} billing SDK marker not found in DEX")
    if cfg["forbidden_sdk"] in dex:
        fail(f"opposite-store billing SDK is packaged in {args.store} APK")

    own_key = cfg["key_file"].read_text(encoding="utf-8").strip().encode()
    other_key = cfg["forbidden_key_file"].read_text(encoding="utf-8").strip().encode()
    if not own_key or own_key not in dex:
        fail(f"{args.store} public billing key is missing from DEX")
    if other_key and other_key in dex:
        fail(f"opposite-store public billing key leaked into {args.store} APK")

    sdk_root = Path(os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT", ""))
    build_tools = sorted((sdk_root / "build-tools").glob("*/aapt"))
    if not build_tools:
        fail("Android aapt not found; install Android build-tools")
    aapt = build_tools[-1]
    badging = subprocess.run([str(aapt), "dump", "badging", str(apk)],
                             check=True, capture_output=True, text=True).stdout
    manifest = subprocess.run([str(aapt), "dump", "xmltree", str(apk), "AndroidManifest.xml"],
                              check=True, capture_output=True, text=True).stdout

    if f"package: name='{cfg['application_id']}'" not in badging:
        fail(f"unexpected applicationId for {args.store}")
    for marker, label in ((cfg["permission"], "required billing permission"),
                          (cfg["bind_action"], "required billing service action")):
        if marker not in manifest:
            fail(f"{label} missing from merged manifest: {marker}")
    for marker, label in ((cfg["forbidden_permission"], "opposite billing permission"),
                          (cfg["forbidden_bind_action"], "opposite billing service action")):
        if marker in manifest:
            fail(f"{label} leaked into merged manifest: {marker}")

    print(f"PASS: {args.store} APK has only its own billing SDK, key, permission, "
          f"service query and applicationId ({cfg['application_id']}).")


if __name__ == "__main__":
    main()
