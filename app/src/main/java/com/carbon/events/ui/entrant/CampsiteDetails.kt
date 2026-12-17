/**
 * CampsiteDetails.kt (Ansh, Vaibhav)
 *
 * Campsite details: the campsite's lotteries (open now, and greyed-out ones opening later) in a
 * section at the bottom that "View lotteries" scrolls to, each opening its lottery page to join
 * (LotteryPage.kt); rate and review the campsite after a stay, read other guests' reviews, report
 * the campsite, plus promo QR links that open a campsite straight from the camera app. The
 * sections under the name are in CampsiteInfo.kt.
 *
 * Stories in this file:
 *   Ansh    - US 01.01.05 campsite details, US 01.01.06 join from details,
 *             US 01.02.01 join the waiting list, US 01.13.01 rate a campsite
 *   Vaibhav - US 01.02.02 leave the waiting list
 *
 * Outstanding issues: none known.
 */
package com.carbon.events


import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Campsite details for entrants (Figma E-DETAILS).
 *
 * @author Ansh Rajput
 * @author Vaibhav Baswala
 */
@Composable
fun CampsiteDetailsScreen(
    container: AppContainer,
    profile: UserProfile,
    campsiteId: String,
    onBack: () -> Unit,
    onMyLotteries: () -> Unit,
    onBook: (String) -> Unit = {},
    onChat: (Chat) -> Unit = {},
    onReservation: (String) -> Unit = {},
    onMap: () -> Unit = {},
    onLottery: (String) -> Unit = {},
) {
    val vm = containerViewModel(container, key = "details-$campsiteId") { CampsiteDetailsViewModel(it, campsiteId) }
    val state by vm.state.collectAsStateWithLifecycle()
    var rating by rememberSaveable { mutableStateOf(false) }
    var reporting by rememberSaveable { mutableStateOf(false) }
    var rateNote by remember { mutableStateOf(false) }
    LaunchedEffect(rateNote) { if (rateNote) { delay(3_500); rateNote = false } }
    val here = LocalDeviceLocation.current
    // "View lotteries" scrolls down to the Lotteries section.
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    var lotteriesAt by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val topGap = with(androidx.compose.ui.platform.LocalDensity.current) { 96.dp.toPx() }
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp

    val site = state.campsite
    when {
        state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = EventsColors.Coral) }
        site == null -> Column(Modifier.fillMaxSize().statusBarsPadding()) {
            BackTopBar(null, onBack)
            EmptyState(R.drawable.ic_info, "Campsite not found", "This campsite is no longer listed.")
        }
        else -> Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().verticalScroll(scroll).testTag("details_scroll")) {
                Box(Modifier.fillMaxWidth().height(270.dp)) { CampsiteImage(site.id, site.imageBase64) }
                // The sheet overlaps the hero by 34dp (hero 270, sheet starts at 236 in Figma).
                Column(
                    Modifier
                        .offset(y = (-34).dp)
                        .fillMaxWidth()
                        .heightIn(min = screenHeight - 236.dp)
                        .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                        .background(EventsColors.Surface)
                        .padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    DetailsBody(site, state.lottery, here, onMap)
                    // Figma E-NO-LOTTERY-NOTIFY: with no lottery running, ask to be told when one opens.
                    if (state.action == LotteryAction.NONE || state.action == LotteryAction.ENDED) {
                        NotifyMeCard(state.following) { vm.toggleFollow(profile.name) }
                    }
                    StayInfoCard(site, state.lottery)
                    RulesAndPolicy(site)
                    ReviewsSection(state.ratings, site.rating, site.ratingCount)
                    LotteriesSection(state.lotteries, state.now, onLottery, Modifier.onGloballyPositioned { lotteriesAt = it })
                    ReportLink { reporting = true }
                }
            }
            Row(Modifier.statusBarsPadding().padding(horizontal = PageMargin, vertical = 8.dp)) { GlassIconButton(R.drawable.ic_arrow_back, "Back", onBack) }
            Column(Modifier.align(Alignment.BottomCenter)) {
                AnimatedVisibility(rateNote, enter = fadeIn() + slideInVertically { it / 2 }, exit = fadeOut()) {
                    JoinedSnackbar("You can rate ${site.name} after you've stayed there.")
                }
                DetailsActionBar(
                    state, Modifier, onViewLotteries = {
                        val at = lotteriesAt ?: return@DetailsActionBar
                        scope.launch { scroll.animateScrollTo((scroll.value + at.positionInRoot().y - topGap).toInt().coerceIn(0, scroll.maxValue)) }
                    },
                    onBook = onBook, onReservation = onReservation,
                    onRate = { if (state.stay != null) rating = true else rateNote = true },
                )
            }
        }
    }
    if (rating) RateDialog(
        state.myRating, onDismiss = { rating = false }, campsiteName = site?.name.orEmpty(),
        stayed = state.stay?.let { e -> if (e.checkInDay != null && e.checkOutDay != null) formatStay(e.checkInDay, e.checkOutDay).substringBefore(" ·") else null },
    ) { stars, comment -> rating = false; vm.rate(profile.name, stars, comment) }
    if (reporting && site != null) ReportDialog(site.name, onDismiss = { reporting = false }) { reason -> reporting = false; vm.report(profile, reason) }
}

