package com.dipti.ariwall

import com.dipti.ariwall.data.local.RotationHistoryEntity
import com.dipti.ariwall.data.local.TasteDao
import com.dipti.ariwall.data.local.TasteWeightEntity
import com.dipti.ariwall.data.sync.RotationQueue
import com.dipti.ariwall.data.taste.TasteRepository
import com.dipti.ariwall.domain.model.RotationSchedule
import com.dipti.ariwall.domain.taste.TasteFeatures
import com.dipti.ariwall.domain.taste.TasteProfile
import com.dipti.ariwall.domain.taste.TasteSignal
import com.dipti.ariwall.domain.taste.TastefulPicker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import kotlin.random.Random

class TasteAndRotationTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val minute = 60_000L
    private val day = 24 * 60 * minute
    private var now = 1_000L * day
    private var learning = true
    private val dao = FakeTasteDao()
    private val taste = TasteRepository(dao, { learning }, { now })

    private val darkBlue = wallpaper("darkBlue", darkness = 0.9f, color = "#1030c0")
    private val brightRed = wallpaper("brightRed", darkness = 0.05f, color = "#e02020")

    // ---- schedule

    @Test
    fun becomesDueAfterTheIntervalAndNotBefore() {
        val due = now + 60 * minute
        assertFalse(RotationSchedule.isDue(now, due, 60))
        assertFalse(RotationSchedule.isDue(now + 59 * minute, due, 60))
        assertTrue(RotationSchedule.isDue(due, due, 60))
        assertTrue(RotationSchedule.isDue(due + 10 * day, due, 60))
        assertFalse(RotationSchedule.isDue(now, null, 60))
    }

    @Test
    fun clockSetBackDoesNotPostponeTheNextChangeByMoreThanOneInterval() {
        val farFuture = now + 30 * day
        assertEquals(now + 60 * minute, RotationSchedule.effectiveDue(now, farFuture, 60))
    }

    @Test
    fun keepsItsRhythmWhenSlightlyLateButNeverCatchesUpInABurst() {
        val due = now
        assertEquals(due + 60 * minute, RotationSchedule.nextAfterRotation(now + 5 * minute, due, 60))
        val veryLate = due + 300 * minute
        assertEquals(veryLate + 60 * minute, RotationSchedule.nextAfterRotation(veryLate, due, 60))
        assertEquals(now + 60 * minute, RotationSchedule.nextAfterRotation(now, null, 60))
    }

    // ---- taste

    @Test
    fun choicesShiftTheScoreTowardsSimilarWallpapers() = runTest {
        repeat(3) { taste.record(TasteSignal.APPLIED, darkBlue) }
        taste.record(TasteSignal.SKIPPED, brightRed)

        val profile = taste.profile()
        val similar = wallpaper("other", albumId = "a2", darkness = 0.8f, color = "#2040d0")
        assertTrue(profile.score(similar) > profile.score(brightRed))
        assertEquals(setOf("Dark", "Blue"), profile.topLikes(4).toSet())
    }

    @Test
    fun internalPhotoNamesAreNotLearnedAsWords() {
        fun words(title: String) =
            TasteFeatures.of(wallpaper("x", title = title)).filter { it.startsWith("word:") }
        assertEquals(emptyList<String>(), words("iHbJfa-ICHQ_2x"))
        assertEquals(listOf("word:misty", "word:forest"), words("Misty forest"))
    }

    @Test
    fun oldPreferencesFadeAndCanBeOverturned() = runTest {
        taste.record(TasteSignal.APPLIED, darkBlue)
        val before = taste.profile().score(darkBlue)
        now += 90 * day
        assertTrue(taste.profile().score(darkBlue) < before / 2)
        taste.record(TasteSignal.APPLIED, brightRed)
        assertTrue(taste.profile().score(brightRed) > taste.profile().score(darkBlue))
    }

    @Test
    fun nothingIsRecordedOrUsedWhileLearningIsOff() = runTest {
        taste.record(TasteSignal.APPLIED, darkBlue)
        learning = false
        taste.record(TasteSignal.APPLIED, brightRed)
        assertTrue(taste.profile().isEmpty)
        learning = true
        assertEquals(0f, dao.weights.value.firstOrNull { it.feature == "color:red" }?.weight ?: 0f)
        taste.reset()
        assertTrue(taste.profile().isEmpty)
    }

    @Test
    fun pickerFavoursTasteWithoutShuttingOutTheRest() = runTest {
        repeat(8) { taste.record(TasteSignal.APPLIED, darkBlue) }
        val profile = taste.profile()
        val pool = (0 until 50).map { darkBlue.copy(id = "blue$it") } + (0 until 50).map { brightRed.copy(id = "red$it") }
        val picker = TastefulPicker(Random(7))
        val blue = (0 until 1_000).count {
            picker.pick(pool, profile, emptySet(), preferPortrait = true)!!.id.startsWith("blue")
        }
        assertTrue("blue picked $blue of 1000", blue in 750..990)

        val fair = (0 until 1_000).count {
            picker.pick(pool, TasteProfile(emptyMap()), emptySet(), true)!!.id.startsWith("blue")
        }
        assertTrue("unbiased pick was $fair of 1000", fair in 430..570)
    }

    @Test
    fun pickerAvoidsRepeatsAndLandscapeWhilePossible() {
        val tall = listOf(wallpaper("a"), wallpaper("b"))
        val wide = wallpaper("wide", 3840, 2160)
        val picker = TastefulPicker(Random(1))
        val none = TasteProfile(emptyMap())
        repeat(50) {
            assertEquals("b", picker.pick(tall + wide, none, setOf("a"), true)?.id)
        }
        assertEquals("wide", picker.pick(listOf(wide), none, emptySet(), true)?.id)
        assertNotNull(picker.pick(tall, none, setOf("a", "b"), true))
        assertNull(picker.pick(emptyList(), none, emptySet(), true))
    }

    // ---- queue

    @Test
    fun queueSurvivesRestartAndIsDroppedWhenTheSourceChanges() {
        val directory = folder.newFolder("queue")
        val image = folder.newFile("photo.png").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        RotationQueue(directory).apply {
            add("favorites:", "one", image)
            add("favorites:", "two", image)
            add("favorites:", "two", image)
        }

        val reopened = RotationQueue(directory)
        assertEquals(listOf("one", "two"), reopened.entries("favorites:").map { it.wallpaperId })
        assertEquals(3L, reopened.peek("favorites:")!!.file.length())
        reopened.remove("favorites:", "one")
        assertEquals("two", reopened.peek("favorites:")?.wallpaperId)

        assertNull(reopened.peek("album:x"))
        reopened.add("album:x", "three", image)
        assertEquals(listOf("three"), reopened.entries("album:x").map { it.wallpaperId })
        // One index file plus one image: nothing from the old source is left behind.
        assertEquals(2, directory.listFiles()!!.size)
    }

    private class FakeTasteDao : TasteDao {
        val weights = MutableStateFlow<List<TasteWeightEntity>>(emptyList())
        private val history = mutableListOf<RotationHistoryEntity>()

        override fun observeWeights() = weights
        override suspend fun getWeights() = weights.value
        override suspend fun upsertWeights(weights: List<TasteWeightEntity>) {
            val changed = weights.map { it.feature }.toSet()
            this.weights.value = this.weights.value.filterNot { it.feature in changed } + weights
        }
        override suspend fun clearWeights() {
            weights.value = emptyList()
        }
        override suspend fun upsertHistory(entry: RotationHistoryEntity) {
            history.add(entry)
        }
        override suspend fun getRecentlyShown(limit: Int) =
            history.sortedByDescending { it.shownAtMs }.take(limit).map { it.wallpaperId }
        override suspend fun trimHistory(keep: Int) = Unit
    }
}
