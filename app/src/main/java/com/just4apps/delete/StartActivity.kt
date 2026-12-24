package com.just4apps.delete

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.Spinner
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Asks for access to the files, then lets the user choose which files to view and in what order. */
class StartActivity : AppCompatActivity() {
    companion object {
        private const val STATE_FOLDER = "folder"
    }

    // null for the entire storage
    private var selectedFolder: String? = null
    private var loadJob: Job? = null
    private lateinit var folderAdapter: FolderAdapter
    private lateinit var btnStart: Button
    private lateinit var orderSpinner: Spinner
    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        // onResume shows the files if access was granted
        if (!hasMediaAccess() && mediaPermissions().none { ActivityCompat.shouldShowRequestPermissionRationale(this, it) }) {
            // Android won't show the permission prompt again
            showOpenSettingsDialog()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_start)
        findViewById<View>(R.id.startRoot).addSafeInsetsToPadding()
        selectedFolder = savedInstanceState?.getString(STATE_FOLDER)

        btnStart = findViewById(R.id.btnStart)
        orderSpinner = findViewById(R.id.orderSpinner)
        // the spinner keeps its own selection when the screen is recreated
        orderSpinner.adapter = ArrayAdapter(
            this, android.R.layout.simple_spinner_item, SortOrder.entries.map { getString(it.label) }
        ).apply { setDropDownViewResource(androidx.appcompat.R.layout.support_simple_spinner_dropdown_item) }
        folderAdapter = FolderAdapter { selectedFolder = it }
        findViewById<RecyclerView>(R.id.folderList).apply {
            layoutManager = LinearLayoutManager(this@StartActivity)
            adapter = folderAdapter
        }

        findViewById<View>(R.id.btnPermission).setOnClickListener { permissionLauncher.launch(mediaPermissions()) }
        findViewById<View>(R.id.btnMoreFiles).setOnClickListener { permissionLauncher.launch(mediaPermissions()) }
        btnStart.setOnClickListener {
            val order = SortOrder.entries[orderSpinner.selectedItemPosition]
            startActivity(ViewerActivity.intent(this, selectedFolder, order))
        }
    }

    override fun onResume() {
        super.onResume()
        val hasAccess = hasMediaAccess()
        findViewById<View>(R.id.permissionPanel).isVisible = !hasAccess
        findViewById<View>(R.id.choicesPanel).isVisible = hasAccess
        if (hasAccess) {
            findViewById<View>(R.id.btnMoreFiles).isVisible = !hasFullMediaAccess()
            loadFolders()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_FOLDER, selectedFolder)
    }

    private val SortOrder.label: Int
        get() = when (this) {
            SortOrder.NEWEST_FIRST -> R.string.sort_newest
            SortOrder.OLDEST_FIRST -> R.string.sort_oldest
            SortOrder.LARGEST_FIRST -> R.string.sort_largest
            SortOrder.SMALLEST_FIRST -> R.string.sort_smallest
            SortOrder.NAME_A_TO_Z -> R.string.sort_name_a_to_z
            SortOrder.NAME_Z_TO_A -> R.string.sort_name_z_to_a
        }

    private fun loadFolders() {
        loadJob?.cancel()
        loadJob = lifecycleScope.launch {
            val (fileCount, folders) = withContext(Dispatchers.IO) {
                val files = queryMediaFiles().orEmpty()
                files.size to foldersOf(files)
            }
            if (folders.none { it.path == selectedFolder }) {
                selectedFolder = null
            }
            val choices = if (fileCount == 0) {
                emptyList()
            } else {
                listOf(FolderChoice(null, fileCount)) + folders.map { FolderChoice(it.path, it.fileCount) }
            }
            folderAdapter.show(choices, selectedFolder)
            findViewById<View>(R.id.loading).isVisible = false
            findViewById<View>(R.id.emptyText).isVisible = fileCount == 0
            btnStart.isEnabled = fileCount > 0
        }
    }

    private fun openAppSettings() = startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
    )

    private fun showOpenSettingsDialog() {
        AlertDialog.Builder(this)
            .setTitle(R.string.permission_denied)
            .setMessage(R.string.permission_denied_message)
            .setPositiveButton(R.string.open_settings) { _, _ -> openAppSettings() }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }
}
