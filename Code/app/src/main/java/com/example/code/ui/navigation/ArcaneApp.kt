package com.example.code.ui.navigation

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.code.ui.admin.AdminCampsiteListScreen
import com.example.code.ui.admin.AdminUserListScreen
import com.example.code.ui.owner.CampsiteCreateScreen
import com.example.code.ui.owner.CampsiteOwnerListPage
import com.example.code.ui.owner.OwnerBookingCalendarScreen
import com.example.code.ui.entrant.CampsiteScreen
import com.example.code.ui.entrant.EntrantHomeScreen
import com.example.code.ui.admin.HomeScreen
import com.example.code.ui.entrant.MyLotteriesScreen
import com.example.code.ui.owner.OwnerHomeScreen
import com.example.code.ui.owner.OwnerLotteryScreen
import com.example.code.ui.owner.OwnerLotteryFormScreen
import com.example.code.ui.owner.LotteryRequestScreen
import com.example.code.ui.owner.OwnerToolsScreen
import com.example.code.ui.owner.OwnerWaitlistScreen
import com.example.code.ui.profile.ProfileScreen
import com.example.code.R
import com.example.code.logged_in_device
import com.example.code.services.NotificationService
import com.example.code.services.showSystemNotification
import com.example.code.ui.entrant.ReservationDetailScreen
import com.example.code.ui.entrant.ReservationsScreen
import com.example.code.ui.start.StartScreens
import com.example.code.ui.entrant.UserCampsiteListScreen
import com.example.code.sites
import com.example.code.ui.admin.AdminNotificationsLogScreen
import com.example.code.ui.entrant.NotificationScreen
import com.example.code.ui.owner.OwnerSentNotificationsScreen
import com.example.code.ui.entrant.ScannerScreen
import com.example.code.users
import com.example.code.ui.admin.AdminReviewsScreen
import com.example.code.ui.owner.OwnerReservationsScreen
import com.example.code.ui.components.ReservationMessagesScreen

@Composable
fun ArcaneApp() {
    val backgroundImg = painterResource(R.drawable.backgroundimg)
    Box(
        modifier = Modifier.fillMaxSize().background(Color.Black)
    ) {
        Image(
            painter = backgroundImg,
            contentDescription = null,
            contentScale = ContentScale.FillHeight,
            modifier = Modifier.fillMaxSize(),
            alpha = 0.5F
        )
    }

    val mainNavCon = rememberNavController()

    // reading the current route re-checks who is signed in after every navigation
    val context = LocalContext.current
    val entry by mainNavCon.currentBackStackEntryAsState()
    val device = if (entry?.destination?.route == "start") "" else logged_in_device
    val askPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {}

    LaunchedEffect(device) {
        if (device.isNotEmpty() && Build.VERSION.SDK_INT >= 33) {
            askPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    DisposableEffect(device) {
        val alerts = if (device.isEmpty()) null else {
            NotificationService().listenForAlerts(device) {
                showSystemNotification(context.applicationContext, it)
            }
        }
        onDispose { alerts?.remove() }
    }

    NavHost(navController = mainNavCon, startDestination = "start") {
        composable("start") { StartScreens(mainNavCon) }
        composable("entrantHome") { EntrantHomeScreen(mainNavCon) }
        composable("campOwnerHome") { OwnerHomeScreen(mainNavCon) }
        composable("adminHome") { HomeScreen(mainNavCon) }
        composable("campsites") { UserCampsiteListScreen(mainNavCon) }
        composable("profile") { ProfileScreen(mainNavCon) }
        composable("qrscan") { ScannerScreen(mainNavCon) }
        composable("campsite/{campsiteId}") { entry ->
            CampsiteScreen(mainNavCon, entry.arguments?.getString("campsiteId") ?: "")
        }
        composable("users") { AdminUserListScreen(mainNavCon, users) }
        composable("adminNotifications") { AdminNotificationsLogScreen(mainNavCon) }
        composable("adminCampsite") { AdminCampsiteListScreen(mainNavCon, sites) }
        composable("myLotteries") { MyLotteriesScreen(mainNavCon) }
        composable("notifications") { NotificationScreen(mainNavCon) }
        composable("reservations") { ReservationsScreen(mainNavCon) }
        composable("reservation/{reservationId}") { entry ->
            ReservationDetailScreen(mainNavCon, entry.arguments?.getString("reservationId") ?: "")
        }
        composable("reservationMessages/{reservationId}") { entry ->
            ReservationMessagesScreen(mainNavCon, entry.arguments?.getString("reservationId") ?: "")
        }
        composable("ownerCampsites") { CampsiteOwnerListPage(mainNavCon) }
        composable("ownerReservations/{campsiteId}") { entry ->
            OwnerReservationsScreen(mainNavCon, entry.arguments?.getString("campsiteId") ?: "")
        }
        composable("ownerBookingCalendar/{campsiteId}") { entry ->
            OwnerBookingCalendarScreen(mainNavCon, entry.arguments?.getString("campsiteId") ?: "")
        }
        composable("ownerCreateCampsite") { CampsiteCreateScreen(mainNavCon) }
        composable("ownerCreateLottery") { OwnerLotteryFormScreen(mainNavCon) }
        composable("lotteryRequest/{requestId}") { entry ->
            LotteryRequestScreen(mainNavCon, entry.arguments?.getString("requestId") ?: "")
        }
        composable("ownerEditLottery/{lotteryId}") { entry ->
            OwnerLotteryFormScreen(mainNavCon, entry.arguments?.getString("lotteryId") ?: "")
        }
        composable("ownerEditCampsite/{campsiteId}") { entry ->
            CampsiteCreateScreen(mainNavCon, entry.arguments?.getString("campsiteId") ?: "")
        }
        composable("ownerSentNotifications/{campsiteId}") { entry ->
            OwnerSentNotificationsScreen(mainNavCon, entry.arguments?.getString("campsiteId") ?: "")
        }
        composable("ownerTools/{campsiteId}") { entry ->
            OwnerToolsScreen(mainNavCon, entry.arguments?.getString("campsiteId") ?: "")
        }
        composable("ownerLottery/{campsiteId}") { entry ->
            OwnerLotteryScreen(mainNavCon, entry.arguments?.getString("campsiteId") ?: "")
        }
        composable("ownerWaitlist/{campsiteId}") { entry ->
            OwnerWaitlistScreen(mainNavCon, entry.arguments?.getString("campsiteId") ?: "")
        }
        composable("adminReviews/{campsiteId}") { entry ->
            AdminReviewsScreen(mainNavCon, entry.arguments?.getString("campsiteId") ?: "")
        }
    }
}

// hello