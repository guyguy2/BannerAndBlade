package com.happypuppy.bannerandblade.ui

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Zero-allocation ShapeRenderer vector iconography for Banner & Blade HUD,
 * campaign/custom screens, settings rows, and modal controls.
 *
 * Caller must have an active ShapeRenderer.begin(ShapeType.Filled) pass
 * (with GameUiPrimitives.enableAlphaBlend() already called for translucent passes).
 */
object UiIcons {
    private const val DEG_TO_RAD = (PI / 180.0).toFloat()

    // Precomputed 8-tooth gear unit vectors (zero per-frame trig)
    private val GEAR_COS = FloatArray(8) { i -> cos(i * 45.0 * PI / 180.0).toFloat() }
    private val GEAR_SIN = FloatArray(8) { i -> sin(i * 45.0 * PI / 180.0).toFloat() }

    // Precomputed 5-point star unit vectors (10 alternating outer/inner vertices)
    private val STAR_COS = FloatArray(10) { i -> cos((90.0 + i * 36.0) * PI / 180.0).toFloat() }
    private val STAR_SIN = FloatArray(10) { i -> sin((90.0 + i * 36.0) * PI / 180.0).toFloat() }

    // Precomputed flat-edged 8-vertex stop octagon unit vectors (zero per-frame trig)
    private val OCT_COS = FloatArray(8) { i -> cos((22.5 + i * 45.0) * PI / 180.0).toFloat() }
    private val OCT_SIN = FloatArray(8) { i -> sin((22.5 + i * 45.0) * PI / 180.0).toFloat() }

    // Precomputed semicircle unit vectors for padlock shackle (0..180 deg, 8 segments)
    private val SHACKLE_COS = FloatArray(9) { i -> cos((i * 22.5) * PI / 180.0).toFloat() }
    private val SHACKLE_SIN = FloatArray(9) { i -> sin((i * 22.5) * PI / 180.0).toFloat() }

    // Precomputed semicircle unit vectors for U-turn retreat bend (-90..+90 deg, 8 segments)
    private val UTURN_COS = FloatArray(9) { i -> cos((-90.0 + i * 22.5) * PI / 180.0).toFloat() }
    private val UTURN_SIN = FloatArray(9) { i -> sin((-90.0 + i * 22.5) * PI / 180.0).toFloat() }

    // Precomputed bow limb arc unit vectors (68..-68 deg, 12 segments)
    private val BOW_COS = FloatArray(13) { i -> cos((68.0 - i * (136.0 / 12.0)) * PI / 180.0).toFloat() }
    private val BOW_SIN = FloatArray(13) { i -> sin((68.0 - i * (136.0 / 12.0)) * PI / 180.0).toFloat() }

