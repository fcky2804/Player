package com.player.minimalist

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioManager
import android.net.Uri
import android.os.Bundle
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlin.math.abs

class PlayerActivity : AppCompatActivity() {

    private lateinit var playerView: PlayerView
    private var player: ExoPlayer? = null
    private var videoUri: Uri? = null

    private lateinit var audioManager: AudioManager
    private lateinit var overlayIndicator: LinearLayout
    private lateinit var indicatorText: TextView
    private lateinit var gestureDetector: GestureDetector

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_player)

        // Sembunyikan status bar & navigasi untuk layar penuh Realme 6
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).let { controller ->
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        playerView = findViewById(R.id.playerView)
        overlayIndicator = findViewById(R.id.overlayIndicator)
        indicatorText = findViewById(R.id.indicatorText)
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager

        // Deteksi Intent dari File Manager / Galeri
        videoUri = intent.data

        setupGestureDetector()

        findViewById<View>(R.id.gestureTouchArea).setOnTouchListener { _, event ->
            gestureDetector.onTouchEvent(event)
            if (event.action == MotionEvent.ACTION_UP) {
                overlayIndicator.visibility = View.GONE
            }
            true
        }
    }

    private fun initializePlayer() {
        val uriToPlay = videoUri ?: run {
            Toast.makeText(this, "Buka video dari File Manager atau Galeri", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        player = ExoPlayer.Builder(this).build().apply {
            playerView.player = this
            setMediaItem(MediaItem.fromUri(uriToPlay))
            prepare()
            playWhenReady = true
        }
    }

    private fun releasePlayer() {
        player?.let {
            it.release()
            player = null
        }
    }

    override fun onStart() {
        super.onStart()
        initializePlayer()
    }

    override fun onStop() {
        super.onStop()
        releasePlayer()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupGestureDetector() {
        gestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onScroll(
                e1: MotionEvent?,
                e2: MotionEvent,
                distanceX: Float,
                distanceY: Float
            ): Boolean {
                if (e1 == null) return false
                val deltaX = e2.x - e1.x
                val deltaY = e1.y - e2.y
                val width = resources.displayMetrics.widthPixels
                val height = resources.displayMetrics.heightPixels

                overlayIndicator.visibility = View.VISIBLE

                if (abs(deltaX) > abs(deltaY)) {
                    // Gesture horizontal: Seek video
                    val duration = player?.duration ?: 0L
                    if (duration > 0) {
                        val currentPos = player?.currentPosition ?: 0L
                        val seekAmount = (deltaX / width * 60000).toLong()
                        val targetPos = (currentPos + seekAmount).coerceIn(0L, duration)
                        player?.seekTo(targetPos)
                        val seconds = targetPos / 1000
                        indicatorText.text = String.format("%02d:%02d / %02d:%02d", seconds / 60, seconds % 60, (duration / 1000) / 60, (duration / 1000) % 60)
                    }
                } else {
                    // Gesture vertikal
                    if (e1.x < width / 2) {
                        // Layar kiri: Kecerahan
                        val lp = window.attributes
                        val currentBrightness = if (lp.screenBrightness < 0) 0.5f else lp.screenBrightness
                        val newBrightness = (currentBrightness + (deltaY / height)).coerceIn(0.01f, 1.0f)
                        lp.screenBrightness = newBrightness
                        window.attributes = lp
                        indicatorText.text = "Kecerahan: ${(newBrightness * 100).toInt()}%"
                    } else {
                        // Layar kanan: Volume
                        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                        val currentVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                        val deltaVol = (deltaY / height * maxVol * 1.5).toInt()
                        val targetVol = (currentVol + deltaVol).coerceIn(0, maxVol)
                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                        indicatorText.text = "Volume: ${(targetVol * 100 / maxVol)}%"
                    }
                }
                return true
            }

            override fun onDoubleTap(e: MotionEvent): Boolean {
                player?.let {
                    if (it.isPlaying) it.pause() else it.play()
                }
                return true
            }
        })
    }
}
