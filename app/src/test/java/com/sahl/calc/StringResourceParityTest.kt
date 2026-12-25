package com.sahl.calc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class StringResourceParityTest {

    private fun parseStrings(file: File): Map<String, String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("string")
        val map = linkedMapOf<String, String>()
        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as Element
            map[el.getAttribute("name")] = el.textContent
        }
        return map
    }

    private fun placeholders(value: String): List<String> =
        Regex("%\\d+\\$[sd]").findAll(value).map { it.value }.sorted().toList()

    @Test fun englishAndArabicStringsMatchKeysAndPlaceholders() {
        val enFile = File("src/main/res/values/strings.xml").let {
            if (it.exists()) it else File("app/src/main/res/values/strings.xml")
        }
        val arFile = File("src/main/res/values-ar/strings.xml").let {
            if (it.exists()) it else File("app/src/main/res/values-ar/strings.xml")
        }
        val en = parseStrings(enFile)
        val ar = parseStrings(arFile)

        assertTrue("English strings must not be empty", en.isNotEmpty())
        assertEquals("Missing Arabic keys: ${en.keys - ar.keys}", emptySet<String>(), en.keys - ar.keys)
        assertEquals("Extra Arabic keys: ${ar.keys - en.keys}", emptySet<String>(), ar.keys - en.keys)

        en.forEach { (key, enVal) ->
            val arVal = ar.getValue(key)
            assertTrue("Arabic string '$key' must not be blank", arVal.isNotBlank())
            assertEquals("Format placeholders mismatch for '$key'", placeholders(enVal), placeholders(arVal))
        }
    }
}
