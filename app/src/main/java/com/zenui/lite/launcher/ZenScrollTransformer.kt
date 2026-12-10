package com.zenui.lite.launcher

import android.view.View
import androidx.viewpager2.widget.ViewPager2
import kotlin.math.abs
import kotlin.random.Random

class ZenScrollTransformer(private val modeProvider: () -> String) : ViewPager2.PageTransformer {

    private val effects = listOf("CARD", "CUBE", "CAROUSEL", "WHEEL", "FADE")
    private var currentRandomEffect = "CARD"
    private var lastResetMark = 0L

    override fun transformPage(page: View, position: Float) {
        val selected = modeProvider()
        val activeEffect = if (selected == "RANDOM") {
            val now = System.currentTimeMillis()
            if (now - lastResetMark > 1500L) {
                currentRandomEffect = effects[Random.nextInt(effects.size)]
                lastResetMark = now
            }
            currentRandomEffect
        } else {
            selected
        }

        // Reset transformasi default agar tidak bocor antar mode
        page.alpha = 1f
        page.scaleX = 1f
        page.scaleY = 1f
        page.rotation = 0f
        page.rotationY = 0f
        page.translationX = 0f
        page.translationY = 0f
        page.pivotX = page.width * 0.5f
        page.pivotY = page.height * 0.5f

        when (activeEffect) {
            "CARD" -> {
                if (position < 0f) {
                    val scale = (1f + position * 0.15f).coerceAtLeast(0.85f)
                    page.scaleX = scale
                    page.scaleY = scale
                    page.alpha = (1f + position * 0.5f).coerceIn(0f, 1f)
                }
            }
            "CUBE" -> {
                page.cameraDistance = 20000f
                page.pivotX = if (position < 0f) page.width.toFloat() else 0f
                page.rotationY = 65f * position
                page.alpha = if (abs(position) <= 1f) 1f else 0f
            }
            "CAROUSEL" -> {
                val scale = (1f - abs(position) * 0.22f).coerceAtLeast(0.75f)
                page.scaleX = scale
                page.scaleY = scale
                page.alpha = (1f - abs(position) * 0.35f).coerceIn(0.3f, 1f)
            }
            "WHEEL" -> {
                page.pivotX = page.width * 0.5f
                page.pivotY = page.height * 1.4f
                page.rotation = position * 22f
            }
            "FADE" -> {
                page.translationX = -position * page.width
                page.alpha = (1f - abs(position)).coerceIn(0f, 1f)
            }
        }
    }
}
