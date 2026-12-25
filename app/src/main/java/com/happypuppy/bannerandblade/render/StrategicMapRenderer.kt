package com.happypuppy.bannerandblade.render

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.happypuppy.bannerandblade.sim.BannerEngine
import com.happypuppy.bannerandblade.sim.BannerTypography
import com.happypuppy.bannerandblade.sim.GridPos
import com.happypuppy.bannerandblade.sim.Side
import com.happypuppy.bannerandblade.sim.SquadAndVisibilitySystem
import com.happypuppy.bannerandblade.sim.SquadState
import com.happypuppy.bannerandblade.sim.TerrainType
import com.happypuppy.bannerandblade.ui.GameUiPalette
import com.happypuppy.bannerandblade.ui.GameUiPrimitives
import kotlin.math.sin

/**
 * Renders the 18x11 Strategic Theater Map, fog of war, A* path previews,
 * live supply tethers, squad standards, and the paused Overview Map.
 * Zero per-frame heap allocations inside render().
 */
class StrategicMapRenderer(
    private val sprites: BannerSprites,
) {
    private val layout = GlyphLayout()
    private val tmpColor = Color()
    private val scratchSortedSquads = ArrayList<SquadState>(24)
    private val scratchText = StringBuilder(16)
    private var visibleCache = BooleanArray(0)
    private var animTime = 0f

    // Cached map screen projection parameters for touch unprojection
    var lastOriginX: Float = 0f
        private set
    var lastOriginY: Float = 0f
        private set
    var lastTileSize: Float = 42f
        private set

    fun updateProjection(engine: BannerEngine) {
        val play = engine.layout.playfieldRect
        val map = engine.map
        val baseTile = minOf((play.w - 28f) / map.width, (play.h - 16f) / map.height)
        val zoom = if (engine.overviewOpen) 0.94f else engine.mapZoom.coerceIn(0.85f, 2.0f)
        val tileSize = baseTile * zoom
        val totalW = tileSize * map.width
        val totalH = tileSize * map.height
        val panX = if (engine.overviewOpen) 0f else engine.mapPanX
        val panY = if (engine.overviewOpen) 0f else engine.mapPanY

        lastTileSize = tileSize
        lastOriginX = play.x + (play.w - totalW) * 0.5f + panX
        lastOriginY = play.y + (play.h - totalH) * 0.5f + panY
    }

    fun worldToGrid(worldX: Float, worldY: Float, engine: BannerEngine): GridPos? {
        updateProjection(engine)
        val gx = ((worldX - lastOriginX) / lastTileSize).toInt()
        val gy = ((worldY - lastOriginY) / lastTileSize).toInt()
        return if (engine.map.inBounds(gx, gy)) GridPos(gx, gy) else null
    }

    fun render(
        dt: Float,
        engine: BannerEngine,
        batch: SpriteBatch,
        shapes: ShapeRenderer,
    ) {
        if (!engine.effectiveReducedMotion) {
            animTime += dt
        }
        updateProjection(engine)
        val map = engine.map
        val ts = lastTileSize
        val ox = lastOriginX
        val oy = lastOriginY

        if (visibleCache.size != map.width * map.height) {
            visibleCache = BooleanArray(map.width * map.height)
        }
        SquadAndVisibilitySystem.computeVisibleTiles(map, engine.squads, Side.PLAYER, visibleCache)

        // 1. Dark theater board frame
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.BG_CANVAS
        shapes.rect(0f, 0f, engine.layout.worldW, engine.layout.worldH)
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            ox - 6f,
            oy - 6f,
            ts * map.width + 12f,
            ts * map.height + 12f,
            10f,
            GameUiPalette.SURFACE_HUD,
        )
        // Base tile ground tint under sprites so edges join seamlessly
        for (y in 0 until map.height) {
            for (x in 0 until map.width) {
                val tile = map.tileAt(x, y)
                shapes.color = tileBaseColor(tile.terrain)
                shapes.rect(ox + x * ts, oy + y * ts, ts, ts)
            }
        }
        shapes.end()

        // 2. Terrain sprites, structures & faction flags
        batch.begin()
        for (y in 0 until map.height) {
            for (x in 0 until map.width) {
                val tile = map.tileAt(x, y)
                val tx = ox + x * ts
                val ty = oy + y * ts
                val tex = sprites.tileSpriteFor(tile.terrain)
                if (tile.terrain == TerrainType.VILLAGE || tile.terrain == TerrainType.FORT) {
                    batch.color = Color.WHITE
                    batch.draw(sprites.get("tile_plains"), tx, ty, ts, ts)
                    val tint = when (tile.owner) {
                        Side.PLAYER -> tmpColor.set(0.82f, 0.92f, 1.0f, 1f)
                        Side.ENEMY -> tmpColor.set(1.0f, 0.78f, 0.78f, 1f)
                        Side.NEUTRAL -> Color.WHITE
                    }
                    batch.color = tint
                    batch.draw(tex, tx + ts * 0.06f, ty + ts * 0.06f, ts * 0.88f, ts * 0.88f)
                } else {
                    batch.color = Color.WHITE
                    batch.draw(tex, tx, ty, ts, ts)
                }

                if (tile.hasFlag) {
                    val flagColor = when (tile.flagOwner) {
                        Side.PLAYER -> GameUiPalette.ACCENT_PRIMARY
                        Side.ENEMY -> GameUiPalette.ACCENT_DANGER
                        Side.NEUTRAL -> GameUiPalette.TEXT_SECONDARY
                    }
                    batch.color = flagColor
                    val fw = ts * 0.52f
                    batch.draw(sprites.get("struct_banner_flag"), tx + ts * 0.45f, ty + ts * 0.35f, fw, fw)
                }
            }
        }
        batch.color = Color.WHITE
        batch.end()

        // 3. Fog of War shroud + supply tether lines + A* path preview + selection rings
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)

        // Subtle grid lines
        shapes.color = tmpColor.set(0.05f, 0.08f, 0.14f, 0.30f)
        for (x in 0..map.width) {
            shapes.rect(ox + x * ts - 0.5f, oy, 1f, ts * map.height)
        }
        for (y in 0..map.height) {
            shapes.rect(ox, oy + y * ts - 0.5f, ts * map.width, 1f)
        }

        // Fog of War overlay
        if (map.fogOfWar) {
            shapes.color = tmpColor.set(0.03f, 0.05f, 0.11f, 0.68f)
            for (y in 0 until map.height) {
                for (x in 0 until map.width) {
                    if (!visibleCache[y * map.width + x]) {
                        shapes.rect(ox + x * ts, oy + y * ts, ts, ts)
                    }
                }
            }
        }

        // Live supply-line tether for selected squad
        val selected = engine.selectedSquad()
        if (selected != null) {
            val sx = ox + selected.worldX * ts
            val sy = oy + selected.worldY * ts
            val tether = selected.tetherTile
            if (tether != null) {
                val tx = ox + (tether.x + 0.5f) * ts
                val ty = oy + (tether.y + 0.5f) * ts
                shapes.color = GameUiPalette.ACCENT_SUCCESS
                drawDottedLine(shapes, sx, sy, tx, ty, 8f, 3f)
            }
            // Selected squad highlight pulse ring
            val pulse = if (engine.effectiveReducedMotion) 1f else (0.85f + 0.15f * sin(animTime * 5f))
            shapes.color = tmpColor.set(
                GameUiPalette.ACCENT_PRIMARY.r,
                GameUiPalette.ACCENT_PRIMARY.g,
                GameUiPalette.ACCENT_PRIMARY.b,
                0.35f * pulse,
            )
            shapes.circle(sx, sy, ts * 0.54f, 20)
        }

        // A* route preview breadcrumbs & hazard markers
        val preview = engine.pathPreview
        if (preview != null && preview.reachable && selected != null) {
            var px = ox + selected.worldX * ts
            var py = oy + selected.worldY * ts
            for (wp in preview.waypoints) {
                val wx = ox + (wp.x + 0.5f) * ts
                val wy = oy + (wp.y + 0.5f) * ts
                val tile = map.tileAt(wp)
                val isHazard = ((tile.terrain == TerrainType.RIVER || tile.terrain == TerrainType.SWAMP) &&
                    map.waterDanger.attritionPerSecond > 0f) ||
                    (tile.terrain == TerrainType.MOUNTAIN && map.mountainDanger.attritionPerSecond > 0f)
                shapes.color = if (isHazard) GameUiPalette.ACCENT_WARN else GameUiPalette.ACCENT_PRIMARY
                shapes.rectLine(px, py, wx, wy, 2.5f)
                shapes.circle(wx, wy, if (isHazard) 5.5f else 3.5f, 12)
                px = wx
                py = wy
            }
        }
        shapes.end()

        // 4. Squad standards & micro meters
        scratchSortedSquads.clear()
        for (sq in engine.squads) {
            if (sq.totalSoldiers <= 0) continue
            if (sq.side == Side.ENEMY && !SquadAndVisibilitySystem.isSquadVisibleToSide(map, engine.squads, sq, Side.PLAYER)) {
                continue
            }
            scratchSortedSquads.add(sq)
        }

        batch.begin()
        for (sq in scratchSortedSquads) {
            val sx = ox + sq.worldX * ts
            val sy = oy + sq.worldY * ts
            val texKey = when {
                sq.isSoloSpy -> "token_spy_cloak"
                sq.side == Side.ENEMY -> "token_enemy_crimson"
                sq.knights >= sq.barbarians + sq.archers -> "token_player_knight"
                else -> "token_player_mixed"
            }
            val size = ts * 0.84f
            batch.color = Color.WHITE
            batch.draw(sprites.get(texKey), sx - size * 0.5f, sy - size * 0.5f, size, size)
        }
        batch.end()

        // Squad food/condition micro-bars & warning rings
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        for (sq in scratchSortedSquads) {
            val sx = ox + sq.worldX * ts
            val sy = oy + sq.worldY * ts
            val barW = ts * 0.72f
            val bx = sx - barW * 0.5f
            val by = sy - ts * 0.50f

            // Warning ring when food < 20% or condition < 30%
            if (sq.side == Side.PLAYER && (sq.isRationing || sq.condition < 30f)) {
                shapes.color = if (sq.isRationing) GameUiPalette.ACCENT_DANGER else GameUiPalette.ACCENT_WARN
                shapes.circle(sx, sy + ts * 0.42f, 5f, 10)
            }

            // Condition bar (cyan/green) + Food bar (amber)
            shapes.color = GameUiPalette.SURFACE_HUD
            shapes.rect(bx - 1f, by - 1f, barW + 2f, 8f)
            shapes.color = if (sq.condition < 30f) GameUiPalette.ACCENT_DANGER else GameUiPalette.ACCENT_SUCCESS
            shapes.rect(bx, by + 3.5f, barW * (sq.condition / 100f).coerceIn(0f, 1f), 3f)
            shapes.color = if (sq.isRationing) GameUiPalette.ACCENT_DANGER else GameUiPalette.ACCENT_WARN
            shapes.rect(bx, by, barW * (sq.food / 100f).coerceIn(0f, 1f), 2.5f)
        }
        shapes.end()

        // Squad count badges + ETA badge
        batch.begin()
        for (i in scratchSortedSquads.indices) {
            val sq = scratchSortedSquads[i]
            val sx = ox + sq.worldX * ts
            val sy = oy + sq.worldY * ts
            val labelColor = if (sq.side == Side.PLAYER) GameUiPalette.TEXT_PRIMARY else GameUiPalette.ACCENT_DANGER
            scratchText.setLength(0)
            scratchText.append(sq.totalSoldiers)
            GameUiPrimitives.drawCenteredText(
                batch,
                sprites.font,
                layout,
                scratchText,
                sx,
                sy + ts * 0.40f,
                scale = BannerTypography.MAP_SQUAD_COUNT,
                color = labelColor,
            )
        }
        if (preview != null && preview.reachable && engine.previewDestination != null) {
            val dst = engine.previewDestination!!
            val dx = ox + (dst.x + 0.5f) * ts
            val dy = oy + (dst.y + 0.9f) * ts
            scratchText.setLength(0)
            scratchText.append(preview.etaSeconds.toInt().coerceAtLeast(1))
            scratchText.append('s')
            GameUiPrimitives.drawCenteredText(
                batch,
                sprites.font,
                layout,
                scratchText,
                dx,
                dy,
                scale = BannerTypography.MAP_ETA_BADGE,
                color = GameUiPalette.ACCENT_PRIMARY,
            )
        }
        batch.end()
    }

    private fun drawDottedLine(
        shapes: ShapeRenderer,
        x0: Float,
        y0: Float,
        x1: Float,
        y1: Float,
        spacing: Float,
        radius: Float,
    ) {
        val dx = x1 - x0
        val dy = y1 - y0
        val len = kotlin.math.hypot(dx, dy)
        if (len < 1f) return
        val steps = (len / spacing).toInt().coerceIn(1, 60)
        for (i in 0..steps) {
            val t = i.toFloat() / steps
            shapes.circle(x0 + dx * t, y0 + dy * t, radius, 8)
        }
    }

    private fun tileBaseColor(terrain: TerrainType): Color = when (terrain) {
        TerrainType.PLAINS -> tmpColor.set(0.18f, 0.34f, 0.18f, 1f)
        TerrainType.ROAD -> tmpColor.set(0.36f, 0.30f, 0.22f, 1f)
        TerrainType.BRIDGE -> tmpColor.set(0.16f, 0.32f, 0.50f, 1f)
        TerrainType.FOREST -> tmpColor.set(0.11f, 0.24f, 0.14f, 1f)
        TerrainType.HILLS -> tmpColor.set(0.32f, 0.31f, 0.20f, 1f)
        TerrainType.DESERT -> tmpColor.set(0.55f, 0.41f, 0.20f, 1f)
        TerrainType.RIVER -> tmpColor.set(0.10f, 0.26f, 0.48f, 1f)
        TerrainType.SWAMP -> tmpColor.set(0.14f, 0.22f, 0.16f, 1f)
        TerrainType.MOUNTAIN -> tmpColor.set(0.24f, 0.26f, 0.31f, 1f)
        TerrainType.VILLAGE -> tmpColor.set(0.22f, 0.34f, 0.19f, 1f)
        TerrainType.FORT -> tmpColor.set(0.26f, 0.28f, 0.32f, 1f)
    }
}
