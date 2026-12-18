/**
 * Owner.kt (Rayner, Aditya, Vaibhav, Suvir)
 *
 * Owner side: the bottom-nav shell and its routes. Each screen lives in its own file:
 * OwnerCampsites, CampsiteForm, ManageCampsite, Availability, CreateLottery, OwnerLotteries
 * (with the waitlist) and OwnerBookings.
 *
 * Draws also run in the background on the owner's phone (BackgroundSync.kt).
 *
 * Outstanding issues: none known.
 */
package com.carbon.events

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kotlinx.coroutines.flow.map

/**
 * Owner route names.
 *
 * @author Rayner Dcunha
 * @author Aditya Nair
 * @author Vaibhav Baswala
 * @author Suvir Duggal
 */
object OwnerRoutes {
    /** Campsites tab. */
    const val CAMPSITES = "owner/campsites"
    /** Lotteries tab. */
    const val LOTTERIES = "owner/lotteries"
    /** Bookings tab. */
    const val BOOKINGS = "owner/bookings"
    /** Profile tab. */
    const val PROFILE = "owner/profile"
    /** Registering a campsite. */
    const val NEW = "owner/new"
    /** Editing a campsite. */
    const val EDIT = "owner/edit/{id}"
    /** Confirmation after a campsite is published. */
    const val PUBLISHED = "owner/published/{id}"
    /** Managing one campsite. */
    const val MANAGE = "owner/campsite/{id}"
    /** Creating a lottery, optionally for one campsite. */
    const val NEW_LOTTERY = "owner/lottery/new?campsiteId={campsiteId}"
    /** A lottery’s waiting list. */
    const val WAITLIST = "owner/waitlist/{id}"
    /** Editing a lottery. */
    const val EDIT_LOTTERY = "owner/lottery/edit/{id}"
    /** One campsite’s bookings. */
    const val CAMPSITE_BOOKINGS = "owner/bookings/{id}"
    /** Inbox tab. */
    const val INBOX = "owner/inbox"
    /** The bell’s notifications. */
    const val NOTIFICATIONS = "owner/notifications"
    /** A conversation with an entrant. */
    const val CHAT = "owner/chat/{id}"
    /** Sending a notice to a lottery’s waiting list. */
    const val NOTIFY = "owner/notify/{id}"
    /** A campsite’s price, guests and stay lengths. */
    const val AVAILABILITY = "owner/availability/{id}"

    /** Route to edit campsite [id]. */
    fun edit(id: String) = "owner/edit/${arg(id)}"

    /** Route to the "your campsite is live" screen for [id]. */
    fun published(id: String) = "owner/published/${arg(id)}"

    /** Route to manage campsite [id]. */
    fun manage(id: String) = "owner/campsite/${arg(id)}"

    /** Route to a new lottery, optionally for [campsiteId]. */
    fun newLottery(campsiteId: String? = null) = "owner/lottery/new?campsiteId=${arg(campsiteId.orEmpty())}"

    /** Route to lottery [id]'s waiting list. */
    fun waitlist(id: String) = "owner/waitlist/${arg(id)}"

    /** Route to edit lottery [id]. */
    fun editLottery(id: String) = "owner/lottery/edit/${arg(id)}"

    /** Route to campsite [id]'s bookings. */
    fun campsiteBookings(id: String) = "owner/bookings/${arg(id)}"

    /** Route to a chat with a guest; remembers [chat] so the screen can start it. */
    fun chat(chat: Chat) = "owner/chat/${arg(ChatStarts.put(chat))}"

    /** Route to Notify waitlist for lottery [id]. */
    fun notify(id: String) = "owner/notify/${arg(id)}"

    /** Route to Availability & price for campsite [id]. */
    fun availability(id: String) = "owner/availability/${arg(id)}"

    // Lottery IDs look like "two-jack-lakeside-7f3k/nov-2026"; the slash must be escaped so it
    // stays one route argument (Navigation decodes it again).
    private fun arg(value: String) = android.net.Uri.encode(value)
}

private val tabs = listOf(
    NavItem(OwnerRoutes.CAMPSITES, "Campsites", R.drawable.ic_tent),
    NavItem(OwnerRoutes.LOTTERIES, "Lotteries", R.drawable.ic_ticket),
    NavItem(OwnerRoutes.BOOKINGS, "Bookings", R.drawable.ic_event_check),
    NavItem(OwnerRoutes.INBOX, "Inbox", R.drawable.ic_chat),
    NavItem(OwnerRoutes.PROFILE, "Profile", R.drawable.ic_person),
)

/** The routes of the bottom bar's tabs. */
private val tabRoutes = tabs.map { it.route }.toSet()

private val idArg = listOf(navArgument("id") { type = NavType.StringType })

/**
 * The campsite owner experience.
 *
 * @author Rayner Dcunha
 * @author Aditya Nair
 * @author Vaibhav Baswala
 * @author Suvir Duggal
 */
