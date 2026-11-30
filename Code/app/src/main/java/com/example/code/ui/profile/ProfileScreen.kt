package com.example.code.ui.profile

import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.example.code.col
import com.example.code.logged_in_device
import com.example.code.logged_in_email
import com.example.code.logged_in_name
import com.example.code.logged_in_phone
import com.example.code.logged_user_img
import com.example.code.repositories.ReviewRepository
import com.example.code.ui.navigation.BottomNavBar
import androidx.compose.ui.res.painterResource
import coil3.compose.AsyncImage
import com.example.code.ui.components.ImageOptions
import com.example.code.ui.components.uploadProfileImg
import com.example.code.ui.theme.DarkGreen
import com.example.code.ui.theme.MossGreen
import com.example.code.users
import com.example.code.R
import kotlin.String

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(mainNav: NavController) {
    var showAppPolicy by remember { mutableStateOf(false) }
    var showEdit by remember { mutableStateOf(false) }
    var showNotifs by remember { mutableStateOf(false) }
    var sheetAPState = rememberModalBottomSheetState( skipPartiallyExpanded = true )
    var sheetEditState = rememberModalBottomSheetState( skipPartiallyExpanded = true )
    var sheetNotifState = rememberModalBottomSheetState( skipPartiallyExpanded = true )

    val placeholderProfileImg = painterResource(R.drawable.placeholder_pp)

    Card(
        modifier = Modifier.height(800.dp)
            .padding(top=70.dp)
            .padding(horizontal=10.dp)
            .padding(bottom=25.dp),
        shape = RoundedCornerShape(11.dp),
        colors = CardDefaults.cardColors(containerColor = col.HomeButton)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(25.dp)
            ) {
                Spacer(modifier = Modifier.height(30.dp))
                AsyncImage(
                    model = logged_user_img,
                    contentDescription = "Profile",
                    placeholder = placeholderProfileImg,
                    error = placeholderProfileImg,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(170.dp).clip(CircleShape),
                )
                Spacer(modifier = Modifier.height(15.dp))
                Text(
                    text = logged_in_name,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 40.sp
                )
                Text(
                    text = logged_in_email,
                    fontSize = 20.sp,
                    lineHeight = 40.sp
                )
                Text(
                    text = logged_in_phone,
                    fontSize = 20.sp,
                    lineHeight = 40.sp
                )
                Spacer(modifier = Modifier.height(100.dp))
                Button(
                    onClick = { showAppPolicy = true },
                    modifier = Modifier.padding(bottom = 10.dp).height(45.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = DarkGreen
                    )
                ) {
                    Text(
                        text = "View App Policy",
                        fontSize = 15.sp
                    )
                }
                Button(
                    onClick = { showEdit = true },
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp).height(45.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = DarkGreen
                    )
                ) {
                    Text(
                        text = "Edit Profile Info",
                        fontSize = 15.sp
                    )
                }
                Button(
                    onClick = { showNotifs = true },
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp).height(45.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = DarkGreen
                    )
                ) {
                    Text(
                        text = "Change Notification Preferences",
                        fontSize = 15.sp
                    )
                }
                Row (
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Button(
                        onClick = { deleteProfile(logged_in_device, mainNav) },
                        modifier = Modifier.height(45.dp).width(200.dp).padding(horizontal = 20.dp)
                    ) {
                        Text(
                            text = "Delete Profile",
                            fontSize = 15.sp
                        )
                    }
                    Button(
                        onClick = { signOut(mainNav) },
                        modifier = Modifier.height(45.dp).width(150.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MossGreen
                        )
                    ) {
                        Text(
                            text = "Sign Out",
                            fontSize = 15.sp
                        )
                    }
                }
            }
            if (showAppPolicy) {
                ModalBottomSheet(
                    onDismissRequest = { showAppPolicy = false },
                    containerColor = col.BottomSheetBackground,
                    sheetState = sheetAPState,
                    modifier = Modifier
                        .padding(horizontal = 10.dp)
                        .padding(top = 120.dp)
                ) {
                    AppPolicyScreen()
                }
            }
            if (showEdit) {
                ModalBottomSheet(
                    onDismissRequest = { showEdit = false },
                    containerColor = col.BottomSheetBackground,
                    sheetState = sheetEditState,
                    modifier = Modifier
                        .padding(horizontal = 10.dp)
                        .padding(top = 120.dp)
                ) {
                    EditDetailsScreen(mainNav)
                }
            }
            if (showNotifs) {
                ModalBottomSheet(
                    onDismissRequest = { showNotifs = false },
                    containerColor = col.BottomSheetBackground,
                    sheetState = sheetNotifState,
                    modifier = Modifier
                        .padding(horizontal = 10.dp)
                        .padding(top = 120.dp)
                ) {
                    NotificationPreferencesScreen(mainNav)
                }
            }
        }
    }
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Bottom
    ) {
        BottomNavBar("adminHome", mainNav)
    }
}

