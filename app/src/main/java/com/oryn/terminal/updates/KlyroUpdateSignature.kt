package com.oryn.terminal.updates

import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

/**
 * Verifies the detached signature over every byte of `klyro-update.json`.
 *
 * The key is an RSA-2048 SubjectPublicKeyInfo in DER, encoded as base64. It is
 * deliberately compiled into the app: a successful update must not depend on a
 * second network trust anchor. The matching private key is an offline CI secret
 * and is never present in the repository or the APK.
 */
internal object KlyroUpdateSignature {
    private const val PUBLIC_KEY_BASE64 =
        "MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAovvoQDZDQ2wdF5C3AI0NNf84vzecWiS97RhpPmIilr+U840nDkz1o3hK6vYmJTM8vQ2ZyYyNtKnxQihc9+aoVco7tET9zfRxsD4Ux0U2ge5RhYpFSf6ne8hdlzd6pE93UiSt68Yuvek5SvUprcoKksAApPjfxG9RRoXhex5f2lvT3uQ+bCfeykbu1lDXvLBBzGC679HpGOtrxHQbWyIYdZiw0wr0gFXfNYfqkcccXWaEiHq+ctAqjUQ5ZUYua4bpkdOFmYbltX4h7/hw6s2JKkE5cx3qLGG/xxg1ND3jPVrb9pdQP3LuLKu/p62kQjcBVniYiiLQrm8EqVDaEHL9QwIDAQAB"

    fun verify(metadata: ByteArray, signature: ByteArray): Boolean = try {
        if (metadata.isEmpty() || signature.isEmpty() || signature.size > MAX_SIGNATURE_BYTES) return false
        val key = KeyFactory.getInstance("RSA").generatePublic(
            X509EncodedKeySpec(Base64.getDecoder().decode(PUBLIC_KEY_BASE64))
        )
        val verifier = Signature.getInstance("SHA256withRSA")
        verifier.initVerify(key)
        verifier.update(metadata)
        verifier.verify(signature)
    } catch (_: Exception) {
        false
    }

    private const val MAX_SIGNATURE_BYTES = 1024
}
