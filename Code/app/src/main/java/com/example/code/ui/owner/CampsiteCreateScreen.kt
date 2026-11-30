package com.example.code.ui.owner

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.example.code.R
import com.example.code.col
import com.example.code.logged_in_device
import com.example.code.repositories.CampsiteRepository
import com.example.code.rules.CampsiteField
import com.example.code.rules.campsiteDraft
import com.example.code.rules.campsiteFormValues
import com.example.code.rules.errorFor
import com.example.code.rules.validateCampsite
import com.example.code.ui.components.ImageOptions
import com.example.code.ui.components.uploadCampsiteImg
import com.example.code.ui.entrant.StarRating
import com.example.code.ui.entrant.StatTile
import com.example.code.ui.entrant.TileText
import com.example.code.ui.navigation.BottomNavBar

/* US 02.01.01 As a campsite owner, I want to register a campsite
US 02.01.02 As a campsite owner, I want to provide campsite details

The campsite details card from the entrant side, with every detail turned into a field the owner
can fill in. Checks the form with validateCampsite before saving and shows what is wrong under
each field instead of saving. Given a campsite id, the same form edits that campsite instead
*/

/**
 * Lets an owner fill in a new campsite and save it to Firestore, or edit an existing one
 *
 * @param nav the app's main nav controller, used for back and after saving
 * @param campsiteId id of the campsite to edit, or null to create a new one
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CampsiteCreateScreen(nav: NavController, campsiteId: String? = null) {
    val repo = remember { CampsiteRepository() }
    val editing = campsiteId != null

    var name by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var maxOccupancy by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var tags by remember { mutableStateOf("") }
    var latitude by remember { mutableStateOf("") }
    var longitude by remember { mutableStateOf("") }
    var imagePath by remember { mutableStateOf("") }
    var editImage by remember { mutableStateOf(false) }
    var rules by remember { mutableStateOf("") }

    var errors by remember { mutableStateOf<List<CampsiteField>>(emptyList()) }
    var saving by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    // when editing, saving waits until the current details have filled the form
    var loaded by remember { mutableStateOf(!editing) }

    LaunchedEffect(campsiteId) {
        if (campsiteId == null) return@LaunchedEffect
        repo.loadCampsite(
            campsiteId,
            { campsite ->
                if (campsite == null) {
                    message = "Could not find this campsite"
                } else {
                    val values = campsiteFormValues(campsite)
                    name = values[0]
                    location = values[1]
                    maxOccupancy = values[2]
                    price = values[3]
                    description = values[4]
                    tags = values[5]
                    latitude = values[6]
                    longitude = values[7]
                    loaded = true
                }
            },
            { message = "Could not load the campsite" }
        )
    }

    var sheetState = rememberModalBottomSheetState ( skipPartiallyExpanded = false )

    fun save() {
        val lat = latitude.trim().toDoubleOrNull() ?: 0.0
        val lng = longitude.trim().toDoubleOrNull() ?: 0.0
        errors = validateCampsite(name, location, maxOccupancy, price, lat, lng)
        if (errors.isNotEmpty()) {
            message = "Fix the highlighted fields"
            return
        }
        val draft = campsiteDraft(name, location, maxOccupancy, price, description, tags, lat, lng, imagePath)
            .copy(rules = rules.trim())
        saving = true
        message = null
        val onSaved: (Boolean) -> Unit = { ok ->
            saving = false
            if (ok) nav.popBackStack()
            else message = "Could not save the campsite. Try again"
        }
        if (campsiteId != null) repo.editCampsite(campsiteId, draft, onSaved)
        else repo.registerCampsite(logged_in_device, draft, onSaved)
    }

    fun errorOf(field: CampsiteField): String? =
        if (field in errors) errorFor(field) else null

    Scaffold(
        containerColor = Color.Transparent,
        bottomBar = { BottomNavBar(selected = "campOwnerHome", navCont = nav) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(col.UnfocusedInputContainer)
            ) {
                EditableHeader(
                    name = name,
                    onNameChange = { name = it },
                    error = errorOf(CampsiteField.NAME)
                )
                AsyncImage(
                    model = imagePath,
                    placeholder = painterResource(R.drawable.backgroundimg),
                    error = painterResource(R.drawable.backgroundimg),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(180.dp)
                        .clickable {
                            editImage = true
                        }
                )

                Column(modifier = Modifier.padding(16.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        StatTile(Modifier.weight(1f)) {
                            TileField(
                                value = maxOccupancy,
                                onValueChange = { maxOccupancy = it.filter(Char::isDigit) },
                                placeholder = "0",
                                keyboard = KeyboardType.Number
                            )
                            TileText("👥", 20)
                        }
                        StatTile(Modifier.weight(1f)) {
                            TileField(
                                value = price,
                                onValueChange = { price = it.filter { c -> c.isDigit() || c == '.' } },
                                placeholder = "$0",
                                keyboard = KeyboardType.Decimal
                            )
                            TileText("per/night", 14)
                        }
                        // the QR code is made once the campsite is saved
                        StatTile(Modifier.weight(1f)) {
                            TileText("QR", 30)
                        }
                    }
                    FieldError(errorOf(CampsiteField.MAX_OCCUPANCY))
                    FieldError(errorOf(CampsiteField.PRICE))
                    Spacer(modifier = Modifier.height(16.dp))

                    CardField(
                        label = "Description",
                        value = description,
                        onValueChange = { description = it },
                        singleLine = false
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    CardField(
                        label = "Location",
                        value = location,
                        onValueChange = { location = it },
                        error = errorOf(CampsiteField.LOCATION)
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    // TODO: replace with a map picker
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CardField(
                            label = "Latitude",
                            value = latitude,
                            onValueChange = { latitude = it },
                            keyboard = KeyboardType.Decimal,
                            modifier = Modifier.weight(1f)
                        )
                        CardField(
                            label = "Longitude",
                            value = longitude,
                            onValueChange = { longitude = it },
                            keyboard = KeyboardType.Decimal,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    FieldError(errorOf(CampsiteField.MAP_LOCATION))
                    Spacer(modifier = Modifier.height(12.dp))

                    CardField(
                        label = "Tags (comma separated)",
                        value = tags,
                        onValueChange = { tags = it }
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    CardField(
                        label = "Rules and cancellation policy",
                        value = rules,
                        onValueChange = { rules = it },
                        singleLine = false
                    )
                    Spacer(modifier = Modifier.height(20.dp))

                    if (message != null) {
                        Text(
                            text = message ?: "",
                            color = col.CardText,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally)
                    ) {
                        Button(
                            onClick = { nav.popBackStack() },
                            shape = RoundedCornerShape(6.dp),
                            contentPadding = PaddingValues(0.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = col.CampsiteCardWaitlist),
                            modifier = Modifier.width(56.dp).height(36.dp)
                        ) {
                            Text("↩", color = col.CardText, fontSize = 18.sp)
                        }
                        Button(
                            onClick = { save() },
                            enabled = !saving && loaded,
                            shape = RoundedCornerShape(6.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = col.CampsiteCardWaitlist,
                                disabledContainerColor = col.CampsiteCardWaitlist.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier.width(190.dp).height(36.dp)
                        ) {
                            Text(
                                text = when {
                                    saving -> "SAVING..."
                                    editing -> "SAVE CHANGES"
                                    else -> "CREATE CAMPSITE"
                                },
                                color = col.CardText.copy(alpha = if (saving) 0.6f else 1f),
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }
        if (editImage) {
            ModalBottomSheet(
                onDismissRequest = { editImage = false },
                containerColor = col.BottomSheetBackground,
                sheetState = sheetState,
                modifier = Modifier
                    .padding(horizontal = 10.dp)
                    .padding(top = 120.dp)
            ) {
                ImageOptions(
                    imagePath,
                    { uri ->
                        uploadCampsiteImg(uri, { downloadUrl ->
                            imagePath = downloadUrl
                        })
                        editImage = false
                    },
                    {
                        imagePath = ""
                        editImage = false
                    },
                    { editImage = false }
                )
            }
        }
    }
}

/**
 * The details card header with the campsite name as a text field
 */