@Composable
fun AppPolicyScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            text = """
            App Policy and Guidelines 
            
            By using this app, 
            YOU acknowledge that you understand and will 
            abide by these rules and guidelines: 

            1. You will not use this app in a manner that 
            attempts to break the software to provide an 
            unfair advantage to either you or others in 
            any manner that may be deemed unethical by 
            Arcane Inc. 

            2. As a user of this app, you acknowledge to 
            maintain safe and respectful message spaces. 

            3. You agree that Arcane Inc. and its 
            employees can fully access your message 
            histories with all other users, modify your 
            permissions, and interact with your public 
            profile images and campsites at any time with
            absolutely no explanation.

            4. As an entrant, you accept all risks that 
            come with bookinga reservation with any owner. 
            Arcane Inc. takes no responsibility at all 
            of any interactions beyond software services 
            for the creation, joining, and reservation of 
            campsite services.
            
            5. Refund policies and cancellations are 
            purely on the hands of campsite owners and 
            subject to their policies which are available
            ahead of reservations.
        """.trimIndent(),
        modifier = Modifier.padding(horizontal = 15.dp)
        )
    }
}

/**
 * Creates the layout for the sign-up elements located inside
 * the login screen's modal bottom sheet.
 *
 * @param mainNav is the navigation controller passed in to share control
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditDetailsScreen(mainNav: NavController) {
    var profileImageUrl by remember { mutableStateOf(logged_user_img) }
    var name by remember { mutableStateOf(logged_in_name) }
    var email by remember { mutableStateOf(logged_in_email) }
    var phoneNumber by remember { mutableStateOf(logged_in_phone) }

    var errorMessage by remember { mutableStateOf("") }
    var raiseError by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val dId = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)

    var showSheet by remember { mutableStateOf(false) }
    var sheetState = rememberModalBottomSheetState ( skipPartiallyExpanded = false )
    val placeholderProfileImg = painterResource(R.drawable.placeholder_pp)

    Column (
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 55.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Create your account",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(25.dp))
        AsyncImage(
            model = profileImageUrl,
            contentDescription = "Profile",
            placeholder = placeholderProfileImg,
            error = placeholderProfileImg,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(170.dp).clip(CircleShape),
        )
        Button(
            onClick = { showSheet = true }
        ) {
            Text("Edit Profile Picture")
        }
        Spacer(modifier = Modifier.height(25.dp))
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Name") },
            colors = TextFieldDefaults.colors(
                unfocusedContainerColor = col.UnfocusedInputContainer,
                focusedContainerColor = col.FocusedInputContainer,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 15.dp)
        )
        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email Address") },
            colors = TextFieldDefaults.colors(
                unfocusedContainerColor = col.UnfocusedInputContainer,
                focusedContainerColor = col.FocusedInputContainer,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 15.dp)
        )
        OutlinedTextField(
            value = phoneNumber,
            onValueChange = { phoneNumber = it },
            label = { Text("Phone Number") },
            colors = TextFieldDefaults.colors(
                unfocusedContainerColor = col.UnfocusedInputContainer,
                focusedContainerColor = col.FocusedInputContainer,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 25.dp)
        )
        if (raiseError) {
            Text(
                text = errorMessage,
                fontSize = 15.sp,
                color = Color.Red
            )
            Spacer(modifier = Modifier.height(5.dp))
        }
        Text(
            text = "Make Edits:",
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(10.dp))
        Button (
            onClick = { handleEditDetails(name, email, phoneNumber, dId, profileImageUrl, { exitCode ->
                if (exitCode == 0) {
                    mainNav.navigate("profile")
                } else if (exitCode == 1) {
                    errorMessage = "Fields don't meet requirements."
                    raiseError = true
                }
            }) },
            colors = ButtonDefaults.buttonColors(
                containerColor = col.SubmitButton
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 50.dp)
                .padding(bottom = 5.dp)
        ) {
            Text(
                text = "Submit"
            )
        }
    }
    if (showSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSheet = false },
            containerColor = col.BottomSheetBackground,
            sheetState = sheetState,
            modifier = Modifier
                .padding(horizontal = 10.dp)
                .padding(top = 120.dp)
        ) {
            ImageOptions(
                url = profileImageUrl,
                { uri ->
                    uploadProfileImg(uri, dId, { downloadUrl ->
                        profileImageUrl = downloadUrl
                        logged_user_img = downloadUrl
                    })
                    showSheet = false
                },
                {
                    profileImageUrl = ""
                    logged_user_img = ""
                    showSheet = false
                },
                {
                    showSheet = false
                }
            )
        }
    }
}


/**
 * Processes user sign-up request
 *
 * This function creates a user, updates the values of the user to match the
 * signup inputs, and then adds the role selected on the page to the user. This
 * is done through passed functions as Firebase calls are asynchronous.
 *
 * @param name input field for mutation
 * @param email input field for mutation
 * @param phone input field for mutation
 * @param deviceID input field for creation and query
 * @param purl input field for profile image url
 * @param onDone callback function to handle success levels
 */
