package com.mangotini.warranty

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mangotini.warranty.data.WarrantyDatabase
import com.mangotini.warranty.data.WarrantyItem
import com.mangotini.warranty.notifications.ReminderScheduler
import com.mangotini.warranty.photo.PhotoHandler
import com.mangotini.warranty.photo.PhotoOutcome
import com.mangotini.warranty.photo.PhotoStore
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate

private class FakeReminderScheduler : ReminderScheduler {
    val scheduled = ArrayList<String>()
    val cancelled = ArrayList<String>()
    override suspend fun scheduleFor(item: WarrantyItem) {
        scheduled += item.id
    }

    override suspend fun cancel(itemId: String) {
        cancelled += itemId
    }

    override suspend fun reconcileAll() = Unit
    override suspend fun cancelAll() = Unit
}

private class FakePhotoHandler(private val photoStore: PhotoStore) : PhotoHandler {
    override fun takePhoto(onResult: (PhotoOutcome) -> Unit) {
        onResult(PhotoOutcome.Saved(photoStore.saveSample()))
    }

    override fun pickPhoto(onResult: (PhotoOutcome) -> Unit) {
        onResult(PhotoOutcome.Saved(photoStore.saveSample()))
    }
}

@RunWith(AndroidJUnit4::class)
class AppFlowTest {
    @get:Rule
    val composeRule = createEmptyComposeRule()

    private lateinit var context: Context
    private lateinit var container: AppContainer
    private lateinit var photoStore: PhotoStore
    private lateinit var scenario: ActivityScenario<MainActivity>

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        val database = Room.inMemoryDatabaseBuilder(context, WarrantyDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        photoStore = PhotoStore(context)
        photoStore.deleteAll()
        container = AppContainer(
            context = context,
            database = database,
            photoStore = photoStore,
            schedulerOverride = FakeReminderScheduler(),
            photoHandlerOverride = { FakePhotoHandler(photoStore) }
        )
        AppGraph.container = container
        runBlocking {
            container.settingsRepository.setRemindersEnabled(true)
            container.settingsRepository.setReminderLeadDays(30)
            container.settingsRepository.setNotificationPromptShown()
            seed("laptop", "Laptop", LocalDate.now().plusDays(10))
            seed("fridge", "Fridge", LocalDate.now().plusDays(60))
            seed("old-toaster", "Old toaster", LocalDate.now().minusDays(1))
        }
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @After
    fun tearDown() {
        if (::scenario.isInitialized) scenario.close()
        if (::container.isInitialized) container.database.close()
        if (::photoStore.isInitialized) photoStore.deleteAll()
    }

    @Test
    fun addEditBackupAndDeleteJourney() {
        // In warranty tab is sorted by end date, soonest first. Expired tab has the old item.
        waitForText("Laptop")
        composeRule.onNodeWithText("Laptop").assertIsDisplayed()
        composeRule.onNodeWithText("Fridge").assertIsDisplayed()
        composeRule.onNodeWithText("Old toaster").assertDoesNotExist()

        composeRule.onNodeWithText("Expired", substring = true).performClick()
        waitForText("Old toaster")
        composeRule.onNodeWithText("Old toaster").assertIsDisplayed()
        composeRule.onNodeWithText("Laptop").assertDoesNotExist()

        composeRule.onNodeWithText("In warranty", substring = true).performClick()
        waitForText("Laptop")

        // Add an item with a receipt photo.
        composeRule.onNodeWithContentDescription("Add item").performClick()
        waitForTag("nameField")
        composeRule.onNodeWithTag("nameField").performTextInput("Washing machine")
        composeRule.onNodeWithTag("shopField").performTextInput("Currys")
        composeRule.onNodeWithTag("monthsField").performTextInput("24")
        composeRule.onNodeWithTag("priceField").performTextInput("499.99")
        composeRule.onNodeWithTag("takeReceiptPhoto").performScrollTo().performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("receiptPhotoImage").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("saveItemButton").performClick()
        waitForText("Washing machine")

        // Open detail, check fields and photo, then edit the name.
        composeRule.onNodeWithText("Washing machine").performClick()
        waitForText("Shop or seller")
        composeRule.onNodeWithText("Currys").assertIsDisplayed()
        composeRule.onNodeWithText("24 months").assertIsDisplayed()
        composeRule.onNodeWithTag("detailReceiptPhoto").assertExists()
        composeRule.onNodeWithContentDescription("Edit item").performClick()
        waitForTag("nameField")
        composeRule.onNodeWithTag("nameField").performTextClearance()
        composeRule.onNodeWithTag("nameField").performTextInput("Washing machine 2")
        composeRule.onNodeWithTag("saveItemButton").performClick()
        waitForText("Washing machine 2")

        // Export a zip with the photo, delete the item in the UI, then restore from the zip.
        val backupFile = File(context.cacheDir, "journey-backup.zip")
        runBlocking {
            backupFile.outputStream().use { container.backupService.exportTo(it) }
        }
        composeRule.onNodeWithContentDescription("Delete item").performClick()
        composeRule.onNodeWithText("Delete").performClick()
        waitForText("Laptop")
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Washing machine 2").fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNodeWithText("Washing machine 2").assertDoesNotExist()

        val session = runBlocking {
            backupFile.inputStream().use { container.backupService.prepareImport(it) }
        }
        assertEquals(4, session.itemCount)
        assertEquals(1, session.photoCount)
        runBlocking { container.backupService.commitImport(session) }
        waitForText("Washing machine 2")
        composeRule.onNodeWithText("Washing machine 2").performClick()
        waitForTag("detailReceiptPhoto")
        composeRule.onNodeWithTag("detailReceiptPhoto").assertExists()
    }

    private fun seed(id: String, name: String, endDate: LocalDate) {
        runBlocking {
            container.repository.save(
                WarrantyItem(
                    id = id,
                    name = name,
                    shop = "Test shop",
                    purchaseDateEpochDay = LocalDate.now().minusDays(200).toEpochDay(),
                    priceMinor = null,
                    currencyCode = "GBP",
                    warrantyMonths = 12,
                    warrantyEndEpochDay = endDate.toEpochDay(),
                    endDateEdited = false,
                    modelOrSerial = null,
                    note = null,
                    receiptPhoto = null,
                    itemPhoto = null,
                    reminderSentAtEpochMillis = null,
                    createdAtEpochMillis = 1L,
                    updatedAtEpochMillis = 1L
                )
            )
        }
    }

    private fun waitForText(text: String) {
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun waitForTag(tag: String) {
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