@Composable
private fun EditableHeader(name: String, onNameChange: (String) -> Unit, error: String?) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(col.CampsiteCardOpen),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = name.trim().take(1).uppercase(),
                color = col.CardText,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            CardField(label = "Campsite name", value = name, onValueChange = onNameChange, error = error)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(modifier = Modifier.weight(1f))
                StarRating(rating = 0)
            }
        }
    }
}

/**
 * A text field on the details card + an error line under it
 */
@Composable
private fun CardField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
    singleLine: Boolean = true,
    keyboard: KeyboardType = KeyboardType.Text
) {
    Column(modifier = modifier) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            singleLine = singleLine,
            minLines = if (singleLine) 1 else 3,
            isError = error != null,
            keyboardOptions = KeyboardOptions(keyboardType = keyboard),
            shape = RoundedCornerShape(12.dp),
            colors = TextFieldDefaults.colors(
                unfocusedContainerColor = col.UnfocusedInputContainer,
                focusedContainerColor = col.FocusedInputContainer,
                focusedLabelColor = col.CardText,
                unfocusedLabelColor = col.CardText,
                focusedTextColor = col.CardText,
                unfocusedTextColor = col.CardText
            ),
            modifier = Modifier.fillMaxWidth()
        )
        FieldError(error)
    }
}

/**
 *  number field inside one of the square stat tiles
 */
@Composable
private fun TileField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboard: KeyboardType
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        textStyle = TextStyle(
            color = col.FocusedInputLabel,
            fontSize = 30.sp,
            textAlign = TextAlign.Center
        ),
        cursorBrush = SolidColor(col.FocusedInputLabel),
        decorationBox = { inner ->
            Box(contentAlignment = Alignment.Center) {
                if (value.isEmpty()) {
                    Text(
                        placeholder,
                        color = col.FocusedInputLabel.copy(alpha = 0.4f),
                        fontSize = 30.sp
                    )
                }
                inner()
            }
        },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
    )
}

@Composable
private fun FieldError(error: String?) {
    if (error != null) {
        Text(error, color = Color(0xFF8B0000), fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
    }
}