@Composable
fun OwnerShell(container: AppContainer, profile: UserProfile, profileVm: ProfileViewModel) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    TwilightSky {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            // Figma O-MANAGE keeps the nav bar, with Campsites selected.
            bottomBar = {
                val selected = if (route == OwnerRoutes.MANAGE || route == OwnerRoutes.NOTIFICATIONS) OwnerRoutes.CAMPSITES else route
                if (route in tabs.map { it.route } || route == OwnerRoutes.MANAGE || route == OwnerRoutes.NOTIFICATIONS) {
                    EventsNavBar(tabs, selected) { nav.tapTab(it.route, tabRoutes) }
                }
            },
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding())) {
                NavHost(nav, startDestination = OwnerRoutes.CAMPSITES) {
                    composable(OwnerRoutes.CAMPSITES) {
                        OwnerCampsitesScreen(
                            container, profile, onAdd = { nav.navigate(OwnerRoutes.NEW) }, onOpen = { nav.navigate(OwnerRoutes.manage(it)) },
                            onBell = { nav.navigate(OwnerRoutes.NOTIFICATIONS) },
                        )
                    }
                    composable(OwnerRoutes.NEW) {
                        CampsiteFormScreen(container, profile, null, onBack = { nav.popBackStack() }, onSaved = { id ->
                            nav.navigate(OwnerRoutes.published(id)) { popUpTo(OwnerRoutes.NEW) { inclusive = true } }
                        })
                    }
                    composable(OwnerRoutes.EDIT, arguments = idArg) {
                        val id = it.arguments?.getString("id").orEmpty()
                        CampsiteFormScreen(container, profile, id, onBack = { nav.popBackStack() }, onSaved = { nav.popBackStack() })
                    }
                    composable(OwnerRoutes.PUBLISHED, arguments = idArg) {
                        val id = it.arguments?.getString("id").orEmpty()
                        PublishedScreen(container, id, onCreateLottery = { nav.navigate(OwnerRoutes.newLottery(id)) { popUpTo(OwnerRoutes.CAMPSITES) } }, onDone = {
                            nav.navigate(OwnerRoutes.manage(id)) { popUpTo(OwnerRoutes.CAMPSITES) }
                        })
                    }
                    composable(OwnerRoutes.MANAGE, arguments = idArg) {
                        val id = it.arguments?.getString("id").orEmpty()
                        ManageCampsiteScreen(
                            container, id, onBack = { nav.popBackStack() }, onEdit = { nav.navigate(OwnerRoutes.edit(id)) },
                            onCreateLottery = { nav.navigate(OwnerRoutes.newLottery(id)) }, onWaitlist = { lot -> nav.navigate(OwnerRoutes.waitlist(lot)) },
                            onBookings = { nav.navigate(OwnerRoutes.campsiteBookings(id)) },
                            onEditLottery = { lot -> nav.navigate(OwnerRoutes.editLottery(lot)) },
                            onNotify = { lot -> nav.navigate(OwnerRoutes.notify(lot)) },
                            onAvailability = { nav.navigate(OwnerRoutes.availability(id)) },
                        )
                    }
                    composable(OwnerRoutes.NEW_LOTTERY, arguments = listOf(navArgument("campsiteId") { type = NavType.StringType; defaultValue = "" })) {
                        val preset = it.arguments?.getString("campsiteId")?.takeIf { s -> s.isNotBlank() }
                        CreateLotteryScreen(container, preset, onBack = { nav.popBackStack() }, onPublished = { lotId ->
                            nav.navigate(OwnerRoutes.waitlist(lotId)) { popUpTo(OwnerRoutes.NEW_LOTTERY) { inclusive = true } }
                        })
                    }
                    composable(OwnerRoutes.LOTTERIES) {
                        OwnerLotteriesScreen(container, onOpen = { nav.navigate(OwnerRoutes.waitlist(it)) }, onNew = { nav.navigate(OwnerRoutes.newLottery()) })
                    }
                    composable(OwnerRoutes.EDIT_LOTTERY, arguments = idArg) {
                        CreateLotteryScreen(container, null, onBack = { nav.popBackStack() }, onPublished = { nav.popBackStack() }, lotteryId = it.arguments?.getString("id").orEmpty())
                    }
                    composable(OwnerRoutes.WAITLIST, arguments = idArg) {
                        WaitlistScreen(
                            container, it.arguments?.getString("id").orEmpty(), onBack = { nav.popBackStack() },
                            onEdit = { lot -> nav.navigate(OwnerRoutes.editLottery(lot)) }, onNotify = { lot -> nav.navigate(OwnerRoutes.notify(lot)) },
                            onChat = { c -> nav.navigate(OwnerRoutes.chat(c)) }, ownerName = profile.name,
                        )
                    }
                    composable(OwnerRoutes.NOTIFY, arguments = idArg) { NotifyWaitlistScreen(container, it.arguments?.getString("id").orEmpty(), onBack = { nav.popBackStack() }) }
                    composable(OwnerRoutes.AVAILABILITY, arguments = idArg) { AvailabilityScreen(container, it.arguments?.getString("id").orEmpty(), onBack = { nav.popBackStack() }) }
                    composable(OwnerRoutes.BOOKINGS) { OwnerBookingsScreen(container, profile, onChat = { c -> nav.navigate(OwnerRoutes.chat(c)) }) }
                    composable(OwnerRoutes.CAMPSITE_BOOKINGS, arguments = idArg) {
                        OwnerBookingsScreen(container, profile, it.arguments?.getString("id").orEmpty(), onBack = { nav.popBackStack() }, onChat = { c -> nav.navigate(OwnerRoutes.chat(c)) })
                    }
                    composable(OwnerRoutes.NOTIFICATIONS) {
                        val myCampsites by remember { container.campsites.observeCampsitesByOwner(container.userId) }.collectAsStateWithLifecycle(emptyList())
                        val myLotteries by remember { container.lotteries.observeLotteriesByOwner(container.userId) }.collectAsStateWithLifecycle(emptyList())
                        NotificationsScreen(
                            container, onBack = { nav.popBackStack() }, onOpen = { nav.tapTab(OwnerRoutes.LOTTERIES, tabRoutes) },
                            onChat = { c -> nav.navigate(OwnerRoutes.chat(c)) }, onManage = { nav.tapTab(OwnerRoutes.PROFILE, tabRoutes) },
                            onNotification = { n ->
                                when (val t = ownerNoticeTarget(n, myCampsites.map { it.id }.toSet(), myLotteries.map { it.id }.toSet())) {
                                    is OwnerNoticeTarget.Lottery -> nav.navigate(OwnerRoutes.waitlist(t.id))
                                    is OwnerNoticeTarget.Campsite -> nav.navigate(OwnerRoutes.manage(t.id))
                                    OwnerNoticeTarget.Lotteries -> nav.tapTab(OwnerRoutes.LOTTERIES, tabRoutes)
                                    null -> Unit
                                }
                            },
                        )
                    }
                    composable(OwnerRoutes.INBOX) { InboxScreen(container, asOwner = true, onOpen = { c -> nav.navigate(OwnerRoutes.chat(c)) }) }
                    composable(OwnerRoutes.CHAT, arguments = idArg) {
                        ChatStarts[it.arguments?.getString("id").orEmpty()]?.let { start -> ChatScreen(container, profile, start, onBack = { nav.popBackStack() }) }
                    }
                    profilePages(OwnerRoutes.PROFILE, nav, { profile }, profileVm)
                }
                NewMessageBannerHost(container, Modifier.align(Alignment.TopCenter)) { nav.navigate(OwnerRoutes.chat(it)) }
                AskOwnerForNotificationsOnce()
                OpenTappedChat(container) { nav.navigate(OwnerRoutes.chat(it)) }
                OpenTappedLottery { nav.tapTab(OwnerRoutes.LOTTERIES, tabRoutes) }
            }
        }
    }
}

