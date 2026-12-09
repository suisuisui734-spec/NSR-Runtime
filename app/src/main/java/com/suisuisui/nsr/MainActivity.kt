package com.suisuisui.nsr

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.DocumentsContract
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var statusView: TextView
    private val folderPickerRequest = 4102

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(28, 48, 28, 28)
        }

        val title = TextView(this).apply {
            text = "NSR Runtime"
            textSize = 28f
            setTextColor(0xFF172554.toInt())
        }
        val subtitle = TextView(this).apply {
            text = "Naruto Shippuden: Ultimate Ninja Storm Revolution"
            textSize = 14f
            setPadding(0, 8, 0, 24)
        }
        statusView = TextView(this).apply {
            textSize = 14f
            setText("Native core: ${NativeBridge.runtimeVersion()}\n\nPilih folder game yang berisi NSUNSR.exe.")
            setPadding(0, 12, 0, 24)
        }
        val chooseButton = Button(this).apply {
            text = "Pilih folder game"
            setOnClickListener {
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
                    addFlags(
                        Intent.FLAG_GRANT_READ_URI_PERMISSION or
                            Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                    )
                }
                startActivityForResult(intent, folderPickerRequest)
            }
        }

        root.addView(title)
        root.addView(subtitle)
        root.addView(statusView, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        root.addView(chooseButton, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))

        val scroll = ScrollView(this).apply { addView(root) }
        setContentView(scroll)
    }

    @Deprecated("Uses the platform document-tree picker for broad Android compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != folderPickerRequest || resultCode != RESULT_OK) return

        val treeUri: Uri = data?.data ?: return
        try {
            contentResolver.takePersistableUriPermission(
                treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: SecurityException) {
            statusView.text = "Izin baca folder tidak dapat disimpan. Silakan pilih ulang."
            return
        }

        val found = containsGameExecutable(treeUri)
        statusView.text = NativeBridge.reportGameSelection(treeUri.toString(), found)
    }

    private fun containsGameExecutable(treeUri: Uri): Boolean {
        return try {
            val rootDocumentId = DocumentsContract.getTreeDocumentId(treeUri)
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
                treeUri, rootDocumentId
            )
            contentResolver.query(
                childrenUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                val nameColumn = cursor.getColumnIndex(
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME
                )
                if (nameColumn < 0) return false
                while (cursor.moveToNext()) {
                    if (cursor.getString(nameColumn).equals("NSUNSR.exe", ignoreCase = true)) {
                        return true
                    }
                }
            }
            false
        } catch (_: Exception) {
            false
        }
    }
}
