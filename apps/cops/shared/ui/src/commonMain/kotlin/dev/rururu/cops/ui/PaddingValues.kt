package dev.rururu.cops.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp

@Composable
fun PaddingValues.copy(
  start: Dp = calculateStartPadding(LocalLayoutDirection.current),
  top: Dp = calculateTopPadding(),
  end: Dp = calculateEndPadding(LocalLayoutDirection.current),
  bottom: Dp = calculateBottomPadding(),
) = PaddingValues(start, top, end, bottom)

@Composable
operator fun PaddingValues.plus(paddingValues: PaddingValues) =
  LocalLayoutDirection.current.let { layoutDirection ->
    PaddingValues(
      start =
        calculateStartPadding(layoutDirection) +
          paddingValues.calculateStartPadding(layoutDirection),
      end =
        calculateEndPadding(layoutDirection) + paddingValues.calculateEndPadding(layoutDirection),
      top = calculateTopPadding() + paddingValues.calculateTopPadding(),
      bottom = calculateBottomPadding() + paddingValues.calculateBottomPadding(),
    )
  }

@Composable
operator fun PaddingValues.plus(dp: Dp) =
  LocalLayoutDirection.current.let { layoutDirection ->
    PaddingValues(
      start = calculateStartPadding(layoutDirection) + dp,
      end = calculateEndPadding(layoutDirection) + dp,
      top = calculateTopPadding() + dp,
      bottom = calculateBottomPadding() + dp,
    )
  }
