# Update metadata signing

Klyro verifies a detached RSA signature over the exact bytes of `klyro-update.json` before it trusts any version, branch, download URL or APK digest. The APK signing-certificate equality check remains in place; metadata signing is an additional, independent anchor.

## Trust model

- **Public key:** compiled into `KlyroUpdateSignature.kt` as an RSA-2048 SubjectPublicKeyInfo (DER, base64).
- **Private key:** an offline CI secret named `KLYRO_UPDATE_SIGNING_KEY_B64`, stored as base64 PEM. It is never committed, never packaged, and never written into release notes.
- **Signature asset:** `klyro-update.json.sig`, published beside `klyro-update.json` on every Preview and stable release.
- **Algorithm:** `SHA256withRSA` (PKCS#1 v1.5).
- **Failure mode:** a missing, truncated, or invalid signature rejects the whole update. The app does not fall back to unsigned metadata.

## What CI does

1. Writes `klyro-update.json`.
2. Decodes `KLYRO_UPDATE_SIGNING_KEY_B64` to a temporary PEM file with mode `0600`.
3. Runs `openssl dgst -sha256 -sign` over the metadata file.
4. Verifies the signature locally before uploading.
5. Publishes `klyro-update.json` and `klyro-update.json.sig` together.

If the secret is absent, publication must fail rather than ship unsigned metadata.

## Local key generation

The audited keypair was generated locally with:

```sh
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 \
  -out .local/klyro-update-signing-key.pem
chmod 600 .local/klyro-update-signing-key.pem
openssl rsa -in .local/klyro-update-signing-key.pem -pubout -outform DER \
  | base64 -w0
```

The public output is embedded in `KlyroUpdateSignature.kt`. The private key stays in `.local/`, which is gitignored.

## GitHub secret setup

```sh
base64 -w0 .local/klyro-update-signing-key.pem \
  | gh secret set KLYRO_UPDATE_SIGNING_KEY_B64 --repo ja3kies/Klyro-Shell
```

Never paste the private key into a PR, issue, release note, or chat.

## Manual verification

```sh
openssl dgst -sha256 -verify <(
  printf '%s' '<embedded-public-key-base64>' | base64 -d | openssl pkey -pubin -inform DER
) -signature klyro-update.json.sig klyro-update.json
```

The app-side verifier is covered by `KlyroUpdateSignatureTest`; the Python verifier used by CI is `tools/verify_update_metadata_signature.py`.

## Rotation

1. Generate a new keypair.
2. Add the new public key to a new app release. Old installations cannot trust metadata signed only by the new key, so publish a transitional release signed by the old key first.
3. After the transitional release has shipped, switch CI to the new private key.
4. Keep the old public key only as long as the transitional update window requires it.
5. Record the rotation in `docs/BRANCH_AND_RELEASE_POLICY.md`.

Do not reuse the APK signing key for update metadata. Separate keys limit the blast radius of a leak and make rotation possible without changing the Android package signer.
