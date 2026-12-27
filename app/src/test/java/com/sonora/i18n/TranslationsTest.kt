package com.sonora.i18n

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Every translation has every English string, with the same placeholders
 * (%1$s, %d...), and every plural has its "other" form. Catches a missing
 * or broken translation before it shows up as English, or crashes.
 */
class TranslationsTest {
    private val res = listOf(File("src/main/res"), File("app/src/main/res")).first { it.isDirectory }
    private val placeholder = Regex("%(\\d+\\$)?[-+ 0#,(]*\\d*(\\.\\d+)?[sdfxc%]")

    private fun load(dir: String): Map<String, String> {
        val file = File(res, "$dir/strings.xml")
        if (!file.exists()) return emptyMap()
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val out = LinkedHashMap<String, String>()
        val strings = doc.getElementsByTagName("string")
        for (i in 0 until strings.length) {
            val e = strings.item(i) as Element
            if (e.getAttribute("translatable") == "false") continue
            out[e.getAttribute("name")] = e.textContent
        }
        val plurals = doc.getElementsByTagName("plurals")
        for (i in 0 until plurals.length) {
            val e = plurals.item(i) as Element
            val items = e.getElementsByTagName("item")
            for (j in 0 until items.length) {
                val item = items.item(j) as Element
                out["${e.getAttribute("name")}#${item.getAttribute("quantity")}"] = item.textContent
            }
        }
        return out
    }

    private fun marks(text: String) = placeholder.findAll(text).map { it.value }.filter { it != "%%" }.sorted().toList()

    @Test fun everyLanguageIsComplete() {
        val english = load("values")
        assertTrue(english.isNotEmpty())
        for (lang in Strings.LANGUAGES - "en") {
            val other = load("values-$lang")
            val missing = english.keys.filter { key ->
                val base = key.substringBefore('#')
                // Plural quantities differ between languages; "other" is the one every language has.
                if ('#' in key) key.endsWith("#other") && "$base#other" !in other else key !in other
            }
            assertEquals("values-$lang is missing $missing", emptyList<String>(), missing)
            for ((key, text) in other) {
                val en = english[key] ?: english["${key.substringBefore('#')}#other"] ?: continue
                assertEquals("values-$lang/$key placeholders", marks(en), marks(text))
            }
        }
    }
}
