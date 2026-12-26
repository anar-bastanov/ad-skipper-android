package com.anarbastanov.adskipper

import android.graphics.Paint.FontMetricsInt
import android.text.Spanned
import android.text.style.LineHeightSpan

/** Adds [space] pixels below the last line of the paragraph that it covers. */
class SpaceBelowSpan(private val space: Int) : LineHeightSpan {

    override fun chooseHeight(
        text: CharSequence,
        start: Int,
        end: Int,
        spanStartVertical: Int,
        lineHeight: Int,
        metrics: FontMetricsInt,
    ) {
        if (end == (text as Spanned).getSpanEnd(this)) {
            metrics.descent += space
            metrics.bottom += space
        }
    }
}
