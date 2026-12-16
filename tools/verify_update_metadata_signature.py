#!/usr/bin/env python3
"""Verify a detached RSA PKCS#1 v1.5 SHA-256 signature over update metadata.

The public key must be a PEM-encoded RSA key, either X.509 SubjectPublicKeyInfo
(``BEGIN PUBLIC KEY``) or PKCS#1 (``BEGIN RSA PUBLIC KEY``). No third-party
crypto package or external command is used.
"""

from __future__ import annotations

import argparse
import base64
import binascii
import hashlib
import hmac
import re
import sys
from pathlib import Path

# DigestInfo(sha256) || NULL, per RFC 8017 / PKCS#1 v1.5.
SHA256_DIGEST_INFO = bytes.fromhex("3031300d060960864801650304020105000420")
RSA_ENCRYPTION_OID = bytes.fromhex("2a864886f70d010101")
PEM_BLOCK = re.compile(
    r"-----BEGIN ([A-Z0-9 ]+)-----\s*(.*?)\s*-----END \1-----", re.DOTALL
)


class PublicKeyError(ValueError):
    """The PEM input is not a supported RSA public key."""


def _read_length(data: bytes, offset: int) -> tuple[int, int]:
    if offset >= len(data):
        raise PublicKeyError("Truncated DER length")
    first = data[offset]
    offset += 1
    if first < 0x80:
        return first, offset
    count = first & 0x7F
    if count == 0 or count > 8 or offset + count > len(data):
        raise PublicKeyError("Invalid DER length")
    length = int.from_bytes(data[offset:offset + count], "big")
    if length < 0x80:
        raise PublicKeyError("Non-minimal DER length")
    return length, offset + count


def _read_tlv(data: bytes, offset: int, tag: int) -> tuple[bytes, int]:
    if offset >= len(data) or data[offset] != tag:
        raise PublicKeyError(f"Expected DER tag 0x{tag:02x}")
    offset += 1
    length, offset = _read_length(data, offset)
    end = offset + length
    if end > len(data):
        raise PublicKeyError("Truncated DER value")
    return data[offset:end], end


def _read_integer(data: bytes, offset: int) -> tuple[int, int]:
    value, offset = _read_tlv(data, offset, 0x02)
    if not value or value[0] & 0x80:
        raise PublicKeyError("Invalid RSA integer")
    number = int.from_bytes(value, "big")
    if number <= 0:
        raise PublicKeyError("Invalid RSA integer")
    return number, offset


def _parse_rsa_public_key(der: bytes) -> tuple[int, int]:
    sequence, end = _read_tlv(der, 0, 0x30)
    if end != len(der):
        raise PublicKeyError("Trailing data after RSA public key")
    modulus, offset = _read_integer(sequence, 0)
    exponent, offset = _read_integer(sequence, offset)
    if offset != len(sequence):
        raise PublicKeyError("Trailing data in RSA public key")
    return modulus, exponent


def _parse_spki(der: bytes) -> tuple[int, int]:
    sequence, end = _read_tlv(der, 0, 0x30)
    if end != len(der):
        raise PublicKeyError("Trailing data after public key info")
    algorithm, algorithm_end = _read_tlv(sequence, 0, 0x30)
    oid, oid_end = _read_tlv(algorithm, 0, 0x06)
    if oid != RSA_ENCRYPTION_OID:
        raise PublicKeyError("Public key is not rsaEncryption")
    if oid_end < len(algorithm):
        _read_tlv(algorithm, oid_end, 0x05)  # optional NULL parameters
    bit_string, key_start = _read_tlv(sequence, algorithm_end, 0x03)
    if key_start != len(sequence) or not bit_string or bit_string[0] != 0:
        raise PublicKeyError("Invalid RSA public key bit string")
    return _parse_rsa_public_key(bit_string[1:])


def load_public_key(pem: bytes) -> tuple[int, int]:
    """Return ``(modulus, exponent)`` from a PEM RSA public key."""
    try:
        text = pem.decode("ascii")
    except UnicodeDecodeError as exc:
        raise PublicKeyError("PEM public key is not ASCII") from exc
    for match in PEM_BLOCK.finditer(text):
        label = match.group(1)
        try:
            der = base64.b64decode(re.sub(r"\s+", "", match.group(2)), validate=True)
        except (binascii.Error, ValueError) as exc:
            raise PublicKeyError("Invalid PEM base64") from exc
        if label == "PUBLIC KEY":
            return _parse_spki(der)
        if label == "RSA PUBLIC KEY":
            return _parse_rsa_public_key(der)
    raise PublicKeyError("No supported RSA public key found in PEM")


def verify(metadata: bytes, signature: bytes, public_key_pem: bytes) -> bool:
    """Verify a detached SHA-256withRSA (PKCS#1 v1.5) signature."""
    try:
        modulus, exponent = load_public_key(public_key_pem)
        key_bytes = (modulus.bit_length() + 7) // 8
        encoded_digest = SHA256_DIGEST_INFO + hashlib.sha256(metadata).digest()
        padding_length = key_bytes - len(encoded_digest) - 3
        if len(signature) != key_bytes or padding_length < 8:
            return False
        representative = int.from_bytes(signature, "big")
        if representative >= modulus:
            return False
        encoded = pow(representative, exponent, modulus).to_bytes(key_bytes, "big")
        expected = b"\x00\x01" + b"\xff" * padding_length + b"\x00" + encoded_digest
        return hmac.compare_digest(encoded, expected)
    except (PublicKeyError, ValueError, TypeError):
        return False


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--metadata", required=True, type=Path,
                        help="Exact bytes of klyro-update.json")
    parser.add_argument("--signature", required=True, type=Path,
                        help="Detached RSA signature file")
    parser.add_argument("--public-key", required=True, type=Path,
                        help="PEM RSA public key (SPKI or PKCS#1)")
    args = parser.parse_args(argv)
    try:
        metadata = args.metadata.read_bytes()
        signature = args.signature.read_bytes()
        public_key = args.public_key.read_bytes()
    except OSError as exc:
        print(f"ERROR: cannot read input: {exc}", file=sys.stderr)
        return 2
    if not verify(metadata, signature, public_key):
        print("FAIL: update metadata signature is invalid", file=sys.stderr)
        return 1
    print("PASS: update metadata signature verified")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
