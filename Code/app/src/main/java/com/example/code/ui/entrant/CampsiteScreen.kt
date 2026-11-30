package com.example.code.ui.entrant

import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.example.code.R
import com.example.code.ui.theme.Purple40
import com.example.code.col
import com.example.code.logged_user_type
import com.example.code.model.Campsite
import com.example.code.model.Role
import com.example.code.repositories.CampsiteRepository
import com.example.code.rules.EntrantLotteryStatus
import com.example.code.rules.canPressLotteryButton
import com.example.code.rules.lotteryButtonLabel
import com.example.code.rules.lotteryStatusMessage
import com.example.code.services.CampsiteLotteryState
import com.example.code.services.EntrantLotteries
import com.example.code.services.currentEntrant
import com.example.code.services.joinMessage
import com.example.code.services.leaveMessage
import com.example.code.services.CampsiteReviews
import com.example.code.sites
import com.example.code.ui.components.CampsiteDateRangeDialog
import com.example.code.ui.navigation.BottomNavBar
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException
import com.example.code.ui.components.CampsiteReviewsSection
import com.example.code.ui.components.ReserveDatesDialog

/* US 01.01.05 As an entrant, I want to see details of a campsite
US 01.01.06 As an entrant, I want to join an active lottery from the campsite details screen
US 01.02.01 As an entrant, I want to join the waiting list for a campsite lottery
US 01.02.02 As an entrant, I want to leave the waiting list for a campsite lottery

Campsite details page. Loads the campsite and its lottery, and the lottery button enters, leaves,
reserves or opens the reservation depending on where the entrant stands
*/

/**
 * Shows the details of one campsite
 *
 * @param mainNav the app's main nav controller, used for the back button
 * @param campsiteId Firestore doc id of the campsite to show
 */
