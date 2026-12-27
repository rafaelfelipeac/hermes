package com.rafaelfelipeac.hermes.core.database

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.security.MessageDigest

private const val EMPTY_SEPARATOR = ""

class ReleasedSchemaTest {
    @Test
    fun releasedSchemasMatchVersion1_14_0() {
        val directory = File("schemas/com.rafaelfelipeac.hermes.core.database.HermesDatabase")
        val expected =
            mapOf(
                "1.json" to "ee4b8d810628a2a7df8797883763358468c8ce6c89b3393f346f9c4614dea19b",
                "2.json" to "037e6683f8121fe912b3b4e4197a938b14ea85bed89c7cd004e7ca8e586cd525",
                "3.json" to "ff9d38f2656d6fcf1aa1563d2b7df93e5b172f6ef9038a2e945ada5360584b65",
                "4.json" to "b1bf381c0cd618366d4ef3df7a6f54866889c2ed2e7537e7e84e3256a8288058",
                "5.json" to "d1575abeea7c49311aa97e55e89bbe2c8cbdcedfc6771a76a45367a9b4ce5172",
                "6.json" to "2e24f48a606a5f6adc09293a6293749d87c896c09c8f4533faff66cd0a3a2260",
                "7.json" to "75ed0453fff7c4cf82cab495e7e63ce3dd572084745235388d3ad1eaab1dd3af",
            )

        expected.forEach { (name, digest) ->
            val snapshot = directory.resolve(name)
            val bytes = MessageDigest.getInstance("SHA-256").digest(snapshot.readBytes())
            assertEquals(snapshot.path, digest, bytes.joinToString(EMPTY_SEPARATOR) { "%02x".format(it) })
        }
    }
}
