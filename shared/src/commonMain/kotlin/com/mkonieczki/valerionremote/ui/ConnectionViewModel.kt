package com.mkonieczki.valerionremote.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mkonieczki.valerionremote.data.ProjectorPrefs
import com.mkonieczki.valerionremote.net.LevelCheck
import com.mkonieczki.valerionremote.net.PICTURE_LIST_READING
import com.mkonieczki.valerionremote.net.PictureGroup
import com.mkonieczki.valerionremote.net.Scene
import com.mkonieczki.valerionremote.net.StepOutcome
import com.mkonieczki.valerionremote.net.PICTURE_MODE_NOT_SWITCHED_MESSAGE
import com.mkonieczki.valerionremote.net.decodeLearnedLists
import com.mkonieczki.valerionremote.net.decodeScenes
import com.mkonieczki.valerionremote.net.encodeLearnedLists
import com.mkonieczki.valerionremote.net.encodeScenes
import com.mkonieczki.valerionremote.net.parsePictureList
import com.mkonieczki.valerionremote.net.pictureListGroup
import com.mkonieczki.valerionremote.net.planScene
import com.mkonieczki.valerionremote.net.recordLearnedList
import com.mkonieczki.valerionremote.net.rewriteScenesForList
import com.mkonieczki.valerionremote.net.runScene
import com.mkonieczki.valerionremote.net.sceneMessage
import com.mkonieczki.valerionremote.net.decodeGameSightings
import com.mkonieczki.valerionremote.net.encodeGameSightings
import com.mkonieczki.valerionremote.net.recordGameSighting
import com.mkonieczki.valerionremote.net.levelPressBlocked
import com.mkonieczki.valerionremote.net.RECEIVER_MESSAGE
import com.mkonieczki.valerionremote.net.checkReadBack
import com.mkonieczki.valerionremote.net.readBackDelayMs
import com.mkonieczki.valerionremote.net.ECHO_WINDOW_MS
import com.mkonieczki.valerionremote.net.muteToggle
import com.mkonieczki.valerionremote.net.unmuteFollowUp
import com.mkonieczki.valerionremote.net.receiverLockClears
import com.mkonieczki.valerionremote.net.invalidatesVolumeReading
import com.mkonieczki.valerionremote.net.settlesPendingLevel
import com.mkonieczki.valerionremote.net.DEFAULT_VOLUME_PRESETS
import com.mkonieczki.valerionremote.net.HIGHEST_LEVEL_MESSAGE
import com.mkonieczki.valerionremote.net.LOWEST_LEVEL_MESSAGE
import com.mkonieczki.valerionremote.net.LevelStep
import com.mkonieczki.valerionremote.net.decodePresets
import com.mkonieczki.valerionremote.net.encodePresets
import com.mkonieczki.valerionremote.net.stepLevel
import com.mkonieczki.valerionremote.net.AwolCommand
import com.mkonieczki.valerionremote.net.AwolCommands
import com.mkonieczki.valerionremote.net.AwolResponse
import com.mkonieczki.valerionremote.net.CINEMA
import com.mkonieczki.valerionremote.net.CodeProblem
import com.mkonieczki.valerionremote.net.DiscoveredProjector
import com.mkonieczki.valerionremote.net.PollOutcome
import com.mkonieczki.valerionremote.net.ProjectorAvailability
import com.mkonieczki.valerionremote.net.REPLY_TIMEOUT_MS
import com.mkonieczki.valerionremote.net.RoundVerdict
import com.mkonieczki.valerionremote.net.SendOutcome
import com.mkonieczki.valerionremote.net.SendReceipt
import com.mkonieczki.valerionremote.net.codeProblemAfterSend
import com.mkonieczki.valerionremote.net.UnansweredRoundAction
import com.mkonieczki.valerionremote.net.backgroundReconnectAddress
import com.mkonieczki.valerionremote.net.unansweredRoundAction
import com.mkonieczki.valerionremote.net.pollRoundVerdict
import com.mkonieczki.valerionremote.net.productModelOf
import com.mkonieczki.valerionremote.net.Reading
import com.mkonieczki.valerionremote.net.Recovery
import com.mkonieczki.valerionremote.net.ReplyEffect
import com.mkonieczki.valerionremote.net.ReplyRouter
import com.mkonieczki.valerionremote.net.SentKind
import com.mkonieczki.valerionremote.net.PICTURE_RECHECK_DELAY_MS
import com.mkonieczki.valerionremote.net.PicturePanel
import com.mkonieczki.valerionremote.net.nextShownPanel
import com.mkonieczki.valerionremote.net.picturePanelOf
import com.mkonieczki.valerionremote.net.commandName
import com.mkonieczki.valerionremote.net.parameter
import com.mkonieczki.valerionremote.net.pictureRecheckMessage
import com.mkonieczki.valerionremote.net.isTheaterByItsSheetName
import com.mkonieczki.valerionremote.net.pruneStale
import com.mkonieczki.valerionremote.net.replyErrorShown
import com.mkonieczki.valerionremote.net.query
import com.mkonieczki.valerionremote.net.recoveryFor
import com.mkonieczki.valerionremote.net.withPictureModeName
import com.mkonieczki.valerionremote.net.replyEffect
import com.mkonieczki.valerionremote.net.ProjectorBusyException
import com.mkonieczki.valerionremote.net.ProjectorRefusedException
import com.mkonieczki.valerionremote.net.ProjectorSecurityCodeNeededException
import com.mkonieczki.valerionremote.net.ProjectorSecurityCodeWrongException
import com.mkonieczki.valerionremote.net.sanitizeSecurityCode
import com.mkonieczki.valerionremote.net.WakeOnLan
import com.mkonieczki.valerionremote.net.POWER_ON_RETRY_WINDOW_MS
import com.mkonieczki.valerionremote.net.WAKE_DISPLAY_WINDOW_MS
import com.mkonieczki.valerionremote.net.wakeInProgress
import com.mkonieczki.valerionremote.net.Wake
import com.mkonieczki.valerionremote.net.WakeStatus
import com.mkonieczki.valerionremote.net.WAKE_SWITCH_GRACE_MS
import com.mkonieczki.valerionremote.net.WakeRoundsResult
import com.mkonieczki.valerionremote.net.wakeRounds
import com.mkonieczki.valerionremote.net.projectorAvailability
import com.mkonieczki.valerionremote.ui.theme.AppTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.launch
import kotlin.concurrent.Volatile
import kotlinx.io.IOException

private const val POLL_INTERVAL_MS = 3_000L

// The reading that says whether the projector is on (%1POWR ?), by command name.
/** One armed read-back after an ERR4; compared by identity so a newer one isn't expired by an older one. */
private class PictureRecheck(val sent: String?)

private val POWER_READING = AwolCommands.POWER_QUERY.commandName
private val VOLUME_READING_NAME = AwolCommands.VOLUME_QUERY.commandName
private val MUTE_READING_NAME = AwolCommands.MUTE_QUERY.commandName
// How long an unmute check waits for %1AVMT's answer (replies take ~0.1 s on a Max).
// Short, so a volume-up step and its read-back land inside the Sound key's 2 s of showing the tap.
private const val MUTE_ANSWER_WAIT_MS = 300L
// How long LEVEL shows the level it sent if no volume answer comes (the same wait as the Sound key).
private const val PENDING_LEVEL_MS = 2_000L
// After the last VOL step, wait for it to land (KeyRepeater paces at 400 ms) before reading the volume.
private const val VOLUME_REREAD_DELAY_MS = 500L
private const val POWER_ON_READING = "1"
private val FIRMWARE_READING = AwolCommands.FIRMWARE_QUERY.commandName
private val KEEP_POWER = setOf(POWER_READING)

sealed class ConnectionUiState {
    /** Launch, until the saved address has been read: then Connected (saved) or Disconnected. */
    data object Starting : ConnectionUiState()
    data object Disconnected : ConnectionUiState()
    data object Searching : ConnectionUiState()
    data class Found(val projectors: List<DiscoveredProjector>) : ConnectionUiState()
    data object NothingFound : ConnectionUiState()
    data class Connected(val ipAddress: String) : ConnectionUiState()
}

/** Why the MAC sheet is open; each has its own wording (see macSheetCopy). */
enum class MacPromptReason { FIRST_CONNECTION, POWER, SETTINGS }

class ConnectionViewModel(private val platform: ProjectorPlatform) : ViewModel() {
    private val prefs = platform.prefs
    private val connection = platform.openTransport(viewModelScope)

    private val _uiState = MutableStateFlow<ConnectionUiState>(ConnectionUiState.Starting)
    val uiState: StateFlow<ConnectionUiState> = _uiState.asStateFlow()

    // One recovery search at a time: several commands can fail together, and several
    // simultaneous searches would be several copies of the same three-second broadcast.
    private val recoveryMutex = Mutex()

    // Snackbar messages: errors, and the prompt shown instead of sending while the projector is off.
    private val _messages = MutableSharedFlow<UiMessage>(extraBufferCapacity = 8)
    val messages: SharedFlow<UiMessage> = _messages

    private fun showMessage(text: String) = _messages.tryEmit(UiMessage(text))

    /** A snackbar from the UI itself (e.g. no email app to open). */
    fun showNotice(text: String) {
        showMessage(text)
    }

    private val projectorSearch = ProjectorSearch(
        scope = viewModelScope,
        discover = { platform.search() },
        onState = { _uiState.value = it },
        onError = { showMessage(it) }
    )

    // Null until the saved theme is read: RemoteActivity draws nothing until then, so the first
    // frame is already in the right colors.
    private val _appTheme = MutableStateFlow<AppTheme?>(null)
    val appTheme: StateFlow<AppTheme?> = _appTheme.asStateFlow()

