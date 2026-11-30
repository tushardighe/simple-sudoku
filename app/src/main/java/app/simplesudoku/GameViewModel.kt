package app.simplesudoku

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.simplesudoku.domain.BoardSpec
import app.simplesudoku.domain.FetchError
import app.simplesudoku.domain.Game
import app.simplesudoku.domain.GameCodec
import app.simplesudoku.domain.Generator
import app.simplesudoku.domain.Level
import app.simplesudoku.domain.SettingLine
import app.simplesudoku.domain.Settings
import app.simplesudoku.domain.SheetCache
import app.simplesudoku.domain.SheetSettings
import app.simplesudoku.platform.FetchResult
import app.simplesudoku.platform.SheetFetcher
import app.simplesudoku.platform.Sounds
import app.simplesudoku.platform.Storage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Screen { Game, Setup }

/** What the Setup screen shows about the sheet. */
data class SetupState(
    val link: String = "",
    val fetching: Boolean = false,
    val fetchedAt: Long = 0,
    val error: FetchError? = null,
    val lines: List<SettingLine> = emptyList(),
)

data class UiState(
    /** Null until the saved puzzle is read, and while a new one takes long to make. */
    val game: Game? = null,
    /** Show the empty board frame: a puzzle has been on its way for more than 300 ms. */
    val showFrame: Boolean = false,
    /** A new puzzle is being made; taps on the old one are ignored. */
    val busy: Boolean = true,
    val settings: Settings = Settings(),
    val screen: Screen = Screen.Game,
    /** The "Start a new game?" card is showing. */
    val askNew: Boolean = false,
    val setup: SetupState = SetupState(),
)

class GameViewModel(app: Application) : AndroidViewModel(app) {

    private val storage = Storage(app)
    private val sounds = Sounds()

    // Saves run one at a time, in order, and are not cancelled when the screen goes away.
    private val saver = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var sheet = SheetCache()
    private var loaded = false
    private var generation: Job? = null
    private var fetch: Job? = null
    private val lastTap = HashMap<String, Long>()

    init {
        viewModelScope.launch {
            val (cache, saved) = withContext(Dispatchers.IO) { storage.readSheet() to storage.readGame() }
            sheet = cache
            publishSheet()
            loaded = true
            val game = saved?.let(GameCodec::decode)
            when {
                game != null -> _state.update { it.copy(game = game, busy = false) }
                // A damaged save falls back to a fresh gentle puzzle (PRD 11).
                saved != null -> newGame(Level.Gentle)
                else -> newGame(_state.value.settings.level)
            }
            fetchIfStale()
        }
    }

    // ---- Playing ----

    fun onCell(cell: Int) = play("cell$cell") { it.select(cell) }

    fun onKey(digit: Int) = play("key$digit") { it.place(digit) }

    fun onErase() = play("erase") { it.erase() }

    fun onUndo() = play("undo") { it.undo() }

    fun onHelp() = play("help") { it.help() }

    /** Applies one tap of hers. A tap that changes nothing makes no sound and saves nothing. */
    private fun play(control: String, change: (Game) -> Game) {
        val before = _state.value
        val game = before.game ?: return
        if (before.busy || game.finished || !accept(control)) return
        val next = change(game)
        if (next === game) return
        _state.update { it.copy(game = next) }
        click()
        if (next.finished && before.settings.sounds) sounds.chime()
        save(next)
    }

    fun onNewGame() {
        val state = _state.value
        val game = state.game ?: return
        if (state.busy || !accept("new")) return
        click()
        if (game.finished) newGame(state.settings.level) else _state.update { it.copy(askNew = true) }
    }

    fun onKeepPlaying() {
        if (!_state.value.askNew || !accept("keep")) return
        click()
        dismissNewGame()
    }

    /** Tapping outside the card, or system Back. */
    fun dismissNewGame() = _state.update { it.copy(askNew = false) }

    fun onConfirmNewGame() {
        val state = _state.value
        if (state.busy || !accept("confirm")) return
        click()
        newGame(state.settings.level)
    }

