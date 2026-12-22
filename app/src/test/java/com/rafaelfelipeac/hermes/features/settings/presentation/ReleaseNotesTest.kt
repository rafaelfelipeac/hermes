package com.rafaelfelipeac.hermes.features.settings.presentation

import com.rafaelfelipeac.hermes.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ReleaseNotesTest {
    @Test
    fun normalizedReleaseNotesVersionRemovesDevSuffix() {
        assertEquals(
            "1.14.0",
            normalizedReleaseNotesVersion("1.14.0-dev"),
        )
    }

    @Test
    fun releaseNotesForVersionReturnsCurrentVersionNotes() {
        assertNotNull(releaseNotesForVersion("1.14.0"))
    }

    @Test
    fun releaseNotesForVersionReturnsOnlySectionsPresentInCurrentChangelog() {
        assertEquals(
            listOf(
                ReleaseNotesSectionDefinition(
                    R.string.settings_release_notes_added,
                    R.array.settings_release_notes_current_added,
                ),
            ),
            releaseNotesForVersion("1.14.0")?.sections,
        )
    }

    @Test
    fun releaseNotesForVersionReturnsCurrentVersionNotesForDevBuilds() {
        assertNotNull(releaseNotesForVersion("1.14.0-dev"))
    }

    @Test
    fun releaseNotesForVersionReturnsNullWhenVersionIsMissing() {
        assertNull(releaseNotesForVersion("0.0.0-test"))
    }
}
