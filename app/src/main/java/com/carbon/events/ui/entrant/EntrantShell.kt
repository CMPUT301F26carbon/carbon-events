/**
 * EntrantShell.kt (Ansh)
 *
 * The entrant's bottom-nav shell and routes, including booking dates after a win and the
 * Bookings tab.
 *
 * Outstanding issues: none known.
 */
package com.carbon.events

import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kotlinx.coroutines.flow.map

/**
 * Entrant route names.
 *
 * @author Ansh Rajput
 */
object EntrantRoutes {
    /** Explore tab. */
    const val EXPLORE = "explore"
    /** Lotteries tab (My Lotteries). */
    const val LOTTERIES = "lotteries"
    /** QR code scanner. */
    const val SCAN = "scan"
    /** Bookings tab. */
    const val BOOKINGS = "bookings"
    /** Profile tab. */
    const val PROFILE = "profile"
    /** The bell’s notifications. */
    const val NOTIFICATIONS = "notifications"
    /** Search results, with the query and filters. */
    const val SEARCH = "search?q={q}&filters={filters}"
    /** A campsite’s page. */
    const val DETAILS = "campsite/{id}"
    /** A lottery’s page. */
    const val LOTTERY = "lottery/{id}"
    /** Choosing which campsite to book after winning several. */
    const val PICK_OWNER = "pick-owner/{id}"
    /** Choosing nights after winning. */
    const val BOOK = "book/{id}"
    /** A booked stay. */
    const val RESERVATION = "reservation/{id}"
    /** A conversation with an owner. */
    const val CHAT = "chat/{id}"
    /** The entrant’s chats. */
    const val MESSAGES = "messages"
    /** Campsites on a map. */
    const val MAP = "map"

    /** Route to pick dates for a won lottery. */
    fun book(lotteryId: String) = "book/${android.net.Uri.encode(lotteryId)}" // ID contains a "/"

    /** Route to search, optionally pre-filled, optionally opening Filters straight away. */
    fun search(q: String = "", filters: Boolean = false) = "search?q=${android.net.Uri.encode(q)}&filters=$filters"

    /** Route to choose which campsite's owner to message in a lottery. */
    fun pickOwner(lotteryId: String) = "pick-owner/${android.net.Uri.encode(lotteryId)}"

    /** Route to a lottery's page. */
    fun lottery(id: String) = "lottery/${android.net.Uri.encode(id)}" // ID contains a "/"

    /** Route to a campsite's details. */
    fun details(id: String) = "campsite/${android.net.Uri.encode(id)}"

    /** Route to a reservation (the lottery ID). */
    fun reservation(lotteryId: String) = "reservation/${android.net.Uri.encode(lotteryId)}"

    /** Route to a chat; remembers [chat] so the screen can start it. */
    fun chat(chat: Chat) = "chat/${android.net.Uri.encode(ChatStarts.put(chat))}"
}

private val tabs = listOf(
    NavItem(EntrantRoutes.EXPLORE, "Explore", R.drawable.ic_explore),
    NavItem(EntrantRoutes.LOTTERIES, "Lotteries", R.drawable.ic_ticket),
    NavItem(EntrantRoutes.SCAN, "Scan", R.drawable.ic_qr_scan, raised = true),
    NavItem(EntrantRoutes.BOOKINGS, "Bookings", R.drawable.ic_event_check),
    NavItem(EntrantRoutes.PROFILE, "Profile", R.drawable.ic_person),
)

/** The routes of the bottom bar's tabs. */
private val tabRoutes = tabs.map { it.route }.toSet()

/**
 * Navigates to a top-level tab without stacking copies.
 *
 * @author Ansh Rajput
 */