@Composable
fun CampsiteScreen(mainNav: NavController, campsiteId: String) {
    val repo = remember { CampsiteRepository() }
    val entrantLotteries = remember { EntrantLotteries() }
    val scope = rememberCoroutineScope()
    var campsite by remember { mutableStateOf<Campsite?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    var lotteryState by remember { mutableStateOf<CampsiteLotteryState?>(null) }
    var refreshKey by remember { mutableStateOf(0) }   // bump to reload the lottery state
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var showLeaveConfirm by remember { mutableStateOf(false) }
    var rating by remember { mutableStateOf(0) }
    var reviewKey by remember { mutableStateOf(0) }
    var showReserveDates by remember { mutableStateOf(false) }
    var confirmDeleteImage by remember { mutableStateOf(false)}
    var confirmDeleteCampsite by remember { mutableStateOf(false)}

    // load the campsite once when the screen opens
    LaunchedEffect(campsiteId) {
        repo.loadCampsite(
            id = campsiteId,
            onDone = { campsite = it; loading = false },
            onError = { error = it.message ?: "Could not load the campsite"; loading = false }
        )
    }

    // load the average rating when the screen opens
    LaunchedEffect(campsiteId, reviewKey) {
        rating = try {
            CampsiteReviews().ratingFor(campsiteId).stars
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            0
        }
    }

    // load the lottery state when the screen opens and after every action
    LaunchedEffect(campsiteId, refreshKey) {
        lotteryState = try {
            entrantLotteries.stateForCampsite(campsiteId, currentEntrant())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            message = e.message ?: "Could not load the lottery"
            null
        }
    }

    val state = lotteryState
    val status = state?.status

    fun onLotteryButton() {
        val lottery = state?.lottery ?: return
        when (status) {
            EntrantLotteryStatus.OPEN -> scope.launch {
                busy = true
                message = joinMessage(entrantLotteries.enter(lottery, currentEntrant()))
                busy = false
                refreshKey++
            }
            EntrantLotteryStatus.JOINED -> showLeaveConfirm = true
            EntrantLotteryStatus.WON -> showReserveDates = true
            EntrantLotteryStatus.WON_ELSEWHERE ->
                state.wonCampsite?.let { mainNav.navigate("campsite/${it.id}") }
            EntrantLotteryStatus.RESERVED ->
                state.reservation?.let { mainNav.navigate("reservation/${it.id}") }
            else -> {}
        }
    }

    Scaffold(
        containerColor = Color.Transparent, // let the background image show through
        bottomBar = { BottomNavBar(selected = "home", navCont = mainNav) }

    ) { innerPadding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentAlignment = Alignment.Center
        ) {
            val loaded = campsite
            when {
                loading -> CircularProgressIndicator(color = col.CampsiteCardOpen)
                error != null -> Text(error ?: "", color = Color(0xFFFF8A80))
                loaded == null -> Text("Campsite not found", color = Color.White)
                else -> CampsiteDetailsCard(
                    campsite = loaded,
                    rating = rating,
                    reviews = { CampsiteReviewsSection(campsiteId) { reviewKey++ } },
                    lotteryLabel = status?.let { lotteryButtonLabel(it) } ?: "LOADING...",
                    lotteryEnabled = status != null && canPressLotteryButton(status) && !busy,
                    lotteryMessage = message ?: status?.let {
                        lotteryStatusMessage(it, state.lottery, state.wonCampsite?.name)
                    },
                    lotteryCampsites = state?.campsites
                        ?.takeIf { it.size > 1 }
                        ?.joinToString { it.name },
                    isAdmin = logged_user_type == Role.ADMIN,
                    onDeleteImage = {confirmDeleteImage = true},
                    onDeleteCampsite = {confirmDeleteCampsite = true},
                    onBack = { mainNav.popBackStack() },
                    onLotteryButton = { message = null; onLotteryButton() }
                )
            }
        }
    }

    if (showLeaveConfirm) {
        AlertDialog(
            onDismissRequest = { showLeaveConfirm = false },
            title = { Text("Leave this lottery?") },
            text = { Text("You'll lose your spot. You can enter again while registration is open.") },
            confirmButton = {
                TextButton(onClick = {
                    showLeaveConfirm = false
                    state?.lottery?.let { lottery ->
                        scope.launch {
                            busy = true
                            message = leaveMessage(entrantLotteries.leave(lottery, currentEntrant()))
                            busy = false
                            refreshKey++
                        }
                    }
                }) { Text("Leave") }
            },
            dismissButton = {
                TextButton(onClick = { showLeaveConfirm = false }) { Text("Stay") }
            }
        )
    }

    if (showReserveDates) {
        ReserveDatesDialog(
            campsiteId = campsiteId,
            rules = campsite?.rules ?: "",
            firstNight = state?.lottery?.stayStartDate ?: 0L,
            lastNight = state?.lottery?.stayEndDate ?: 0L,
            onConfirm = { start, end ->
                showReserveDates = false
                val lottery = state?.lottery
                val site = campsite
                if (lottery != null && site != null) {
                    scope.launch {
                        busy = true
                        try {
                            val reservation = entrantLotteries.reserve(
                                currentEntrant(), lottery, site, start, end
                            )
                            mainNav.navigate("reservation/${reservation.id}")
                        } catch (e: CancellationException){
                            throw e
                        } catch (e: Exception){
                            message = e.message ?: "Could not make the reservation"
                        }
                        busy = false
                        refreshKey++
                    }
                }
            },
            onDismiss = { showReserveDates = false }
        )
    }
    if (confirmDeleteImage) {
        AlertDialog(
            onDismissRequest = { confirmDeleteImage = false },
            title = { Text("Delete campsite image?") },
            text = { Text("The image will be removed from this campsite.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDeleteImage = false
                    busy = true
                    repo.deleteCampsiteImage(campsiteId) { ok ->
                        message = if (ok) "Image deleted" else "Could not delete the image"
                        if (ok) {
                            campsite = campsite?.copy(imagePath = "")
                        }
                        busy = false
                    }
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteImage = false }) { Text("Cancel") }
            }
        )
    }

    if (confirmDeleteCampsite) {
        AlertDialog(
            onDismissRequest = { confirmDeleteCampsite = false },
            title = { Text("Delete this campsite?") },
            text = { Text("This permanently removes the campsite and cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDeleteCampsite = false
                    busy = true
                    repo.deleteCampsite(campsiteId) { ok ->
                        busy = false
                        if (ok) mainNav.popBackStack() else message = "Could not delete the campsite"
                    }
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteCampsite = false }) { Text("Cancel") }
            }
        )
    }
}

/**
 * The rounded card holding everything about the campsite
 *
 * @param campsite the campsite to show
 * @param lotteryLabel text on the lottery button
 * @param lotteryEnabled false greys the lottery button out
 * @param lotteryMessage one line about the lottery shown above the buttons, or null
 * @param onBack called when the back button is tapped
 * @param onLotteryButton called when the lottery button is tapped
 * @param lotteryCampsites names of every campsite in the lottery when there are several, or null
 * @param rating whole stars to draw, 0 if nobody has rated
 * @param reviews content drawn under the card, the reviews section, empty by default
 */
