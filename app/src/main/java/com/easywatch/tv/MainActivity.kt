package com.easywatch.tv

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

/**
 * 主页:频道列表。
 * 老年人操作方式:上下键选择频道 → OK 键播放。
 */
class MainActivity : AppCompatActivity() {

    private lateinit var recycler: RecyclerView
    private lateinit var statusText: TextView
    private val adapter = MainAdapter { channel -> openPlayer(channel) }
    private var groups: List<ChannelGroup> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        recycler = findViewById(R.id.recycler)
        statusText = findViewById(R.id.status_text)
        recycler.layoutManager = LinearLayoutManager(this)
        recycler.adapter = adapter

        // 1) 立刻显示内置频道(离线也能用)
        groups = ChannelStore.loadBundled(this)
        adapter.submit(groups)

        // 2) 后台联网拉取最新清单,成功则自动替换
        refreshRemote()
    }

    private fun refreshRemote() {
        Thread {
            val remote = ChannelStore.loadRemote()
            Handler(Looper.getMainLooper()).post {
                if (remote != null) {
                    groups = remote
                    adapter.submit(remote)
                    statusText.text = getString(R.string.press_ok)
                } else {
                    statusText.text = getString(R.string.load_failed)
                }
            }
        }.start()
    }

    private fun openPlayer(channel: Channel) {
        val flat = ArrayList<Channel>()
        groups.forEach { g -> g.channels.forEach { flat.add(it) } }
        val idx = flat.indexOfFirst { it.name == channel.name && it.urls == channel.urls }
        val intent = Intent(this, PlayerActivity::class.java)
        intent.putExtra(PlayerActivity.EXTRA_CHANNELS, flat)
        intent.putExtra(PlayerActivity.EXTRA_INDEX, if (idx < 0) 0 else idx)
        startActivity(intent)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) recycler.post { recycler.requestFocus() }
    }
}
