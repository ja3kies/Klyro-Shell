"""Integrity guard for the local, previously built ble.sh PTY fixture."""

import hashlib
import os
from pathlib import Path

BLE_SHA256 = "618e779bd75e604656bb9eec6a32337b996f86e3fe15ab52fecd7157b893e626"


def checked_ble():
    configured = os.environ.get("KLYRO_PTY_BLE")
    if not configured:
        raise SystemExit("Set KLYRO_PTY_BLE to the checked ble.sh host build")
    path = Path(configured).resolve()
    if not path.is_file():
        raise SystemExit(f"Pinned local ble.sh fixture not found: {path}")
    if hashlib.sha256(path.read_bytes()).hexdigest() != BLE_SHA256:
        raise SystemExit("Local ble.sh fixture differs from the verified host build")
    return path