    // Volume presets for the projector's built-in speakers (see VolumePresets.kt).
    private val _volumePresetsEnabled = MutableStateFlow(false)
    val volumePresetsEnabled: StateFlow<Boolean> = _volumePresetsEnabled.asStateFlow()
    // Scenes are on by default (user 2026-10-13), so start true: the card doesn't pop in after loading.
    private val _scenesEnabled = MutableStateFlow(true)
    val scenesEnabled: StateFlow<Boolean> = _scenesEnabled.asStateFlow()

    // Tablet mode: Remote, Picture and Advanced on one screen, on tablets that offer it (TabletMode.kt).
    private val _tabletMode = MutableStateFlow(true)
    val tabletMode: StateFlow<Boolean> = _tabletMode.asStateFlow()
    // Device volume buttons → Also in the background (Android: VolumeKeysService).
    // What's new: the release to tell about (null once closed), and the Settings box Show me
    // points at, until MainTabsScaffold has gone there and the highlight has had its moment.
    private val _whatsNew = MutableStateFlow<WhatsNewRelease?>(null)
    val whatsNew: StateFlow<WhatsNewRelease?> = _whatsNew.asStateFlow()

    // Which device this is (AppRoot reports it): What's new waits for it, to pick the features for it.
    private val deviceKind = MutableStateFlow<DeviceKind?>(null)

    fun setDeviceKind(kind: DeviceKind) {
        deviceKind.value = kind
    }
    private val _settingsSpot = MutableStateFlow<SettingsSpot?>(null)
    val settingsSpot: StateFlow<SettingsSpot?> = _settingsSpot.asStateFlow()

    private val _volumeKeysInBackground = MutableStateFlow(false)
    val volumeKeysInBackground: StateFlow<Boolean> = _volumeKeysInBackground.asStateFlow()
    private val _scenes = MutableStateFlow<List<Scene>>(emptyList())
    val scenes: StateFlow<List<Scene>> = _scenes.asStateFlow()
    private val _learnedPictureLists = MutableStateFlow<Map<PictureGroup, List<String>>>(emptyMap())
    val learnedPictureLists: StateFlow<Map<PictureGroup, List<String>>> = _learnedPictureLists.asStateFlow()
    // The scene being applied (its key shows pressed), and the job applying it.
    private val _applyingScene = MutableStateFlow<String?>(null)
    val applyingScene: StateFlow<String?> = _applyingScene.asStateFlow()
    private var sceneJob: Job? = null
    // Every reply, for a scene step waiting on its own (see sceneStep).
    // Paired with the send each answers (null if none), so a poll's reply isn't taken for a scene's.
    private val sceneReplies = MutableSharedFlow<Pair<AwolResponse, SentKind?>>(extraBufferCapacity = 32)
    // Scene sends cancelled before their reply came (a new scene replaced them), per command name:
    // the reply loop swallows that many setting replies for the name (main dispatcher only).
    private val orphanedSceneSends = mutableMapOf<String, Int>()
    // The command name a scene step is waiting on: its error and ERR4 recheck are the scene's to
    // report, in its one message, not the reply loop's.
    @Volatile private var sceneAwaiting: String? = null
    private val _volumePresetLevels = MutableStateFlow(DEFAULT_VOLUME_PRESETS)
    val volumePresetLevels: StateFlow<List<Int>> = _volumePresetLevels.asStateFlow()
    // The level LEVEL just sent, shown until the projector's next volume answer (see settlesPendingLevel),
    // or for PENDING_LEVEL_MS if none comes. Also the base for the next LEVEL tap meanwhile.
    private val _pendingVolumeLevel = MutableStateFlow<Int?>(null)
    val pendingVolumeLevel: StateFlow<Int?> = _pendingVolumeLevel.asStateFlow()
    private var pendingLevelTimeout: Job? = null
    // A Sound key unmute waiting to see whether it took (see toggleMute).
    private var unmuteCheck: Job? = null
    // The last LEVEL set awaiting its read-back, to spot a receiver (see checkReadBack).
    private var levelCheck: LevelCheck? = null
    // Set to the volume reading when a LEVEL set didn't take (audio going to a receiver): LEVEL
    // then sends nothing until that reading changes or VMote reconnects (see receiverLockClears).
    private val _receiverLockReading = MutableStateFlow<String?>(null)
    val receiverLockReading: StateFlow<String?> = _receiverLockReading.asStateFlow()
    // The held key is a VOL step: on release, read the volume again for LEVEL (see releaseHeldKey).
    private var heldKeyChangesVolume = false

    // The projector's MAC for Wake-on-LAN, or null if the user hasn't entered one.
    private val _wakeMacAddress = MutableStateFlow<String?>(null)
    val wakeMacAddress: StateFlow<String?> = _wakeMacAddress.asStateFlow()