/** Figma E-DETAILS body: name, place and rating, description, three tiles and map. */
@Composable
private fun DetailsBody(site: Campsite, lottery: Lottery?, here: GeoPoint?, onMap: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(site.name, style = EventsType.Headline, color = EventsColors.Text, modifier = Modifier.testTag("details_name"))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetaItem(R.drawable.ic_location, site.location, modifier = Modifier.weight(1f, fill = false))
            if (site.ratingCount > 0) RatingLine(site.rating, site.ratingCount, "· ${site.ratingCount} rating${if (site.ratingCount == 1) "" else "s"}")
            else Text("No ratings yet", style = EventsType.Caption, color = EventsColors.TextTertiary)
        }
        distanceKm(here, site)?.let { MetaItem(R.drawable.ic_my_location, "${formatKm(it)} from you", EventsColors.TextSecondary) }
    }
    CampsiteAbout(site)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        // Figma E-DETAILS tiles: guests, price, and the nights winners can book.
        InfoTile(R.drawable.ic_group, "${site.maxOccupancy} guests", "Max occupancy", Modifier.weight(1.1f))
        InfoTile(R.drawable.ic_money, "$${site.pricePerNight}", "per night", Modifier.weight(0.8f))
        InfoTile(
            R.drawable.ic_calendar,
            lottery?.takeIf { it.hasBookingPeriod }?.let { shortRange(it.bookingStartDay!!, it.bookingEndDay!!) } ?: "—",
            "Stays from", Modifier.weight(1.1f),
        )
    }
    if (site.hasMapLocation) MapPreview(site.latitude!!, site.longitude!!, site.location, Modifier.testTag("details_map"), height = 96.dp, onClick = onMap)
}

/**
 * The campsite page's bottom bar: Rate beside "View lotteries", which scrolls to the Lotteries
 * section (joining is on each lottery's page). A winner here books, or opens their reservation.
 */
@Composable
private fun DetailsActionBar(
    state: DetailsState, modifier: Modifier, onViewLotteries: () -> Unit, onBook: (String) -> Unit,
    onRate: () -> Unit, onReservation: (String) -> Unit,
) {
    ActionBar(modifier, header = {
        if (state.message != null) Text(state.message, style = EventsType.BodySmall, color = EventsColors.Danger, modifier = Modifier.padding(bottom = 10.dp).testTag("details_message"))
    }) {
        val full = Modifier.weight(1.4f).testTag("lottery_action")
        // Figma E-DETAILS: "Rate" sits beside the main button.
        val rate = @Composable { SecondaryButton(if (state.myRating == null) "Rate" else "Edit rating", onRate, Modifier.weight(1f).testTag("details_rate"), icon = R.drawable.ic_star) }
        val entry = state.myEntry
        when {
            state.action == LotteryAction.WON && entry != null && entry.isBooked -> {
                rate()
                PrimaryButton("Your reservation", { onReservation(entry.lotteryId) }, full, icon = R.drawable.ic_event_check)
            }
            state.action == LotteryAction.WON -> PrimaryButton("You won! Book your dates", { onBook(state.lottery!!.id) }, Modifier.weight(1f).testTag("lottery_action"), icon = R.drawable.ic_calendar)
            else -> { rate(); PrimaryButton("View lotteries", onViewLotteries, Modifier.weight(1.4f).testTag("details_view_lotteries"), icon = R.drawable.ic_ticket) }
        }
    }
}

