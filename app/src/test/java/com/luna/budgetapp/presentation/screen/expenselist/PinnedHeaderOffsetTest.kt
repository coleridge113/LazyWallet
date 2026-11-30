package com.luna.budgetapp.presentation.screen.expenselist

import androidx.compose.foundation.lazy.LazyListItemInfo
import com.google.common.truth.Truth.assertThat
import com.luna.budgetapp.presentation.screen.expenselist.components.pinnedHeaderPushOffset
import org.junit.Test

class PinnedHeaderOffsetTest {

    private data class Item(
        override val offset: Int,
        override val contentType: Any?,
        override val size: Int = 32,
        override val index: Int = 0,
        override val key: Any = offset
    ) : LazyListItemInfo

    @Test
    fun `no push while the next header is more than a header height away`() {
        val items = listOf(Item(-10, "row", 56), Item(46, "header"))

        assertThat(pinnedHeaderPushOffset(items)).isEqualTo(0)
    }

    @Test
    fun `next header pushes the pinned one up by the overlap`() {
        val items = listOf(Item(-44, "row", 56), Item(12, "header"))

        assertThat(pinnedHeaderPushOffset(items)).isEqualTo(-20)
    }

    @Test
    fun `header that reached the top does not push, the one after it decides`() {
        val items = listOf(Item(0, "header"), Item(32, "row", 56), Item(88, "header"))

        assertThat(pinnedHeaderPushOffset(items)).isEqualTo(0)
    }

    @Test
    fun `rows never push`() {
        val items = listOf(Item(-50, "row", 56), Item(6, "row", 56))

        assertThat(pinnedHeaderPushOffset(items)).isEqualTo(0)
    }
}
