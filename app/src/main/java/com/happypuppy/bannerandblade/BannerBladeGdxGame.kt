package com.happypuppy.bannerandblade

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.utils.ScreenUtils
import com.badlogic.gdx.utils.viewport.ExtendViewport
import com.happypuppy.bannerandblade.audio.BannerAudioController
import com.happypuppy.bannerandblade.data.GameRepository
import com.happypuppy.bannerandblade.input.BannerInputController
import com.happypuppy.bannerandblade.render.BannerSprites
import com.happypuppy.bannerandblade.render.StrategicMapRenderer
import com.happypuppy.bannerandblade.render.TacticalBattleRenderer
import com.happypuppy.bannerandblade.sim.BannerEngine
import com.happypuppy.bannerandblade.sim.BannerLayout
import com.happypuppy.bannerandblade.sim.GamePhase
import com.happypuppy.bannerandblade.sim.SimEvent
import com.happypuppy.bannerandblade.ui.AppBuildInfo
import com.happypuppy.bannerandblade.ui.BannerHudAndModals
import com.happypuppy.bannerandblade.ui.GameUiPalette
import com.happypuppy.bannerandblade.ui.StartupSplashController

class BannerBladeGdxGame(
    private val buildInfo: AppBuildInfo = AppBuildInfo("1.0.0", 1L),
    private val onRateApp: () -> Unit = {},
    private val onOpenPrivacy: () -> Unit = {},
    private val onFirstFrameRendered: () -> Unit = {},
    private val onExitApp: () -> Unit = { Gdx.app.exit() },
) : ApplicationAdapter() {

    private lateinit var uiCam: OrthographicCamera
    private lateinit var uiViewport: ExtendViewport
    private lateinit var batch: SpriteBatch
    private lateinit var shapes: ShapeRenderer

    private lateinit var sprites: BannerSprites
    private lateinit var mapRenderer: StrategicMapRenderer
    private lateinit var tacticalRenderer: TacticalBattleRenderer
    private lateinit var audio: BannerAudioController
    private lateinit var repository: GameRepository
    private lateinit var engine: BannerEngine
    private lateinit var splash: StartupSplashController
    private lateinit var hud: BannerHudAndModals
    private lateinit var inputController: BannerInputController

    private val frameEvents = ArrayList<SimEvent>(16)
    private var firstFrameDispatched = false
    private var toastMessage: String? = null
    private var toastWarning = false
    private var toastTimer = 0f

    override fun create() {
        uiCam = OrthographicCamera()
        uiViewport = ExtendViewport(BannerLayout.BASE_WORLD_W, BannerLayout.BASE_WORLD_H, uiCam)

        batch = SpriteBatch()
        shapes = ShapeRenderer()

        sprites = BannerSprites()
        mapRenderer = StrategicMapRenderer(sprites)
        tacticalRenderer = TacticalBattleRenderer(sprites)
        audio = BannerAudioController()
        repository = GameRepository()

        engine = BannerEngine()
        engine.loadSaveData(repository.load())
        if (buildInfo.systemReducedMotionProvider()) {
            engine.settings.reducedMotion = true
        }

        splash = StartupSplashController()
        hud = BannerHudAndModals(sprites, buildInfo)
        inputController = BannerInputController(
            engine = engine,
            uiViewport = uiViewport,
            mapRenderer = mapRenderer,
            splash = splash,
            hud = hud,
            onSaveRequested = { repository.save(engine.exportSaveData()) },
            onResetProgressRequested = {
                val fresh = repository.resetAll()
                engine.loadSaveData(fresh)
            },
            onOpenPrivacy = onOpenPrivacy,
            onRateApp = onRateApp,
            onEvents = { ev -> audio.handleEvents(ev, engine.settings) },
            onToast = { msg, warn ->
                toastMessage = msg
                toastWarning = warn
                toastTimer = 2.0f
            },
            onExitApp = onExitApp,
        )

        Gdx.input.inputProcessor = inputController
        Gdx.input.setCatchKey(Input.Keys.BACK, true)
    }

    override fun resize(width: Int, height: Int) {
        uiViewport.update(width, height, true)
        val safeH = height.coerceAtLeast(1)
        val scaleY = uiViewport.worldHeight / safeH
        val safeTop = Gdx.graphics.safeInsetTop.toFloat() * scaleY
        val safeBottom = Gdx.graphics.safeInsetBottom.toFloat() * scaleY
        engine.layout.recompute(
            worldW = uiViewport.worldWidth,
            worldH = uiViewport.worldHeight,
            safeTopInset = safeTop,
            safeBottomInset = safeBottom,
        )
    }

    override fun render() {
        val rawDt = Gdx.graphics.deltaTime
        val dt = rawDt.coerceIn(0f, BannerEngine.MAX_FRAME_DT)

        if (toastTimer > 0f) {
            toastTimer -= dt
            if (toastTimer <= 0f) {
                toastMessage = null
            }
        }

        if (splash.isActive) {
            splash.step(dt, engine.settings.reducedMotion || buildInfo.systemReducedMotionProvider())
            if (!splash.isActive) {
                engine.finishIntro()
            }
        } else if (engine.phase == GamePhase.INTRO) {
            engine.finishIntro()
        }

        frameEvents.clear()
        engine.step(dt, frameEvents)
        if (frameEvents.isNotEmpty()) {
            audio.handleEvents(frameEvents, engine.settings)
        }
        audio.updateMusicForPhase(engine.phase, engine.settings)

        ScreenUtils.clear(
            GameUiPalette.BG_CANVAS.r,
            GameUiPalette.BG_CANVAS.g,
            GameUiPalette.BG_CANVAS.b,
            1f,
        )

        uiViewport.apply()
        batch.projectionMatrix = uiCam.combined
        shapes.projectionMatrix = uiCam.combined

        when (engine.phase) {
            GamePhase.STRATEGIC_MAP -> mapRenderer.render(dt, engine, batch, shapes)
            GamePhase.TACTICAL_BATTLE -> tacticalRenderer.render(dt, engine, batch, shapes)
            GamePhase.PAUSED, GamePhase.VICTORY, GamePhase.DEFEAT -> {
                if (engine.phaseBeforePause == GamePhase.TACTICAL_BATTLE && engine.activeBattle != null) {
                    tacticalRenderer.render(dt, engine, batch, shapes)
                } else {
                    mapRenderer.render(dt, engine, batch, shapes)
                }
            }
            else -> Unit
        }

        hud.render(dt, engine, splash, batch, shapes, toastMessage, toastWarning)

        if (!firstFrameDispatched) {
            firstFrameDispatched = true
            onFirstFrameRendered()
        }
    }

    override fun pause() {
        engine.pauseForLifecycle()
        audio.pauseAll()
        repository.save(engine.exportSaveData())
    }

    override fun resume() {
        audio.updateMusicForPhase(engine.phase, engine.settings)
    }

    override fun dispose() {
        repository.save(engine.exportSaveData())
        audio.dispose()
        sprites.dispose()
        batch.dispose()
        shapes.dispose()
    }
}
