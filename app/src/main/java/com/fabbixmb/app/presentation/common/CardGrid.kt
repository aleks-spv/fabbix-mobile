package com.fabbixmb.app.presentation.common

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fabbixmb.app.R

/** One column on a phone, more on a tablet or in landscape. */
val CARD_MIN_WIDTH = 340.dp

/** A new [filter] starts the list from the top. */
@Composable
fun CardGrid(filter: Any? = null, content: LazyGridScope.() -> Unit) {
    val grid = key(filter) { rememberLazyGridState() }
    // The grid holds on to its first visible card, so a new problem would land above it, out of sight.
    SideEffect {
        if (grid.firstVisibleItemIndex == 0 && grid.firstVisibleItemScrollOffset == 0) grid.requestScrollToItem(0)
    }
    LazyVerticalGrid(
        state = grid,
        columns = GridCells.Adaptive(CARD_MIN_WIDTH),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content
    )
}

/** Tells "the server has none" from "the filter hid everything". */
@Composable
fun EmptyList(nothingAtAll: Boolean, @StringRes emptyText: Int, @DrawableRes icon: Int) {
    MessageState(
        icon = if (nothingAtAll) icon else R.drawable.sym_search,
        title = stringResource(if (nothingAtAll) emptyText else R.string.nothing_found)
    )
}
