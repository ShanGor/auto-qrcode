package com.autoqrcode.app

import android.os.Bundle
import android.os.Environment
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.viewmodel.compose.viewModel
import com.autoqrcode.app.ui.ScanScreen
import com.autoqrcode.app.ui.theme.AutoQRCodeTheme
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val publicDocs = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
        val preferredRoot = publicDocs?.let { File(it, "AutoQRCode") }
        val storageRoot = when {
            preferredRoot != null && (preferredRoot.exists() || preferredRoot.mkdirs()) -> preferredRoot
            getExternalFilesDir(null) != null -> File(getExternalFilesDir(null), "qr_parts").apply { mkdirs() }
            else -> File(filesDir, "qr_parts").apply { mkdirs() }
        }

        setContent {
            AutoQRCodeTheme {
                val scanViewModel: ScanViewModel = viewModel(factory = ScanViewModel.factory(storageRoot))
                ScanScreen(viewModel = scanViewModel)
            }
        }
    }
}
