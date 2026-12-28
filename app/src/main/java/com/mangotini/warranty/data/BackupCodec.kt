package com.mangotini.warranty.data

import com.mangotini.warranty.domain.Money
import com.mangotini.warranty.domain.ReminderPlan
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeParseException

class BackupException(message: String) : Exception(message)

data class BackupSettings(
    val remindersEnabled: Boolean,
    val reminderLeadDays: Int
)

data class BackupData(
    val items: List<WarrantyItem>,
    val settings: BackupSettings,
    val referencedPhotos: Set<String>
)

/** JSON half of a backup. It has no Android dependencies, so unit tests cover it. */
object BackupCodec {
    const val FORMAT = "warranty-keeper-backup"
    const val FORMAT_VERSION = 1
    const val MAX_ITEMS = 5000
    const val MAX_PHOTO_NAME_LENGTH = 80

    private val PHOTO_NAME = Regex("""^[A-Za-z0-9][A-Za-z0-9_-]{0,70}\.jpg$""")
    private val ITEM_ID = Regex("""^[A-Za-z0-9-]{1,64}$""")
    private val CURRENCY = Regex("""^[A-Z]{3}$""")

    fun isValidPhotoName(name: String): Boolean = PHOTO_NAME.matches(name)

    fun encode(items: List<WarrantyItem>, settings: BackupSettings, exportedAtEpochMs: Long): String {
        val root = JSONObject()
        root.put("format", FORMAT)
        root.put("formatVersion", FORMAT_VERSION)
        root.put("exportedAtEpochMs", exportedAtEpochMs)
        root.put(
            "settings",
            JSONObject()
                .put("remindersEnabled", settings.remindersEnabled)
                .put("reminderLeadDays", settings.reminderLeadDays)
        )
        val array = JSONArray()
        for (item in items) {
            array.put(
                JSONObject()
                    .put("id", item.id)
                    .put("name", item.name)
                    .put("shop", item.shop)
                    .put("purchaseDate", item.purchaseDate.toString())
                    .put("priceMinor", item.priceMinor ?: JSONObject.NULL)
                    .put("currencyCode", item.currencyCode)
                    .put("warrantyMonths", item.warrantyMonths)
                    .put("warrantyEndDate", item.endDate.toString())
                    .put("endDateEdited", item.endDateEdited)
                    .put("modelOrSerial", item.modelOrSerial ?: JSONObject.NULL)
                    .put("note", item.note ?: JSONObject.NULL)
                    .put("receiptPhoto", item.receiptPhoto ?: JSONObject.NULL)
                    .put("itemPhoto", item.itemPhoto ?: JSONObject.NULL)
                    .put("reminderSentAtEpochMillis", item.reminderSentAtEpochMillis ?: JSONObject.NULL)
                    .put("createdAtEpochMillis", item.createdAtEpochMillis)
                    .put("updatedAtEpochMillis", item.updatedAtEpochMillis)
            )
        }
        root.put("items", array)
        return root.toString(2)
    }

