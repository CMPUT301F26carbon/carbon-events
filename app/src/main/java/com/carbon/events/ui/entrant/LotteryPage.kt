/*
 * LotteryPage.kt (Suvir)
 *
 * One lottery's page for entrants (Figma E-LOTTERY), opened with View from a campsite's
 * Lotteries section: its name, status and dates, the price range of the campsites in it, a
 * dropdown of those campsites with each one's price, and Join lottery / Leave waitlist at the
 * bottom. Only campsites whose owners accepted are in a lottery, so only they are listed.
 *
 * Stories: US 01.01.06 join from details, US 01.02.01 join the waiting list, US 01.02.02 leave it.
 *
 * Outstanding issues: none known.
 */
package com.carbon.events

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** One campsite in a lottery, with its price, for the lottery page's dropdown. */
data class LotterySite(val lottery: Lottery, val campsite: Campsite?) {
    /** Price per night, or null if the campsite is no longer listed. */
    val price: Int? get() = campsite?.pricePerNight
}

/** The lowest and highest price a night of [sites], or null if none has a price. */
fun priceRange(sites: List<LotterySite>): IntRange? {
    val prices = sites.mapNotNull { it.price }
    return if (prices.isEmpty()) null else prices.min()..prices.max()
}

/** "$45 – $80 / night", or "$65 / night" when every campsite costs the same. */
fun priceRangeText(range: IntRange): String =
    if (range.first == range.last) "$${range.first} / night" else "$${range.first} – $${range.last} / night"

/** State of the lottery page. */
data class LotteryPageState(
    val loading: Boolean = true,
    val lottery: Lottery? = null,
    /** Every campsite in the lottery (accepted ones only), cheapest first. */
    val sites: List<LotterySite> = emptyList(),
    val myEntry: WaitlistEntry? = null,
    val action: LotteryAction = LotteryAction.NONE,
    val now: Long = 0L,
    val working: Boolean = false,
    val message: String? = null,
)

/**
 * One lottery for entrants: join or leave it (for every campsite in it at once).
 *
 * @param lotteryId the lottery shown.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LotteryPageViewModel(private val container: AppContainer, private val lotteryId: String) : ViewModel() {
    private val ui = MutableStateFlow(false to (null as String?))

    private val lottery = container.lotteries.observeLottery(lotteryId)
    private val sites = lottery.flatMapLatest { lot ->
        if (lot == null) flowOf(emptyList())
        else combine(
            if (lot.groupId.isBlank()) flowOf(listOf(lot)) else container.lotteries.observeLotteries().map { LotteryGroups.members(lot, it) },
            container.campsites.observeCampsites(),
        ) { members, campsites ->
            val byId = campsites.associateBy { it.id }
            members.map { LotterySite(it, byId[it.campsiteId]) }.sortedWith(compareBy({ it.price ?: Int.MAX_VALUE }, { it.lottery.campsiteName }))
        }
    }

    /** Lottery page state. */
    val state: StateFlow<LotteryPageState> = combine(
        lottery, sites, myEntry(container, lotteryId), nowTicker(container.clock, 15_000), ui,
    ) { lot, s, entry, now, (working, message) ->
        LotteryPageState(false, lot, s, entry, lotteryAction(lot, entry, now), now, working, message)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LotteryPageState())

    private val _banner = MutableStateFlow<String?>(null)

    /** The line for the banner at the top once a join or leave has gone through, or null. */
    val banner: StateFlow<String?> = _banner.asStateFlow()

    /** Hides the banner. */
    fun clearBanner() { _banner.value = null }

    /** Joins the lottery's waiting list, for every campsite in it (US 01.02.01). */
    fun join(entrantName: String) = act({ "You joined ${it.title}. We’ll let you know after the ${formatDay(it.registrationEnd)} draw." }) {
        LotteryGroups.joinAll(container.lotteries, it, container.userId, entrantName, container.clock.now())
    }

    /** Leaves the lottery's waiting list, for every campsite in it (US 01.02.02). */
    fun leave() = act({ "You left ${it.title}. You can rejoin before ${formatDay(it.registrationEnd)}." }) {
        LotteryGroups.leaveAll(container.lotteries, it, container.userId, container.clock.now())
    }

    private fun act(done: (Lottery) -> String, block: suspend (Lottery) -> Unit) {
        val lot = state.value.lottery ?: return
        ui.value = true to null
        _banner.value = null
        viewModelScope.launch {
            val error = runCatching { block(lot) }.exceptionOrNull()
            ui.value = false to error?.userMessage()
            if (error == null) _banner.value = done(lot)
        }
    }
}

/**
 * The lottery page (Figma E-LOTTERY): name, status, dates, price range, the campsites in it with
 * their prices, and Join lottery at the bottom. Rating is on the campsite page only.
 */