/**
 * The campsite's lotteries (Figma E-DETAILS-LOTTERIES): "Open now" first, then "Opening soon"
 * greyed out; each row has the lottery's name, status, waitlist period and draw, and View.
 */
@Composable
private fun LotteriesSection(lotteries: List<Lottery>, now: Long, onView: (String) -> Unit, modifier: Modifier = Modifier) {
    val (later, open) = lotteries.partition { it.isUpcoming(now) }
    Column(modifier.fillMaxWidth().testTag("details_lotteries"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Lotteries", style = EventsType.Title, color = EventsColors.Text)
        if (lotteries.isEmpty()) Text("No lotteries are open or coming up here right now.", style = EventsType.BodySmall, color = EventsColors.TextSecondary)
        if (open.isNotEmpty()) Text("Open now", style = EventsType.LabelSmall, color = EventsColors.TextSoft)
        open.forEach { LotteryRow(it, now, later = false, onView) }
        if (later.isNotEmpty()) Text("Opening soon", style = EventsType.LabelSmall, color = EventsColors.TextSoft)
        later.forEach { LotteryRow(it, now, later = true, onView) }
    }
}

/** "Oct 15" for a time. */
private fun monthDay(millis: Long): String = java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneId.systemDefault())
    .format(java.time.format.DateTimeFormatter.ofPattern("MMM d", java.util.Locale.CANADA))

@Composable
private fun LotteryRow(lot: Lottery, now: Long, later: Boolean, onView: (String) -> Unit) {
    val alpha = if (later) 0.6f else 1f
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(EventsColors.PrimaryContainer.copy(alpha = if (later) 0.5f else 1f))
            .clickable(role = Role.Button) { onView(lot.id) }
            .padding(horizontal = 14.dp, vertical = 12.dp).testTag("details_lottery_${lot.id}"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(lot.title, style = EventsType.BodyStrong, color = EventsColors.Text.copy(alpha = alpha), maxLines = 2, modifier = Modifier.weight(1f, fill = false))
                LotteryStatusTag(lot, now)
            }
            Text(
                "${monthDay(lot.registrationStart)} – ${monthDay(lot.registrationEnd)} · draw ${monthDay(lot.registrationEnd)}",
                style = EventsType.Caption, color = EventsColors.TextSecondary.copy(alpha = alpha), maxLines = 1,
            )
        }
        if (later) SecondaryButton("View", { onView(lot.id) }, Modifier.testTag("details_lottery_view_${lot.id}"), size = ButtonSize.SMALL)
        else PrimaryButton("View", { onView(lot.id) }, Modifier.testTag("details_lottery_view_${lot.id}"), size = ButtonSize.SMALL)
    }
}

