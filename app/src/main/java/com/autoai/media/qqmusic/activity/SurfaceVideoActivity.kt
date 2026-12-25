package com.autoai.media.qqmusic.activity

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.SurfaceHolder
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import com.autoai.media.qqmusic.R
import com.autoai.media.qqmusic.databinding.ActivitySurfaceVideoBinding

/** 独立 SurfaceView 视频测试，不连接现有音乐播放服务。 */
class SurfaceVideoActivity : AppCompatActivity() {
    private lateinit var binding: ActivitySurfaceVideoBinding
    private lateinit var videoUri: Uri
    private var player: ExoPlayer? = null
    private var resumePosition = 0L
    private var resumePlaying = true
    private var surfaceReady = false
    private var firstFrame = false
    private var videoWidth = 0
    private var videoHeight = 0
    private var videoAspect = 0f
    private var errorText: String? = null

    private val chooseVideo = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (error: SecurityException) {
                Log.w(TAG, "Provider does not support persistent read permission", error)
            }
            selectVideo(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySurfaceVideoBinding.inflate(layoutInflater)
        setContentView(binding.root)
        videoUri = savedInstanceState?.getString("video_uri")?.let(Uri::parse) ?: defaultVideo()
        resumePosition = savedInstanceState?.getLong("video_position") ?: 0L
        resumePlaying = savedInstanceState?.getBoolean("video_playing") ?: true
        binding.videoSurface.holder.addCallback(object : SurfaceHolder.Callback {
            override fun surfaceCreated(holder: SurfaceHolder) {
                surfaceReady = true
                Log.i(TAG, "surfaceCreated")
                showStatus()
            }

            override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
                Log.i(TAG, "surfaceChanged ${width}x$height format=$format")
                showStatus()
            }

            override fun surfaceDestroyed(holder: SurfaceHolder) {
                surfaceReady = false
                firstFrame = false
                Log.i(TAG, "surfaceDestroyed")
                showStatus()
            }
        })
        binding.videoContainer.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> fitSurface() }
        binding.togglePlayback.setOnClickListener {
            player?.let {
                if (it.playWhenReady) {
                    it.pause()
                } else {
                    if (it.playbackState == Player.STATE_IDLE) it.prepare()
                    it.play()
                }
            }
        }
        binding.restartVideo.setOnClickListener {
            player?.apply {
                errorText = null
                seekTo(0)
                if (playbackState == Player.STATE_IDLE) prepare()
                play()
            }
        }
        binding.chooseVideo.setOnClickListener { chooseVideo.launch(arrayOf("video/*")) }
        binding.defaultVideo.setOnClickListener { selectVideo(defaultVideo()) }
        binding.closeVideo.setOnClickListener { finish() }
        showStatus()
    }

    override fun onStart() {
        super.onStart()
        firstFrame = false
        player = ExoPlayer.Builder(this).build().also { videoPlayer ->
            videoPlayer.repeatMode = Player.REPEAT_MODE_ONE
            // 测试页面默认静音，避免影响车机其他音频。
            videoPlayer.volume = 0f
            videoPlayer.addListener(object : Player.Listener {
                override fun onEvents(player: Player, events: Player.Events) = showStatus()

                override fun onRenderedFirstFrame() {
                    firstFrame = true
                    Log.i(TAG, "onRenderedFirstFrame uri=$videoUri")
                    showStatus()
                }

                override fun onVideoSizeChanged(videoSize: VideoSize) {
                    videoWidth = videoSize.width
                    videoHeight = videoSize.height
                    videoAspect = if (videoHeight > 0) {
                        videoWidth * videoSize.pixelWidthHeightRatio / videoHeight
                    } else 0f
                    Log.i(TAG, "videoSize ${videoWidth}x$videoHeight aspect=$videoAspect")
                    fitSurface()
                    showStatus()
                }

                override fun onPlayerError(error: PlaybackException) {
                    errorText = "${error.errorCodeName}: ${error.message}"
                    Log.e(TAG, "Playback failed uri=$videoUri", error)
                    showStatus()
                }
            })
            // 由 ExoPlayer 跟踪 Surface 创建和销毁，不额外手动绑定 Surface。
            videoPlayer.setVideoSurfaceView(binding.videoSurface)
            videoPlayer.setMediaItem(MediaItem.fromUri(videoUri))
            videoPlayer.seekTo(resumePosition)
            videoPlayer.prepare()
            videoPlayer.playWhenReady = resumePlaying
        }
        showStatus()
    }

    override fun onStop() {
        player?.let {
            resumePosition = it.currentPosition
            resumePlaying = it.playWhenReady
            it.release()
        }
        player = null
        Log.i(TAG, "player released position=$resumePosition")
        super.onStop()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("video_uri", videoUri.toString())
        outState.putLong("video_position", player?.currentPosition ?: resumePosition)
        outState.putBoolean("video_playing", player?.playWhenReady ?: resumePlaying)
        super.onSaveInstanceState(outState)
    }

    private fun defaultVideo(): Uri = Uri.parse("android.resource://$packageName/${R.raw.weather_cloudy_1}")

    private fun selectVideo(uri: Uri) {
        videoUri = uri
        resumePosition = 0L
        resumePlaying = true
        firstFrame = false
        errorText = null
        videoWidth = 0
        videoHeight = 0
        videoAspect = 0f
        fitSurface()
        player?.apply {
            setMediaItem(MediaItem.fromUri(uri))
            prepare()
            play()
        }
        Log.i(TAG, "selected uri=$uri")
        showStatus()
    }

    private fun fitSurface() {
        val availableWidth = binding.videoContainer.width
        val availableHeight = binding.videoContainer.height
        if (availableWidth <= 0 || availableHeight <= 0) return
        var width = availableWidth
        var height = availableHeight
        if (videoAspect > 0f) {
            if (availableWidth.toFloat() / availableHeight > videoAspect) {
                width = (availableHeight * videoAspect).toInt().coerceAtLeast(1)
            } else {
                height = (availableWidth / videoAspect).toInt().coerceAtLeast(1)
            }
        }
        val params: ViewGroup.LayoutParams = binding.videoSurface.layoutParams
        if (params.width != width || params.height != height) {
            params.width = width
            params.height = height
            binding.videoSurface.layoutParams = params
        }
    }

    private fun showStatus() {
        if (!::binding.isInitialized) return
        val current = player
        val state = when (current?.playbackState) {
            Player.STATE_BUFFERING -> "缓冲中"
            Player.STATE_READY -> if (current.playWhenReady) "播放中" else "已暂停"
            Player.STATE_ENDED -> "已结束"
            else -> "未就绪"
        }
        binding.videoStatus.text = getString(R.string.surface_video_status,
            errorText ?: state, surfaceReady.toString(), firstFrame.toString(),
            videoWidth, videoHeight, videoUri.toString())
        binding.togglePlayback.setText(if (current?.playWhenReady == true) R.string.action_pause else R.string.action_play)
    }

    companion object {
        private const val TAG = "SurfaceVideoTest"
    }
}
