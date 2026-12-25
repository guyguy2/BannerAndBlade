package com.happypuppy.bannerandblade.render

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.happypuppy.bannerandblade.sim.BannerEngine
import com.happypuppy.bannerandblade.sim.BannerLayout
import com.happypuppy.bannerandblade.sim.BannerTypography
import com.happypuppy.bannerandblade.sim.Side
import com.happypuppy.bannerandblade.sim.TacticalCombatSystem
import com.happypuppy.bannerandblade.sim.TacticalSoldier
import com.happypuppy.bannerandblade.sim.UnitType
import com.happypuppy.bannerandblade.ui.GameUiPalette
import com.happypuppy.bannerandblade.ui.GameUiPrimitives
import kotlin.math.abs
import kotlin.math.sin

/**
 * Renders the zoomed side-view 14v14 Tactical Battle arena with cover-aspect backdrops,
 * Y-sorted pixel-art soldiers, parabolic arrow flights, clash sparks, and friendly-fire
 * landing danger zone. Zero per-frame heap allocations.
 */
class TacticalBattleRenderer(
    private val sprites: BannerSprites,
) {
    private val layout = GlyphLayout()
    private val tmpColor = Color()
    private val sortedSoldiers = ArrayList<TacticalSoldier>(32)
    private val scratchBanner = StringBuilder(64)
    private var animTime = 0f

    fun render(
        dt: Float,
        engine: BannerEngine,
        batch: SpriteBatch,
        shapes: ShapeRenderer,
    ) {
        val battle = engine.activeBattle ?: return
        val reducedMotion = engine.effectiveReducedMotion
        if (!reducedMotion) {
            animTime += dt
        }
        val lay = engine.layout
        val worldW = lay.worldW
        val worldH = lay.worldH
        val bannerY = lay.playfieldRect.y + lay.playfieldRect.h - 14f

        // Center 960x540 tactical arena on expanded viewports (20:9 / 4:3) while keeping top HP bars clear of banner.
        val ox = lay.usableCenterX - BannerLayout.BASE_WORLD_W * 0.5f
        val maxOy = (bannerY - 16f) - (TacticalCombatSystem.ARENA_MAX_Y + 56f)
        val minOy = (lay.playfieldRect.y + 8f) - TacticalCombatSystem.ARENA_MIN_Y
        val rawOy = (worldH - BannerLayout.BASE_WORLD_H) * 0.5f
        val oy = if (minOy <= maxOy) rawOy.coerceIn(minOy, maxOy) else maxOy

        // 1. Cover-aspect backdrop
        val bgTex = sprites.backdropFor(battle.terrain)
        val scale = maxOf(worldW / bgTex.width.toFloat(), worldH / bgTex.height.toFloat())
        val drawW = bgTex.width * scale
        val drawH = bgTex.height * scale
        batch.begin()
        batch.color = tmpColor.set(0.92f, 0.92f, 0.96f, 1f)
        batch.draw(bgTex, (worldW - drawW) * 0.5f, (worldH - drawH) * 0.5f, drawW, drawH)
        batch.color = Color.WHITE
        batch.end()

        // 2. Arena depth shading, fort battlements & friendly-fire danger band
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = tmpColor.set(0.03f, 0.05f, 0.10f, 0.22f)
        shapes.rect(
            0f,
            TacticalCombatSystem.ARENA_MIN_Y + oy - 24f,
            worldW,
            TacticalCombatSystem.ARENA_MAX_Y - TacticalCombatSystem.ARENA_MIN_Y + 48f,
        )

        if (battle.isFortSiege && battle.fortOwner != Side.NEUTRAL) {
            val wallX = (if (battle.fortOwner == Side.PLAYER) 190f else 752f) + ox
            val wallTrim = if (battle.fortOwner == Side.PLAYER) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.ACCENT_DANGER
            shapes.color = tmpColor.set(0.32f, 0.34f, 0.40f, 0.72f)
            shapes.rect(wallX, TacticalCombatSystem.ARENA_MIN_Y + oy - 10f, 18f, TacticalCombatSystem.ARENA_MAX_Y - TacticalCombatSystem.ARENA_MIN_Y + 18f)
            shapes.color = wallTrim
            shapes.rect(wallX, TacticalCombatSystem.ARENA_MAX_Y + oy + 8f, 18f, 4f)
        }

        if (battle.friendlyFireRiskActive) {
            val pulse = if (reducedMotion) 0.25f else (0.18f + 0.12f * abs(sin(animTime * 6f)))
            shapes.color = tmpColor.set(
                GameUiPalette.ACCENT_DANGER.r,
                GameUiPalette.ACCENT_DANGER.g,
                GameUiPalette.ACCENT_DANGER.b,
                pulse,
            )
            shapes.rect(420f + ox, TacticalCombatSystem.ARENA_MIN_Y + oy, 120f, TacticalCombatSystem.ARENA_MAX_Y - TacticalCombatSystem.ARENA_MIN_Y)
        }

        // Ground shadow ellipses under active soldiers (zero-alloc in-place insertion sort by Y desc)
        sortedSoldiers.clear()
        val soldiers = battle.soldiers
        for (i in soldiers.indices) {
            val s = soldiers[i]
            if (s.alive) sortedSoldiers.add(s)
        }
        sortSoldiersByYDescending(sortedSoldiers)

        shapes.color = tmpColor.set(0.02f, 0.03f, 0.06f, 0.45f)
        for (i in sortedSoldiers.indices) {
            val s = sortedSoldiers[i]
            shapes.ellipse(s.x + ox - 14f, s.y + oy - 4f, 28f, 9f)
        }
        shapes.end()

        // 3. Y-sorted 14v14 soldiers + arrow trajectories + clash sparks
        batch.begin()
        for (i in sortedSoldiers.indices) {
            val s = sortedSoldiers[i]
            val texKey = spriteKeyFor(s)
            val tex = sprites.get(texKey)
            val h = 48f
            val w = h * (tex.width.toFloat() / tex.height.coerceAtLeast(1).toFloat())
            val bob = if (reducedMotion) 0f else abs(sin(animTime * 7f + s.id)) * 2.5f
            val flipX = s.side == Side.ENEMY
            val hpRatio = (s.hp / s.maxHp).coerceIn(0f, 1f)
            val drawX = s.x + ox
            val drawY = s.y + oy
            batch.color = if (hpRatio < 0.35f) tmpColor.set(1f, 0.72f, 0.72f, 1f) else Color.WHITE
            batch.draw(
                tex,
                drawX - w * 0.5f,
                drawY + bob,
                w,
                h,
                0,
                0,
                tex.width,
                tex.height,
                flipX,
                false,
            )

            if (s.slashTimer > 0.05f && s.type != UnitType.ARCHER) {
                val clashTex = sprites.get("fx_sword_clash")
                val fxX = if (s.side == Side.PLAYER) drawX + 14f else drawX - 30f
                batch.color = Color.WHITE
                batch.draw(clashTex, fxX, drawY + 18f, 22f, 22f)
            }
        }

        // Flying arrows
        val arrowTex = sprites.get("fx_arrow_flight")
        val arrows = battle.arrows
        for (i in arrows.indices) {
            val arrow = arrows[i]
            val flipArrow = arrow.shooterSide == Side.ENEMY
            batch.color = Color.WHITE
            batch.draw(
                arrowTex,
                arrow.currentX + ox - 10f,
                arrow.currentY + oy - 5f,
                20f,
                10f,
                0,
                0,
                arrowTex.width,
                arrowTex.height,
                flipArrow,
                false,
            )
        }
        batch.color = Color.WHITE
        batch.end()

        // 4. Soldier HP micro-bars
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        for (i in sortedSoldiers.indices) {
            val s = sortedSoldiers[i]
            if (s.hp >= s.maxHp * 0.99f) continue
            val ratio = (s.hp / s.maxHp).coerceIn(0f, 1f)
            val bw = 24f
            val drawX = s.x + ox
            val drawY = s.y + oy
            shapes.color = GameUiPalette.SURFACE_HUD
            shapes.rect(drawX - bw * 0.5f, drawY + 52f, bw, 4f)
            shapes.color = if (s.side == Side.PLAYER) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.ACCENT_DANGER
            shapes.rect(drawX - bw * 0.5f, drawY + 52f, bw * ratio, 4f)
        }
        shapes.end()

        // 5. Top live troop count banner over battlefield (zero-alloc StringBuilder)
        batch.begin()
        var pAlive = 0
        var eAlive = 0
        for (i in sortedSoldiers.indices) {
            if (sortedSoldiers[i].side == Side.PLAYER) pAlive++ else eAlive++
        }
        scratchBanner.setLength(0)
        appendUpperAscii(scratchBanner, battle.terrain.label)
        if (battle.isFortSiege && battle.fortOwner != Side.NEUTRAL) {
            scratchBanner.append(if (battle.fortOwner == Side.PLAYER) " [YOUR FORT +45%]" else " [FOE FORT +45%]")
        }
        scratchBanner.append("   YOU ")
        scratchBanner.append(pAlive)
        scratchBanner.append("  vs  ")
        scratchBanner.append(eAlive)
        scratchBanner.append(" FOE")
        GameUiPrimitives.drawCenteredText(
            batch,
            sprites.font,
            layout,
            scratchBanner,
            lay.usableCenterX,
            bannerY,
            scale = BannerTypography.BATTLE_TOP_BANNER,
            color = GameUiPalette.TEXT_PRIMARY,
        )
        batch.end()
    }

    private fun sortSoldiersByYDescending(list: ArrayList<TacticalSoldier>) {
        for (i in 1 until list.size) {
            val key = list[i]
            val keyY = key.y
            var j = i - 1
            while (j >= 0 && list[j].y < keyY) {
                list[j + 1] = list[j]
                j--
            }
            list[j + 1] = key
        }
    }

    private fun appendUpperAscii(sb: StringBuilder, text: String) {
        for (i in text.indices) {
            val c = text[i]
            sb.append(if (c in 'a'..'z') (c.code - 32).toChar() else c)
        }
    }

    private fun spriteKeyFor(s: TacticalSoldier): String {
        val blue = s.side == Side.PLAYER
        val active = s.slashTimer > 0f
        return when (s.type) {
            UnitType.KNIGHT -> when {
                blue && active -> "knight_blue_slash"
                blue -> "knight_blue_idle"
                active -> "knight_red_slash"
                else -> "knight_red_idle"
            }
            UnitType.BARBARIAN -> when {
                blue && active -> "barbarian_blue_axe"
                blue -> "barbarian_blue_run"
                active -> "barbarian_red_axe"
                else -> "barbarian_red_run"
            }
            UnitType.ARCHER -> if (blue) "archer_blue_draw" else "archer_red_draw"
            UnitType.SPY -> if (blue) "spy_blue_sneak" else "spy_red_sneak"
        }
    }
}