    // The projector's latest replies, keyed by command name ("PICT", "INPT", ...), each with
    // the time it arrived so the poll can drop anything too old to trust (see pruneStale).
    private val _readings = MutableStateFlow<Map<String, Reading>>(emptyMap())
    val statusValues: StateFlow<Map<String, String>> = _readings
        .map { readings -> readings.mapValues { it.value.value } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    // Whether this projector answers %3PICL on this connection: true after a PICL reply, false
    // after an error, null until it has said (reset in connectTo). Pruning a reading changes nothing.
    private val piclAnswers = MutableStateFlow<Boolean?>(null)

    // The picture card, kept here (not in the screens) so the last one survives leaving the tab
    // and the readings' pruning, and shows the moment the tab is back. Null: nothing to show.
    val picturePanel: StateFlow<PicturePanel?> = combine(_readings, piclAnswers) { readings, answers ->
        val values = readings.mapValues { it.value.value }
        picturePanelOf(values, answers) to (values[POWER_READING]?.trim() == POWER_ON_READING)
    }
        .runningFold<Pair<PicturePanel?, Boolean>, PicturePanel?>(null) { last, (current, powerOn) ->
            nextShownPanel(current, last, powerOn)
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    // Whether the projector has answered anything since connectTo. "Connected" only means an
    // address was recorded (the session opens lazily), so this is what says it's really there.
    private val _hasReplied = MutableStateFlow(false)
    val hasReplied: StateFlow<Boolean> = _hasReplied.asStateFlow()

    // What projectorAvailability is derived from, besides the network and the POWR reading.
    private val _pollOutcome = MutableStateFlow(PollOutcome.NONE)
    // Power On's progress since the last press; null when not pressed since connecting, or
    // once the projector has reported power on.
    private val _wake = MutableStateFlow<Wake?>(null)
    // Bumped when Waking's display window ends, so availability is re-derived at that moment.
    private val _wakeWindowTick = MutableStateFlow(0)
    private var wakeWindowJob: Job? = null

    // Set when the projector asks for its security code and VMote has none, or rejects the one it
    // has; cleared by the next send that gets through or that nothing answers (see
    // noteSendOutcome). Wins over Off in projectorAvailability.
    private val _codeProblem = MutableStateFlow<CodeProblem?>(null)

    // Set when the latest send found the projector busy with another device (let in, never
    // greeted); cleared by the next send that gets through, nothing answers, or a code problem
    // ends. Like a code problem it means the projector is there, so no address search.
    private val _busy = MutableStateFlow(false)

    // Set when the latest send found nothing answering because the address refused the connection
    // (ProjectorRefusedException): awake there, but not listening on the AWOL Link port — AWOL Link
    // off, or another device on a stale address. Only changes the banner's wording (bannerContent):
    // availability, searching and Power behave exactly as for any send nothing answered.
    private val _awolLinkRefused = MutableStateFlow(false)
    val awolLinkRefused: StateFlow<Boolean> = _awolLinkRefused.asStateFlow()

    // The security code sheet, when open.
    private val _codePrompt = MutableStateFlow<CodePrompt?>(null)
    val codePrompt: StateFlow<CodePrompt?> = _codePrompt.asStateFlow()

    // The MAC sheet, when open.
    private val _macPrompt = MutableStateFlow<MacPromptReason?>(null)
    val macPrompt: StateFlow<MacPromptReason?> = _macPrompt.asStateFlow()

    // Whether a security code is saved (the Status tab shows "Saved" / "None"; never the code).
    private val _securityCodeSaved = MutableStateFlow(false)
    val securityCodeSaved: StateFlow<Boolean> = _securityCodeSaved.asStateFlow()

    // The projector's model ("VisionMaster Max", from %1INF2), for the Remote tab's wordmark; null
    // until it's known. Saved, so it shows from launch even while the projector is in standby.
    private val _projectorModel = MutableStateFlow<String?>(null)
    val projectorModel: StateFlow<String?> = _projectorModel.asStateFlow()

    // The last good %2SVER reply. Not kept among the readings: those age out after ten seconds, and
    // the firmware is asked for once, not polled. Saved like the model, so it shows while the
    // projector is off; forgotten with the model, since it belongs to one projector.
    private val _firmware = MutableStateFlow<String?>(null)
    val firmware: StateFlow<String?> = _firmware.asStateFlow()

    // Per format, whether this projector listed a game mode on HDMI (see showsGameHint). Saved, cleared with the model.
    private val _gameSightings = MutableStateFlow<Map<PictureGroup, Boolean>>(emptyMap())
    val gameSightings: StateFlow<Map<PictureGroup, Boolean>> = _gameSightings.asStateFlow()

    // Whether this connection has asked for the model yet: once, when the projector first answers.
    @Volatile private var modelAsked = false

    // Whether the code sheet was opened from the Status tab (it then offers "Remove security code").
    private val _codeSettingsOpen = MutableStateFlow(false)
    val codeSettingsOpen: StateFlow<Boolean> = _codeSettingsOpen.asStateFlow()

    // When the projector last replied to anything (elapsed realtime), for pollRoundOutcome. Only
    // replies after this connection's first write count: see noteWrite.
    @Volatile private var lastReplyAtMs: Long? = null
    @Volatile private var wroteSinceReset = false

    // The quiet search for a projector that moved (design.md, Amendment 2): the running one, and
    // when the last one finished (null: none since the projector last answered).
    private var backgroundSearchJob: Job? = null
    @Volatile private var lastBackgroundSearchAtMs: Long? = null

    // Bumped by connectTo/disconnect, so a poll round or Power On that finishes after one of
    // those can't overwrite the state that replaced it. wakeAttempt is also bumped per press:
    // only the latest press decides the wake status.
    @Volatile private var pollGeneration = 0
    @Volatile private var wakeAttempt = 0
    // Bumped per code entered: only the latest submitSecurityCode may end the sheet's check.
    private var codeCheck = 0

    /** Whether the projector can take commands; see projectorAvailability. */
    val availability: StateFlow<ProjectorAvailability> = combine(
        platform.onLocalNetwork
            // A missing permission or the system's callback limit must not crash the app;
            // assuming a network just means presses are tried and fail the old way.
            .catch { emit(true) },
        _pollOutcome,
        _readings.map { it[POWER_READING]?.value },
        combine(_wake, _wakeWindowTick) { wake, tick -> wake to tick },
        combine(_codeProblem, _busy) { code, busy -> code to busy },
    ) { onLocalNetwork, lastPoll, power, (wake, _), (code, busy) ->
        projectorAvailability(onLocalNetwork, lastPoll, power, wake, platform.elapsedRealtimeMs(), code, busy)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, ProjectorAvailability.Unknown)

    private val replyRouter = ReplyRouter()
    private var pollJob: Job? = null

    // Whether this projector calls the SDR Theater mode "Cinema" (see withPictureModeName):
    // learned when it reports Cinema, or when it refuses "Theater" as invalid. Per connection.
    @Volatile private var usesCinema = false
    // A "%3PICT Theater" is out and unanswered: an ERR2 for it may mean "say Cinema" (see the replies).
    @Volatile private var theaterSent = false
    // "Cinema" was sent to try that name after a refused "Theater": only its OK proves the
    // projector uses it. A projector that refused Theater for another reason (HDR playing, where
    // SDR modes are refused) refuses Cinema too, and keeps "Theater".
    @Volatile private var cinemaTried = false
    // The last picture mode sent, as sent (after withPictureModeName), for an ERR4's read-back.
    @Volatile private var pictureSent: String? = null
    // Set while an ERR4's delayed read-back is out: the next PICT reading decides (pictureRecheckMessage).
    @Volatile private var pictureRecheckFor: PictureRecheck? = null
    private var pollQueries: List<AwolCommand> = emptyList()

    init {
        viewModelScope.launch {
            // Same corrupt-prefs fallback as the address: unreadable means today's look. Only
            // fills the empty slot, so a theme picked before this read finishes isn't undone.
            _appTheme.compareAndSet(null, AppTheme.fromStored(prefs.savedThemeName.catch { emit(null) }.first()))
        }
        viewModelScope.launch {
            // Same corrupt-prefs fallback as the theme: unreadable means off, with the default levels.
            _volumePresetsEnabled.value = prefs.savedVolumePresetsEnabled.catch { emit(false) }.first()
            _scenesEnabled.value = prefs.savedScenesEnabled.catch { emit(true) }.first()
            _tabletMode.value = prefs.savedTabletMode.catch { emit(true) }.first()
            _volumeKeysInBackground.value = prefs.savedVolumeKeysInBackground.catch { emit(false) }.first()
            _scenes.value = decodeScenes(prefs.savedScenes.catch { emit(null) }.first())
            _learnedPictureLists.value = decodeLearnedLists(prefs.savedPictureLists.catch { emit(null) }.first())
            _volumePresetLevels.value = decodePresets(prefs.savedVolumePresetLevels.catch { emit(null) }.first())
        }
        viewModelScope.launch {
            _whatsNew.value = whatsNewForThisLaunch(deviceKind.filterNotNull().first())
        }
        viewModelScope.launch {
            connection.responses.collect { response ->
                // A reply before this connection wrote anything is a straggler from the session
                // connectTo/disconnect just closed: it's about the previous projector (or the
                // previous address), so it must neither light a key nor say anything is there.
                if (!wroteSinceReset) return@collect
                // Replies come back in send order on the one session, so each is routed to the
                // oldest outstanding send of its name; replyEffect decides what that means.
                val command = when (response) {
                    is AwolResponse.Success -> response.command
                    is AwolResponse.Error -> response.command
                    is AwolResponse.Unrecognized -> null
                }
                val answered = command?.let { replyRouter.reply(it) }
                // The reply to a send of a scene since abandoned: nobody reports on it.
                val orphans = command?.let { orphanedSceneSends[it] } ?: 0
                val abandonedSceneReply = answered == SentKind.SETTING && orphans > 0
                if (abandonedSceneReply) orphanedSceneSends[command] = orphans - 1
                else sceneReplies.tryEmit(response to answered)
                val sceneReports = command == sceneAwaiting && answered == SentKind.SETTING
                if (response is AwolResponse.Success) _hasReplied.value = true
                productModelOf(response)?.let { rememberModel(it) }
                // Ask once per connection, as soon as it's answering: a query sent while it's in
                // standby would only fail. Asked even when a model is saved, in case a different
                // projector now answers at this address.
                if (response is AwolResponse.Success && !modelAsked) {
                    modelAsked = true
                    viewModelScope.launch { quietQuery(AwolCommands.PRODUCT_NAME_QUERY) }
                }
                // Any line at all, even an error, means the projector is there. Not the end of
                // Waking, though: that takes it reporting power on (see projectorAvailability).
                lastReplyAtMs = platform.elapsedRealtimeMs()
                _pollOutcome.value = PollOutcome.SUCCEEDED
                // Next time it goes quiet, look for it straight away.
                lastBackgroundSearchAtMs = null
                if (command == "PICT") {
                    when {
                        response is AwolResponse.Success && response.value == CINEMA -> usesCinema = true
                        // Its "Cinema" was taken: this projector uses that name from now on.
                        response is AwolResponse.Success && response.value == "OK" && cinemaTried -> usesCinema = true
                        // A projector that calls Theater "Cinema" refuses the sheet's name as
                        // invalid: try its name instead, without showing the refusal (yet).
                        response is AwolResponse.Error && response.code == "ERR2" && theaterSent -> {
                            theaterSent = false
                            cinemaTried = true
                            sendSetting(withPictureModeName(AwolCommands.PICTURE_MODES_SDR.first(::isTheaterByItsSheetName), usesCinema = true))
                            return@collect
                        }
                    }
                    // Any other PICT answer settles both: "Cinema" refused too shows its error below.
                    if (response !is AwolResponse.Success || response.value == "OK") {
                        theaterSent = false
                        cinemaTried = false
                    }
                }
                if (command == FIRMWARE_READING) {
                    rememberFirmware((response as? AwolResponse.Success)?.value)
                }
                if (command == PICTURE_LIST_READING) {
                    when (response) {
                        is AwolResponse.Success -> if (response.value != "OK") piclAnswers.value = true
                        is AwolResponse.Error -> piclAnswers.value = false
                        is AwolResponse.Unrecognized -> {}
                    }
                }
                val effect = replyEffect(response, answered)
                if (settlesPendingLevel(command, effect)) _pendingVolumeLevel.value = null
                if (command == VOLUME_READING_NAME) {
                    val result = checkReadBack(levelCheck, effect, platform.elapsedRealtimeMs())
                    levelCheck = result.check
                    if (result.receiver && effect is ReplyEffect.Store) {
                        _receiverLockReading.value = effect.value
                        showMessage(RECEIVER_MESSAGE)
                    } else if (effect is ReplyEffect.Store && receiverLockClears(_receiverLockReading.value, effect.value)) {
                        _receiverLockReading.value = null
                    }
                }
                if (command == "PICT" && effect is ReplyEffect.Store) {
                    pictureRecheckFor?.let { recheck ->
                        pictureRecheckFor = null
                        pictureRecheckMessage(recheck.sent, effect.value)?.let(::showMessage)
                    }
                }
                when (effect) {
                    is ReplyEffect.Store -> {
                        val reading = Reading(effect.value, platform.elapsedRealtimeMs())
                        _readings.update { it + (effect.command to reading) }
                        if (effect.command == PICTURE_LIST_READING) rememberGameSighting()
                        if (effect.command == PICTURE_LIST_READING) rememberPictureList()
                        // Reported on: Power On is done with, whether it woke it or not.
                        if (effect.command == POWER_READING && effect.value == POWER_ON_READING) {
                            _wake.value = null
                        }
                    }
                    is ReplyEffect.Forget -> {
                        if (effect.command == "PICT") pictureRecheckFor = null
                        _readings.update { it - effect.command }
                    }
                    is ReplyEffect.ShowError ->
                        if (!sceneReports && !abandonedSceneReply && replyErrorShown(command, wakeInProgress(_wake.value, platform.elapsedRealtimeMs()))) {
                            showMessage(effect.message)
                        }
                    is ReplyEffect.Recheck -> if (!sceneReports && !abandonedSceneReply) {
                        val sent = pictureSent
                        viewModelScope.launch {
                            delay(PICTURE_RECHECK_DELAY_MS)
                            val recheck = PictureRecheck(sent)
                            pictureRecheckFor = recheck
                            if (quietQuery(AwolCommands.PICTURE_MODE_QUERY) != null) {
                                // An unanswered query is dropped silently (see ReplyRouter): expire
                                // this expectation, and only this one, so a later reading isn't judged by it.
                                delay(REPLY_TIMEOUT_MS)
                            }
                            if (pictureRecheckFor === recheck) pictureRecheckFor = null
                        }
                    }
                    ReplyEffect.Ignore -> Unit
                }
            }
        }
        viewModelScope.launch {
            // The code first: the first poll after connecting must already sign in with it.
            // Same corrupt-prefs fallback as the address.
            val code = prefs.savedSecurityCode.catch { emit(null) }.first()
            connection.setSecurityCode(code)
            _securityCodeSaved.value = code != null
            _projectorModel.value = prefs.savedProjectorModel.catch { emit(null) }.first()
            _firmware.value = prefs.savedProjectorFirmware.catch { emit(null) }.first()
            _gameSightings.value = decodeGameSightings(prefs.savedGameSightings.catch { emit(null) }.first())
            // DataStore.data emits IOException if the prefs file is corrupt or unreadable.
            // viewModelScope has no exception handler, so an uncaught throw here would crash
            // the process on every launch with no way to recover short of clearing app data;
            // fall back to "no saved address" instead.
            val saved = prefs.savedIpAddress.catch { emit(null) }.first()
            if (saved != null) {
                // Without the phone's OK a connect only times out, which would read as the projector
                // not answering; the app shows its permission screen meanwhile.
                platform.awaitLocalNetworkAccess()
                connectTo(saved)
            } else {
                // Only from Starting: a search or connect the user started meanwhile stands.
                _uiState.compareAndSet(ConnectionUiState.Starting, ConnectionUiState.Disconnected)
            }
        }
        viewModelScope.launch {
            // Same corrupt-prefs fallback as the saved IP above.
            prefs.savedMacAddress.catch { emit(null) }.collect { _wakeMacAddress.value = it }
        }
    }

    fun search() = projectorSearch.start()

    fun stopSearch() = projectorSearch.stop()

    fun connectTo(ipAddress: String) {
        // A search still running in the background would finish after this and replace
        // Connected with its Found/NothingFound result.
        projectorSearch.cancel()
        _hasReplied.value = false
        usesCinema = false
        theaterSent = false
        cinemaTried = false
        pictureSent = null
        pictureRecheckFor = null
        levelCheck = null
        _receiverLockReading.value = null
        resetAvailability()
        viewModelScope.launch {
            try {
                connection.connect(ipAddress)
                // A different address is (most likely) a different projector: don't show the old
                // one's model until this one says what it is.
                // (An unreadable prefs file reads as "no saved address": forget, don't fail.)
                if (prefs.savedIpAddress.catch { emit(null) }.first() != ipAddress) forgetModel()
                prefs.saveIpAddress(ipAddress)
                _uiState.value = ConnectionUiState.Connected(ipAddress)
                askForMacOnce()
            } catch (e: IOException) {
                showMessage("Can't reach projector at $ipAddress — check Wi-Fi")
                _uiState.value = ConnectionUiState.Disconnected
            }
        }
    }

    fun disconnect() {
        connection.disconnect()
        _hasReplied.value = false
        resetAvailability()
        viewModelScope.launch {
            try {
                // The MAC deliberately survives: disconnecting is how you reconnect after the
                // projector's address changes, and that is exactly when you would not want to
                // re-type it. "Remove" in the MAC dialog clears it.
                prefs.clearIpAddress()
            } catch (e: IOException) {
                // Forgetting the address is best-effort; the user still needs to get out.
            }
            pollJob?.cancel()
            pollJob = null
            replyRouter.clear()
            orphanedSceneSends.clear()
            _readings.value = emptyMap()
            _uiState.value = ConnectionUiState.Disconnected
        }
    }

    /** Opens the security code sheet (banner's Enter code, a snackbar, or Power while a code is needed). */
    fun openCodePrompt() {
        _codePrompt.value = CodePrompt(_codeProblem.value ?: CodeProblem.NEEDED)
    }

    fun dismissCodePrompt() {
        closeCodePrompt()
    }

    /**
     * Saves and uses [input] as the security code, then checks it straight away: a query (or, if
     * Power On is in progress, Power On again — Wake-on-LAN included: with "Network IP Control
     * Port" on, a wake that isn't followed by a power command goes back to sleep, likely while the
     * code was being typed). The sheet shows "checking" until the projector accepts it (sheet
     * closes), rejects it (sheet shows the error), or nothing answers (sheet closes; the banner
     * says why).
     */
    fun submitSecurityCode(input: String) {
        val code = sanitizeSecurityCode(input)
        if (code.isEmpty()) return
        connection.setSecurityCode(code)
        val check = ++codeCheck
        val generation = pollGeneration
        _codePrompt.value = CodePrompt(_codeProblem.value ?: CodeProblem.NEEDED, checking = true)
        viewModelScope.launch {
            // A session opened with the old code (or none) would take the next send unchecked —
            // a poll's too, "accepting" the code before it's checked. So first, before saving can
            // hold things up.
            connection.closeCurrentSession()
            try {
                prefs.saveSecurityCode(code)
                // Only once it's really saved; the connection uses the code either way.
                _securityCodeSaved.value = true
            } catch (e: IOException) {
                showMessage("Couldn't save the security code")
            }
            if (uiState.value is ConnectionUiState.Connected) {
                if (wakeInProgress(_wake.value, platform.elapsedRealtimeMs())) {
                    // Its sending ends in a send that got through, was rejected or reached
                    // nothing, each of which settles the check (noteSendOutcome); waited for so
                    // the line below only has the leftovers, e.g. no network for Wake-on-LAN.
                    powerOn().join()
                } else {
                    quietQuery(AwolCommands.POWER_QUERY)
                }
            }
            // Still checking: neither accepted nor rejected, so nothing answered it (or not
            // connected). Settled like any send nothing answered.
            if (check == codeCheck && _codePrompt.value?.checking == true) {
                noteSendOutcome(generation, SendOutcome.NOTHING_ANSWERED)
            }
        }
    }

    /** The Status tab's Security code key: the same sheet, plus "Remove security code" when one is saved. */
    fun openCodeSettings() {
        openCodePrompt()
        _codeSettingsOpen.value = true
    }

    /** Forgets the security code (the sheet's "Remove security code", Status tab only). */
    fun removeSecurityCode() {
        connection.setSecurityCode(null)
        _securityCodeSaved.value = false
        closeCodePrompt()
        viewModelScope.launch {
            try {
                prefs.clearSecurityCode()
            } catch (e: IOException) {
                // Best-effort, like clearing the MAC.
            }
            connection.closeCurrentSession()
        }
    }

    // Every "close the code sheet" goes through here, so it always drops the Status-tab flag too.
    private fun closeCodePrompt() {
        _codePrompt.value = null
        _codeSettingsOpen.value = false
    }

    // Back to Unknown: whatever was known was about the previous connection.
    private fun resetAvailability() {
        pollGeneration++
        wakeAttempt++
        _pollOutcome.value = PollOutcome.NONE
        lastReplyAtMs = null
        wroteSinceReset = false
        modelAsked = false
        wakeWindowJob?.cancel()
        backgroundSearchJob?.cancel()
        lastBackgroundSearchAtMs = null
        _wake.value = null
        _codeProblem.value = null
        _busy.value = false
        _awolLinkRefused.value = false
        closeCodePrompt()
        // A Power-reason MAC sheet is about the previous connection; nor may it show over discovery.
        _macPrompt.value = null
        // Nothing read from the previous projector carries over, and its unanswered sends
        // mustn't claim this one's replies.
        _readings.value = emptyMap()
        piclAnswers.value = null
        // The shown panel needs no reset of its own: no POWR reading means power off, which shows nothing.
        replyRouter.clear()
        orphanedSceneSends.clear()
    }

    private fun rememberModel(model: String) {
        if (_projectorModel.value == model) return
        _projectorModel.value = model
        viewModelScope.launch {
            try {
                prefs.saveProjectorModel(model)
            } catch (e: IOException) {
                // Best-effort: it's asked for again on the next connection.
            }
        }
    }

    private fun rememberFirmware(reply: String?) {
        val keep = firmwareToRemember(_firmware.value, reply)
        if (keep == null || keep == _firmware.value) return
        _firmware.value = keep
        viewModelScope.launch {
            try {
                prefs.saveProjectorFirmware(keep)
            } catch (e: IOException) {
                // Best-effort: it's read again the next time the projector is on.
            }
        }
    }

    private fun rememberGameSighting() {
        val now = recordGameSighting(_gameSightings.value, _readings.value.mapValues { it.value.value })
        if (now == _gameSightings.value) return
        _gameSightings.value = now
        viewModelScope.launch {
            try {
                prefs.saveGameSightings(encodeGameSightings(now))
            } catch (e: IOException) {
                // Best-effort: seen again the next time that format plays on HDMI.
            }
        }
    }

    private fun rememberPictureList() {
        val readings = _readings.value.mapValues { it.value.value }
        val now = recordLearnedList(_learnedPictureLists.value, readings)
        if (now === _learnedPictureLists.value) return
        _learnedPictureLists.value = now
        val list = parsePictureList(readings[PICTURE_LIST_READING])
        val group = list?.let(::pictureListGroup)
        val rewritten = if (group != null) rewriteScenesForList(_scenes.value, group, now.getValue(group)) else _scenes.value
        val scenesChanged = rewritten != _scenes.value
        if (scenesChanged) _scenes.value = rewritten
        viewModelScope.launch {
            try {
                prefs.savePictureLists(encodeLearnedLists(now))
                if (scenesChanged) prefs.saveScenes(encodeScenes(rewritten))
            } catch (e: IOException) {
                // Best-effort: learned again the next time that format plays.
            }
        }
    }

    private suspend fun forgetModel() {
        _projectorModel.value = null
        _firmware.value = null
        _gameSightings.value = emptyMap()
        _learnedPictureLists.value = emptyMap()
        try {
            prefs.clearProjectorModel()
            prefs.clearProjectorFirmware()
            prefs.clearGameSightings()
            prefs.clearPictureLists()
        } catch (e: IOException) {
            // Best-effort, like forgetting the IP.
        }
    }

    // Called once a send has actually gone out; see wroteSinceReset.
    private fun noteWrite() {
        wroteSinceReset = true
    }

    // What a send says about the security code: the problem and the sheet follow
    // codeProblemAfterSend / codePromptAfterSend. [generation] is pollGeneration when the send
    // started: one from a connection since replaced says nothing about this one.
    // [refused]: nothing answered because the address refused the connection (see _awolLinkRefused).
    private fun noteSendOutcome(generation: Int, outcome: SendOutcome, refused: Boolean = false) {
        if (generation != pollGeneration) return
        _awolLinkRefused.value = refused && outcome == SendOutcome.NOTHING_ANSWERED
        val previous = _codeProblem.value
        val prompt = _codePrompt.value
        val nextPrompt = codePromptAfterSend(prompt, previous, outcome)
        // Accepted after a problem (or after another device let go): the FAILED decideRound
        // recorded meanwhile would read as Off until the first reply comes. Unknown (no banner)
        // till then. Before the problem is cleared, so availability never passes through Off.
        if ((previous != null || _busy.value) && outcome == SendOutcome.GOT_THROUGH) {
            _pollOutcome.compareAndSet(PollOutcome.FAILED, PollOutcome.NONE)
        }
        _busy.value = outcome == SendOutcome.BUSY
        _codeProblem.value = codeProblemAfterSend(previous, outcome)
        when {
            nextPrompt == prompt -> Unit
            nextPrompt == null -> closeCodePrompt()
            else -> _codePrompt.value = nextPrompt
        }
    }

    // While nothing would answer, a key press says so at once instead of spending ~5 s on a
    // connect timeout and an address search only to blame the Wi-Fi. True if it was held back.
    private fun holdBackPress(): Boolean {
        val message = blockedPressMessage(availability.value) ?: return false
        _messages.tryEmit(message)
        return true
    }

    fun sendCommand(command: AwolCommand) {
        if (holdBackPress()) return
        viewModelScope.launch { sendKeyCommand(command) }
    }

    /**
     * Sends [commands] in order in one coroutine, so they reach the projector in that order, and
     * stops at the first that fails (the lens panel must not open a menu after a Back that never
     * arrived). False, and nothing sent, while presses are being held back.
     */
    fun sendCommands(commands: List<AwolCommand>): Boolean {
        if (commands.isEmpty()) return true
        if (holdBackPress()) return false
        viewModelScope.launch {
            for (command in commands) if (!sendKeyCommand(command)) break
        }
        return true
    }

    // Press-and-hold repeat for the D-pad arrows and volume, on screen and the phone's own volume buttons.
    private val keyRepeater = KeyRepeater(viewModelScope, ::sendKeyCommand)

    /**
     * A key that repeats while held: sends [command] at once, then again while held until
     * [releaseHeldKey] (see KeyRepeater). False, and nothing sent, while presses are held back.
     */
    fun pressAndHold(command: AwolCommand): Boolean {
        if (holdBackPress()) return false
        heldKeyChangesVolume = invalidatesVolumeReading(command)
        keyRepeater.press(command)
        return true
    }

    fun releaseHeldKey() {
        keyRepeater.release()
        // With presets on, read the volume once the VOL steps have landed, so LEVEL shows it again
        // instead of "—" until the next poll.
        if (heldKeyChangesVolume && _volumePresetsEnabled.value) {
            heldKeyChangesVolume = false
            viewModelScope.launch {
                delay(VOLUME_REREAD_DELAY_MS)
                quietQuery(AwolCommands.VOLUME_QUERY)
            }
        }
    }

    /**
     * Whether the phone's volume buttons control the projector right now: only while it's on.
     * Off, waking or out of reach, they keep changing the phone's own volume.
     */
    val volumeButtonsControlProjector: Boolean get() = availability.value == ProjectorAvailability.On

    private suspend fun sendKeyCommand(command: AwolCommand): Boolean {
        if (invalidatesVolumeReading(command)) {
            _readings.update { it - VOLUME_READING_NAME }
            _pendingVolumeLevel.value = null
        }
        val name = command.commandName
        replyRouter.sent(name, SentKind.SETTING)
        if (sendOrRecover(command, SentKind.SETTING)) return true
        replyRouter.unsent(name, SentKind.SETTING)
        showSendFailedMessage()
        return false
    }

    // Why a press didn't go out. A code problem has its own banner and sheet, and "check Wi-Fi"
    // would be wrong while another device has the projector.
    private fun showSendFailedMessage() {
        when {
            _codeProblem.value != null -> Unit
            _busy.value -> _messages.tryEmit(blockedPressMessage(ProjectorAvailability.Busy)!!)
            else -> showMessage("Can't reach projector — check Wi-Fi")
        }
    }

    // A projector's DHCP lease can change while it sits in standby, and nothing about the
    // connection says so: commands just stop arriving. On failure, search once and follow the
    // result — reconnect if the projector plainly moved, otherwise leave the address alone.
    // [kind] is how the caller registered [command] with the reply router; whichever attempt
    // gets it out stamps it (see ReplyRouter.written).
    private suspend fun sendOrRecover(command: AwolCommand, kind: SentKind): Boolean {
        if (trySend(command, kind)) return true
        // It answered and wants a code, or let us in while busy: it hasn't moved, so no address search.
        if (_codeProblem.value != null || _busy.value) return false
        val current = (uiState.value as? ConnectionUiState.Connected)?.ipAddress ?: return false

        return recoveryMutex.withLock {
            // Several commands can fail at once; whoever got here first may already
            // have moved the connection to the projector's new address. Only retry when that
            // happened — an unconditional retry would queue behind the other failing
            // sends before this one could even start searching.
            val addressNow = (uiState.value as? ConnectionUiState.Connected)?.ipAddress
            if (addressNow != current) return@withLock addressNow != null && trySend(command, kind)

            val results = try {
                platform.search()
            } catch (e: IOException) {
                emptyList()
            }
            when (val recovery = recoveryFor(current, results)) {
                is Recovery.Reconnect -> {
                    showMessage("The projector's address changed — reconnecting")
                    try {
                        connection.connect(recovery.ipAddress)
                        prefs.saveIpAddress(recovery.ipAddress)
                        _uiState.value = ConnectionUiState.Connected(recovery.ipAddress)
                    } catch (e: IOException) {
                        return@withLock false
                    }
                    trySend(command, kind)
                }
                // Several projectors and none at the old address: which one is the user's call.
                is Recovery.Choose -> {
                    showMessage("The projector's address changed — pick it again")
                    _uiState.value = ConnectionUiState.Found(recovery.projectors)
                    false
                }
                Recovery.GiveUp -> false
            }
        }
    }

    // sendOrRecover for a user's command, registered with the router like sendCommand's.
    private suspend fun sendOrRecoverSetting(command: AwolCommand): Boolean {
        val name = command.commandName
        replyRouter.sent(name, SentKind.SETTING)
        val sent = try {
            sendOrRecover(command, SentKind.SETTING)
        } catch (e: IOException) {
            replyRouter.unsent(name, SentKind.SETTING)
            throw e
        }
        if (!sent) replyRouter.unsent(name, SentKind.SETTING)
        return sent
    }

    // A successful write stamps the send's reply-router entry (registered by the caller as
    // [kind]), so its reply timeout counts from now, not from however long it waited to get out.
    private suspend fun trySend(command: AwolCommand, kind: SentKind): Boolean =
        trySendWithReceipt(command, kind) != null

    // trySend, returning the connection's receipt (null if it didn't go out). Every send passes
    // through here, so this is where a security code problem is caught — before the generic
    // IOException, which would otherwise read it as "can't reach" and, in polling, as Off.
    private suspend fun trySendWithReceipt(command: AwolCommand, kind: SentKind): SendReceipt? {
        val generation = pollGeneration
        return try {
            val receipt = connection.send(command)
            noteWrite()
            replyRouter.written(command.commandName, kind)
            noteSendOutcome(generation, SendOutcome.GOT_THROUGH)
            receipt
        } catch (e: ProjectorSecurityCodeNeededException) {
            noteSendOutcome(generation, SendOutcome.CODE_NEEDED)
            null
        } catch (e: ProjectorSecurityCodeWrongException) {
            noteSendOutcome(generation, SendOutcome.CODE_WRONG)
            null
        } catch (e: ProjectorBusyException) {
            noteSendOutcome(generation, SendOutcome.BUSY)
            null
        } catch (e: ProjectorRefusedException) {
            // Nothing answered, as below, but something there refused: the banner names AWOL Link.
            noteSendOutcome(generation, SendOutcome.NOTHING_ANSWERED, refused = true)
            null
        } catch (e: IOException) {
            // Nothing answered: it isn't asking for a code now (standby, or gone back to sleep
            // while the code was typed), and Power must be able to wake it.
            noteSendOutcome(generation, SendOutcome.NOTHING_ANSWERED)
            null
        } catch (e: CancellationException) {
            // A poll stopped while this waited to go out, or just after it went. Which, we can't
            // tell; stamped, the entry ages out like any send, where unstamped it never would.
            replyRouter.written(command.commandName, kind)
            throw e
        }
    }

    fun selectTheme(theme: AppTheme) {
        _appTheme.value = theme
        viewModelScope.launch {
            try {
                prefs.saveThemeName(theme.name)
            } catch (e: IOException) {
                // The colors already switched; only the next launch would forget them.
                showMessage("Couldn't save the theme")
            }
        }
    }

    fun setVolumePresetsEnabled(enabled: Boolean) {
        _volumePresetsEnabled.value = enabled
        viewModelScope.launch {
            try {
                prefs.saveVolumePresetsEnabled(enabled)
            } catch (e: IOException) {
                showMessage("Couldn't save the volume presets")
            }
        }
    }

    fun setScenesEnabled(enabled: Boolean) {
        _scenesEnabled.value = enabled
        viewModelScope.launch {
            try {
                prefs.saveScenesEnabled(enabled)
            } catch (e: IOException) {
                showMessage("Couldn't save the scenes setting")
            }
        }
    }

    fun setTabletMode(enabled: Boolean) {
        _tabletMode.value = enabled
        viewModelScope.launch {
            try {
                prefs.saveTabletMode(enabled)
            } catch (e: IOException) {
                showMessage("Couldn't save the tablet mode setting")
            }
        }
    }

    private suspend fun whatsNewForThisLaunch(device: DeviceKind): WhatsNewRelease? {
        val install = platform.appInstall() ?: return null
        val version = install.versionCode
        // Installed and never updated: everything is new, so there's nothing to point out.
        val fresh = install.freshInstall
        val lastSeen = prefs.savedWhatsNewSeen.catch { emit(null) }.first()
        val release = whatsNewToShow(whatsNewReleasesFor(install), version, lastSeen, fresh, device)
        // A fresh install starts as seen, so its first update with an entry is the one that shows.
        if (release == null && lastSeen == null) saveWhatsNewSeen(version)
        return release
    }

    /** Closes the What's new sheet for good; [showMe] also goes to that feature in Settings. */
    fun closeWhatsNew(showMe: Boolean) {
        val release = _whatsNew.value ?: return
        _whatsNew.value = null
        if (showMe) _settingsSpot.value = release.showMeSpot
        viewModelScope.launch { saveWhatsNewSeen(release.versionCode) }
    }

    /** Settings has scrolled to and highlighted the Show me box. */
    fun settingsSpotShown() {
        _settingsSpot.value = null
    }

    private suspend fun saveWhatsNewSeen(version: Long) {
        try {
            prefs.saveWhatsNewSeen(version)
        } catch (e: IOException) {
            // Not saved: the sheet shows once more next time, which does no harm.
        }
    }

    fun setVolumeKeysInBackground(enabled: Boolean) {
        _volumeKeysInBackground.value = enabled
        viewModelScope.launch {
            try {
                prefs.saveVolumeKeysInBackground(enabled)
            } catch (e: IOException) {
                showMessage("Couldn't save the volume buttons setting")
            }
        }
    }

    /**
     * Lets go of the projector when VMote leaves the screen while VolumeKeysService has the volume
     * buttons: the service opens its own session, and the projector shouldn't have two. The next
     * send (back on screen) opens a fresh one.
     */
    fun closeSessionForBackground() {
        viewModelScope.launch { connection.closeCurrentSession() }
    }

    // The scene editor, when open. Its work lives here and not in the sheet, so it survives the
    // screen being rebuilt (rotating, folding, resizing the window) and shows over whichever
    // layout comes back: Google Play's adaptive quality check expects typed text to be kept.
    private val _sceneEditor = MutableStateFlow<SceneEditorState?>(null)
    val sceneEditor: StateFlow<SceneEditorState?> = _sceneEditor.asStateFlow()

    /** Opens the editor on [scene], or on a new one. */
    fun openSceneEditor(scene: Scene?) {
        val start = scene ?: Scene("")
        _sceneEditor.value = SceneEditorState(scene?.name, start, start)
    }

    /** The open editor reports where it is, each time that changes. */
    fun keepSceneEditor(state: SceneEditorState) {
        if (_sceneEditor.value != null) _sceneEditor.value = state
    }

    fun closeSceneEditor() {
        _sceneEditor.value = null
    }

    /** Adds [scene], or replaces the one called [original]. Already checked by sceneProblem. */
    fun saveScene(original: String?, scene: Scene) {
        val trimmed = scene.copy(name = scene.name.trim())
        val list = _scenes.value
        val index = list.indexOfFirst { it.name == original }
        _scenes.value = if (index >= 0) list.toMutableList().also { it[index] = trimmed } else list + trimmed
        persistScenes()
    }

    fun deleteScene(name: String) {
        _scenes.value = _scenes.value.filterNot { it.name == name }
        persistScenes()
    }

    private fun persistScenes() {
        val text = encodeScenes(_scenes.value)
        viewModelScope.launch {
            try {
                prefs.saveScenes(text)
            } catch (e: IOException) {
                showMessage("Couldn't save the scenes")
            }
        }
    }

    /** [levels] already checked by parsePresetBoxes: in range, no repeats, sorted. */
    fun saveVolumePresetLevels(levels: List<Int>) {
        _volumePresetLevels.value = levels
        viewModelScope.launch {
            try {
                prefs.saveVolumePresetLevels(encodePresets(levels))
            } catch (e: IOException) {
                showMessage("Couldn't save the volume presets")
            }
        }
    }

    /**
     * A LEVEL press: sends the next preset above ([up]) or below the projector's volume [current]
     * (null with no reading), or says it's already at that end. The level sent, or null if nothing was.
     */
    fun stepVolumeLevel(up: Boolean, current: Int?): Int? {
        if (holdBackPress()) return null
        if (_receiverLockReading.value != null) {
            showMessage(RECEIVER_MESSAGE)
            return null
        }
        // Quick taps wait for the last level's answer: only it can reveal a receiver.
        if (levelPressBlocked(levelCheck, platform.elapsedRealtimeMs())) return null
        return when (val step = stepLevel(_volumePresetLevels.value, current, up)) {
            is LevelStep.Send -> step.level.takeIf { sendSetting(AwolCommands.volumeSet(it)) }?.also { level ->
                levelCheck = LevelCheck(level, sentAtMs = platform.elapsedRealtimeMs())
                _pendingVolumeLevel.value = level
                pendingLevelTimeout?.cancel()
                pendingLevelTimeout = viewModelScope.launch {
                    delay(PENDING_LEVEL_MS)
                    _pendingVolumeLevel.compareAndSet(level, null)
                }
            }
            LevelStep.AtTop -> { showMessage(HIGHEST_LEVEL_MESSAGE); null }
            LevelStep.AtBottom -> { showMessage(LOWEST_LEVEL_MESSAGE); null }
        }
    }

    /** Saves [input] as the projector's MAC; false (nothing saved) if it isn't a valid MAC. */
    fun setWakeMacAddress(input: String): Boolean {
        val mac = WakeOnLan.normalizeMac(input) ?: return false
        _wakeMacAddress.value = mac
        viewModelScope.launch {
            try {
                prefs.saveMacAddress(mac)
            } catch (e: IOException) {
                showMessage("Couldn't save the MAC address")
            }
        }
        return true
    }

    fun clearWakeMacAddress() {
        _wakeMacAddress.value = null
        viewModelScope.launch {
            try {
                prefs.clearMacAddress()
            } catch (e: IOException) {
                // Best-effort, like forgetting the IP in disconnect().
            }
        }
    }

    /** The Status tab's Add MAC / Change MAC. */
    fun openMacSettings() {
        _macPrompt.value = MacPromptReason.SETTINGS
    }

    fun dismissMacPrompt() {
        _macPrompt.value = null
    }

    /**
     * Saves the MAC typed into the sheet; false (sheet stays open) if it isn't a valid MAC. From
     * the Power prompt it then powers on straight away ("Save and turn on").
     */
    fun saveMacFromPrompt(input: String): Boolean {
        if (!setWakeMacAddress(input)) return false
        val reason = _macPrompt.value
        _macPrompt.value = null
        if (reason == MacPromptReason.POWER) powerOn()
        return true
    }

    fun removeMacFromPrompt() {
        clearWakeMacAddress()
        _macPrompt.value = null
    }

    // Once, after connecting with no MAC saved: the only moment we can ask before the user needs
    // it. "Not now" is final for this prompt; pressing Power asks again. Removing a saved MAC
    // (ProjectorPrefs.clearMacAddress) lets it ask once more.
    private suspend fun askForMacOnce() {
        try {
            val savedMac = prefs.savedMacAddress.first()
            if (!shouldAskForMacAfterConnect(savedMac, prefs.macPromptShown.first())) return
            prefs.setMacPromptShown()
            _macPrompt.value = MacPromptReason.FIRST_CONNECTION
        } catch (e: IOException) {
            // A convenience only; Power still asks.
        }
    }

    /** The power key held while the projector is on: standby. */
    fun powerOff() = sendCommand(AwolCommands.POWER_STANDBY)

    /**
     * A tap on a setting the playing format locks: say why instead of sending (see AdvancedLocks.kt).
     * While nothing would answer, that comes first: the lock came from readings that may be stale.
     */
    fun showLockedSetting(reason: String) {
        if (holdBackPress()) return
        showMessage(reason)
    }

    /** The power key only tapped while the projector is on: say how to turn it off. */
    fun showHoldToTurnOffHint() {
        _messages.tryEmit(holdToTurnOffMessage)
    }

    /** Power from anywhere in the UI: powers on, or first asks for what's missing (see powerPressAction). */
    fun onPowerPressed() {
        when (powerPressAction(availability.value, hasMac = _wakeMacAddress.value != null)) {
            PowerPress.POWER_ON -> powerOn()
            PowerPress.ASK_FOR_MAC -> _macPrompt.value = MacPromptReason.POWER
            PowerPress.ASK_FOR_CODE -> openCodePrompt()
        }
    }

    // A projector in standby is off the network, so the power command alone can't reach it;
    // a saved MAC lets a Wake-on-LAN packet wake it first. What the packet wakes depends on the
    // projector's settings (observed on a Visionmaster Max): by default it powers fully on, but
    // with "Network IP Control Port" enabled it only brings the network up (~1.7s) and goes back
    // to sleep unless a power command follows within seconds. So the command is retried until
    // the projector is listening, covering both.
    // Between retries it searches (wakeRounds): after a long standby the projector often wakes
    // at a new address, and the saved one may even belong to another device by then.
    //
    // Never held back by availability: it's the way out of Off. It drives Waking until the
    // projector reports power on; WakeFailed only once WAKE_DISPLAY_WINDOW_MS passes without
    // that. No failure snackbars: a slow projector can wake after the sends
    // gave up, and a "didn't wake up" message followed by it waking is just wrong. The banner
    // is the only failure report.
    // Returns its sending, for submitSecurityCode to wait on.
    private fun powerOn(): Job {
        // Power On's own flow searches if it must; don't hold the recovery lock against it.
        backgroundSearchJob?.cancel()
        val attempt = ++wakeAttempt
        val pressedAt = platform.elapsedRealtimeMs()
        // Only a reading that arrives after the press can say it woke.
        _readings.update { it - POWER_READING }
        _wake.value = Wake(WakeStatus.WAKING, pressedAt, inFlight = true)
        wakeWindowJob?.cancel()
        wakeWindowJob = viewModelScope.launch {
            delay(WAKE_DISPLAY_WINDOW_MS)
            _wakeWindowTick.update { it + 1 }
        }
        return viewModelScope.launch {
            val failure = sendPowerOn(attempt)
            // A later press or a connect/disconnect owns the wake status now.
            if (attempt != wakeAttempt) return@launch
            // Sending's over: from here the display window alone decides (a POWR=1 may already
            // have cleared the wake).
            _wake.update { wake ->
                wake?.takeIf { it.pressedAtMs == pressedAt }?.copy(status = failure ?: wake.status, inFlight = false)
                    ?: wake
            }
        }
    }

    // powerOn's sending: null if the command reached the projector, otherwise how it failed.
    private suspend fun sendPowerOn(attempt: Int): WakeStatus? {
        val mac = _wakeMacAddress.value
        if (mac == null) {
            // Only reached while the projector is known to be on, when the command alone is
            // enough, or with no network, when nothing will work and the banner says so (see
            // powerPressAction).
            return if (sendOrRecoverSetting(AwolCommands.POWER_ON)) null else WakeStatus.NO_ANSWER
        }
        try {
            platform.sendWakeOnLan(mac)
        } catch (e: IOException) {
            // No network to send it on; the NoNetwork banner or the wake window says so.
            return WakeStatus.NO_ANSWER
        }
        val name = AwolCommands.POWER_ON.commandName
        // pollGeneration as the latest attempt started, for noteSendOutcome.
        var generation = pollGeneration
        // The connection this wake belongs to: a disconnect/connect since, or a later press, ends it.
        val wakeGeneration = pollGeneration
        // Whether the latest attempt was refused rather than unanswered, for the banner's wording.
        var lastRefused = false
        val result = try {
            wakeRounds(
                windowMs = POWER_ON_RETRY_WINDOW_MS,
                intervalMs = 1_000,
                switchGraceMs = WAKE_SWITCH_GRACE_MS,
                currentAddress = { (uiState.value as? ConnectionUiState.Connected)?.ipAddress },
                stillOurs = { attempt == wakeAttempt && wakeGeneration == pollGeneration },
                trySend = {
                    // Registered per attempt, so the Status tab's POWR query can't be answered by
                    // Power On's reply (or the other way round); a failed attempt reached nothing.
                    replyRouter.sent(name, SentKind.SETTING)
                    generation = pollGeneration
                    try {
                        connection.send(AwolCommands.POWER_ON)
                        noteWrite()
                        replyRouter.written(name, SentKind.SETTING)
                        noteSendOutcome(generation, SendOutcome.GOT_THROUGH)
                    } catch (e: IOException) {
                        lastRefused = e is ProjectorRefusedException
                        replyRouter.unsent(name, SentKind.SETTING)
                        throw e
                    }
                },
                // One search or switch at a time: a key press's recovery may be at it too.
                // Stops as soon as the saved address answers: it's awake, so send straight away.
                search = { saved ->
                    recoveryMutex.withLock {
                        platform.search(stopWhen = { found -> found.any { it.ipAddress == saved } })
                    }
                },
                switchTo = { ip ->
                    recoveryMutex.withLock {
                        // connection, uiState and prefs must end up agreeing (as for the background search).
                        withContext(NonCancellable) {
                            // A later Power press does its own search: this one mustn't switch too.
                            switchAddressQuietly(ip, wakeGeneration) { attempt == wakeAttempt }
                        } == true
                    }
                },
            )
        } catch (e: ProjectorSecurityCodeNeededException) {
            // It woke and answered: the code banner and sheet take it from here, and entering
            // the code sends Power On again (submitSecurityCode).
            noteSendOutcome(generation, SendOutcome.CODE_NEEDED)
            return null
        } catch (e: ProjectorSecurityCodeWrongException) {
            noteSendOutcome(generation, SendOutcome.CODE_WRONG)
            return null
        } catch (e: ProjectorBusyException) {
            // It's on, just talking to another device: the Busy banner says so, and clears once
            // that device lets go and a poll gets through.
            noteSendOutcome(generation, SendOutcome.BUSY)
            return null
        }
        return when (result) {
            // Abandoned: a later press or a connect/disconnect owns the wake status now.
            WakeRoundsResult.Sent, WakeRoundsResult.Abandoned -> null
            // The chooser asks the user to act; a "couldn't wake" banner behind it would say nothing new.
            is WakeRoundsResult.Choose -> {
                showMessage("The projector's address changed — pick it again")
                _uiState.value = ConnectionUiState.Found(result.projectors)
                null
            }
            WakeRoundsResult.NoAnswer -> {
                // Nothing answered in the whole window: no code state to keep.
                noteSendOutcome(generation, SendOutcome.NOTHING_ANSWERED, refused = lastRefused)
                WakeStatus.NO_ANSWER
            }
        }
    }

    // While a tab is on screen it polls the readings it shows (see PollWhileVisible). The job is
    // returned so a screen stops only its own poll: the next tab's poll may already have started.
    fun startPolling(queries: List<AwolCommand>): Job {
        pollJob?.cancel()
        pollQueries = queries
        val job = viewModelScope.launch {
            while (isActive) {
                pollOnce(queries)
                delay(POLL_INTERVAL_MS)
            }
        }
        pollJob = job
        return job
    }

    fun stopPolling(job: Job) {
        job.cancel()
        if (pollJob === job) {
            pollJob = null
            pollQueries = emptyList()
            // A background search already running is left to finish (at most one search window):
            // cancelling it on a tab switch made the next tab start over, ~6 s later. It
            // re-checks the connection before acting, and no new one starts without polling.
        }
    }

    /** Asks the projector for its firmware, once; the reply lands in [firmware]. For the About box. */
    fun queryFirmware() {
        viewModelScope.launch {
            if (uiState.value is ConnectionUiState.Connected) quietQuery(AwolCommands.FIRMWARE_QUERY)
        }
    }

    /** One poll round right now, e.g. for pull-to-refresh. */
    fun pollNow() {
        val queries = pollQueries
        viewModelScope.launch { pollOnce(queries) }
    }

    private suspend fun pollOnce(queries: List<AwolCommand>) {
        if (uiState.value !is ConnectionUiState.Connected) return
        val generation = pollGeneration
        // Drop anything already too old to trust before this round adds to it, not just after.
        // Except the power reading: until this round is decided it's what availability rests on,
        // and dropping it first (e.g. on resume) would read as On for as long as the send took.
        _readings.update { pruneStale(it, platform.elapsedRealtimeMs(), keep = KEEP_POWER) }
        // Stop at the first failure: an unreachable projector would otherwise cost a connect
        // timeout per query, every round.
        // Stamped before the send, not after: on the LAN the reply can be collected before
        // this coroutine resumes from the write, and must still count as answering it.
        var firstWroteAt: Long? = null
        var firstReceipt: SendReceipt? = null
        for ((index, query) in queries.withIndex()) {
            val startedAt = platform.elapsedRealtimeMs()
            val receipt = quietQuery(query) ?: break
            if (index == 0) {
                firstWroteAt = startedAt
                firstReceipt = receipt
            }
        }
        _readings.update { pruneStale(it, platform.elapsedRealtimeMs(), keep = KEEP_POWER) }
        if (queries.isEmpty()) return
        val wroteAt = firstWroteAt
        if (wroteAt == null || firstReceipt == null) {
            decideRound(generation, wroteAtMs = null, receipt = null)
        } else {
            // Replies decide the round (the collector marks SUCCEEDED as they come); what's
            // left is a round nothing answered within the reply timeout. Decided on its own so
            // the next round's wait isn't added to it — and before the next round's send, so a
            // reconnect it asks for happens in that send.
            viewModelScope.launch {
                delay(REPLY_TIMEOUT_MS)
                decideRound(generation, wroteAt, firstReceipt)
            }
        }
    }

    // Settles a poll round whose first send started at [wroteAtMs] and went out as [receipt]
    // (both null: it didn't go out). See pollRoundVerdict.
    private suspend fun decideRound(generation: Int, wroteAtMs: Long?, receipt: SendReceipt?) {
        if (generation != pollGeneration) return
        val now = platform.elapsedRealtimeMs()
        val verdict = pollRoundVerdict(
            wroteAtMs = wroteAtMs,
            freshSession = receipt?.openedSession == true,
            lastReplyAtMs = lastReplyAtMs,
            nowMs = now,
        ) ?: return
        when (verdict) {
            RoundVerdict.SUCCEEDED -> Unit  // the collector already said so
            RoundVerdict.FAILED ->
                // It answered and wants its code, or is busy with another device: availability
                // already says so, and a search would only find it where it is.
                if (_codeProblem.value != null || _busy.value) {
                    _pollOutcome.value = PollOutcome.FAILED
                } else when (
                    unansweredRoundAction(
                        waking = wakeInProgress(_wake.value, now),
                        searching = backgroundSearchJob?.isActive == true,
                        lastSearchAtMs = lastBackgroundSearchAtMs,
                        nowMs = now,
                    )
                ) {
                    UnansweredRoundAction.OFF -> _pollOutcome.value = PollOutcome.FAILED
                    // Stay in the state shown until the search decides, rather than flash Off for
                    // the ~3 s it takes and then clear it again if the projector turns up.
                    UnansweredRoundAction.SEARCH_FIRST -> {
                        // This runs REPLY_TIMEOUT_MS after the round, in viewModelScope: polling
                        // may have stopped since (tab hidden, app backgrounded). No search then;
                        // the next round after it resumes decides.
                        if (pollJob?.isActive != true) return
                        startBackgroundSearch(generation)
                        return
                    }
                    UnansweredRoundAction.AWAIT_SEARCH -> return
                }
            // Dead or just slow: not Off yet. The next round's send reconnects, and that
            // round decides — a failed connect in the connect timeout, a silent fresh session
            // after the reply timeout.
            RoundVerdict.RECONNECT -> {
                if (receipt != null) connection.dropSession(receipt.sessionId)
                // Undecided still: the power reading stays until a round is.
                return
            }
        }
        // Decided: now the power reading can age out like the rest.
        _readings.update { pruneStale(it, now) }
    }

    // Nothing answered at the saved address: before calling it Off, look for the projector
    // somewhere else (its DHCP lease may have changed). A single projector at a new address is
    // reconnected to silently, as a key press's recovery would (new address saved, Status tab
    // updated); anything else is Off. Never pops the chooser or a snackbar.
    private fun startBackgroundSearch(generation: Int) {
        backgroundSearchJob = viewModelScope.launch {
            val current = (uiState.value as? ConnectionUiState.Connected)?.ipAddress ?: return@launch
            if (pollJob?.isActive != true) return@launch
            // One search at a time: a key press's recovery already searching will act on what
            // it finds, and the next unanswered round decides again.
            if (!recoveryMutex.tryLock()) return@launch
            try {
                val results = try {
                    platform.search()
                } catch (e: IOException) {
                    emptyList()
                }
                val now = platform.elapsedRealtimeMs()
                lastBackgroundSearchAtMs = now
                if (generation != pollGeneration) return@launch
                val moved = backgroundReconnectAddress(current, results)
                if (moved != null && uiState.value == ConnectionUiState.Connected(current)) {
                    // Past this point connection, uiState and prefs must end up agreeing, so a
                    // cancellation (polling stopping) waits for it.
                    val switched = withContext(NonCancellable) { switchAddressQuietly(moved, generation) }
                    // Switched, or the user disconnected / picked a projector meanwhile: either
                    // way not this search's call to say Off.
                    if (switched != false) return@launch
                }
                _pollOutcome.value = PollOutcome.FAILED
                _readings.update { pruneStale(it, now) }
            } finally {
                recoveryMutex.unlock()
            }
        }
    }

    // The background search's and Power On's reconnect: the new address in use, shown and saved, and a word to
    // the user — with two projectors on the network it may be the other one. True if switched;
    // false if the connect failed; null if the user disconnected or connected elsewhere since
    // [generation] (their choice stands: nothing is retargeted, shown or saved), or if
    // [stillWanted] no longer holds when the session lock is taken (Power pressed again). The state
    // shown stays as it was; the next round, at the new address, decides.
    private suspend fun switchAddressQuietly(
        ipAddress: String,
        generation: Int,
        stillWanted: () -> Boolean = { true },
    ): Boolean? {
        val retargeted = try {
            // Checked under the session lock: connecting can wait seconds behind other sends.
            connection.connectIf(ipAddress) { generation == pollGeneration && stillWanted() }
        } catch (e: IOException) {
            return false
        }
        // Not retargeted: the user acted first. Retargeted but stale now: they acted just
        // after, and their own disconnect/connect retargets the connection again.
        if (!retargeted || generation != pollGeneration) return null
        _uiState.value = ConnectionUiState.Connected(ipAddress)
        _messages.tryEmit(backgroundReconnectMessage(ipAddress))
        try {
            prefs.saveIpAddress(ipAddress)
        } catch (e: IOException) {
            // Best-effort: this session already uses the new address.
        }
        return true
    }

    // Background reads never show an error and never start the key-press recovery (an
    // unanswered round runs its own quiet search, see decideRound): in standby the
    // projector is simply off the network, and the keys going dark says so. Null if it
    // didn't go out.
    private suspend fun quietQuery(query: AwolCommand): SendReceipt? {
        val name = query.commandName
        replyRouter.sent(name, SentKind.QUERY)
        val receipt = trySendWithReceipt(query, SentKind.QUERY)
        if (receipt == null) replyRouter.unsent(name, SentKind.QUERY)
        return receipt
    }

    /** Applies [scene] to what's playing now (see ScenePlan.kt); a new tap stops the one before. */
    fun applyScene(scene: Scene) {
        if (holdBackPress()) return
        sceneJob?.cancel()
        val plan = planScene(scene, _readings.value.mapValues { it.value.value }, usesCinema)
        sceneJob = viewModelScope.launch {
            val me = coroutineContext[Job]
            _applyingScene.value = scene.name
            try {
                val result = runScene(plan, ::sceneStep)
                showMessage(sceneMessage(scene.name, plan.skips, result))
            } finally {
                if (sceneJob === me) {
                    _applyingScene.value = null
                    sceneAwaiting = null
                }
            }
        }
    }

    // One scene command: send it, wait for its own reply, read it back so its key lights.
    private suspend fun sceneStep(command: AwolCommand): StepOutcome = coroutineScope {
        val name = command.commandName
        sceneAwaiting = name
        val reply = async(start = CoroutineStart.UNDISPATCHED) {
            withTimeoutOrNull(REPLY_TIMEOUT_MS) {
                sceneReplies.first { (r, kind) -> kind == SentKind.SETTING && r.commandOrNull() == name }.first
            }
        }
        if (name == "PICT") pictureSent = command.parameter
        if (!sendOrRecoverSetting(command)) {
            reply.cancel()
            return@coroutineScope StepOutcome.NotSent
        }
        var awaitingReply = true
        val answer = try {
            reply.await().also { awaitingReply = false }
        } finally {
            // Cancelled with the send out and no reply taken: its reply is still to come.
            if (awaitingReply && !reply.isCompleted) orphanedSceneSends[name] = (orphanedSceneSends[name] ?: 0) + 1
        }
        val outcome = when (val r = answer) {
            null -> StepOutcome.NoAnswer
            is AwolResponse.Error ->
                if (name == "PICT" && r.code == "ERR4") pictureTook(command.parameter)
                else StepOutcome.Refused((replyEffect(r, SentKind.SETTING) as? ReplyEffect.ShowError)?.message ?: "${r.command}: ${r.message}")
            else -> StepOutcome.Set
        }
        // Not the step's to wait for: the next setting goes out meanwhile.
        viewModelScope.launch {
            delay(readBackDelayMs(command))
            quietQuery(command.query)
        }
        outcome
    }

    // A switch that answers ERR4 may still have worked (see ReplyEffect.Recheck): read it back.
    private suspend fun pictureTook(sent: String): StepOutcome = coroutineScope {
        delay(PICTURE_RECHECK_DELAY_MS)
        val reply = async(start = CoroutineStart.UNDISPATCHED) {
            withTimeoutOrNull(REPLY_TIMEOUT_MS) { sceneReplies.first { (r, kind) -> kind == SentKind.QUERY && r.commandOrNull() == "PICT" }.first }
        }
        if (quietQuery(AwolCommands.PICTURE_MODE_QUERY) == null) {
            reply.cancel()
            return@coroutineScope StepOutcome.NotSent
        }
        when (val r = reply.await()) {
            null -> StepOutcome.NoAnswer
            is AwolResponse.Success -> if (r.value == sent) StepOutcome.Set else StepOutcome.Refused(PICTURE_MODE_NOT_SWITCHED_MESSAGE)
            else -> StepOutcome.Refused(PICTURE_MODE_NOT_SWITCHED_MESSAGE)
        }
    }

    private fun AwolResponse.commandOrNull(): String? = when (this) {
        is AwolResponse.Success -> command
        is AwolResponse.Error -> command
        is AwolResponse.Unrecognized -> null
    }

    /**
     * A Sound key tap: sends the opposite of [shownMuted] (see [sendSetting]). An unmute the
     * projector didn't take gets one volume-up step (see unmuteFollowUp). True if let through.
     */
    fun toggleMute(shownMuted: Boolean): Boolean {
        val sent = muteToggle(shownMuted)
        unmuteCheck?.cancel()
        if (!sendSetting(sent)) return false
        if (sent != AwolCommands.MUTE_OFF) return true
        unmuteCheck = viewModelScope.launch {
            delay(ECHO_WINDOW_MS)
            val askedAt = platform.elapsedRealtimeMs()
            quietQuery(AwolCommands.MUTE_QUERY) ?: return@launch
            delay(MUTE_ANSWER_WAIT_MS)
            // Only an answer to that query counts: an older reading may predate the unmute.
            val after = _readings.value[MUTE_READING_NAME]?.takeIf { it.receivedAtMs >= askedAt }?.value
            val followUp = unmuteFollowUp(sent, after) ?: return@launch
            if (!sendKeyCommand(followUp)) return@launch
            // Mute is read at once, inside the Sound key's 2 s of showing the tap; the level only
            // after the echo window, as for any volume change.
            quietQuery(AwolCommands.MUTE_QUERY)
            delay(ECHO_WINDOW_MS)
            quietQuery(AwolCommands.VOLUME_QUERY)
        }
        return true
    }

    /** Sends a setting, then reads it straight back so its key lights without waiting for the poll. */
    /** True if the press was let through (not held back because nothing would answer), like [sendCommands]. */
    fun sendSetting(setting: AwolCommand): Boolean {
        // A single key tapped during a scene stops the scene (spec "Interruptions").
        sceneJob?.cancel()
        if (holdBackPress()) return false
        val command = withPictureModeName(setting, usesCinema)
        if (isTheaterByItsSheetName(command)) theaterSent = true
        if (command.commandName == "PICT") pictureSent = command.parameter
        viewModelScope.launch {
            val name = command.commandName
            replyRouter.sent(name, SentKind.SETTING)
            if (!sendOrRecover(command, SentKind.SETTING)) {
                replyRouter.unsent(name, SentKind.SETTING)
                showSendFailedMessage()
                return@launch
            }
            delay(readBackDelayMs(command))
            quietQuery(command.query)
        }
        return true
    }
}
