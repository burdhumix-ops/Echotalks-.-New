package co.znxdnd.echotalk

import android.Manifest
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.calling.AudioOutputRoute
import co.znxdnd.echotalk.calling.CallController
import co.znxdnd.echotalk.calling.CallMediaClient
import co.znxdnd.echotalk.calling.CallMediaEvent
import co.znxdnd.echotalk.calling.CallPermissionChecker
import co.znxdnd.echotalk.calling.CallSessionRecord
import co.znxdnd.echotalk.calling.CallSignalingGateway
import co.znxdnd.echotalk.calling.CallState
import co.znxdnd.echotalk.calling.CallType
import co.znxdnd.echotalk.calling.IncomingCallInvite
import co.znxdnd.echotalk.calling.LiveKitTokenPayload
import co.znxdnd.echotalk.companion.controller.CompanionAudioBridge
import co.znxdnd.echotalk.data.model.PendingStoryCleanup
import co.znxdnd.echotalk.data.model.StoryViewerInfo
import co.znxdnd.echotalk.data.model.TrackedOwnStory
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.remote.StoryDto
import co.znxdnd.echotalk.data.remote.StoryInsertDto
import co.znxdnd.echotalk.data.remote.SupabaseConfig
import co.znxdnd.echotalk.data.remote.SupabaseMappers
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.data.repository.StoriesBackendApi
import co.znxdnd.echotalk.data.repository.StoriesRepository
import co.znxdnd.echotalk.data.repository.StoryCleanupQueueStore
import co.znxdnd.echotalk.data.repository.StoryCleanupScheduler
import co.znxdnd.echotalk.data.storage.DriveUploadedFile
import co.znxdnd.echotalk.data.storage.StoriesDriveApi
import co.znxdnd.echotalk.fcm.QuickReplyReceiver
import co.znxdnd.echotalk.utils.PerformanceManager
import io.livekit.android.renderer.TextureViewRenderer
import io.livekit.android.room.track.VideoTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CallStoryPerformancePart4Test {

    private val testDispatcher = RobolectricTestCleanup.createTestDispatcher()

    @Before
    fun setUp() {
        RobolectricTestCleanup.setUpDeterministicTest(testDispatcher)
    }

    @After
    fun tearDown() {
        runCatching { PerformanceManager.resetForTesting() }
        runCatching { CompanionAudioBridge.resetForTesting() }
        RobolectricTestCleanup.tearDownDeterministicTest(testDispatcher)
    }

    private class FakeCallSignalingGateway : CallSignalingGateway {
        var uid: String? = "11111111-1111-1111-1111-111111111111"
        val statusUpdates = mutableListOf<Pair<String, String>>()
        private var onActiveCallUpdate: ((CallSessionRecord) -> Unit)? = null

        override fun currentUserId(): String? = uid

        override suspend fun createCallInvitation(calleeId: String, callType: CallType): Result<CallSessionRecord> =
            Result.success(
                CallSessionRecord(
                    id = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa",
                    roomName = "echocall_test_room",
                    callerId = uid ?: "",
                    calleeId = calleeId,
                    callType = callType,
                    status = "ringing"
                )
            )

        override suspend fun fetchCallSession(callId: String): Result<CallSessionRecord?> = Result.success(null)

        override suspend fun updateCallSessionStatus(
            callId: String,
            status: String,
            endReason: String?,
            durationSeconds: Int?
        ): Result<Unit> {
            statusUpdates += callId to status
            return Result.success(Unit)
        }

        override suspend fun requestLiveKitToken(callId: String): Result<LiveKitTokenPayload> =
            Result.success(
                LiveKitTokenPayload(
                    token = "jwt.test.token",
                    wsUrl = "wss://test.livekit.cloud",
                    roomName = "echocall_test_room",
                    callId = callId
                )
            )

        override suspend fun sendCallPushNotification(
            recipientId: String,
            callId: String,
            callType: CallType,
            notificationType: String,
            previewText: String
        ) = Unit

        override fun observeIncomingCallsForUser(userId: String, onCallEvent: (CallSessionRecord) -> Unit) = Unit

        override fun observeActiveCallSession(callId: String, onCallUpdated: (CallSessionRecord) -> Unit) {
            onActiveCallUpdate = onCallUpdated
        }

        fun emitActiveCallUpdate(record: CallSessionRecord) {
            onActiveCallUpdate?.invoke(record)
        }

        override fun stopActiveCallObserver() {
            onActiveCallUpdate = null
        }

        override fun stopIncomingCallObserver() = Unit
    }

    private class FakeCallMediaClient : CallMediaClient {
        private val _events = MutableSharedFlow<CallMediaEvent>(extraBufferCapacity = 16)
        override val events: SharedFlow<CallMediaEvent> = _events.asSharedFlow()

        private val _availableAudioRoutes = MutableStateFlow(
            listOf(AudioOutputRoute.EARPIECE, AudioOutputRoute.SPEAKERPHONE)
        )
        override val availableAudioRoutes: StateFlow<List<AudioOutputRoute>> = _availableAudioRoutes.asStateFlow()

        private val _activeAudioRoute = MutableStateFlow(AudioOutputRoute.EARPIECE)
        override val activeAudioRoute: StateFlow<AudioOutputRoute> = _activeAudioRoute.asStateFlow()

        private val _remoteVideoTrack = MutableStateFlow<VideoTrack?>(null)
        override val remoteVideoTrack: StateFlow<VideoTrack?> = _remoteVideoTrack.asStateFlow()

        private val _localVideoTrack = MutableStateFlow<VideoTrack?>(null)
        override val localVideoTrack: StateFlow<VideoTrack?> = _localVideoTrack.asStateFlow()

        var connectDelayMs: Long = 0L
        var failCameraEnable: Boolean = false
        var released = false

        override suspend fun connect(
            wsUrl: String,
            token: String,
            enableMic: Boolean,
            enableCamera: Boolean,
            preferredSpeakerOn: Boolean
        ): Result<Unit> {
            if (connectDelayMs > 0L) {
                delay(connectDelayMs)
            }
            released = false
            return Result.success(Unit)
        }

        override suspend fun setMicrophoneEnabled(enabled: Boolean): Result<Unit> = Result.success(Unit)

        override suspend fun setCameraEnabled(enabled: Boolean, frontCamera: Boolean): Result<Unit> {
            return if (failCameraEnable) {
                Result.failure(IllegalStateException("Camera hardware busy"))
            } else {
                Result.success(Unit)
            }
        }

        override suspend fun switchCamera(frontCamera: Boolean): Result<Unit> = Result.success(Unit)
        override fun selectAudioRoute(route: AudioOutputRoute) { _activeAudioRoute.value = route }
        override fun initRenderer(renderer: TextureViewRenderer) = Unit
        override suspend fun disconnectAndRelease() { released = true }
    }

    private fun testPartner(id: String = "22222222-2222-2222-2222-222222222222"): User = User(
        id = id,
        name = "Lucas Silva",
        handle = "@lucas",
        country = "Brazil",
        countryCode = "BR",
        gender = "Male",
        age = 26,
        online = true,
        isFriend = true
    )

    @Test
    fun `incoming call safety timeout marks call missed when caller never cancels`() = runTest {
        val signaling = FakeCallSignalingGateway()
        val media = FakeCallMediaClient()
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val controller = CallController.createForTesting(
            signaling = signaling,
            mediaClient = media,
            permissionChecker = CallPermissionChecker { true },
            scope = scope
        )

        val invite = IncomingCallInvite(
            callId = "cccc-timeout-1",
            roomName = "echocall_timeout",
            callerId = "22222222-2222-2222-2222-222222222222",
            calleeId = "11111111-1111-1111-1111-111111111111",
            caller = testPartner(),
            callType = CallType.AUDIO
        )

        controller.receiveIncomingCall(invite)
        runCurrent()
        assertEquals(CallState.INCOMING_RINGING, controller.uiState.value.state)

        advanceTimeBy(SupabaseConfig.CALL_RINGING_TIMEOUT_MS + 6_000L)
        runCurrent()

        assertTrue(signaling.statusUpdates.contains("cccc-timeout-1" to "missed"))
        assertTrue(controller.uiState.value.state == CallState.MISSED || controller.uiState.value.state == CallState.IDLE)
        assertNull(controller.uiState.value.incomingInvite)
        scope.cancel()
    }

    @Test
    fun `stalled media handshake times out cleanly instead of hanging in CONNECTING`() = runTest {
        val signaling = FakeCallSignalingGateway()
        val media = FakeCallMediaClient().apply { connectDelayMs = 30_000L }
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val controller = CallController.createForTesting(
            signaling = signaling,
            mediaClient = media,
            permissionChecker = CallPermissionChecker { true },
            scope = scope
        )

        val invite = IncomingCallInvite(
            callId = "dddd-stall-1",
            roomName = "echocall_stall",
            callerId = "22222222-2222-2222-2222-222222222222",
            calleeId = "11111111-1111-1111-1111-111111111111",
            caller = testPartner(),
            callType = CallType.AUDIO
        )

        controller.receiveIncomingCall(invite)
        runCurrent()
        controller.acceptIncomingCall()
        runCurrent()
        assertEquals(CallState.CONNECTING, controller.uiState.value.state)

        advanceTimeBy(26_000L)
        runCurrent()

        assertEquals(CallState.FAILED, controller.uiState.value.state)
        assertTrue(signaling.statusUpdates.contains("dddd-stall-1" to "failed"))
        assertTrue(media.released)
        scope.cancel()
    }

    @Test
    fun `mid-call camera permission grant does not fake local video when camera fails to start`() = runTest {
        var camGranted = false
        val signaling = FakeCallSignalingGateway()
        val media = FakeCallMediaClient().apply { failCameraEnable = true }
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val controller = CallController.createForTesting(
            signaling = signaling,
            mediaClient = media,
            permissionChecker = CallPermissionChecker { perm ->
                perm == Manifest.permission.RECORD_AUDIO || (perm == Manifest.permission.CAMERA && camGranted)
            },
            scope = scope
        )

        val partner = testPartner()
        controller.startOutgoingCall(partner, CallType.AUDIO)
        runCurrent()
        signaling.emitActiveCallUpdate(
            CallSessionRecord(
                id = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa",
                roomName = "echocall_test_room",
                callerId = "11111111-1111-1111-1111-111111111111",
                calleeId = partner.id,
                callType = CallType.AUDIO,
                status = "accepted"
            )
        )
        runCurrent()
        assertEquals(CallState.CONNECTED, controller.uiState.value.state)

        controller.toggleCamera()
        runCurrent()
        assertEquals(listOf(Manifest.permission.CAMERA), controller.permissionPromptTrigger.value)

        camGranted = true
        controller.onPermissionsResult(mapOf(Manifest.permission.CAMERA to true))
        runCurrent()

        assertFalse(controller.uiState.value.isCameraEnabled)
        assertFalse(controller.uiState.value.hasLocalVideo)
        assertEquals("Camera hardware busy", controller.uiState.value.statusMessage)

        controller.endCall()
        runCurrent()
        scope.cancel()
    }

    @Test
    fun `StoriesRepository preserves cached groups on fetch failure and clears loading state`() = runTest {
        var shouldFailFetch = false
        val now = 2_000_000L
        val currentUser = User(
            id = "u-self",
            name = "Self User",
            handle = "@self",
            country = "US",
            countryCode = "US",
            gender = "Female",
            age = 23,
            online = true
        )
        val fakeDrive = object : StoriesDriveApi {
            override suspend fun getAccessTokenSilently(): String? = "tok"
            override suspend fun uploadStoryFile(file: File, mimeType: String, fileName: String, onProgress: (Float) -> Unit): Result<DriveUploadedFile> =
                Result.success(DriveUploadedFile("d1", "p1"))
            override suspend fun revokePublicPermission(fileId: String, permissionId: String?) = Result.success(Unit)
            override suspend fun deleteFile(fileId: String) = Result.success(Unit)
            override fun clearEphemeralCache() = Unit
        }
        val fakeBackend = object : StoriesBackendApi {
            override fun currentUid(): String = currentUser.id
            override suspend fun fetchActiveStories(nowMillis: Long): Result<List<StoryDto>> {
                return if (shouldFailFetch) {
                    Result.failure(IllegalStateException("Network timeout"))
                } else {
                    Result.success(
                        listOf(
                            StoryDto(
                                id = "story-1",
                                ownerId = currentUser.id,
                                driveFileId = "drive-1",
                                mediaType = "image",
                                mimeType = "image/jpeg",
                                width = 720,
                                height = 1280,
                                durationMs = 5000,
                                caption = "Hello",
                                createdAt = SupabaseMappers.formatIsoTimestamp(now - 5_000L),
                                expiresAt = SupabaseMappers.formatIsoTimestamp(now + 60_000L)
                            )
                        )
                    )
                }
            }
            override suspend fun fetchExpiredOwnStories(ownerId: String, nowMillis: Long) = Result.success(emptyList<StoryDto>())
            override suspend fun fetchViewerViewedStoryIds(viewerId: String) = Result.success(emptySet<String>())
            override suspend fun fetchViewCountsForStories(storyIds: List<String>) = Result.success(emptyMap<String, Int>())
            override suspend fun countActiveOwnStories(ownerId: String, nowMillis: Long) = Result.success(1)
            override suspend fun insertStory(dto: StoryInsertDto) = Result.failure<StoryDto>(IllegalStateException("unused"))
            override suspend fun insertStoryView(storyId: String, viewerId: String) = Result.success(Unit)
            override suspend fun deleteStoryRow(storyId: String) = Result.success(Unit)
            override suspend fun fetchStoryViewers(storyId: String) = Result.success(emptyList<StoryViewerInfo>())
            override suspend fun fetchUsersByIds(ids: List<String>) = Result.success(emptyMap<String, User>())
        }
        val queueStore = object : StoryCleanupQueueStore {
            private var pending = emptyList<PendingStoryCleanup>()
            private var tracked = emptyList<TrackedOwnStory>()
            override fun loadPending() = pending
            override fun savePending(items: List<PendingStoryCleanup>) { pending = items }
            override fun loadTrackedOwn() = tracked
            override fun saveTrackedOwn(items: List<TrackedOwnStory>) { tracked = items }
        }

        val repo = StoriesRepository(
            driveClient = fakeDrive,
            backendApi = fakeBackend,
            queueStore = queueStore,
            scheduler = StoryCleanupScheduler { _, _ -> },
            nowProvider = { now }
        )

        val ok = repo.refreshStories(emptyList(), currentUser)
        assertTrue(ok.isSuccess)
        assertEquals(1, repo.storyGroups.value.size)
        assertFalse(repo.isLoadingStories.value)

        shouldFailFetch = true
        val fail = repo.refreshStories(emptyList(), currentUser)
        assertTrue(fail.isFailure)
        assertEquals(1, repo.storyGroups.value.size)
        assertFalse(repo.isLoadingStories.value)
        assertEquals("Network timeout", repo.lastStoriesError.value)
    }

    @Test
    fun `PerformanceManager jank summary bounds window cleanly and QuickReplyReceiver ignores invalid intents safely`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val perf = PerformanceManager.getInstance(ctx)
        perf.resetJankStats()

        // Invalid frames must be ignored without corrupting metrics
        perf.recordFrameDurationMs(Float.NaN)
        perf.recordFrameDurationMs(-5f)
        assertEquals(0, perf.jankSummary.value.totalFrames)

        repeat(150) { idx ->
            perf.recordFrameDurationMs(if (idx % 10 == 0) 24f else 12f)
        }
        // Window stays bounded to 120 recent frames
        assertEquals(120, perf.jankSummary.value.totalFrames)
        assertTrue(perf.jankSummary.value.jankPercent > 0f)

        // Blank quick reply intent exits cleanly without crash
        val receiver = QuickReplyReceiver()
        receiver.onReceive(ctx, Intent(QuickReplyReceiver.ACTION_QUICK_REPLY))
    }
}
