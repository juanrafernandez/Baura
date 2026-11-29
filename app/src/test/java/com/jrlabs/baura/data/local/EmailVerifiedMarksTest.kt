package com.jrlabs.baura.data.local

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EmailVerifiedMarksTest {

    private fun marks() = SharedPrefsEmailVerifiedMarks(RuntimeEnvironment.getApplication())

    @Test
    fun `a user is not marked until marked`() {
        assertThat(marks().isMarked("u1")).isFalse()
    }

    @Test
    fun `the mark is per user and survives a new instance`() {
        marks().mark("u1")
        assertThat(marks().isMarked("u1")).isTrue()
        assertThat(marks().isMarked("u2")).isFalse()
    }
}