fun handleEditDetails(name: String, email: String, phone: String,
                 deviceID: String, purl: String, onDone : (Number) -> Unit) {
    if (name == "" || email == "" || phone == "" || deviceID == "") {
        onDone(1)
        return
    } // fail if fields are empty

    users.updateUser(deviceID, name, email, phone, null, purl, { success ->
        if (!success) {
            onDone(1)
            return@updateUser
        } else {
            if (name != logged_in_name) ReviewRepository().updateReviewerName(deviceID, name)
            logged_in_name = name
            logged_in_device = deviceID
            logged_in_email = email
            logged_in_phone = phone
            logged_user_img = purl
            onDone(0)
        }
    })
}

@Composable
fun NotificationPreferencesScreen(mainNav: NavController) {
    var enabled by remember { mutableStateOf<Boolean?>(null) }   // null while loading
    var saveFailed by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        users.getUser(logged_in_device) { user -> enabled = user?.notificationPreference ?: true }
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 55.dp)) {
        Text("Change Notification Preferences",
            modifier = Modifier.padding(bottom = 20.dp), fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Opt out of all notifications", modifier = Modifier.weight(1f))
            Switch(
                checked = enabled == false,
                enabled = enabled != null,
                onCheckedChange = { optedOut ->
                    val previous = enabled
                    enabled = !optedOut                          // update right away
                    saveFailed = false
                    users.updateUser(logged_in_device, notificationPreference = !optedOut) { ok ->
                        if (!ok) { enabled = previous; saveFailed = true }   // undo if it failed
                    }
                }
            )
        }
        if (saveFailed) Text("Could not save, try again", color = Color(0xFFFF8A80))
    }
}

fun signOut(mainNav: NavController) {
    mainNav.navigate("start")
}

fun deleteProfile(deviceID: String, mainNav: NavController) {
    users.deleteUser(deviceID, {
        mainNav.navigate("start")
    })
}