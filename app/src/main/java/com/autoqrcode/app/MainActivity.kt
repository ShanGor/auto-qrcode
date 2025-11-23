package com.autoqrcode.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.viewmodel.compose.viewModel
import com.autoqrcode.app.ui.ScanScreen
import com.autoqrcode.app.ui.theme.AutoQRCodeTheme
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val storageRoot = (getExternalFilesDir(null) ?: filesDir).let { base ->
            File(base, "qr_parts").apply { mkdirs() }
        }

        setContent {
            AutoQRCodeTheme {
                val scanViewModel: ScanViewModel = viewModel(factory = ScanViewModel.factory(storageRoot))
                ScanScreen(viewModel = scanViewModel)
            }
        }
    }
}