fun NavHostController.goToTab(route: String) = navigate(route) {
    popUpTo(graph.startDestinationId) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

/**
 * Taps a tab in the bottom bar from any page. A page opened over a tab (notifications, a
 * campsite's manage page) is closed first; otherwise it would be saved with the tab beneath and
 * come straight back, so the tab would look like it did nothing.
 *
 * @author Ansh Rajput
 */
fun NavHostController.tapTab(route: String, tabRoutes: Set<String>) {
    while (currentDestination?.route !in tabRoutes && previousBackStackEntry != null) popBackStack()
    goToTab(route)
}

/**
 * The entrant experience.
 *
 * @param deepLinkCampsiteId campsite to open from a promo QR link, if any.
 *
 * @author Ansh Rajput
 */
@Composable
fun EntrantShell(
    container: AppContainer,
    profile: UserProfile,
    profileVm: ProfileViewModel,
    deepLinkCampsiteId: String?,
    onDeepLinkConsumed: () -> Unit,
) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    LaunchedEffect(deepLinkCampsiteId) {
        if (deepLinkCampsiteId != null) {
            nav.navigate(EntrantRoutes.details(deepLinkCampsiteId))
            onDeepLinkConsumed()
        }
    }
    val here by DeviceLocation.location.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(Unit) { DeviceLocation.refresh(context) }
    androidx.compose.runtime.CompositionLocalProvider(LocalDeviceLocation provides here) {
    TwilightSky(variant = if (route == EntrantRoutes.EXPLORE) SkyVariant.MOON else SkyVariant.SCREEN) {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                // Figma E-NOTIFS keeps the nav bar with Lotteries selected.
                val selected = if (route == EntrantRoutes.NOTIFICATIONS) EntrantRoutes.LOTTERIES else route
                if (route in setOf(EntrantRoutes.EXPLORE, EntrantRoutes.LOTTERIES, EntrantRoutes.BOOKINGS, EntrantRoutes.PROFILE, EntrantRoutes.NOTIFICATIONS)) {
                    EventsNavBar(tabs, selected) { item -> if (item.raised) nav.navigate(item.route) else nav.tapTab(item.route, tabRoutes) }
                }
            },
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding())) {
                NavHost(nav, startDestination = EntrantRoutes.EXPLORE) {
                    composable(EntrantRoutes.EXPLORE) {
                        ExploreScreen(
                            container, profile,
                            onSearch = { nav.navigate(EntrantRoutes.search(it)) },
                            onOpen = { nav.navigate(EntrantRoutes.details(it)) },
                            onNotifications = { nav.navigate(EntrantRoutes.NOTIFICATIONS) },
                            onProfile = { nav.tapTab(EntrantRoutes.PROFILE, tabRoutes) },
                            onFilters = { nav.navigate(EntrantRoutes.search(filters = true)) },
                            onLottery = { nav.navigate(EntrantRoutes.lottery(it)) },
                        )
                    }
                    composable(EntrantRoutes.MAP) { CampsiteMapScreen(container, onBack = { nav.popBackStack() }, onOpen = { nav.navigate(EntrantRoutes.details(it)) }) }
                    composable(EntrantRoutes.MESSAGES) {
                        InboxScreen(container, asOwner = false, onOpen = { nav.navigate(EntrantRoutes.chat(it)) }, onBack = { nav.popBackStack() })
                    }
                    composable(EntrantRoutes.CHAT, arguments = listOf(navArgument("id") { type = NavType.StringType })) {
                        val id = it.arguments?.getString("id").orEmpty()
                        ChatStarts[id]?.let { start -> ChatScreen(container, profile, start, onBack = { nav.popBackStack() }) }
                    }
                    composable(EntrantRoutes.RESERVATION, arguments = listOf(navArgument("id") { type = NavType.StringType })) {
                        ReservationScreen(
                            container, profile, it.arguments?.getString("id").orEmpty(), onBack = { nav.popBackStack() },
                            onCampsite = { id -> nav.navigate(EntrantRoutes.details(id)) }, onChat = { c -> nav.navigate(EntrantRoutes.chat(c)) },
                        )
                    }
                    composable(
                        EntrantRoutes.SEARCH,
                        arguments = listOf(
                            navArgument("q") { type = NavType.StringType; defaultValue = "" },
                            navArgument("filters") { type = NavType.BoolType; defaultValue = false },
                        ),
                    ) {
                        SearchScreen(
                            container, it.arguments?.getString("q").orEmpty(), onBack = { nav.popBackStack() }, onOpen = { id -> nav.navigate(EntrantRoutes.details(id)) },
                            openFilters = it.arguments?.getBoolean("filters") ?: false,
                        )
                    }
                    composable(EntrantRoutes.DETAILS, arguments = listOf(navArgument("id") { type = NavType.StringType })) {
                        val id = it.arguments?.getString("id").orEmpty()
                        CampsiteDetailsScreen(
                            container, profile, id, onBack = { nav.popBackStack() }, onMyLotteries = { nav.tapTab(EntrantRoutes.LOTTERIES, tabRoutes) },
                            onBook = { lot -> nav.navigate(EntrantRoutes.book(lot)) }, onChat = { c -> nav.navigate(EntrantRoutes.chat(c)) },
                            onReservation = { lot -> nav.navigate(EntrantRoutes.reservation(lot)) },
                            onMap = { nav.navigate(EntrantRoutes.MAP) }, onLottery = { lot -> nav.navigate(EntrantRoutes.lottery(lot)) },
                        )
                    }
                    composable(EntrantRoutes.LOTTERY, arguments = listOf(navArgument("id") { type = NavType.StringType })) {
                        LotteryPageScreen(
                            container, profile, it.arguments?.getString("id").orEmpty(), onBack = { nav.popBackStack() },
                            onCampsite = { id -> nav.navigate(EntrantRoutes.details(id)) }, onMyLotteries = { nav.tapTab(EntrantRoutes.LOTTERIES, tabRoutes) },
                            onBook = { lot -> nav.navigate(EntrantRoutes.book(lot)) }, onReservation = { lot -> nav.navigate(EntrantRoutes.reservation(lot)) },
                        )
                    }
                    composable(EntrantRoutes.LOTTERIES) {
                        MyLotteriesScreen(
                            container, onOpen = { nav.navigate(EntrantRoutes.lottery(it)) }, onExplore = { nav.tapTab(EntrantRoutes.EXPLORE, tabRoutes) },
                            onNotifications = { nav.navigate(EntrantRoutes.NOTIFICATIONS) }, onBook = { nav.navigate(EntrantRoutes.book(it)) },
                            onChat = { nav.navigate(EntrantRoutes.chat(it)) }, onPickOwner = { nav.navigate(EntrantRoutes.pickOwner(it)) },
                        )
                    }
                    composable(EntrantRoutes.PICK_OWNER, arguments = listOf(navArgument("id") { type = NavType.StringType })) {
                        MessageOwnerPickerScreen(
                            container, profile, it.arguments?.getString("id").orEmpty(), onBack = { nav.popBackStack() },
                            onChat = { c -> nav.navigate(EntrantRoutes.chat(c)) },
                        )
                    }
                    composable(EntrantRoutes.BOOK, arguments = listOf(navArgument("id") { type = NavType.StringType })) {
                        BookDatesScreen(
                            container, profile, it.arguments?.getString("id").orEmpty(), onBack = { nav.popBackStack() },
                            onBooked = { nav.tapTab(EntrantRoutes.BOOKINGS, tabRoutes) },
                            onReservation = { lot -> nav.navigate(EntrantRoutes.reservation(lot)) { popUpTo(EntrantRoutes.LOTTERIES) } },
                        )
                    }
                    composable(EntrantRoutes.NOTIFICATIONS) {
                        NotificationsScreen(
                            container, onBack = { nav.popBackStack() }, onOpen = { nav.navigate(EntrantRoutes.details(it)) },
                            onChat = { nav.navigate(EntrantRoutes.chat(it)) }, onManage = { nav.tapTab(EntrantRoutes.PROFILE, tabRoutes) },
                            onLottery = { nav.navigate(EntrantRoutes.lottery(it)) },
                        )
                    }
                    composable(EntrantRoutes.SCAN) {
                        ScanScreen(onClose = { nav.popBackStack() }, onCampsite = { id ->
                            nav.navigate(EntrantRoutes.details(id)) { popUpTo(EntrantRoutes.SCAN) { inclusive = true } }
                        }, campsite = container.campsites::observeCampsite)
                    }
                    composable(EntrantRoutes.BOOKINGS) {
                        EntrantBookingsScreen(
                            container, onOpen = { nav.navigate(EntrantRoutes.reservation(it)) }, onExplore = { nav.tapTab(EntrantRoutes.EXPLORE, tabRoutes) },
                            onChat = { nav.navigate(EntrantRoutes.chat(it)) }, profile = profile,
                        )
                    }
                    profilePages(EntrantRoutes.PROFILE, nav, { profile }, profileVm)
                }
                NewMessageBannerHost(container, Modifier.align(Alignment.TopCenter)) { nav.navigate(EntrantRoutes.chat(it)) }
                OpenTappedChat(container) { nav.navigate(EntrantRoutes.chat(it)) }
                OpenTappedLottery { nav.navigate(EntrantRoutes.lottery(it)) }
            }
        }
    }
    }
}

/**
 * Chats being opened, by ID, so a route only needs to carry the ID.
 *
 * @author Ansh Rajput
 */
object ChatStarts {
    private val open = mutableMapOf<String, Chat>()

    /** The chat for [id], if it was opened in this run of the app. */
    operator fun get(id: String): Chat? = open[id]

    /** Remembers [chat] and returns its ID. */
    fun put(chat: Chat): String { open[chat.id] = chat; return chat.id }
}
