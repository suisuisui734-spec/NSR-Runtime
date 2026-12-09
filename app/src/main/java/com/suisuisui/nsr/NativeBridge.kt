package com.suisuisui.nsr

internal object NativeBridge {
    init {
        System.loadLibrary("nsr_android")
    }

    external fun runtimeVersion(): String
    external fun graphicsProfile(): String
    external fun reportGameSelection(treeUri: String, executableFound: Boolean): String
    external fun validateImportedGame(executablePath: String): Boolean
}
