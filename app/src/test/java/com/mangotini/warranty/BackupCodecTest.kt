package com.mangotini.warranty

import com.mangotini.warranty.data.BackupCodec
import com.mangotini.warranty.data.BackupException
import com.mangotini.warranty.data.BackupSettings
import com.mangotini.warranty.data.WarrantyItem
import com.mangotini.warranty.domain.Changelog
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.time.LocalDate

class BackupCodecTest {
    private val item = WarrantyItem(
        id = "11111111-2222-3333-4444-555555555555",
        name = "Oven",
        shop = "Currys",
        purchaseDateEpochDay = LocalDate.of(2026, 1, 31).toEpochDay(),
        priceMinor = 49999L,
        currencyCode = "GBP",
        warrantyMonths = 24,
        warrantyEndEpochDay = LocalDate.of(2028, 1, 31).toEpochDay(),
        endDateEdited = true,
        modelOrSerial = "ABC-123",
        note = "Keep the receipt.",
        receiptPhoto = "11111111-2222-3333-4444-555555555555.jpg",
        itemPhoto = null,
        reminderSentAtEpochMillis = 123456789L,
        createdAtEpochMillis = 1000L,
        updatedAtEpochMillis = 2000L
    )

    @Test
    fun roundTripKeepsEveryField() {
        val json = BackupCodec.encode(
            listOf(item),
            BackupSettings(remindersEnabled = true, reminderLeadDays = 14),
            987654321L
        )
        val data = BackupCodec.decode(json)
        assertEquals(1, data.items.size)
        assertEquals(item, data.items.first())
        assertEquals(14, data.settings.reminderLeadDays)
        assertTrue(data.settings.remindersEnabled)
        assertEquals(setOf(item.receiptPhoto!!), data.referencedPhotos)
    }

    @Test
    fun encodedJsonIsReadableAndVersioned() {
        val root = JSONObject(BackupCodec.encode(emptyList(), BackupSettings(false, 7), 5L))
        assertEquals("warranty-keeper-backup", root.getString("format"))
        assertEquals(1, root.getInt("formatVersion"))
        assertEquals(0, root.getJSONArray("items").length())
        assertFalse(root.getJSONObject("settings").getBoolean("remindersEnabled"))
        assertEquals(7, root.getJSONObject("settings").getInt("reminderLeadDays"))
    }

    @Test
    fun rejectsUnknownFormatVersion() {
        val root = JSONObject(BackupCodec.encode(emptyList(), BackupSettings(true, 30), 5L))
        root.put("formatVersion", 99)
        assertRejects(root.toString(), "newer version")
    }

    @Test
    fun rejectsWrongFormatAndDamagedJson() {
        assertRejects("""{"format":"other","formatVersion":1}""", "not a Warranty Keeper")
        assertRejects("{broken", "damaged")
    }

    @Test
    fun rejectsUnsafePhotoNamesAndTraversal() {
        val root = JSONObject(backupJson())
        root.getJSONArray("items").getJSONObject(0).put("receiptPhoto", "../secret.jpg")
        assertRejects(root.toString(), "photo name")
        root.getJSONArray("items").getJSONObject(0).put("receiptPhoto", "folder/receipt.jpg")
        assertRejects(root.toString(), "photo name")
        root.getJSONArray("items").getJSONObject(0).put("receiptPhoto", "receipt.png")
        assertRejects(root.toString(), "photo name")
    }

    @Test
    fun rejectsEndBeforePurchaseAndBadMonths() {
        val root = JSONObject(backupJson())
        root.getJSONArray("items").getJSONObject(0).put("warrantyEndDate", "2025-12-31")
        assertRejects(root.toString(), "ends before")
        val second = JSONObject(backupJson())
        second.getJSONArray("items").getJSONObject(0).put("warrantyMonths", 0)
        assertRejects(second.toString(), "warranty length")
    }

    @Test
    fun rejectsDuplicateIdsAndNegativePrice() {
        val root = JSONObject(backupJson())
        val items = root.getJSONArray("items")
        items.put(items.getJSONObject(0))
        assertRejects(root.toString(), "same ID")
        val negative = JSONObject(backupJson())
        negative.getJSONArray("items").getJSONObject(0).put("priceMinor", -1)
        assertRejects(negative.toString(), "negative price")
    }

    @Test
    fun nullOptionalFieldsStayNull() {
        val item = item.copy(priceMinor = null, modelOrSerial = null, note = null, receiptPhoto = null, itemPhoto = null)
        val data = BackupCodec.decode(BackupCodec.encode(listOf(item), BackupSettings(true, 30), 1L))
        assertNull(data.items.first().priceMinor)
        assertNull(data.items.first().receiptPhoto)
        assertTrue(data.referencedPhotos.isEmpty())
    }

    @Test
    fun changelogParserReadsNewestFirstSections() {
        val markdown = """
            # Changelog

            ## 2.0.0 — 2027-01-01

            Big release.
            - New thing.
            - Another thing.

            ## 1.0.0 — 2026-12-28

            First release.
            - Start.
        """.trimIndent()
        val sections = Changelog.parse(markdown)
        assertEquals(2, sections.size)
        assertEquals("2.0.0 — 2027-01-01", sections[0].heading)
        assertTrue(sections[0].lines.contains("- New thing."))
        assertEquals("1.0.0 — 2026-12-28", sections[1].heading)
    }

    private fun backupJson(): String = BackupCodec.encode(listOf(item), BackupSettings(true, 30), 1L)

    private fun assertRejects(json: String, part: String) {
        try {
            BackupCodec.decode(json)
            fail("Expected BackupException containing '$part'")
        } catch (error: BackupException) {
            assertTrue(error.message.orEmpty().contains(part, ignoreCase = true))
        }
    }
}