/**
 * Where tapping one of the owner's notifications goes.
 *
 * @author Rayner Dcunha
 * @author Aditya Nair
 * @author Vaibhav Baswala
 * @author Suvir Duggal
 */
sealed interface OwnerNoticeTarget {
    /**
     * One of their lotteries: its waiting list and winners.
     *
     * @property id the lottery’s ID.
     */
    data class Lottery(val id: String) : OwnerNoticeTarget
    /**
     * One of their campsites: its manage page.
     *
     * @property id the campsite’s ID.
     */
    data class Campsite(val id: String) : OwnerNoticeTarget
    /** The Lotteries tab, where invitations to shared lotteries are answered and followed. */
    data object Lotteries : OwnerNoticeTarget
}

/**
 * Where [n] leads for an owner with [myCampsites] and [myLotteries]: their own lottery, else their
 * own campsite, else Lotteries for anything about a shared lottery (an invitation or an answer
 * about another owner's campsite). A notice about neither, such as a warning, stays on the list (null).
 *
 * @author Rayner Dcunha
 * @author Aditya Nair
 * @author Vaibhav Baswala
 * @author Suvir Duggal
 */
fun ownerNoticeTarget(n: AppNotification, myCampsites: Set<String>, myLotteries: Set<String>): OwnerNoticeTarget? = when {
    n.lotteryId.isNotBlank() && n.lotteryId in myLotteries -> OwnerNoticeTarget.Lottery(n.lotteryId)
    n.lotteryId.isBlank() && n.campsiteId in myCampsites -> OwnerNoticeTarget.Campsite(n.campsiteId)
    n.lotteryId.isNotBlank() || n.campsiteId.isNotBlank() -> OwnerNoticeTarget.Lotteries
    else -> null
}
