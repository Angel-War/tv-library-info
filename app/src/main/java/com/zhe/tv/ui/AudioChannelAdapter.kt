package com.zhe.tv.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.zhe.tv.R
import com.zhe.tv.audio.AudioChannel

/**
 * محوّل قائمة القنوات الصوتية: يعرض اسم القناة ومصدرها
 * (ملف أو رابط) واسم قناة المباراة التي تُزامَن معها إن وُجد.
 */
class AudioChannelAdapter(
    private val channels: List<AudioChannel>,
    private var selectedChannel: AudioChannel?,
    private val onChannelClicked: (AudioChannel) -> Unit,
) : RecyclerView.Adapter<AudioChannelAdapter.ChannelViewHolder>() {

    fun setSelected(channel: AudioChannel?) {
        selectedChannel = channel
        notifyDataSetChanged()
    }

    class ChannelViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val name: TextView = itemView.findViewById(R.id.channel_name)
        val source: TextView = itemView.findViewById(R.id.channel_source)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ChannelViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_audio_channel, parent, false)
        return ChannelViewHolder(view)
    }

    override fun onBindViewHolder(holder: ChannelViewHolder, position: Int) {
        val channel = channels[position]
        holder.name.text = channel.name
        val kindLabel = if (channel.kind == AudioChannel.ChannelKind.URL) "رابط" else "ملف"
        holder.source.text = "$kindLabel: ${channel.source}"
        // القناة المختارة تظهر مميزة في القائمة (لكن اختيارها وحده لا يشغّلها).
        holder.itemView.setBackgroundColor(
            if (channel.id == selectedChannel?.id) {
                holder.itemView.context.getColor(R.color.tab_selected)
            } else {
                holder.itemView.context.getColor(R.color.surface_dark)
            },
        )
        holder.itemView.setOnClickListener { onChannelClicked(channel) }
    }

    override fun getItemCount(): Int = channels.size
}
