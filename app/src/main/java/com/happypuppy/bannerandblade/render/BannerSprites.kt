package com.happypuppy.bannerandblade.render

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.happypuppy.bannerandblade.sim.CommanderId
import com.happypuppy.bannerandblade.sim.TerrainType

/**
 * Centralized asset holder for all 6 backdrops, 40 sprites, brand logo, and bitmap font.
 * Disposes every native GPU resource inside dispose().
 */
class BannerSprites {

    val font = BitmapFont(Gdx.files.internal("fonts/arcade_ui.fnt"))
    val happyPuppyLogo = loadLinear("images/happy_puppy_logo.png")

    private val textures = HashMap<String, Texture>(64)

    init {
        font.setUseIntegerPositions(false)
        font.region.texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)

        val backdropNames = listOf(
            "bg_battle_plains",
            "bg_battle_forest",
            "bg_battle_mountain",
            "bg_battle_bridge",
            "bg_battle_fort",
            "bg_battle_desert",
        )
        for (name in backdropNames) {
            textures[name] = loadLinear("sprites/$name.png")
        }

        val spriteNames = listOf(
            "tile_plains", "tile_road", "tile_forest", "tile_hill", "tile_mountain",
            "tile_river", "tile_bridge", "tile_swamp", "tile_desert",
            "struct_village", "struct_fort", "struct_banner_flag",
            "token_player_knight", "token_player_mixed", "token_enemy_crimson", "token_spy_cloak",
            "knight_blue_idle", "knight_blue_slash", "knight_red_idle", "knight_red_slash",
            "barbarian_blue_run", "barbarian_blue_axe", "barbarian_red_run", "barbarian_red_axe",
            "archer_blue_draw", "archer_red_draw", "spy_blue_sneak", "spy_red_sneak",
            "fx_arrow_flight", "fx_sword_clash", "fx_dust_puff", "fx_supply_crate",
            "portrait_ivan", "portrait_athena", "portrait_alexander", "portrait_caesar",
            "portrait_genghis", "portrait_napoleon", "portrait_geronimo", "portrait_suntzu",
        )
        for (name in spriteNames) {
            textures[name] = loadLinear("sprites/$name.png")
        }
    }

    private fun loadLinear(path: String): Texture {
        return Texture(Gdx.files.internal(path)).apply {
            setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
        }
    }

    fun get(key: String): Texture = textures[key] ?: textures.getValue("tile_plains")

    fun backdropFor(terrain: TerrainType): Texture = get(terrain.backdropKey)

    fun portraitFor(commanderId: CommanderId): Texture = get(commanderId.portraitKey)

    fun tileSpriteFor(terrain: TerrainType): Texture = when (terrain) {
        TerrainType.PLAINS -> get("tile_plains")
        TerrainType.ROAD -> get("tile_road")
        TerrainType.BRIDGE -> get("tile_bridge")
        TerrainType.FOREST -> get("tile_forest")
        TerrainType.HILLS -> get("tile_hill")
        TerrainType.DESERT -> get("tile_desert")
        TerrainType.RIVER -> get("tile_river")
        TerrainType.SWAMP -> get("tile_swamp")
        TerrainType.MOUNTAIN -> get("tile_mountain")
        TerrainType.VILLAGE -> get("struct_village")
        TerrainType.FORT -> get("struct_fort")
    }

    fun dispose() {
        font.dispose()
        happyPuppyLogo.dispose()
        for (tex in textures.values) {
            tex.dispose()
        }
        textures.clear()
    }
}
