package com.easywatch.tv

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

/** 列表条目:分组标题 或 频道行 */
private sealed class RowItem {
    data class GroupRow(val name: String) : RowItem()
    data class ChannelRow(val channel: Channel) : RowItem()
}

/** 频道列表适配器:大字号、分组标题、OK 键播放 */
class MainAdapter(
    private val onChannelClick: (Channel) -> Unit
) : RecyclerView.Adapter<MainAdapter.VH>() {

    private val items = ArrayList<RowItem>()

    class VH(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val num: TextView? = itemView.findViewById(R.id.channel_num)
        val name: TextView? = itemView.findViewById(R.id.channel_name)
        val group: TextView? = itemView.findViewById(R.id.group_name)
    }

    fun submit(groups: List<ChannelGroup>) {
        items.clear()
        for (g in groups) {
            items.add(RowItem.GroupRow(g.name))
            g.channels.forEach { items.add(RowItem.ChannelRow(it)) }
        }
        notifyDataSetChanged()
    }

    /** 频道总数(不含分组标题) */
    fun channelCount(): Int = items.count { it is RowItem.ChannelRow }

    /** 第 index 个频道(自动跳过分组标题) */
    fun channelAt(index: Int): Channel? {
        var n = 0
        for (item in items) {
            if (item is RowItem.ChannelRow) {
                if (n == index) return item.channel
                n++
            }
        }
        return null
    }

    override fun getItemCount() = items.size

    override fun getItemViewType(position: Int): Int =
        if (items[position] is RowItem.GroupRow) 0 else 1

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val inflater = LayoutInflater.from(parent.context)
        val v = if (viewType == 0) {
            inflater.inflate(R.layout.item_group_header, parent, false)
        } else {
            inflater.inflate(R.layout.item_channel, parent, false)
        }
        return VH(v)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        when (val item = items[position]) {
            is RowItem.GroupRow -> {
                holder.group?.text = item.name
                holder.itemView.isFocusable = false
            }
            is RowItem.ChannelRow -> {
                val num = (0..position).count { items[it] is RowItem.ChannelRow }
                holder.num?.text = "%02d".format(num)
                holder.name?.text = item.channel.name
                holder.itemView.isFocusable = true
                holder.itemView.isClickable = true
                holder.itemView.setOnClickListener { onChannelClick(item.channel) }
            }
        }
    }
}