@Composable
fun LotteryPageScreen(
    container: AppContainer,
    profile: UserProfile,
    lotteryId: String,
    onBack: () -> Unit,
    onCampsite: (String) -> Unit,
    onMyLotteries: () -> Unit,
    onBook: (String) -> Unit = {},
    onReservation: (String) -> Unit = {},
) {
    val askNotifications = rememberNotificationPermission {}
    val vm = containerViewModel(container, key = "lottery-$lotteryId") { LotteryPageViewModel(it, lotteryId) }
    val s by vm.state.collectAsStateWithLifecycle()
    var confirmLeave by rememberSaveable { mutableStateOf(false) }
    val banner by vm.banner.collectAsStateWithLifecycle()
    LaunchedEffect(banner) { if (banner != null) { delay(4_000); vm.clearBanner() } }
    val lot = s.lottery
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            BackTopBar("Lottery details", onBack)
            when {
                s.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = EventsColors.Coral) }
                lot == null -> EmptyState(R.drawable.ic_info, "Lottery not found", "It may have been removed.")
                else -> Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = PageMargin).padding(top = 8.dp, bottom = 120.dp).testTag("lottery_page"),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // The campsite's photo, or the app's default scene when it has none, so the page doesn't open bare.
                    val hero = s.sites.firstOrNull { it.lottery.campsiteId == lot.campsiteId }?.campsite
                    Box(Modifier.fillMaxWidth().height(180.dp).clip(EventsShapes.Large).testTag("lottery_picture")) {
                        CampsiteImage(lot.campsiteId, lot.imageBase64 ?: hero?.imageBase64, Modifier.fillMaxSize())
                    }
                    LotteryOverview(lot, s.sites, s.action, s.now)
                    CampsitesDropdown(s.sites, onCampsite)
                }
            }
        }
        if (lot != null) Column(Modifier.align(Alignment.BottomCenter)) {
            ActionBar(header = {
                if (s.message != null) Text(s.message!!, style = EventsType.BodySmall, color = EventsColors.Danger, modifier = Modifier.padding(bottom = 10.dp).testTag("lottery_message"))
            }) {
                LotteryPageAction(s, onJoin = { askNotifications(); vm.join(profile.name) }, onLeave = { confirmLeave = true }, onMyLotteries, onBook, onReservation)
            }
        }
        // Drops in at the top once joining or leaving has gone through, and hides after a few seconds.
        AnimatedVisibility(
            banner != null, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(horizontal = PageMargin, vertical = 8.dp),
            enter = slideInVertically { -it } + fadeIn(), exit = slideOutVertically { -it } + fadeOut(),
        ) {
            DuskCard(
                Modifier.fillMaxWidth().testTag("lottery_banner"), onClick = { vm.clearBanner() },
                padding = PaddingValues(12.dp), color = EventsColors.SurfaceSoft, borderColor = EventsColors.Primary,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    IconTile(R.drawable.ic_ticket, bg = EventsColors.GreenContainer, tint = EventsColors.Green)
                    Text(banner.orEmpty(), style = EventsType.BodySmall, color = EventsColors.Text, modifier = Modifier.weight(1f))
                }
            }
        }
    }
    if (confirmLeave) ConfirmDialog(
        R.drawable.ic_logout, "Leave the Waitlist?",
        "You’ll lose your spot in ${lot?.title ?: "this lottery"}, for every campsite in it. You can rejoin any time before registration closes on ${lot?.let { formatDay(it.registrationEnd) } ?: "the closing date"}.",
        "Leave", onConfirm = { confirmLeave = false; vm.leave() }, onDismiss = { confirmLeave = false }, dismissText = "Stay",
    )
}

/**
 * Figma E-LOTTERY: the name, host and campsite count, status, then one card with registration,
 * draw and winners, booking period, price range, spots a night and the waitlist.
 */
@Composable
private fun LotteryOverview(lot: Lottery, sites: List<LotterySite>, action: LotteryAction, now: Long) {
    val host = sites.firstOrNull { it.lottery.ownerId == lot.host }?.campsite?.ownerName?.ifBlank { null }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(lot.title, style = EventsType.Headline, color = EventsColors.Text, modifier = Modifier.testTag("lottery_title"))
        Text(
            listOfNotNull(host, "${sites.size} campsite${if (sites.size == 1) "" else "s"}").joinToString(" · "),
            style = EventsType.BodySmall, color = EventsColors.TextSecondary,
        )
        if (action == LotteryAction.JOINED) StatusTag("Joined", TagTone.GREEN) else LotteryStatusTag(lot, now)
    }
    DuskCard(Modifier.fillMaxWidth().testTag("lottery_card"), padding = PaddingValues(horizontal = 14.dp, vertical = 12.dp), spacing = 10.dp) {
        DetailRow(R.drawable.ic_calendar, "Registration", formatRange(lot.registrationStart, lot.registrationEnd))
        DetailRow(R.drawable.ic_trophy, "Draw · winners", "${formatDayTime(lot.registrationEnd)} · ${lot.winnerCount} winner${if (lot.winnerCount == 1) "" else "s"}")
        if (lot.hasBookingPeriod) DetailRow(R.drawable.ic_event_check, "Booking period", formatStay(lot.bookingStartDay!!, lot.bookingEndDay!!).substringBefore(" ·"))
        priceRange(sites)?.let { Box(Modifier.testTag("lottery_price_range")) { DetailRow(R.drawable.ic_money, "Price range", priceRangeText(it)) } }
        val most = sites.maxOfOrNull { it.lottery.spots } ?: lot.spots
        DetailRow(R.drawable.ic_tent, "Spots a night", if (sites.size > 1) "Up to $most per campsite" else spots(lot.spots))
        DetailRow(R.drawable.ic_group, "On waitlist", lot.waitlistCap?.let { "${lot.entrantCount} / $it" } ?: "${lot.entrantCount}")
    }
}

