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
    private lateinit var chooseButton: Button
    private lateinit var importButton: Button
    private lateinit var graphicsView: TextView
    private var selectedTreeUri: Uri? = null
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
            text = "Native core: ${NativeBridge.runtimeVersion()}\n\nPilih folder game yang berisi NSUNSR.exe."
            setPadding(0, 12, 0, 24)
        }
        graphicsView = TextView(this).apply {
            textSize = 13f
            text = "GPU: memeriksa dukungan Vulkan..."
            setPadding(0, 0, 0, 16)
        }
        chooseButton = Button(this).apply {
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
        importButton = Button(this).apply {
            text = "Impor file game ke runtime"
            isEnabled = false
            setOnClickListener { startGameImport() }
        }

        root.addView(title)
        root.addView(subtitle)
        root.addView(statusView, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        root.addView(graphicsView, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        root.addView(chooseButton, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        root.addView(importButton, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))

        val scroll = ScrollView(this).apply { addView(root) }
        setContentView(scroll)
        Thread {
            val profile = try {
                NativeBridge.graphicsProfile()
            } catch (error: Exception) {
                "GPU: pemeriksaan gagal."
            }
            runOnUiThread {
                graphicsView.text = profile
            }
        }.start()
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
            selectedTreeUri = null
            importButton.isEnabled = false
            statusView.text = "Izin baca folder tidak dapat disimpan. Silakan pilih ulang."
            return
        }

        selectedTreeUri = treeUri
        importButton.isEnabled = false
        statusView.text = "Memeriksa struktur folder game..."
        Thread {
            try {
                val info = GameImportManager(this).inspect(treeUri)
                runOnUiThread {
                    importButton.isEnabled = true
                    statusView.text = buildString {
                        append("NSUNSR.exe ditemukan.\n")
                        append("Lokasi: ${info.executableRelativePath}\n")
                        append("File: ${info.fileCount}\n")
                        append("Ukuran terdeteksi: ${GameImportManager.formatBytes(info.totalBytes)}\n\n")
                        append("Tekan Impor untuk menyalin file ke folder POSIX milik aplikasi. ")
                        append("Impor memerlukan ruang kosong tambahan.")
                    }
                }
            } catch (error: Exception) {
                runOnUiThread {
                    selectedTreeUri = null
                    importButton.isEnabled = false
                    statusView.text = "Folder game tidak valid: ${error.message ?: "gagal membaca folder"}"
                }
            }
        }.start()
    }

    private fun startGameImport() {
        val treeUri = selectedTreeUri ?: return
        chooseButton.isEnabled = false
        importButton.isEnabled = false
        statusView.text = "Menyiapkan impor file game..."

        Thread {
            try {
                val imported = GameImportManager(this).importTree(treeUri) { progress ->
                    runOnUiThread {
                        val total = if (progress.totalBytes > 0L) {
                            GameImportManager.formatBytes(progress.totalBytes)
                        } else {
                            "ukuran total tidak tersedia"
                        }
                        statusView.text = buildString {
                            append("Mengimpor file game...\n")
                            append("File: ${progress.filesCopied}/${progress.totalFiles}\n")
                            append("Data: ${GameImportManager.formatBytes(progress.bytesCopied)} / $total\n")
                            append("Saat ini: ${progress.currentFile}")
                        }
                    }
                }
                val nativePathValid = NativeBridge.validateImportedGame(
                    imported.executable.absolutePath
                )
                runOnUiThread {
                    chooseButton.isEnabled = true
                    importButton.isEnabled = true
                    statusView.text = buildString {
                        append("Impor selesai.\n")
                        append("File disalin: ${imported.fileCount}\n")
                        append("Data disalin: ${GameImportManager.formatBytes(imported.bytesCopied)}\n")
                        append("Folder runtime: ${imported.gameDirectory.absolutePath}\n")
                        append("Executable: ${imported.executable.absolutePath}\n\n")
                        if (nativePathValid) {
                            append("Validasi native: berhasil. Path POSIX dapat dibaca oleh proses aplikasi.\n")
                        } else {
                            append("Validasi native: gagal. Periksa izin dan file hasil impor.\n")
                        }
                        append("Box64/Wine belum terhubung untuk menjalankan game.")
                    }
                }
            } catch (error: Exception) {
                runOnUiThread {
                    chooseButton.isEnabled = true
                    importButton.isEnabled = true
                    statusView.text = "Impor gagal: ${error.message ?: "kesalahan tidak diketahui"}\n" +
                        "File yang sudah tersalin dapat tertinggal; jalankan impor lagi untuk mencoba ulang."
                }
            }
        }.start()
    }
}
