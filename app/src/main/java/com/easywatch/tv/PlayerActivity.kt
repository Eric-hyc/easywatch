package com.easywatch.tv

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
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView

/**
 * 播放页。
 * 老年人操作方式:
 * - 左右键(或遥控器 CH+/CH-)换台
 * - 返回键退出
 * - 当前频道所有地址都失败时,自动提示换台
 *
 * 播放策略:有实时解析 ID(api)时先去接口现取新鲜地址,
 * 取不到或播放失败就依次尝试静态清单里的备选地址。
 */
class PlayerActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_CHANNELS = "channels"
        const val EXTRA_INDEX = "index"

        /** 浏览器 UA:国内不少直播 CDN 会拦截播放器默认 UA */
        private const val UA = "Mozilla/5.0 (Linux; Android 13) " +
            "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36"
    }

    private lateinit var playerView: PlayerView
    private lateinit var overlay: View
    private lateinit var nameText: TextView
    private lateinit var hintText: TextView
    private lateinit var statusText: TextView
    private var player: ExoPlayer? = null
    private var channels: List<Channel> = emptyList()
    private var index = 0
    private var urlIndex = 0
    private var playToken = 0 // 换台时递增,防止旧解析结果串到新频道
    private val handler = Handler(Looper.getMainLooper())
    private val hideOverlayRunnable = Runnable { overlay.visibility = View.GONE }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_player)

        playerView = findViewById(R.id.player_view)
        overlay = findViewById(R.id.overlay)
        nameText = findViewById(R.id.channel_name)
        hintText = findViewById(R.id.nav_hint)
        statusText = findViewById(R.id.status_text)
        playerView.keepScreenOn = true

        @Suppress("UNCHECKED_CAST")
        channels = intent.getSerializableExtra(EXTRA_CHANNELS) as? ArrayList<Channel> ?: emptyList()
        index = intent.getIntExtra(EXTRA_INDEX, 0)
        if (channels.isEmpty()) {
            finish()
            return
        }

        // HTTP 数据源:浏览器 UA + 允许跨协议重定向(部分源返回 302)
        val httpDataSource = DefaultHttpDataSource.Factory()
            .setUserAgent(UA)
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(6_000)
            .setReadTimeoutMs(10_000)

        val renderersFactory = DefaultRenderersFactory(this)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)

        player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(httpDataSource))
            .setRenderersFactory(renderersFactory)
            .build()
        playerView.player = player
        playerView.useController = false // 电视遥控器操作,不显示屏幕控制条

        player?.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                statusText.text = "地址失败:" + errorReason(error) + ",尝试下一个…"
                tryNextUrl()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) hideOverlaySoon()
            }
        })

        playChannel(index, 0)
    }

    /** 播放第 idx 个频道的第 urlIdx 个地址;urlIdx==0 时先尝试 API 现场解析 */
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

        val api = channel.api
        if (urlIdx == 0 && api != null) {
            statusText.text = "正在获取播放地址…"
            val myToken = ++playToken
            Thread {
                val resolved = LiveApi.resolve(api)
                handler.post {
                    if (myToken == playToken && index == idx) {
                        if (resolved != null) {
                            statusText.text = "正在连接…"
                            playUrl(resolved)
                        } else {
                            statusText.text = "接口不可用,换备用地址…"
                            playUrl(channel.urls[0])
                        }
                    }
                }
            }.start()
        } else {
            statusText.text = "正在连接…"
            playUrl(channel.urls[urlIdx])
        }
    }

    private fun playUrl(url: String) {
        player?.setMediaItem(MediaItem.fromUri(url))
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
        statusText.text = "已尝试全部地址"
        overlay.visibility = View.VISIBLE
        player?.stop()
    }

    /** 把播放错误转成老人看得懂的话 */
    private fun errorReason(error: PlaybackException): String {
        val cause = error.cause
        if (cause is HttpDataSource.InvalidResponseCodeException) {
            return "服务器拒绝(${cause.responseCode})"
        }
        if (cause is HttpDataSource.HttpDataSourceException) {
            return "网络异常"
        }
        return when (error.errorCode) {
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
            PlaybackException.ERROR_CODE_TIMEOUT -> "连接超时"
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED -> "网络连接失败"
            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> "服务器拒绝"
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED -> "地址无效"
            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
            PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED -> "设备解码不支持"
            else -> "播放失败"
        }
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