/**
 * "Campsites in this lottery": a dropdown listing each campsite, its price on the right in
 * coral. Joining enters you for all of them; a winner of more than one chooses which to book.
 */
@Composable
private fun CampsitesDropdown(sites: List<LotterySite>, onCampsite: (String) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    DuskCard(Modifier.fillMaxWidth().testTag("lottery_sites"), padding = PaddingValues(14.dp), spacing = 10.dp) {
        Row(Modifier.fillMaxWidth().clickable { open = !open }.testTag("lottery_sites_toggle"), verticalAlignment = Alignment.CenterVertically) {
            EventsIcon(R.drawable.ic_tent, size = 18.dp, tint = EventsColors.TextSecondary)
            Text("Campsites in this lottery", style = EventsType.BodySmallStrong, color = EventsColors.Text, modifier = Modifier.weight(1f).padding(start = 8.dp))
            Text("${sites.size} campsite${if (sites.size == 1) "" else "s"}", style = EventsType.BodySmallStrong, color = EventsColors.Text, modifier = Modifier.padding(end = 6.dp))
            EventsIcon(if (open) R.drawable.ic_chevron_down else R.drawable.ic_chevron_right, size = 18.dp, tint = EventsColors.TextSecondary)
        }
        if (open) sites.forEachIndexed { i, site ->
            if (i > 0) CardDivider()
            Row(
                Modifier.fillMaxWidth().clickable { onCampsite(site.lottery.campsiteId) }.padding(vertical = 4.dp).testTag("lottery_site_${site.lottery.campsiteId}"),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(site.lottery.campsiteName, style = EventsType.BodySmallStrong, color = EventsColors.Text, maxLines = 1)
                    site.campsite?.let { Text("${it.location} · ${spots(site.lottery.spots)} a night", style = EventsType.Caption, color = EventsColors.TextSecondary, maxLines = 1) }
                }
                Text(site.price?.let { "$$it / night" } ?: "—", style = EventsType.BodySmallStrong, color = EventsColors.Coral)
            }
        }
        if (sites.size > 1) Text(
            "Joining enters you for every campsite in this lottery. If you win more than one, you choose which to book.",
            style = EventsType.Caption, color = EventsColors.TextSecondary,
        )
    }
}

/** The lottery page's bottom button: Join lottery, Leave waitlist, or the result. */
@Composable
private fun RowScope.LotteryPageAction(
    s: LotteryPageState, onJoin: () -> Unit, onLeave: () -> Unit, onMyLotteries: () -> Unit, onBook: (String) -> Unit, onReservation: (String) -> Unit,
) {
    val full = Modifier.weight(1f).testTag("lottery_action")
    val lot = s.lottery ?: return
    when (s.action) {
        LotteryAction.CAN_JOIN -> PrimaryButton("Join lottery", onJoin, full, icon = R.drawable.ic_ticket, loading = s.working)
        LotteryAction.JOINED -> {
            SecondaryButton("Leave waitlist", onLeave, full)
            SecondaryButton("My lotteries", onMyLotteries, Modifier.weight(1f))
        }
        LotteryAction.WON -> {
            val entry = s.myEntry
            if (entry != null && entry.isBooked) PrimaryButton("Your reservation", { onReservation(entry.lotteryId) }, full, icon = R.drawable.ic_event_check)
            else PrimaryButton("You won! Book your dates", { onBook(lot.id) }, full, icon = R.drawable.ic_calendar)
        }
        LotteryAction.LOST -> PrimaryButton("Not selected this time", {}, full, enabled = false)
        LotteryAction.UPCOMING -> PrimaryButton("Opens ${formatDay(lot.registrationStart)}", {}, full, enabled = false)
        LotteryAction.FULL -> PrimaryButton("Waitlist full", {}, full, enabled = false)
        LotteryAction.CLOSED -> PrimaryButton("Waiting for the draw", {}, full, enabled = false)
        LotteryAction.GAVE_UP -> PrimaryButton("You gave your spot back", {}, full, enabled = false)
        LotteryAction.ENDED -> PrimaryButton("Winners drawn", {}, full, enabled = false)
        LotteryAction.NONE -> PrimaryButton("No active lottery", {}, full, enabled = false)
    }
}
