package com.iopo.chat

import android.content.Context
import android.media.AudioManager
import org.json.JSONObject
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoTrack

class WebRtcCallManager(
    context: Context,
    private val videoEnabled: Boolean,
    private val onLocalIce: (JSONObject) -> Unit,
    private val onRemoteVideo: (VideoTrack?) -> Unit,
    private val onConnectionState: (String) -> Unit
) {
    val eglBase: EglBase = EglBase.create()
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val factory: PeerConnectionFactory
    private val peer: PeerConnection
    private val audioSource: org.webrtc.AudioSource
    private val audioTrack: org.webrtc.AudioTrack
    private var videoSource: org.webrtc.VideoSource? = null
    private var videoCapturer: CameraVideoCapturer? = null
    private var textureHelper: SurfaceTextureHelper? = null
    private var localVideo: VideoTrack? = null
    var remoteVideo: VideoTrack? = null
        private set
    private var remoteRenderer: SurfaceViewRenderer? = null
    private var localRenderer: SurfaceViewRenderer? = null
    private val queuedRemoteIce = mutableListOf<IceCandidate>()
    private var remoteDescriptionSet = false

    private val observer = object : PeerConnection.Observer {
        override fun onSignalingChange(state: PeerConnection.SignalingState) {}
        override fun onIceConnectionChange(state: PeerConnection.IceConnectionState) {
            onConnectionState(when (state) {
                PeerConnection.IceConnectionState.CONNECTED,
                PeerConnection.IceConnectionState.COMPLETED -> "تماس وصل شد"
                PeerConnection.IceConnectionState.DISCONNECTED -> "ارتباط ناپایدار است"
                PeerConnection.IceConnectionState.FAILED -> "اتصال برقرار نشد"
                PeerConnection.IceConnectionState.CLOSED -> "تماس پایان یافت"
                else -> "در حال اتصال…"
            })
        }
        override fun onIceConnectionReceivingChange(receiving: Boolean) {}
        override fun onIceGatheringChange(state: PeerConnection.IceGatheringState) {}
        override fun onIceCandidate(candidate: IceCandidate) {
            onLocalIce(JSONObject()
                .put("sdpMid", candidate.sdpMid)
                .put("sdpMLineIndex", candidate.sdpMLineIndex)
                .put("candidate", candidate.sdp))
        }
        override fun onIceCandidatesRemoved(candidates: Array<IceCandidate>) {}
        override fun onAddStream(stream: org.webrtc.MediaStream) {
            stream.videoTracks.firstOrNull()?.let { setRemoteVideo(it) }
        }
        override fun onRemoveStream(stream: org.webrtc.MediaStream) {
            setRemoteVideo(null)
        }
        override fun onDataChannel(channel: org.webrtc.DataChannel) {}
        override fun onRenegotiationNeeded() {}
        override fun onAddTrack(receiver: org.webrtc.RtpReceiver, streams: Array<out org.webrtc.MediaStream>) {
            (receiver.track() as? VideoTrack)?.let { setRemoteVideo(it) }
        }
        override fun onTrack(transceiver: org.webrtc.RtpTransceiver) {
            (transceiver.receiver.track() as? VideoTrack)?.let { setRemoteVideo(it) }
        }
    }

    init {
        audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
        audioManager.isSpeakerphoneOn = true
        PeerConnectionFactory.initialize(
            PeerConnectionFactory.InitializationOptions.builder(appContext)
                .createInitializationOptions()
        )
        factory = PeerConnectionFactory.builder()
            .setVideoEncoderFactory(DefaultVideoEncoderFactory(eglBase.eglBaseContext, true, true))
            .setVideoDecoderFactory(DefaultVideoDecoderFactory(eglBase.eglBaseContext))
            .createPeerConnectionFactory()

        val iceServers = mutableListOf(
            PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun.cloudflare.com:3478").createIceServer()
        )
        val turnUrls=BuildConfig.TURN_URL.split(",").map{it.trim()}.filter{it.startsWith("turn:")||it.startsWith("turns:")}
        if(turnUrls.isNotEmpty()&&BuildConfig.TURN_USERNAME.isNotBlank()&&BuildConfig.TURN_CREDENTIAL.isNotBlank()){
            turnUrls.forEach{url->
                iceServers.add(
                    PeerConnection.IceServer.builder(url)
                        .setUsername(BuildConfig.TURN_USERNAME)
                        .setPassword(BuildConfig.TURN_CREDENTIAL)
                        .createIceServer()
                )
            }
        }
        val config = PeerConnection.RTCConfiguration(iceServers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
        }
        peer = factory.createPeerConnection(config, observer)
            ?: error("ساخت ارتباط تماس ناموفق بود.")

        audioSource = factory.createAudioSource(MediaConstraints())
        audioTrack = factory.createAudioTrack("iopo-audio", audioSource)
        peer.addTrack(audioTrack, listOf("iopo-stream"))

        if (videoEnabled) createCamera()
    }



    private fun setRemoteVideo(track: VideoTrack?) {
        remoteVideo?.removeSink(remoteRenderer)
        remoteVideo = track
        if (track != null && remoteRenderer != null) track.addSink(remoteRenderer)
        onRemoteVideo(track)
    }

    private fun createCamera() {
        val enumerator = Camera2Enumerator(appContext)
        val cameraName = enumerator.deviceNames.firstOrNull { enumerator.isFrontFacing(it) }
            ?: enumerator.deviceNames.firstOrNull()
            ?: error("دوربینی پیدا نشد.")
        videoCapturer = enumerator.createCapturer(cameraName, null)
            ?: error("راه‌اندازی دوربین ناموفق بود.")
        textureHelper = SurfaceTextureHelper.create("IOPOCameraThread", eglBase.eglBaseContext)
        videoSource = factory.createVideoSource(false)
        videoCapturer!!.initialize(textureHelper!!, appContext, videoSource!!.capturerObserver)
        videoCapturer!!.startCapture(1280, 720, 24)
        localVideo = factory.createVideoTrack("iopo-video", videoSource)
        peer.addTrack(localVideo!!, listOf("iopo-stream"))
        localRenderer?.let { localVideo?.addSink(it) }
    }

    fun attachRemoteRenderer(renderer: SurfaceViewRenderer) {
        remoteVideo?.removeSink(remoteRenderer)
        remoteRenderer = renderer
        renderer.setEnableHardwareScaler(true)
        renderer.setMirror(false)
        remoteVideo?.addSink(renderer)
    }

    fun attachLocalRenderer(renderer: SurfaceViewRenderer) {
        localVideo?.removeSink(localRenderer)
        localRenderer = renderer
        renderer.setEnableHardwareScaler(true)
        renderer.setMirror(true)
        localVideo?.addSink(renderer)
    }

    fun setMicrophoneEnabled(enabled: Boolean) {
        audioTrack.setEnabled(enabled)
    }

    fun setCameraEnabled(enabled: Boolean) {
        localVideo?.setEnabled(enabled)
    }

    fun setSpeakerEnabled(enabled: Boolean) {
        audioManager.isSpeakerphoneOn = enabled
    }

    fun createOffer(onSdp: (String, String) -> Unit, onError: (String) -> Unit) {
        peer.createOffer(object : SdpObserver {
            override fun onCreateSuccess(sdp: SessionDescription) {
                peer.setLocalDescription(object : SdpObserver {
                    override fun onSetSuccess() = onSdp(sdp.type.canonicalForm(), sdp.description)
                    override fun onSetFailure(error: String) = onError(error)
                    override fun onCreateSuccess(value: SessionDescription) {}
                    override fun onCreateFailure(error: String) {}
                }, sdp)
            }
            override fun onSetSuccess() {}
            override fun onCreateFailure(error: String) = onError(error)
            override fun onSetFailure(error: String) = onError(error)
        }, MediaConstraints())
    }

    fun acceptOffer(sdpText: String, onSdp: (String, String) -> Unit, onError: (String) -> Unit) {
        val offer = SessionDescription(SessionDescription.Type.OFFER, sdpText)
        peer.setRemoteDescription(object : SdpObserver {
            override fun onSetSuccess() {
                remoteDescriptionSet = true
                flushRemoteIce()
                peer.createAnswer(object : SdpObserver {
                    override fun onCreateSuccess(sdp: SessionDescription) {
                        peer.setLocalDescription(object : SdpObserver {
                            override fun onSetSuccess() = onSdp(sdp.type.canonicalForm(), sdp.description)
                            override fun onSetFailure(error: String) = onError(error)
                            override fun onCreateSuccess(value: SessionDescription) {}
                            override fun onCreateFailure(error: String) {}
                        }, sdp)
                    }
                    override fun onSetSuccess() {}
                    override fun onCreateFailure(error: String) = onError(error)
                    override fun onSetFailure(error: String) = onError(error)
                }, MediaConstraints())
            }
            override fun onSetFailure(error: String) = onError(error)
            override fun onCreateSuccess(value: SessionDescription) {}
            override fun onCreateFailure(error: String) {}
        }, offer)
    }

    fun applyAnswer(sdpText: String, onError: (String) -> Unit) {
        peer.setRemoteDescription(object : SdpObserver {
            override fun onSetSuccess() { remoteDescriptionSet = true; flushRemoteIce() }
            override fun onSetFailure(error: String) = onError(error)
            override fun onCreateSuccess(value: SessionDescription) {}
            override fun onCreateFailure(error: String) {}
        }, SessionDescription(SessionDescription.Type.ANSWER, sdpText))
    }

    fun addRemoteIce(json: JSONObject) {
        val candidate = IceCandidate(
            json.optString("sdpMid"),
            json.optInt("sdpMLineIndex"),
            json.optString("candidate")
        )
        if (remoteDescriptionSet) peer.addIceCandidate(candidate) else queuedRemoteIce.add(candidate)
    }

    private fun flushRemoteIce() {
        queuedRemoteIce.forEach { peer.addIceCandidate(it) }
        queuedRemoteIce.clear()
    }

    fun close() {
        try { videoCapturer?.stopCapture() } catch (_: Exception) {}
        remoteVideo?.removeSink(remoteRenderer)
        localVideo?.removeSink(localRenderer)
        peer.close()
        peer.dispose()
        videoCapturer?.dispose()
        textureHelper?.dispose()
        videoSource?.dispose()
        audioTrack.dispose()
        audioSource.dispose()
        factory.dispose()
        audioManager.isSpeakerphoneOn = false
        audioManager.mode = AudioManager.MODE_NORMAL
        eglBase.release()
    }
}