    fun drawPauseIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        val barW = 5.2f * scale
        val barH = 18.0f * scale
        val gap = 6.0f * scale
        val corner = 1.8f * scale
        val bottomY = cy - barH * 0.5f
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx - gap * 0.5f - barW, bottomY, barW, barH, corner, color)
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx + gap * 0.5f, bottomY, barW, barH, corner, color)
    }

    fun drawSettingsGearIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, scale: Float = 1f) {
        shapes.color = color
        val innerR = 7.4f * scale
        val outerR = 12.6f * scale
        val halfW = 2.4f * scale
        for (i in 0 until 8) {
            val ux = GEAR_COS[i]
            val uy = GEAR_SIN[i]
            val px = -uy * halfW
            val py = ux * halfW
            val x1 = cx + ux * innerR
            val y1 = cy + uy * innerR
            val x2 = cx + ux * outerR
            val y2 = cy + uy * outerR
            drawQuad(
                shapes,
                x1 - px, y1 - py,
                x1 + px, y1 + py,
                x2 + px * 0.82f, y2 + py * 0.82f,
                x2 - px * 0.82f, y2 - py * 0.82f,
            )
        }
        shapes.circle(cx, cy, 9.2f * scale, 22)
        shapes.color = bgCutout
        shapes.circle(cx, cy, 4.3f * scale, 16)
    }

    fun drawSpeakerIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, muted: Boolean, scale: Float = 1f) {
        shapes.color = color
        shapes.rect(cx - 8.5f * scale, cy - 3.6f * scale, 4.2f * scale, 7.2f * scale)
        drawQuad(
            shapes,
            cx - 4.6f * scale, cy - 3.6f * scale,
            cx + 1.0f * scale, cy - 8.2f * scale,
            cx + 1.0f * scale, cy + 8.2f * scale,
            cx - 4.6f * scale, cy + 3.6f * scale,
        )
        if (!muted) {
            drawArcStroke(shapes, cx + 1.6f * scale, cy, 3.2f * scale, 5.0f * scale, startDeg = 48f, endDeg = -48f, segments = 8)
            drawArcStroke(shapes, cx + 1.6f * scale, cy, 6.8f * scale, 8.6f * scale, startDeg = 52f, endDeg = -52f, segments = 10)
        } else {
            drawThickLine(shapes, cx - 8.8f * scale, cy - 7.8f * scale, cx + 9.4f * scale, cy + 7.8f * scale, 2.3f * scale)
        }
    }

    fun drawMusicIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, muted: Boolean, scale: Float = 1f) {
        shapes.color = color
        shapes.circle(cx - 5.2f * scale, cy - 5.2f * scale, 3.0f * scale, 12)
        shapes.circle(cx + 4.4f * scale, cy - 3.8f * scale, 3.0f * scale, 12)
        shapes.rect(cx - 3.2f * scale, cy - 5.2f * scale, 2.2f * scale, 12.2f * scale)
        shapes.rect(cx + 6.4f * scale, cy - 3.8f * scale, 2.2f * scale, 12.6f * scale)
        drawQuad(
            shapes,
            cx - 3.2f * scale, cy + 7.0f * scale,
            cx + 8.6f * scale, cy + 9.2f * scale,
            cx + 8.6f * scale, cy + 6.4f * scale,
            cx - 3.2f * scale, cy + 4.2f * scale,
        )
        if (muted) {
            drawThickLine(shapes, cx - 9.0f * scale, cy - 8.0f * scale, cx + 9.0f * scale, cy + 8.5f * scale, 2.4f * scale)
        }
    }

    fun drawHapticsIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, muted: Boolean, scale: Float = 1f) {
        shapes.color = color
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx - 4.6f * scale, cy - 8.2f * scale, 9.2f * scale, 16.4f * scale, 2.0f * scale, color)
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx - 3.0f * scale, cy - 5.4f * scale, 6.0f * scale, 10.8f * scale, 1.0f * scale, bgCutout)
        shapes.color = color
        if (!muted) {
            shapes.rect(cx - 7.8f * scale, cy - 5.2f * scale, 1.8f * scale, 10.4f * scale)
            shapes.rect(cx + 6.0f * scale, cy - 5.2f * scale, 1.8f * scale, 10.4f * scale)
            shapes.rect(cx - 10.6f * scale, cy - 2.8f * scale, 1.6f * scale, 5.6f * scale)
            shapes.rect(cx + 9.0f * scale, cy - 2.8f * scale, 1.6f * scale, 5.6f * scale)
        } else {
            drawThickLine(shapes, cx - 8.8f * scale, cy - 7.8f * scale, cx + 8.8f * scale, cy + 7.8f * scale, 2.3f * scale)
        }
    }

    fun drawMotionIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, reduced: Boolean, scale: Float = 1f) {
        shapes.color = color
        val r = 5.4f * scale
        shapes.triangle(cx + 3.0f * scale, cy + r, cx + 3.0f * scale + r, cy, cx + 3.0f * scale, cy - r)
        shapes.triangle(cx + 3.0f * scale, cy + r, cx + 3.0f * scale - r, cy, cx + 3.0f * scale, cy - r)
        if (!reduced) {
            shapes.rect(cx - 9.4f * scale, cy + 3.2f * scale, 6.6f * scale, 2.0f * scale)
            shapes.rect(cx - 10.8f * scale, cy - 1.0f * scale, 7.6f * scale, 2.0f * scale)
            shapes.rect(cx - 8.4f * scale, cy - 5.2f * scale, 5.6f * scale, 2.0f * scale)
        } else {
            shapes.rect(cx - 9.2f * scale, cy - 1.0f * scale, 5.8f * scale, 2.0f * scale)
        }
    }

    fun drawAutoPauseIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, enabled: Boolean, scale: Float = 1f) {
        shapes.color = color
        shapes.circle(cx, cy, 10.6f * scale, 22)
        shapes.color = bgCutout
        shapes.circle(cx, cy, 8.2f * scale, 20)
        shapes.color = color
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx - 3.9f * scale, cy - 4.4f * scale, 2.8f * scale, 8.8f * scale, 1.0f * scale, color)
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx + 1.1f * scale, cy - 4.4f * scale, 2.8f * scale, 8.8f * scale, 1.0f * scale, color)
        if (!enabled) {
            drawThickLine(shapes, cx - 8.8f * scale, cy - 8.0f * scale, cx + 8.8f * scale, cy + 8.0f * scale, 2.3f * scale)
        }
    }

    fun drawInfoIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, scale: Float = 1f) {
        shapes.color = color
        shapes.circle(cx, cy, 12.2f * scale, 24)
        shapes.color = bgCutout
        shapes.circle(cx, cy, 9.8f * scale, 22)

        shapes.color = color
        shapes.circle(cx, cy + 5.2f * scale, 1.85f * scale, 12)
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            cx - 1.65f * scale,
            cy - 6.6f * scale,
            3.3f * scale,
            8.8f * scale,
            1.4f * scale,
            color,
        )
    }

    fun drawRestartIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        val rMid = 10.0f * scale
        val halfThick = 2.0f * scale
        shapes.color = color
        drawArcStroke(shapes, cx, cy, rMid - halfThick, rMid + halfThick, startDeg = -20f, endDeg = -310f, segments = 20)
        drawClockwiseArrowhead(shapes, cx, cy, rMid, angleDeg = 50f, tipLen = 6.8f * scale, backLen = 1.6f * scale, barbHalfW = 5.4f * scale)
    }

    fun drawHomeIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, scale: Float = 1f) {
        shapes.color = color
        shapes.triangle(
            cx - 13.0f * scale, cy + 0.5f * scale,
            cx + 13.0f * scale, cy + 0.5f * scale,
            cx, cy + 12.0f * scale,
        )
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            cx - 9.4f * scale,
            cy - 11.0f * scale,
            18.8f * scale,
            12.4f * scale,
            2.0f * scale,
            color,
        )
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            cx - 3.2f * scale,
            cy - 11.2f * scale,
            6.4f * scale,
            7.6f * scale,
            1.4f * scale,
            bgCutout,
        )
    }

    fun drawBackArrowIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        val thick = 3.2f * scale
        val leftX = cx - 9.2f * scale
        val rightX = cx + 9.4f * scale
        drawThickLine(shapes, leftX + 2.0f * scale, cy, rightX, cy, thick)
        drawThickLine(shapes, leftX, cy, cx - 1.2f * scale, cy + 7.6f * scale, thick)
        drawThickLine(shapes, leftX, cy, cx - 1.2f * scale, cy - 7.6f * scale, thick)
        shapes.circle(leftX, cy, thick * 0.5f, 8)
        shapes.circle(rightX, cy, thick * 0.5f, 8)
        shapes.circle(cx - 1.2f * scale, cy + 7.6f * scale, thick * 0.5f, 8)
        shapes.circle(cx - 1.2f * scale, cy - 7.6f * scale, thick * 0.5f, 8)
    }

    fun drawForwardArrowIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        val thick = 3.2f * scale
        val leftX = cx - 9.4f * scale
        val rightX = cx + 9.2f * scale
        drawThickLine(shapes, leftX, cy, rightX - 2.0f * scale, cy, thick)
        drawThickLine(shapes, rightX, cy, cx + 1.2f * scale, cy + 7.6f * scale, thick)
        drawThickLine(shapes, rightX, cy, cx + 1.2f * scale, cy - 7.6f * scale, thick)
        shapes.circle(leftX, cy, thick * 0.5f, 8)
        shapes.circle(rightX, cy, thick * 0.5f, 8)
        shapes.circle(cx + 1.2f * scale, cy + 7.6f * scale, thick * 0.5f, 8)
        shapes.circle(cx + 1.2f * scale, cy - 7.6f * scale, thick * 0.5f, 8)
    }

    fun drawCloseIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        val d = 8.0f * scale
        val thick = 3.1f * scale
        drawThickLine(shapes, cx - d, cy - d, cx + d, cy + d, thick)
        drawThickLine(shapes, cx - d, cy + d, cx + d, cy - d, thick)
        shapes.circle(cx - d, cy - d, thick * 0.5f, 8)
        shapes.circle(cx + d, cy + d, thick * 0.5f, 8)
        shapes.circle(cx - d, cy + d, thick * 0.5f, 8)
        shapes.circle(cx + d, cy - d, thick * 0.5f, 8)
    }

    fun drawStarIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        val rOut = 12.2f * scale
        val rIn = 5.2f * scale
        for (i in 0 until 10) {
            val next = (i + 1) % 10
            val r1 = if (i % 2 == 0) rOut else rIn
            val r2 = if (next % 2 == 0) rOut else rIn
            shapes.triangle(
                cx, cy,
                cx + STAR_COS[i] * r1, cy + STAR_SIN[i] * r1,
                cx + STAR_COS[next] * r2, cy + STAR_SIN[next] * r2,
            )
        }
    }

    fun drawFlagIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        // Pole
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx - 6.8f * scale, cy - 10.2f * scale, 2.6f * scale, 20.4f * scale, 1.0f * scale, color)
        // Pennant banner
        shapes.triangle(
            cx - 4.2f * scale, cy + 9.4f * scale,
            cx + 9.2f * scale, cy + 4.4f * scale,
            cx - 4.2f * scale, cy - 1.0f * scale,
        )
    }

    fun drawShieldIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, scale: Float = 1f) {
        shapes.color = color
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx - 9.0f * scale, cy - 1.0f * scale, 18.0f * scale, 11.4f * scale, 2.2f * scale, color)
        shapes.triangle(cx - 9.0f * scale, cy + 0.2f * scale, cx + 9.0f * scale, cy + 0.2f * scale, cx, cy - 11.4f * scale)
        shapes.color = bgCutout
        shapes.triangle(cx - 5.6f * scale, cy + 0.8f * scale, cx + 5.6f * scale, cy + 0.8f * scale, cx, cy - 7.4f * scale)
        shapes.rect(cx - 5.6f * scale, cy + 0.4f * scale, 11.2f * scale, 6.8f * scale)
    }

    fun drawCrossedSwordsIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        val blade = 2.4f * scale
        drawThickLine(shapes, cx - 8.2f * scale, cy - 8.2f * scale, cx + 8.8f * scale, cy + 8.8f * scale, blade)
        drawThickLine(shapes, cx - 7.2f * scale, cy - 2.4f * scale, cx - 2.4f * scale, cy - 7.2f * scale, 2.4f * scale)
        drawThickLine(shapes, cx + 8.2f * scale, cy - 8.2f * scale, cx - 8.8f * scale, cy + 8.8f * scale, blade)
        drawThickLine(shapes, cx + 7.2f * scale, cy - 2.4f * scale, cx + 2.4f * scale, cy - 7.2f * scale, 2.4f * scale)
    }

    fun drawBowIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        color: Color,
        scale: Float = 1f,
        holdFire: Boolean = false,
        bgCutout: Color? = null,
    ) {
        shapes.color = color
        drawArcStrokeLut(shapes, cx - 4.0f * scale, cy, 8.2f * scale, 10.6f * scale, BOW_COS, BOW_SIN)
        // Bowstring
        shapes.rect(cx - 1.2f * scale, cy - 8.8f * scale, 1.5f * scale, 17.6f * scale)
        // Arrow shaft & tip
        shapes.rect(cx - 7.8f * scale, cy - 1.1f * scale, 14.0f * scale, 2.2f * scale)
        shapes.triangle(cx + 5.2f * scale, cy + 4.2f * scale, cx + 5.2f * scale, cy - 4.2f * scale, cx + 10.4f * scale, cy)
        if (holdFire) {
            val x1 = cx - 9.4f * scale
            val y1 = cy - 9.0f * scale
            val x2 = cx + 9.4f * scale
            val y2 = cy + 9.0f * scale
            if (bgCutout != null) {
                shapes.color = bgCutout
                drawThickLine(shapes, x1, y1, x2, y2, 4.6f * scale)
            }
            shapes.color = color
            val slashThick = 2.6f * scale
            drawThickLine(shapes, x1, y1, x2, y2, slashThick)
            shapes.circle(x1, y1, slashThick * 0.5f, 8)
            shapes.circle(x2, y2, slashThick * 0.5f, 8)
        }
    }

    fun drawPlayIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        shapes.triangle(
            cx - 6.8f * scale, cy + 9.2f * scale,
            cx - 6.8f * scale, cy - 9.2f * scale,
            cx + 9.4f * scale, cy,
        )
    }

    fun drawFastForwardIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        shapes.triangle(
            cx - 10.4f * scale, cy + 8.0f * scale,
            cx - 10.4f * scale, cy - 8.0f * scale,
            cx + 0.4f * scale, cy,
        )
        shapes.triangle(
            cx - 0.2f * scale, cy + 8.0f * scale,
            cx - 0.2f * scale, cy - 8.0f * scale,
            cx + 10.6f * scale, cy,
        )
    }

    fun drawMapIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, scale: Float = 1f) {
        shapes.color = color
        // Left panel
        drawQuad(
            shapes,
            cx - 10.2f * scale, cy - 8.8f * scale,
            cx - 3.4f * scale, cy - 6.4f * scale,
            cx - 3.4f * scale, cy + 8.8f * scale,
            cx - 10.2f * scale, cy + 6.4f * scale,
        )
        // Center panel
        drawQuad(
            shapes,
            cx - 3.4f * scale, cy - 6.4f * scale,
            cx + 3.4f * scale, cy - 8.8f * scale,
            cx + 3.4f * scale, cy + 6.4f * scale,
            cx - 3.4f * scale, cy + 8.8f * scale,
        )
        // Right panel
        drawQuad(
            shapes,
            cx + 3.4f * scale, cy - 8.8f * scale,
            cx + 10.2f * scale, cy - 6.4f * scale,
            cx + 10.2f * scale, cy + 8.8f * scale,
            cx + 3.4f * scale, cy + 6.4f * scale,
        )
        // Fold creases
        shapes.color = bgCutout
        val creaseW = 1.5f * scale
        shapes.rect(cx - 3.4f * scale - creaseW * 0.5f, cy - 7.8f * scale, creaseW, 17.4f * scale)
        shapes.rect(cx + 3.4f * scale - creaseW * 0.5f, cy - 9.4f * scale, creaseW, 17.4f * scale)
    }

    fun drawSplitArrowsIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        val thick = 2.7f * scale
        val stemLeftX = cx - 10.2f * scale
        val forkX = cx - 1.8f * scale
        drawThickLine(shapes, stemLeftX, cy, forkX, cy, thick)
        shapes.circle(stemLeftX, cy, thick * 0.5f, 8)
        shapes.circle(forkX, cy, thick * 0.5f, 8)

        // Upper diverging branch + arrowhead
        val upEndX = cx + 6.2f * scale
        val upEndY = cy + 6.2f * scale
        drawThickLine(shapes, forkX, cy, upEndX, upEndY, thick)
        shapes.triangle(
            cx + 10.0f * scale, cy + 9.2f * scale,
            cx + 2.8f * scale, cy + 8.6f * scale,
            cx + 8.4f * scale, cy + 2.4f * scale,
        )

        // Lower diverging branch + arrowhead
        val dnEndX = cx + 6.2f * scale
        val dnEndY = cy - 6.2f * scale
        drawThickLine(shapes, forkX, cy, dnEndX, dnEndY, thick)
        shapes.triangle(
            cx + 10.0f * scale, cy - 9.2f * scale,
            cx + 8.4f * scale, cy - 2.4f * scale,
            cx + 2.8f * scale, cy - 8.6f * scale,
        )
    }

    fun drawJoinArrowsIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        val thick = 2.7f * scale
        val mergeX = cx - 0.6f * scale
        val inLeftX = cx - 9.6f * scale
        val inTopY = cy + 7.4f * scale
        val inBotY = cy - 7.4f * scale
        drawThickLine(shapes, inLeftX, inTopY, mergeX, cy, thick)
        drawThickLine(shapes, inLeftX, inBotY, mergeX, cy, thick)
        shapes.circle(inLeftX, inTopY, thick * 0.5f, 8)
        shapes.circle(inLeftX, inBotY, thick * 0.5f, 8)
        shapes.circle(mergeX, cy, thick * 0.5f, 8)

        // Merged forward arrow
        drawThickLine(shapes, mergeX, cy, cx + 5.6f * scale, cy, thick)
        shapes.triangle(
            cx + 10.6f * scale, cy,
            cx + 4.2f * scale, cy + 5.6f * scale,
            cx + 4.2f * scale, cy - 5.6f * scale,
        )
    }

    fun drawFormationGridIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        val pip = 4.6f * scale
        val step = 7.2f * scale
        val corner = 1.2f * scale
        val halfPip = pip * 0.5f
        for (row in -1..1) {
            val py = cy + row * step - halfPip
            for (col in -1..1) {
                val px = cx + col * step - halfPip
                GameUiPrimitives.drawRoundedRectFilled(shapes, px, py, pip, pip, corner, color)
            }
        }
    }

    fun drawStopIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        val r = 10.4f * scale
        for (i in 0 until 8) {
            val next = (i + 1) % 8
            shapes.triangle(
                cx, cy,
                cx + OCT_COS[i] * r, cy + OCT_SIN[i] * r,
                cx + OCT_COS[next] * r, cy + OCT_SIN[next] * r,
            )
        }
    }

    fun drawAxeIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        // Upright battle-axe haft
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            cx - 1.6f * scale,
            cy - 10.2f * scale,
            3.2f * scale,
            20.0f * scale,
            1.2f * scale,
            color,
        )
        // Top finial spike
        shapes.triangle(
            cx - 2.0f * scale, cy + 8.6f * scale,
            cx + 2.0f * scale, cy + 8.6f * scale,
            cx, cy + 11.4f * scale,
        )
        // Left flared crescent blade
        drawQuad(
            shapes,
            cx - 1.4f * scale, cy + 0.6f * scale,
            cx - 1.4f * scale, cy + 6.2f * scale,
            cx - 10.2f * scale, cy + 8.8f * scale,
            cx - 10.2f * scale, cy - 1.8f * scale,
        )
        // Right flared crescent blade
        drawQuad(
            shapes,
            cx + 1.4f * scale, cy + 0.6f * scale,
            cx + 10.2f * scale, cy - 1.8f * scale,
            cx + 10.2f * scale, cy + 8.8f * scale,
            cx + 1.4f * scale, cy + 6.2f * scale,
        )
        // Pommel cap
        shapes.circle(cx, cy - 9.6f * scale, 2.2f * scale, 10)
    }

    fun drawRetreatIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        val thick = 2.8f * scale
        val rMid = 5.6f * scale
        val bendCx = cx + 3.0f * scale
        val botY = cy - rMid
        val topY = cy + rMid
        val startX = cx - 5.6f * scale

        // Lower incoming leg
        drawThickLine(shapes, startX, botY, bendCx, botY, thick)
        shapes.circle(startX, botY, thick * 0.5f, 8)
        // Right semicircular U-turn bend (precomputed LUT, zero per-frame trig)
        drawArcStrokeLut(shapes, bendCx, cy, rMid - thick * 0.5f, rMid + thick * 0.5f, UTURN_COS, UTURN_SIN)
        // Upper return leg
        drawThickLine(shapes, bendCx, topY, cx - 3.6f * scale, topY, thick)
        // Left-pointing arrowhead
        shapes.triangle(
            cx - 10.4f * scale, topY,
            cx - 2.6f * scale, topY + 4.8f * scale,
            cx - 2.6f * scale, topY - 4.8f * scale,
        )
    }

    fun drawAutoBoltIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        // Upper jagged bolt half
        shapes.triangle(
            cx + 2.4f * scale, cy + 10.6f * scale,
            cx - 7.8f * scale, cy - 1.2f * scale,
            cx + 1.2f * scale, cy - 1.2f * scale,
        )
        // Lower jagged bolt half
        shapes.triangle(
            cx - 2.4f * scale, cy - 10.6f * scale,
            cx + 7.8f * scale, cy + 1.2f * scale,
            cx - 1.2f * scale, cy + 1.2f * scale,
        )
    }

    fun drawMinusIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        val w = 16.4f * scale
        val h = 3.4f * scale
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx - w * 0.5f, cy - h * 0.5f, w, h, h * 0.5f, color)
    }

    fun drawPlusIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        val len = 16.4f * scale
        val thick = 3.4f * scale
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx - len * 0.5f, cy - thick * 0.5f, len, thick, thick * 0.5f, color)
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx - thick * 0.5f, cy - len * 0.5f, thick, len, thick * 0.5f, color)
    }

    fun drawPadlockIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, scale: Float = 1f) {
        shapes.color = color
        val archCy = cy + 4.4f * scale
        val rIn = 3.4f * scale
        val rOut = 5.8f * scale
        // Shackle arch (precomputed LUT, zero per-frame trig)
        drawArcStrokeLut(shapes, cx, archCy, rIn, rOut, SHACKLE_COS, SHACKLE_SIN)
        // Vertical shackle legs
        val legW = rOut - rIn
        shapes.rect(cx - rOut, cy + 1.0f * scale, legW, 3.6f * scale)
        shapes.rect(cx + rIn, cy + 1.0f * scale, legW, 3.6f * scale)
        // Lock body
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            cx - 8.2f * scale,
            cy - 9.8f * scale,
            16.4f * scale,
            11.6f * scale,
            2.4f * scale,
            color,
        )
        // Keyhole cutout
        shapes.color = bgCutout
        shapes.circle(cx, cy - 2.8f * scale, 2.0f * scale, 12)
        shapes.rect(cx - 1.1f * scale, cy - 7.0f * scale, 2.2f * scale, 4.2f * scale)
    }

    fun drawScrollIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, scale: Float = 1f) {
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            cx - 6.8f * scale,
            cy - 8.2f * scale,
            13.6f * scale,
            16.4f * scale,
            2.0f * scale,
            color,
        )
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            cx - 8.8f * scale,
            cy + 6.4f * scale,
            17.6f * scale,
            3.4f * scale,
            1.7f * scale,
            color,
        )
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            cx - 8.8f * scale,
            cy - 9.8f * scale,
            17.6f * scale,
            3.4f * scale,
            1.7f * scale,
            color,
        )
        shapes.color = bgCutout
        shapes.rect(cx - 4.2f * scale, cy + 2.4f * scale, 8.4f * scale, 1.8f * scale)
        shapes.rect(cx - 4.2f * scale, cy - 1.0f * scale, 8.4f * scale, 1.8f * scale)
        shapes.rect(cx - 4.2f * scale, cy - 4.4f * scale, 5.8f * scale, 1.8f * scale)
    }

    /**
     * Pill toggle switch for boolean settings rows.
     */
    fun drawToggleSwitch(
        shapes: ShapeRenderer,
        rightX: Float,
        cy: Float,
        enabled: Boolean,
        activeColor: Color = GameUiPalette.ACCENT_PRIMARY,
    ) {
        val w = 46f
        val h = 24f
        val x = rightX - w
        val y = cy - h * 0.5f
        val trackColor = if (enabled) activeColor else GameUiPalette.TOGGLE_OFF_TRACK
        GameUiPrimitives.drawRoundedRectFilled(shapes, x, y, w, h, h * 0.5f, trackColor)

        val thumbR = 8.8f
        val thumbCx = if (enabled) x + w - h * 0.5f else x + h * 0.5f
        shapes.color = if (enabled) GameUiPalette.BG_CANVAS else GameUiPalette.TEXT_PRIMARY
        shapes.circle(thumbCx, cy, thumbR, 18)
    }

    private fun drawArcStrokeLut(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        rIn: Float,
        rOut: Float,
        cosLut: FloatArray,
        sinLut: FloatArray,
    ) {
        for (i in 0 until cosLut.size - 1) {
            val c0 = cosLut[i]
            val s0 = sinLut[i]
            val c1 = cosLut[i + 1]
            val s1 = sinLut[i + 1]
            drawQuad(
                shapes,
                cx + c0 * rIn, cy + s0 * rIn,
                cx + c0 * rOut, cy + s0 * rOut,
                cx + c1 * rOut, cy + s1 * rOut,
                cx + c1 * rIn, cy + s1 * rIn,
            )
        }
    }

    private fun drawArcStroke(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        rIn: Float,
        rOut: Float,
        startDeg: Float,
        endDeg: Float,
        segments: Int,
    ) {
        val step = (endDeg - startDeg) / segments
        var prevRad = startDeg * DEG_TO_RAD
        var prevCos = cos(prevRad)
        var prevSin = sin(prevRad)
        for (i in 1..segments) {
            val nextRad = (startDeg + step * i) * DEG_TO_RAD
            val nextCos = cos(nextRad)
            val nextSin = sin(nextRad)
            drawQuad(
                shapes,
                cx + prevCos * rIn, cy + prevSin * rIn,
                cx + prevCos * rOut, cy + prevSin * rOut,
                cx + nextCos * rOut, cy + nextSin * rOut,
                cx + nextCos * rIn, cy + nextSin * rIn,
            )
            prevCos = nextCos
            prevSin = nextSin
        }
    }

    private fun drawClockwiseArrowhead(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        rMid: Float,
        angleDeg: Float,
        tipLen: Float,
        backLen: Float,
        barbHalfW: Float,
    ) {
        val rad = angleDeg * DEG_TO_RAD
        val ux = cos(rad)
        val uy = sin(rad)
        val tx = uy
        val ty = -ux
        val ax = cx + ux * rMid
        val ay = cy + uy * rMid
        shapes.triangle(
            ax + tx * tipLen, ay + ty * tipLen,
            ax - tx * backLen + ux * barbHalfW, ay - ty * backLen + uy * barbHalfW,
            ax - tx * backLen - ux * barbHalfW, ay - ty * backLen - uy * barbHalfW,
        )
    }

    private fun drawThickLine(shapes: ShapeRenderer, x1: Float, y1: Float, x2: Float, y2: Float, thickness: Float) {
        val dx = x2 - x1
        val dy = y2 - y1
        val len = sqrt(dx * dx + dy * dy)
        if (len < 1e-4f) return
        val nx = -dy / len * (thickness * 0.5f)
        val ny = dx / len * (thickness * 0.5f)
        drawQuad(
            shapes,
            x1 - nx, y1 - ny,
            x1 + nx, y1 + ny,
            x2 + nx, y2 + ny,
            x2 - nx, y2 - ny,
        )
    }

    private fun drawQuad(
        shapes: ShapeRenderer,
        x1: Float, y1: Float,
        x2: Float, y2: Float,
        x3: Float, y3: Float,
        x4: Float, y4: Float,
    ) {
        shapes.triangle(x1, y1, x2, y2, x3, y3)
        shapes.triangle(x1, y1, x3, y3, x4, y4)
    }
}
