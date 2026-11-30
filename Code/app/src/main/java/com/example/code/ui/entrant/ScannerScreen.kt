package com.example.code.ui.entrant

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.navigation.NavController
import com.google.zxing.client.android.Intents
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
/*
Opens the camera scanner as soon as the screen is shown. A scanned QR code is treated as a campsite
id and opens that campsite's details. If the scan is cancelled the entrant goes back

Role: QR Scanner Screen

Current Issues:
- The scanned text is not checked, so a QR code that is not a campsite id opens an empty
  "Campsite not found" screen
 */
/**
 *
 * Launches the camera scanner once when first shown. It only reads QR codes and the orientation is
 * locked. If a code is read, its text is used as the campsite id and the campsite details screen
 * opens. If the entrant backs out without scanning, they are returned to the previous screen. The
 * screen draws nothing itself, the scanner is a separate activity
 *
 * @param mainNav the main nav
 */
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