/** Snackbar from Figma: 48dp, radius 16, deep night fill, green check. */
@Composable
private fun JoinedSnackbar(text: String) {
    Row(
        Modifier.padding(horizontal = PageMargin, vertical = 10.dp).fillMaxWidth().heightIn(min = 48.dp)
            .clip(RoundedCornerShape(16.dp)).background(EventsColors.SkyTop.copy(alpha = 0.94f))
            .padding(horizontal = 16.dp, vertical = 12.dp).testTag("joined_snackbar"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        EventsIcon(R.drawable.ic_check, tint = EventsColors.Green, size = 18.dp)
        Text(text, style = EventsType.BodySmall, color = EventsColors.TextSoft)
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.ResultBanner(text: String, tone: TagTone) {
    Box(Modifier.weight(1f).height(52.dp).clip(RoundedCornerShape(26.dp)).background(tone.bg).padding(horizontal = 18.dp).testTag("lottery_result"), contentAlignment = Alignment.CenterStart) {
        Text(text, style = EventsType.Label, color = tone.fg)
    }
}

/**
 * What the details screen's action bar offers, based on the lottery and the entrant's entry.
 *
 * @author Ansh Rajput
 * @author Vaibhav Baswala
 */
enum class LotteryAction {
    /** No lottery has been listed for this campsite. */
    NONE,
    /** Registration opens later. */
    UPCOMING,
    /** Registration is open and the entrant may join. */
    CAN_JOIN,
    /** The entrant is on the waiting list and may leave. */
    JOINED,
    /** The waiting list is full. */
    FULL,
    /** Registration closed; the draw is running. */
    CLOSED,
    /** Drawn: the entrant won. */
    WON,
    /** Drawn: the entrant was not selected. */
    LOST,
    /** Drawn, and the entrant did not enter. */
    ENDED,
    /** The entrant won, then declined, cancelled or was rejected. */
    GAVE_UP,
}

/**
 * State of the campsite details screen.
 *
 * @property loading whether the campsite is still loading.
 * @property campsite the campsite, or null if not found.
 * @property lottery its current lottery, or null.
 * @property myEntry the entrant’s entry in that lottery, or null.
 * @property action what the main button does.
 * @property now current time (epoch ms).
 * @property working whether a request is in progress.
 * @property message error to show, or null.
 * @property ratings the campsite’s reviews.
 * @property myRating the entrant’s own review, or null.
 * @property following whether the entrant follows the campsite.
 * @property note information to show, or null.
 *
 * @author Ansh Rajput
 * @author Vaibhav Baswala
 */
data class DetailsState(
    val loading: Boolean = true,
    val campsite: Campsite? = null,
    val lottery: Lottery? = null,
    val myEntry: WaitlistEntry? = null,
    val action: LotteryAction = LotteryAction.NONE,
    val now: Long = 0L,
    val working: Boolean = false,
    val message: String? = null,
    val ratings: List<Rating> = emptyList(),
    val myRating: Rating? = null,
    val following: Boolean = false,
    val note: String? = null,
    /** The campsite's lotteries open now or opening later, open ones first. */
    val lotteries: List<Lottery> = emptyList(),
    /** A stay this entrant booked here through any of its lotteries, which lets them rate it (null if none). */
    val stay: WaitlistEntry? = null,
) {
    /** True once loading finished and the campsite no longer exists (e.g. removed by an admin). */
    val notFound: Boolean get() = !loading && campsite == null
}

/**
 * The lotteries a campsite page lists at [now]: taking entries or drawing, closing soonest first,
 * then those opening later, soonest first.
 *
 * @author Ansh Rajput
 * @author Vaibhav Baswala
 */
fun listedLotteries(lotteries: List<Lottery>, now: Long): List<Lottery> =
    lotteries.filter { it.status == LotteryStatus.OPEN && !it.isUpcoming(now) }.sortedBy { it.registrationEnd } +
        lotteries.filter { it.isUpcoming(now) }.sortedBy { it.registrationStart }

/**
 * Decides [LotteryAction] from the lottery, the entrant's entry and the time.
 *
 * @author Ansh Rajput
 * @author Vaibhav Baswala
 */
fun lotteryAction(lottery: Lottery?, entry: WaitlistEntry?, now: Long): LotteryAction = when {
    lottery == null -> LotteryAction.NONE
    lottery.status == LotteryStatus.DRAWN -> when (entry?.status) {
        EntryStatus.WON -> LotteryAction.WON
        EntryStatus.LOST -> LotteryAction.LOST
        EntryStatus.DECLINED, EntryStatus.CANCELLED, EntryStatus.REJECTED -> LotteryAction.GAVE_UP
        else -> LotteryAction.ENDED
    }
    entry != null && lottery.isRegistrationOpen(now) -> LotteryAction.JOINED
    lottery.isUpcoming(now) -> LotteryAction.UPCOMING
    !lottery.isRegistrationOpen(now) -> LotteryAction.CLOSED
    lottery.waitlistCap != null && lottery.entrantCount >= lottery.waitlistCap -> LotteryAction.FULL
    else -> LotteryAction.CAN_JOIN
}

/**
 * Campsite details with join / leave waiting list.
 *
 * @param campsiteId the campsite shown.
 *
 * @author Ansh Rajput
 * @author Vaibhav Baswala
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CampsiteDetailsViewModel(private val container: AppContainer, private val campsiteId: String) : ViewModel() {
    private val ui = MutableStateFlow(Pair(false, null as String?))
    private val note = MutableStateFlow<String?>(null)
    private val social = combine(
        container.social.observeRatings(campsiteId), container.social.observeFollowing(campsiteId, container.userId), note,
    ) { r, f, n -> Triple(r, f, n) }

    // The lottery to show is chosen again each minute, so one opening or closing takes over on time.
    private val lotteryFlow = combine(container.lotteries.observeLotteriesForCampsite(campsiteId), nowTicker(container.clock, 60_000)) { list, now -> currentLottery(list, now) }
        .distinctUntilChanged()
    // The Lotteries section: open now (or drawing), then opening later.
    private val listedFlow = combine(container.lotteries.observeLotteriesForCampsite(campsiteId), nowTicker(container.clock, 60_000)) { list, now -> listedLotteries(list, now) }
        .distinctUntilChanged()
    private val myEntries = container.lotteries.observeEntriesForEntrant(container.userId)
    private val entryFlow = lotteryFlow.flatMapLatest { lot ->
        if (lot == null) flowOf(null)
        else myEntries.map { list -> list.firstOrNull { it.lotteryId == lot.id } }
    }
    // Guests from any earlier lottery here can rate their stay, not only those in the one shown.
    private val stayFlow = myEntries.map { list -> list.filter { (it.campsiteId == campsiteId || Paths.campsiteOf(it.lotteryId) == campsiteId) && RatingPolicy.canRate(it) }.maxByOrNull { it.checkInDay ?: 0L } }

    /** Details screen state. */
    val state: StateFlow<DetailsState> = combine(
        container.campsites.observeCampsite(campsiteId), combine(lotteryFlow, listedFlow) { l, listed -> l to listed }, combine(entryFlow, stayFlow) { e, s -> e to s },
        combine(nowTicker(container.clock, 15_000), ui) { n, u -> n to u }, social,
    ) { site, (lottery, listed), (entry, stay), (now, u), (ratings, following, n) ->
        DetailsState(
            false, site, lottery, entry, lotteryAction(lottery, entry, now), now, u.first, u.second,
            ratings, ratings.firstOrNull { it.userId == container.userId }, following, n, listed, stay,
        )
    }.stateIn(viewModelScope, sharing, DetailsState())

    /** Follows or unfollows the campsite ("notify me when a lottery opens"). */
    fun toggleFollow(name: String) {
        val follow = !state.value.following
        viewModelScope.launch {
            runCatching { container.social.setFollowing(campsiteId, container.userId, name, follow, container.clock.now()) }
                .onSuccess { note.value = if (follow) "We'll tell you when ${state.value.campsite?.name ?: "it"} opens a lottery." else null }
                .onFailure { ui.value = false to it.userMessage() }
        }
    }

    /** Rates and reviews the campsite (only after booking a stay through one of its lotteries). */
    fun rate(name: String, stars: Int, comment: String) {
        val entry = state.value.stay ?: return
        viewModelScope.launch {
            runCatching { container.social.rate(Rating(campsiteId, container.userId, name, stars, comment.trim().take(RatingPolicy.MAX_COMMENT), entry.lotteryId, container.clock.now())) }
                .onSuccess { note.value = "Thanks for rating your stay." }
                .onFailure { ui.value = false to it.userMessage() }
        }
    }

    /** Reports the campsite to the admins. */
    fun report(profile: UserProfile, reason: String) {
        val site = state.value.campsite ?: return
        viewModelScope.launch {
            runCatching { container.social.report(Report("", site.id, site.name, profile.id, profile.name, reason, container.clock.now())) }
                .onSuccess { note.value = "Thanks. An admin will review ${site.name}." }
                .onFailure { ui.value = false to it.userMessage() }
        }
    }

    /** Clears the last error / info message. */
    fun clearMessage() { ui.value = ui.value.copy(second = null) }
}

/**
 * Promo QR links (carbon-events://campsite/<id>) waiting to open on the details screen.
 *
 * @author Ansh Rajput
 * @author Vaibhav Baswala
 */
object PromoLinks {
    /** Campsite to open, or null when there is nothing waiting. */
    var pending by mutableStateOf<String?>(null)
        private set

    /** Remembers the campsite from a link the app was opened with. */
    fun handle(intent: Intent?) {
        val data = intent?.dataString ?: return
        QrCodes.parseCampsiteId(data)?.let { pending = it }
    }

    /** Called once the details screen has opened the campsite. */
    fun consume() {
        pending = null
    }
}

/** Keep flows alive for 5s after the screen goes away (survives rotation). */
private val sharing = SharingStarted.WhileSubscribed(5_000)

/** "1 spot", "8 spots". */
internal fun spots(n: Int) = if (n == 1) "1 spot" else "$n spots"
