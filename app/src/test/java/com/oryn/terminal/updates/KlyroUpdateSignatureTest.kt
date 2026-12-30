package com.oryn.terminal.updates

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class KlyroUpdateSignatureTest {
    private val metadata = """{"packageName":"com.klyro.shell","versionCode":1,"versionName":"1.0.0","apkSha256":"0000000000000000000000000000000000000000000000000000000000000000"}"""
        .toByteArray(Charsets.UTF_8)

    private val validSignature = Base64.getDecoder().decode(
        "L8F3Kiv9oe7jfSyyKJ5kGk7g4zI0JXZQgwAywXtDOEj+8FKhLUT8EnlyWbVvjKFjRX0kJu8YGov6AaXycRrLnY0FIJ0MjoCPBRAfzlKMobjyk8ZG4DSVeM+sp9DYjNH2zH1ZN/ZqnH8etqp2mNBvYaJjeStRVKdh9jl9/Vsi8bb/fntJ/EFKNkHb6WtCthWOPgcnFNtvMF7/iL+eTT1hOXW29JSJm8HeTZFaqYhUt/n9CYeUFb1nflaPr66vtJUE55TlOd+u9koqhueKk5d0/GK9DroZk3Ey309SUM9PxK6ZTy8yfOuXM2SIyHPoR5SGnLfZnqJapxZo7KzHh5hW4w=="
    )

    @Test fun acceptsSignatureOverExactPublishedBytes() {
        assertTrue(KlyroUpdateSignature.verify(metadata, validSignature))
    }

    @Test fun rejectsAnyTamperedMetadataByte() {
        val tampered = metadata.copyOf()
        tampered[tampered.size - 2] = '1'.code.toByte()
        assertFalse(KlyroUpdateSignature.verify(tampered, validSignature))
    }

    @Test fun rejectsEmptyOrOversizedSignature() {
        assertFalse(KlyroUpdateSignature.verify(metadata, ByteArray(0)))
        assertFalse(KlyroUpdateSignature.verify(metadata, ByteArray(1025)))
    }
}
