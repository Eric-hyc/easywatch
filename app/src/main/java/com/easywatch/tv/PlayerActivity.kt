package com.easywatch.tv

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView

/**
 * 播放页。
 * 老年人操作方式:
 * - 左右键(或遥控器 CH+/CH-)换台
 * - 返回键退出
 * - 当前频道所有地址都失败时,自动提示换台
 */
class PlayerActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_CHANNELS = "channels"
        const val EXTRA_INDEX = "index"
    }

    private lateinit var playerView: PlayerView
    private lateinit var overlay: View
    private lateinit var nameText: TextView
    private lateinit var hintText: TextView
    private var player: ExoPlayer? = null
    private var channels: List<Channel> = emptyList()
    private var index = 0
    private var urlIndex = 0
    private val handler = Handler(Looper.getMainLooper())
    private val hideOverlayRunnable = Runnable { overlay.visibility = View.GONE }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_player)

        playerView = findViewById(R.id.player_view)
        overlay = findViewById(R.id.overlay)
        nameText = findViewById(R.id.channel_name)
        hintText = findViewById(R.id.nav_hint)
        playerView.keepScreenOn = true

        @Suppress("UNCHECKED_CAST")
        channels = intent.getSerializableExtra(EXTRA_CHANNELS) as? ArrayList<Channel> ?: emptyList()
        index = intent.getIntExtra(EXTRA_INDEX, 0)
        if (channels.isEmpty()) {
            finish()
            return
        }

        player = ExoPlayer.Builder(this).build()
        playerView.player = player
        playerView.useController = false // 电视遥控器操作,不显示屏幕控制条

        player?.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                tryNextUrl()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) hideOverlaySoon()
            }
        })

        playChannel(index, 0)
    }

    /** 播放第 idx 个频道的第 urlIdx 个地址 */
    private fun playChannel(idx: Int, urlIdx: Int) {
        if (idx < 0 || idx >= channels.size) return
        index = idx
        urlIndex = urlIdx
        val channel = channels[idx]
        if (urlIdx >= channel.urls.size) {
            showPlayError()
            return
        }
        nameText.text = channel.name
        hintText.text = getString(R.string.channel_prev) + "   " +
                getString(R.string.channel_next) + "   " +
                getString(R.string.back_hint)
        overlay.visibility = View.VISIBLE
        player?.setMediaItem(MediaItem.fromUri(channel.urls[urlIdx]))
        player?.prepare()
        player?.playWhenReady = true
    }

    /** 当前地址失效 → 自动换下一个地址 */
    private fun tryNextUrl() {
        val channel = channels[index]
        if (urlIndex + 1 < channel.urls.size) {
            playChannel(index, urlIndex + 1)
        } else {
            showPlayError()
        }
    }

    private fun showPlayError() {
        nameText.text = getString(R.string.play_error)
        hintText.text = getString(R.string.channel_prev) + "   " + getString(R.string.channel_next)
        overlay.visibility = View.VISIBLE
        player?.stop()
    }

    private fun hideOverlaySoon() {
        handler.removeCallbacks(hideOverlayRunnable)
        handler.postDelayed(hideOverlayRunnable, 3500)
    }

    private fun switchChannel(delta: Int) {
        val next = index + delta
        if (next in channels.indices) playChannel(next, 0)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        return when (keyCode) {
            KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_CHANNEL_DOWN -> {
                switchChannel(1)
                true
            }
            KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_CHANNEL_UP -> {
                switchChannel(-1)
                true
            }
            KeyEvent.KEYCODE_BACK -> {
                finish()
                true
            }
            else -> super.onKeyDown(keyCode, event)
        }
    }

    override fun onStop() {
        super.onStop()
        player?.release()
        player = null
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacks(hideOverlayRunnable)
        player?.release()
        player = null
    }
}
