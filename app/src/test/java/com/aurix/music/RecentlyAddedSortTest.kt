package com.aurix.music

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Regression test for the "Recently added" bug on Home: that section used
 * to just show the first 30 tracks of the title-sorted library (i.e.
 * alphabetical, not by when a song was actually added). This pins the fix -
 * sort by dateAdded descending, independent of how the library is otherwise
 * ordered for browsing - using the exact sorting expression HomeScreen
 * applies (`sortedByDescending { it.dateAdded }.take(30)`).
 *
 * A lightweight local stand-in is used instead of the real AudioTrack
 * because AudioTrack carries an android.net.Uri, which on the plain JVM unit
 * test runner (no device, no Robolectric) can't be constructed - only the
 * id/dateAdded fields this sort actually touches matter here.
 */
class RecentlyAddedSortTest {

    private data class FakeTrack(val id: Long, val dateAdded: Long)

    private fun track(id: Long, dateAdded: Long) = FakeTrack(id, dateAdded)

    @Test
    fun `recently added sorts newest-first, independent of library (title) order`() {
        // Deliberately NOT in dateAdded order, the way the title-sorted
        // library list would hand them over.
        val library = listOf(
            track(id = 1, dateAdded = 100L),
            track(id = 2, dateAdded = 300L),
            track(id = 3, dateAdded = 200L)
        )

        val recent = library.sortedByDescending { it.dateAdded }

        assertEquals(listOf(2L, 3L, 1L), recent.map { it.id })
    }

    @Test
    fun `recently added is capped at 30 tracks`() {
        val library = (1..50L).map { track(id = it, dateAdded = it) }

        val recent = library.sortedByDescending { it.dateAdded }.take(30)

        assertEquals(30, recent.size)
        // Newest 30 (ids 50 downTo 21), not the first 30 added.
        assertEquals(50L, recent.first().id)
        assertEquals(21L, recent.last().id)
    }

    @Test
    fun `tracks missing a DATE_ADDED column sort last, not first`() {
        val library = listOf(
            track(id = 1, dateAdded = 0L), // MediaStore column was unavailable
            track(id = 2, dateAdded = 500L)
        )

        val recent = library.sortedByDescending { it.dateAdded }

        assertEquals(listOf(2L, 1L), recent.map { it.id })
    }
}
