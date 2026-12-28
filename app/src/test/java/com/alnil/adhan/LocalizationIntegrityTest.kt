package com.alnil.adhan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Verifies that all 12 localized strings.xml files share the exact same resource keys,
 * matching format placeholders (%1$s, %1$d, etc.), and concise 1-word bottom-nav labels.
 */
class LocalizationIntegrityTest {

    private val expectedLocaleFolders = listOf(
        "values",      // English (default, LTR)
        "values-ar",   // Arabic (RTL)
        "values-fr",   // French (LTR)
        "values-es",   // Spanish (LTR)
        "values-de",   // German (LTR)
        "values-tr",   // Turkish (LTR)
        "values-in",   // Indonesian (LTR)
        "values-ms",   // Malay (LTR)
        "values-ur",   // Urdu (RTL)
        "values-fa",   // Persian (RTL)
        "values-ru",   // Russian (LTR)
        "values-bn"    // Bengali (LTR)
    )

    private val navKeys = listOf("nav_prayers", "nav_qibla", "nav_audio", "nav_settings")
    private val placeholderRegex = Regex("""%(?:\d+\$)?[-#+ 0,(]*\d*(?:\.\d+)?[a-zA-Z]""")

    private fun resolveResDir(): File {
        val candidates = listOf(
            File("src/main/res"),
            File("app/src/main/res")
        )
        return candidates.firstOrNull { it.isDirectory }
            ?: error("Could not locate app/src/main/res from working dir ${File("").absolutePath}")
    }

    private fun parseStringsXml(file: File): Map<String, String> {
        val factory = DocumentBuilderFactory.newInstance()
        val builder = factory.newDocumentBuilder()
        val doc = builder.parse(file)
        doc.documentElement.normalize()

        val nodes = doc.getElementsByTagName("string")
        val map = linkedMapOf<String, String>()
        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as Element
            val key = el.getAttribute("name")
            assertFalse("Duplicate string key '$key' in ${file.path}", map.containsKey(key))
            map[key] = el.textContent
        }
        return map
    }

    private fun extractPlaceholders(value: String): List<String> =
        placeholderRegex.findAll(value).map { it.value }.sorted().toList()

    @Test
    fun resourcesPropertiesSetsEnglishUnqualifiedLocale() {
        val resDir = resolveResDir()
        val propsFile = File(resDir, "resources.properties")
        assertTrue("Expected resources.properties to exist", propsFile.isFile)
        val content = propsFile.readText()
        assertTrue(
            "Expected unqualifiedResLocale=en in resources.properties",
            content.lines().any { it.trim() == "unqualifiedResLocale=en" }
        )
    }

    @Test
    fun all12LocaleFilesExistAndMatchDefaultKeysAndPlaceholders() {
        val resDir = resolveResDir()
        val defaultFile = File(resDir, "values/strings.xml")
        assertTrue("Missing default values/strings.xml", defaultFile.isFile)

        val defaultStrings = parseStringsXml(defaultFile)
        assertTrue("Default strings.xml should not be empty", defaultStrings.size >= 80)

        for (folder in expectedLocaleFolders) {
            val file = File(resDir, "$folder/strings.xml")
            assertTrue("Missing localized file: $folder/strings.xml", file.isFile)

            val localized = parseStringsXml(file)

            val missingKeys = defaultStrings.keys - localized.keys
            val extraKeys = localized.keys - defaultStrings.keys
            assertTrue(
                "Missing keys in $folder/strings.xml: $missingKeys",
                missingKeys.isEmpty()
            )
            assertTrue(
                "Extra/stale keys in $folder/strings.xml: $extraKeys",
                extraKeys.isEmpty()
            )

            for ((key, defaultValue) in defaultStrings) {
                val locValue = localized[key].orEmpty()
                assertTrue(
                    "Blank translation for '$key' in $folder/strings.xml",
                    locValue.isNotBlank()
                )
                assertEquals(
                    "Format placeholders mismatch for '$key' in $folder/strings.xml",
                    extractPlaceholders(defaultValue),
                    extractPlaceholders(locValue)
                )
            }

            // Ensure all 4 bottom-navigation tab labels are concise single words (no whitespace)
            for (navKey in navKeys) {
                val navLabel = localized[navKey].orEmpty().trim()
                assertFalse(
                    "Bottom nav label '$navKey'='$navLabel' in $folder/strings.xml should be a single word",
                    navLabel.any { it.isWhitespace() }
                )
            }
        }
    }
}
