package com.novel.book.app.engine.extensions

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NovelBookConfigDiscoveryTest {
    private val json = Json { isLenient = true }

    @Test fun normalizeAcceptsItemsWrapperArrayAndMapForms() {
        val wrapped = NovelBookConfigDiscovery.normalize(json.parseToJsonElement(
            """{"items":[{"key":"email","title":"Email"},{"key":"password","type":"password"}]}"""))
        assertEquals(listOf("email", "password"), wrapped.map { it.key })
        assertEquals("password", wrapped[1].format)

        val array = NovelBookConfigDiscovery.normalize(json.parseToJsonElement(
            """[{"title":"Tài khoản","items":[{"key":"email"}]},{"key":"domain","default":"https://a.b"}]"""))
        assertEquals(setOf("email", "domain"), array.map { it.key }.toSet())

        val map = NovelBookConfigDiscovery.normalize(json.parseToJsonElement(
            """{"email":{"title":"Email"},"DOMAIN":"https://x.y"}"""))
        assertTrue(map.any { it.key == "email" } && map.any { it.key == "DOMAIN" })
    }
}
