package com.simpsonsstore.shared

import com.simpsonsstore.shared.api.ApiJson
import com.simpsonsstore.shared.model.DesignRequest
import com.simpsonsstore.shared.model.LayerRequest
import com.simpsonsstore.shared.model.OrderResponse
import com.simpsonsstore.shared.util.formatMoney
import com.simpsonsstore.shared.util.parseMoney
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SharedTest {
    @Test
    fun formatsMoney() {
        assertEquals("R249.00", formatMoney(249.0))
        assertEquals("R5.05", formatMoney(5.05))
        assertEquals("-R1.50", formatMoney(-1.5))
    }

    @Test
    fun parsesMoney() {
        assertEquals(249.5, parseMoney("249,50"))
        assertNull(parseMoney("abc"))
        assertNull(parseMoney("-3"))
    }

    @Test
    fun decodesAServerOrderIgnoringUnknownFields() {
        val json = """
            {"id":7,"status":"PAID","total":538.00,"shippingName":"A","shippingAddress":"B","shippingPhone":"0123456",
             "createdAt":"2026-10-20T08:00:00Z","customerEmail":null,"somethingNew":1,
             "items":[{"id":1,"productName":"Tee","sku":"TEE-SUN-M","sizeLabel":"M","colorName":"Sunshine Yellow",
                       "quantity":2,"unitPrice":269.00,"lineTotal":538.00,"design":null}]}
        """.trimIndent()
        val order = ApiJson.decodeFromString<OrderResponse>(json)
        assertEquals(538.0, order.total)
        assertEquals(2, order.items.single().quantity)
    }

    @Test
    fun sendsDefaultsLikeRotationAndOmitsNulls() {
        val req = DesignRequest(1, 2, "d", layers = listOf(LayerRequest(3, "TEXT", textContent = "Hi", fontName = "Fredoka", colorHex = "#000000", x = 0.1, y = 0.1, width = 0.5, height = 0.2)))
        val text = ApiJson.encodeToString(req)
        assertTrue("\"rotation\":0.0" in text)
        assertTrue("assetId" !in text)
    }
}
