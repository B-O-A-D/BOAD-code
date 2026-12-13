package com.ba.protector

import android.view.View
import android.widget.LinearLayout

internal object ReflectionStageIndicator {
    fun render(container: LinearLayout, stages: ReflectionStages) {
        if (container.tag == stages && container.childCount == stages.count) return
        val density = container.resources.displayMetrics.density
        fun dp(value: Int) = (value * density + 0.5f).toInt()

        container.removeAllViews()
        container.tag = stages
        container.contentDescription = stages.description
        container.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
        repeat(stages.count) { index ->
            val state = stages.stateAt(index)
            container.addView(View(container.context).apply {
                layoutParams = LinearLayout.LayoutParams(
                    dp(if (state == ReflectionStageState.CURRENT) 28 else 18), dp(4)
                ).apply { if (index > 0) marginStart = dp(6) }
                setBackgroundResource(when (state) {
                    ReflectionStageState.VIEWED -> R.drawable.reflection_stage_viewed
                    ReflectionStageState.CURRENT -> R.drawable.reflection_stage_current
                    ReflectionStageState.UPCOMING -> R.drawable.reflection_stage_upcoming
                })
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            })
        }
    }
}
