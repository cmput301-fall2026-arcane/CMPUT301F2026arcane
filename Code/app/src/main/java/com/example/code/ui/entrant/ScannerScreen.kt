package com.example.code.ui.entrant

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.navigation.NavController
import com.google.zxing.client.android.Intents
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions

@Composable
fun ScannerScreen(mainNav: NavController) {
    val scanner = rememberLauncherForActivityResult(
        contract = ScanContract()
    ) { result ->
        if (result.contents != null) {
            mainNav.navigate("campsite/${result.contents}")
        } else {
            mainNav.popBackStack()
        }
    }
    LaunchedEffect(Unit) {
        val options = ScanOptions().apply {
            setDesiredBarcodeFormats(ScanOptions.QR_CODE)
            setOrientationLocked(true)
            addExtra(
                Intents.Scan.SCAN_TYPE,
                Intents.Scan.INVERTED_SCAN
            )
        }
        scanner.launch(options)
    }
}