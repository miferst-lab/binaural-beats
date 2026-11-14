package com.miferstlab.binauralbeats.i18n

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** Checks res/values-* translations against the English default (values/). Runs on the JVM, no device. */
class TranslationsTest {

    private val res: File = listOf(File("src/main/res"), File("app/src/main/res")).first { it.isDirectory }

    private val locales = listOf("pl", "de", "es", "fr", "it", "pt", "uk")

    private data class Entry(val texts: Map<String, String>, val translatable: Boolean)

    private fun load(dir: String): Map<String, Entry> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(File(res, "$dir/strings.xml"))
        val out = linkedMapOf<String, Entry>()
        val strings = doc.getElementsByTagName("string")
        for (i in 0 until strings.length) {
            val e = strings.item(i) as Element
            out[e.getAttribute("name")] = Entry(mapOf("" to e.textContent), e.getAttribute("translatable") != "false")
        }
        val plurals = doc.getElementsByTagName("plurals")
        for (i in 0 until plurals.length) {
            val e = plurals.item(i) as Element
            val items = e.getElementsByTagName("item")
            val m = (0 until items.length).associate {
                val it2 = items.item(it) as Element
                it2.getAttribute("quantity") to it2.textContent
            }
            out[e.getAttribute("name")] = Entry(m, true)
        }
        return out
    }

    private fun args(s: String) = Regex("%\\d\\$[sd]").findAll(s).map { it.value }.sorted().toList()

    @Test
    fun everyLocaleTranslatesEveryStringWithSameArguments() {
        val en = load("values").filterValues { it.translatable }
        for (loc in locales) {
            val tr = load("values-$loc")
            assertEquals("missing/extra keys in $loc", en.keys, tr.keys)
            for ((key, entry) in en) {
                val enArgs = entry.texts.values.flatMap(::args).toSet()
                for ((q, text) in tr.getValue(key).texts) {
                    assertTrue("$loc/$key[$q] is blank", text.isNotBlank())
                    assertEquals("$loc/$key[$q] format args", enArgs, args(text).toSet())
                }
            }
        }
    }

    @Test
    fun pluralsCoverLanguageCategories() {
        val required = mapOf(
            "pl" to setOf("one", "few", "many", "other"),
            "uk" to setOf("one", "few", "many", "other"),
            "de" to setOf("one", "other"),
            "es" to setOf("one", "other"),
            "fr" to setOf("one", "other"),
            "it" to setOf("one", "other"),
            "pt" to setOf("one", "other")
        )
        for ((loc, cats) in required) {
            val q = load("values-$loc").getValue("trial_days_remaining").texts.keys
            assertTrue("$loc plural categories $q", q.containsAll(cats))
        }
    }

    @Test
    fun localeConfigListsExactlyTheShippedLanguages() {
        val xml = File(res, "xml/locales_config.xml").readText()
        val listed = Regex("android:name=\"([a-zA-Z-]+)\"").findAll(xml).map { it.groupValues[1] }.toSet()
        assertEquals(setOf("en") + locales, listed)
    }

    @Test
    fun polishTextsUnchanged() {
        val pl = load("values-pl")
        assertEquals("Głośność", pl.getValue("volume").texts[""])
        assertEquals("Okres próbny: został %1\$d dzień", pl.getValue("trial_days_remaining").texts["one"])
    }
}
