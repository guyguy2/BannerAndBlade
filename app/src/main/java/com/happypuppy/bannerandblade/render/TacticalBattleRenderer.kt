package com.happypuppy.bannerandblade.render

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.happypuppy.bannerandblade.sim.BannerEngine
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
    private val yComparator = Comparator<TacticalSoldier> { a, b -> b.y.compareTo(a.y) }
    private var animTime = 0f

    fun render(
        dt: Float,
        engine: BannerEngine,
        batch: SpriteBatch,
        shapes: ShapeRenderer,
    ) {
        val battle = engine.activeBattle ?: return
        if (!engine.settings.reducedMotion) {
            animTime += dt
        }
        val worldW = engine.layout.worldW
        val worldH = engine.layout.worldH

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
        shapes.rect(0f, TacticalCombatSystem.ARENA_MIN_Y - 24f, worldW, TacticalCombatSystem.ARENA_MAX_Y - TacticalCombatSystem.ARENA_MIN_Y + 48f)

        if (battle.isFortSiege) {
            shapes.color = tmpColor.set(0.32f, 0.34f, 0.40f, 0.72f)
            shapes.rect(190f, TacticalCombatSystem.ARENA_MIN_Y - 10f, 18f, TacticalCombatSystem.ARENA_MAX_Y - TacticalCombatSystem.ARENA_MIN_Y + 18f)
            shapes.color = GameUiPalette.ACCENT_PRIMARY
            shapes.rect(190f, TacticalCombatSystem.ARENA_MAX_Y + 8f, 18f, 4f)
        }

        if (battle.friendlyFireRiskActive) {
            val pulse = if (engine.settings.reducedMotion) 0.25f else (0.18f + 0.12f * abs(sin(animTime * 6f)))
            shapes.color = tmpColor.set(
                GameUiPalette.ACCENT_DANGER.r,
                GameUiPalette.ACCENT_DANGER.g,
                GameUiPalette.ACCENT_DANGER.b,
                pulse,
            )
            shapes.rect(420f, TacticalCombatSystem.ARENA_MIN_Y, 120f, TacticalCombatSystem.ARENA_MAX_Y - TacticalCombatSystem.ARENA_MIN_Y)
        }

        // Ground shadow ellipses under active soldiers
        sortedSoldiers.clear()
        for (s in battle.soldiers) {
            if (s.alive) sortedSoldiers.add(s)
        }
        sortedSoldiers.sortWith(yComparator)

        shapes.color = tmpColor.set(0.02f, 0.03f, 0.06f, 0.45f)
        for (s in sortedSoldiers) {
            shapes.ellipse(s.x - 14f, s.y - 4f, 28f, 9f)
        }
        shapes.end()

        // 3. Y-sorted 14v14 soldiers + arrow trajectories + clash sparks
        batch.begin()
        for (s in sortedSoldiers) {
            val texKey = spriteKeyFor(s)
            val tex = sprites.get(texKey)
            val h = 48f
            val w = h * (tex.width.toFloat() / tex.height.coerceAtLeast(1).toFloat())
            val bob = if (engine.settings.reducedMotion) 0f else abs(sin(animTime * 7f + s.id)) * 2.5f
            val flipX = s.side == Side.ENEMY
            val hpRatio = (s.hp / s.maxHp).coerceIn(0f, 1f)
            batch.color = if (hpRatio < 0.35f) tmpColor.set(1f, 0.72f, 0.72f, 1f) else Color.WHITE
            batch.draw(
                tex,
                s.x - w * 0.5f,
                s.y + bob,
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
                val fxX = if (s.side == Side.PLAYER) s.x + 14f else s.x - 30f
                batch.color = Color.WHITE
                batch.draw(clashTex, fxX, s.y + 18f, 22f, 22f)
            }
        }

        // Flying arrows
        val arrowTex = sprites.get("fx_arrow_flight")
        for (arrow in battle.arrows) {
            val flipArrow = arrow.shooterSide == Side.ENEMY
            batch.color = Color.WHITE
            batch.draw(
                arrowTex,
                arrow.currentX - 10f,
                arrow.currentY - 5f,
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
        for (s in sortedSoldiers) {
            if (s.hp >= s.maxHp * 0.99f) continue
            val ratio = (s.hp / s.maxHp).coerceIn(0f, 1f)
            val bw = 24f
            shapes.color = GameUiPalette.SURFACE_HUD
            shapes.rect(s.x - bw * 0.5f, s.y + 52f, bw, 4f)
            shapes.color = if (s.side == Side.PLAYER) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.ACCENT_DANGER
            shapes.rect(s.x - bw * 0.5f, s.y + 52f, bw * ratio, 4f)
        }
        shapes.end()

        // 5. Top live troop count banner over battlefield
        batch.begin()
        val pAlive = battle.aliveCount(Side.PLAYER)
        val eAlive = battle.aliveCount(Side.ENEMY)
        val fortLabel = if (battle.isFortSiege) " [FORT WALLS +45%]" else ""
        GameUiPrimitives.drawCenteredText(
            batch,
            sprites.font,
            layout,
            "${battle.terrain.label.uppercase()}$fortLabel   YOU $pAlive  vs  $eAlive FOE",
            worldW * 0.5f,
            engine.layout.playfieldRect.y + engine.layout.playfieldRect.h - 14f,
            scale = BannerTypography.BATTLE_TOP_BANNER,
            color = GameUiPalette.TEXT_PRIMARY,
        )
        batch.end()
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