    fun decode(json: String): BackupData {
        try {
            val root = JSONObject(json)
            if (root.optString("format") != FORMAT) {
                fail("This is not a Warranty Keeper backup.")
            }
            if (root.optInt("formatVersion", -1) != FORMAT_VERSION) {
                fail("This backup was made by a newer version of Warranty Keeper.")
            }
            val settingsJson = root.optJSONObject("settings")
                ?: fail("This backup has no settings.")
            requiredBoolean(settingsJson, "remindersEnabled", "settings")
            val leadDays = requiredInt(settingsJson, "reminderLeadDays", "settings")
            if (leadDays !in ReminderPlan.ALLOWED_LEAD_DAYS) {
                fail("This backup has an invalid reminder lead time.")
            }
            val settings = BackupSettings(
                remindersEnabled = settingsJson.getBoolean("remindersEnabled"),
                reminderLeadDays = leadDays
            )
            val itemsJson = root.optJSONArray("items") ?: fail("This backup has no item list.")
            if (itemsJson.length() > MAX_ITEMS) fail("This backup has too many items.")

            val items = ArrayList<WarrantyItem>(itemsJson.length())
            val ids = HashSet<String>()
            val photos = LinkedHashSet<String>()

            for (index in 0 until itemsJson.length()) {
                val obj = itemsJson.optJSONObject(index)
                    ?: fail("This backup has a damaged item.")
                val where = "Item ${index + 1}"
                val id = requiredString(obj, "id", where, 64)
                if (!ITEM_ID.matches(id)) fail("$where has an invalid ID.")
                if (!ids.add(id)) fail("This backup has two items with the same ID.")
                val name = requiredString(obj, "name", where, 200)
                val shop = requiredString(obj, "shop", where, 200)
                val purchase = requiredDate(obj, "purchaseDate", where)
                val end = requiredDate(obj, "warrantyEndDate", where)
                if (end.isBefore(purchase)) fail("$where ends before its purchase date.")
                val months = requiredInt(obj, "warrantyMonths", where)
                if (months !in 1..600) fail("$where has an invalid warranty length.")
                requiredBoolean(obj, "endDateEdited", where)
                val currency = requiredString(obj, "currencyCode", where, 3)
                if (!CURRENCY.matches(currency) || !Money.isValidCurrencyCode(currency)) {
                    fail("$where has an invalid currency.")
                }
                val price = optionalLong(obj, "priceMinor", where, allowNull = true)?.also {
                    if (it < 0L) fail("$where has a negative price.")
                }
                val createdAt = requiredLong(obj, "createdAtEpochMillis", where)
                val updatedAt = requiredLong(obj, "updatedAtEpochMillis", where)
                if (createdAt < 0L || updatedAt < 0L) fail("$where has invalid timestamps.")
                val reminderSentAt = optionalLong(obj, "reminderSentAtEpochMillis", where, allowNull = true)
                if (reminderSentAt != null && reminderSentAt < 0L) fail("$where has an invalid reminder time.")
                val model = optionalString(obj, "modelOrSerial", where, 200)
                val note = optionalString(obj, "note", where, 5000)
                val receiptPhoto = optionalPhotoName(obj, "receiptPhoto", where, photos)
                val itemPhoto = optionalPhotoName(obj, "itemPhoto", where, photos)

                items += WarrantyItem(
                    id = id,
                    name = name,
                    shop = shop,
                    purchaseDateEpochDay = purchase.toEpochDay(),
                    priceMinor = price,
                    currencyCode = currency,
                    warrantyMonths = months,
                    warrantyEndEpochDay = end.toEpochDay(),
                    endDateEdited = obj.getBoolean("endDateEdited"),
                    modelOrSerial = model,
                    note = note,
                    receiptPhoto = receiptPhoto,
                    itemPhoto = itemPhoto,
                    reminderSentAtEpochMillis = reminderSentAt,
                    createdAtEpochMillis = createdAt,
                    updatedAtEpochMillis = updatedAt
                )
            }
            return BackupData(items, settings, photos)
        } catch (error: BackupException) {
            throw error
        } catch (error: JSONException) {
            throw BackupException("This backup file is damaged or not a Warranty Keeper backup.")
        }
    }

    private fun fail(message: String): Nothing = throw BackupException(message)

    private fun requiredString(obj: JSONObject, key: String, where: String, max: Int): String {
        if (obj.isNull(key)) fail("$where is missing $key.")
        val value = obj.get(key)
        if (value !is String) fail("$where has an invalid $key.")
        val clean = value.trim()
        if (clean.isEmpty() || clean.length > max) fail("$where has an invalid $key.")
        return clean
    }

    private fun optionalString(obj: JSONObject, key: String, where: String, max: Int): String? {
        if (obj.isNull(key)) return null
        val value = obj.get(key)
        if (value !is String) fail("$where has an invalid $key.")
        val clean = value.trim()
        if (clean.length > max) fail("$where has an invalid $key.")
        return clean.ifEmpty { null }
    }

    private fun requiredBoolean(obj: JSONObject, key: String, where: String): Boolean {
        if (!obj.has(key) || obj.isNull(key)) fail("$where is missing $key.")
        val value = obj.get(key)
        if (value !is Boolean) fail("$where has an invalid $key.")
        return value
    }

    private fun requiredInt(obj: JSONObject, key: String, where: String): Int {
        val value = requiredLong(obj, key, where)
        if (value !in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()) fail("$where has an invalid $key.")
        return value.toInt()
    }

    private fun requiredLong(obj: JSONObject, key: String, where: String): Long =
        optionalLong(obj, key, where, allowNull = false)
            ?: fail("$where is missing $key.")

    private fun optionalLong(obj: JSONObject, key: String, where: String, allowNull: Boolean): Long? {
        if (!obj.has(key) || obj.isNull(key)) {
            if (allowNull) return null
            fail("$where is missing $key.")
        }
        val value = obj.get(key)
        if (value !is Number) fail("$where has an invalid $key.")
        val asDouble = value.toDouble()
        val asLong = value.toLong()
        if (asDouble != asLong.toDouble()) fail("$where has an invalid $key.")
        return asLong
    }

    private fun requiredDate(obj: JSONObject, key: String, where: String): LocalDate {
        val raw = requiredString(obj, key, where, 10)
        return try {
            LocalDate.parse(raw)
        } catch (error: DateTimeParseException) {
            fail("$where has an invalid $key.")
        }
    }

    private fun optionalPhotoName(
        obj: JSONObject,
        key: String,
        where: String,
        photos: MutableSet<String>
    ): String? {
        val name = optionalString(obj, key, where, MAX_PHOTO_NAME_LENGTH) ?: return null
        if (!isValidPhotoName(name)) fail("$where has an invalid photo name.")
        photos += name
        return name
    }
}
