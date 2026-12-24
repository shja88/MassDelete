package com.just4apps.delete

import android.annotation.SuppressLint
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.RadioButton
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

/** @param path null for the entire storage */
data class FolderChoice(val path: String?, val fileCount: Int)

class FolderAdapter(private val onSelected: (String?) -> Unit) : RecyclerView.Adapter<FolderAdapter.Holder>() {

    private var choices: List<FolderChoice> = emptyList()
    private var selectedPath: String? = null

    // the whole list is replaced after loading, and it's short
    @SuppressLint("NotifyDataSetChanged")
    fun show(newChoices: List<FolderChoice>, newSelectedPath: String?) {
        choices = newChoices
        selectedPath = newSelectedPath
        notifyDataSetChanged()
    }

    override fun getItemCount() = choices.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = Holder(
        LayoutInflater.from(parent.context).inflate(R.layout.item_folder, parent, false)
    )

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val choice = choices[position]
        val context = holder.itemView.context
        holder.selected.isChecked = choice.path == selectedPath
        holder.itemView.isSelected = choice.path == selectedPath
        holder.name.text = choice.path?.let { context.folderLabel(it) } ?: context.getString(R.string.folder_all)
        holder.count.text = context.resources.getQuantityString(
            R.plurals.file_count, choice.fileCount, choice.fileCount
        )
        holder.itemView.setOnClickListener {
            show(choices, choice.path)
            onSelected(choice.path)
        }
    }

    class Holder(view: View) : RecyclerView.ViewHolder(view) {
        val selected: RadioButton = view.findViewById(R.id.folderSelected)
        val name: TextView = view.findViewById(R.id.folderName)
        val count: TextView = view.findViewById(R.id.folderCount)
    }
}