@Composable
internal fun CampsiteDetailsCard(
    campsite: Campsite,
    lotteryLabel: String,
    lotteryEnabled: Boolean,
    lotteryMessage: String?,
    isAdmin: Boolean,
    onDeleteImage: () -> Unit,
    onDeleteCampsite: () -> Unit,
    onBack: () -> Unit,
    onLotteryButton: () -> Unit,
    lotteryCampsites: String? = null,
    rating: Int = 0,
    reviews: @Composable () -> Unit = {}
) {
    var imPath = campsite.imagePath

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(col.UnfocusedInputContainer)
        ) {
            Header(campsite, rating)

            AsyncImage(
                model = imPath,
                placeholder = campsiteImage(campsite),
                error = campsiteImage(campsite),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(180.dp)
            )

            Column(modifier = Modifier.padding(16.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    StatTile(Modifier.weight(1f)) {
                        TileText(campsite.maxOccupancy.toString(), 40)
                        TileText("👥", 20)
                    }
                    StatTile(Modifier.weight(1f)) {
                        TileText(formatPrice(campsite.pricePerNight), 34)
                        TileText("per/night", 14)
                    }
                    // TODO: generate the real QR code for this campsite
                    StatTile(Modifier.weight(1f)) {
                        Image(
                            bitmap = sites.generateQr(campsite.id).asImageBitmap(),
                            contentDescription = "QR Code",
                            modifier = Modifier.fillMaxWidth().height(100.dp).background(Color.Transparent),
                            contentScale = ContentScale.Fit
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))

                Text("Description:", color = col.CardText, fontSize = 14.sp)
                Text(
                    text = campsite.description.ifEmpty { "No description yet" },
                    color = col.CardText,
                    fontSize = 14.sp
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text("Location: ${campsite.location}", color = col.CardText, fontSize = 14.sp)
                Text(
                    text = "Capacity: Space for ${campsite.maxOccupancy} campers",
                    color = col.CardText,
                    fontSize = 14.sp
                )
                Spacer(modifier = Modifier.height(20.dp))

                if (lotteryCampsites != null) {
                    Text(
                        text = "This lottery includes: $lotteryCampsites. Winners are given one of them",
                        color = col.CardText,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }
                if (lotteryMessage != null) {
                    Text(
                        text = lotteryMessage,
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
                        onClick = onBack,
                        shape = RoundedCornerShape(6.dp),
                        contentPadding = PaddingValues(0.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = col.CampsiteCardWaitlist),
                        modifier = Modifier.width(56.dp).height(36.dp)
                    ) {
                        Text("↩", color = col.CardText, fontSize = 18.sp)
                    }
                    Button(
                        onClick = onLotteryButton,
                        enabled = lotteryEnabled,
                        shape = RoundedCornerShape(6.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = col.CampsiteCardWaitlist,
                            disabledContainerColor = col.CampsiteCardWaitlist.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier.width(190.dp).height(36.dp)
                    ) {
                        Text(
                            text = lotteryLabel,
                            color = col.CardText.copy(alpha = if (lotteryEnabled) 1f else 0.6f),
                            fontSize = 13.sp
                        )
                    }
                }
            }

            if (isAdmin) {
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = onDeleteImage,
                        shape = RoundedCornerShape(6.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Purple40),
                        modifier = Modifier.weight(1f).height(40.dp)
                    ) {
                        Text("Delete Image", fontSize = 13.sp)
                    }
                    Button(
                        onClick = onDeleteCampsite,
                        shape = RoundedCornerShape(6.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Purple40),
                        modifier = Modifier.weight(1f).height(40.dp)
                    ) {
                        Text("Delete Campsite", fontSize = 13.sp)
                    }
                }
            }
        }
        reviews()
    }
}

/**
 * Owner avatar, campsite name and star rating along the top of the card
 */
@Composable
private fun Header(campsite: Campsite, rating: Int) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // TODO: the owner's profile photo once users have images
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(col.CampsiteCardOpen),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = campsite.name.take(1).uppercase(),
                color = col.CardText,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = campsite.name,
                color = col.CardText,
                fontSize = 20.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                // TODO: show the owner's @name once it can be loaded from the users collection
                Spacer(modifier = Modifier.weight(1f))
                StarRating(rating = rating)
            }
        }
    }
}

/**
 * Five stars, filled up to the rating
 *
 * @param rating number of filled stars, 0 to 5
 */
@Composable
fun StarRating(rating: Int) {
    val stars = (1..5).joinToString("") { if (it <= rating) "★" else "☆" }
    Text(stars, color = col.CardText, fontSize = 16.sp)
}

/**
 * One of the dark square tiles under the photo
 */
@Composable
internal fun StatTile(modifier: Modifier, content: @Composable () -> Unit) {
    Column(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(12.dp))
            .background(col.CardText.copy(alpha = 0.7f)),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        content()
    }
}

@Composable
internal fun TileText(text: String, size: Int) {
    Text(text = text, color = col.FocusedInputLabel, fontSize = size.sp, lineHeight = (size + 2).sp)
}

/**
 * Shows whole prices without decimals ($75) and others with two ($75.50)
 */
fun formatPrice(price: Double): String {
    return if (price % 1.0 == 0.0) "$${price.toInt()}" else "$%.2f".format(price)
}

@Composable
fun campsiteImage(campsite: Campsite): Painter {
    return painterResource(R.drawable.backgroundimg)
}