    /** Debounce: a second tap on the same control within 300 ms is ignored (PRD 5.3). */
    private fun accept(control: String): Boolean {
        val now = SystemClock.elapsedRealtime()
        val last = lastTap[control]
        if (last != null && now - last < DEBOUNCE_MILLIS) return false
        lastTap[control] = now
        return true
    }

    private fun click() {
        if (_state.value.settings.sounds) sounds.click()
    }

    private fun newGame(level: Level) {
        if (generation?.isActive == true) return
        val spec = BoardSpec.of(_state.value.settings.boardSize) ?: BoardSpec.Nine
        generation = viewModelScope.launch {
            _state.update { it.copy(busy = true, askNew = false) }
            // Usually ready at once. Past 300 ms, show the empty frame and nothing else until it is.
            val frame = launch {
                delay(FRAME_AFTER_MILLIS)
                _state.update { it.copy(game = null, showFrame = true) }
            }
            val puzzle = withContext(Dispatchers.Default) { Generator.generate(spec, level) }
            frame.cancel()
            val game = Game.start(puzzle)
            _state.update { it.copy(game = game, showFrame = false, busy = false) }
            save(game)
        }
    }

    private fun save(game: Game) {
        saver.launch { storage.writeGame(GameCodec.encode(game)) }
    }

    // ---- Setup and the settings sheet ----

    fun openSetup() = _state.update { it.copy(screen = Screen.Setup, askNew = false) }

    fun closeSetup() = _state.update { it.copy(screen = Screen.Game) }

    fun onSaveLink(text: String) {
        val link = text.trim()
        fetch?.cancel()
        // With the link removed there is no sheet, so the game returns to the defaults.
        sheet = if (link.isEmpty()) SheetCache() else sheet.copy(link = link, error = null)
        persistSheet()
        publishSheet(fetching = false)
        fetchNow()
    }

    fun onRefresh() = fetchNow()

    /** The app came to the foreground (PRD 8.3). */
    fun onForegrounded() {
        if (loaded) fetchIfStale()
    }

    private fun fetchIfStale() {
        val age = System.currentTimeMillis() - sheet.fetchedAt
        if (age > STALE_MILLIS || age < 0) fetchNow()
    }

    private fun fetchNow() {
        val link = sheet.link
        if (link.isEmpty() || fetch?.isActive == true) return
        val url = SheetSettings.fetchUrl(link)
        if (url == null) {
            sheet = sheet.copy(error = FetchError.BadLink)
            persistSheet()
            publishSheet()
            return
        }
        fetch = viewModelScope.launch {
            publishSheet(fetching = true)
            val result = withContext(Dispatchers.IO) { SheetFetcher.fetch(url) }
            sheet = when (result) {
                is FetchResult.Ok ->
                    // Google answers with the first tab when there is none named Sudoku, so a tab
                    // holding no setting at all is an error, and the last good settings stay.
                    if (SheetSettings.parse(result.text).recognised) {
                        sheet.copy(csv = result.text, fetchedAt = System.currentTimeMillis(), error = null)
                    } else {
                        sheet.copy(error = FetchError.NoSudokuTab)
                    }
                FetchResult.Unreachable -> sheet.copy(error = FetchError.Unreachable)
                FetchResult.NotASheet -> sheet.copy(error = FetchError.NotShared)
            }
            persistSheet()
            publishSheet(fetching = false)
        }
    }

    private fun persistSheet() {
        val cache = sheet
        saver.launch { storage.writeSheet(cache) }
    }

    /** Puts the settings now in force, and what Setup says about them, on screen. */
    private fun publishSheet(fetching: Boolean = _state.value.setup.fetching) {
        val report = SheetSettings.parse(sheet.csv)
        _state.update {
            it.copy(
                settings = report.settings,
                setup = SetupState(sheet.link, fetching, sheet.fetchedAt, sheet.error, report.lines),
            )
        }
    }

    override fun onCleared() {
        sounds.release()
    }

    private companion object {
        const val DEBOUNCE_MILLIS = 300L
        const val FRAME_AFTER_MILLIS = 300L
        const val STALE_MILLIS = 15 * 60 * 1000L
    }
}
