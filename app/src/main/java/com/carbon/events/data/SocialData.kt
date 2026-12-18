/**
 * SocialData.kt (Tausif)
 *
 * Models and the repository for everything people send each other: ratings, follows
 * ("notify me when a lottery opens"), guest-owner chats, owner announcements to a waiting list,
 * reports to admins, admin warnings and the admin logs. Firestore and in-memory versions live in
 * Data.kt next to the other stores.
 *
 * Outstanding issues: with the app closed, messages and announcements arrive through
 * BackgroundSync about every 15 minutes rather than instantly (no push server).
 */
package com.carbon.events

import kotlinx.coroutines.flow.Flow

/**
 * A guest's rating of a campsite they booked.
 *
 * @property userId who rated (also the document ID, so one rating per person).
 * @property stars 1 to 5.
 * @property comment optional short review.
 * @property lotteryId the lottery they booked through, which proves they stayed.
 * @property campsiteId the campsite rated.
 * @property userName reviewer’s name as shown with the review.
 * @property createdAt when it was posted (epoch ms).
 *
 * @author Tausif Hasnine Choudhury
 */
data class Rating(
    val campsiteId: String,
    val userId: String,
    val userName: String,
    val stars: Int,
    val comment: String,
    val lotteryId: String,
    val createdAt: Long,
)

/**
 * Rating rules.
 *
 * @author Tausif Hasnine Choudhury
 */
object RatingPolicy {
    /** Longest review comment. */
    const val MAX_COMMENT = 280

    /**
     * New average and count after [stars] replaces [previous] (or is added when null).
     * @return the rounded-to-0.1 average and the count.
     */
    fun aggregate(average: Double, count: Int, stars: Int, previous: Int?): Pair<Double, Int> {
        require(stars in 1..5) { "stars must be 1-5" }
        val sum = average * count - (previous ?: 0) + stars
        val n = if (previous == null) count + 1 else count
        return (Math.round(sum / n * 10) / 10.0) to n
    }

    /** Whether a rating can be sent: both the [stars] and a written [review] are required. */
    fun isComplete(stars: Int, review: String): Boolean = stars in 1..5 && review.isNotBlank()

    /** Whether [entry] lets its entrant rate the campsite: they won and booked nights. */
    fun canRate(entry: WaitlistEntry): Boolean = entry.status == EntryStatus.WON && entry.checkInDay != null

    /**
     * A campsite's average (rounded to 0.1) and count worked out from all of its [stars], e.g.
     * after an admin removes a rating (US 03.09.01). No ratings gives 0 and 0. Working it out
     * again from the ratings themselves also clears any drift from rounding along the way.
     */
    fun summary(stars: List<Int>): Pair<Double, Int> =
        if (stars.isEmpty()) 0.0 to 0 else (Math.round(stars.average() * 10) / 10.0) to stars.size
}

/**
 * A conversation between a guest and a campsite's owner (one per guest per campsite).
 *
 * @property id "{campsiteId}--{entrantId}".
 * @property unreadForOwner how many messages the owner hasn't read yet.
 * @property unreadForEntrant how many messages (including notices) the guest hasn't read yet.
 * @property campsiteId campsite the conversation is about.
 * @property campsiteName its name.
 * @property ownerId campsite owner’s profile ID.
 * @property ownerName owner’s name.
 * @property entrantId entrant’s profile ID.
 * @property entrantName entrant’s name.
 * @property lastText preview of the latest message.
 * @property lastAt when the latest message was sent (epoch ms).
 * @property lastSenderId who sent the latest message.
 *
 * @author Tausif Hasnine Choudhury
 */
data class Chat(
    val id: String,
    val campsiteId: String,
    val campsiteName: String,
    val ownerId: String,
    val ownerName: String,
    val entrantId: String,
    val entrantName: String,
    val lastText: String = "",
    val lastAt: Long = 0L,
    val lastSenderId: String = "",
    val unreadForOwner: Int = 0,
    val unreadForEntrant: Int = 0,
    /** The lottery (its key) the entrant was selected in; a chat can only start after selection. */
    val lotteryKey: String = "",
) {
    /** Unread messages in this conversation for [userId]. */
    fun unreadCount(userId: String): Int = if (userId == ownerId) unreadForOwner else if (userId == entrantId) unreadForEntrant else 0

    /** Whether [userId] has an unread message here. */
    fun unreadFor(userId: String): Boolean = unreadCount(userId) > 0

    /** The other person's name, as seen by [userId]. */
    fun otherName(userId: String): String = if (userId == ownerId) entrantName else ownerName

    /** Chat IDs. */
    companion object {
        /** The chat ID for a guest at a campsite. */
        fun idFor(campsiteId: String, entrantId: String) = "$campsiteId--$entrantId"
    }
}

/**
 * One message in a conversation. [announcement] marks an owner's notice sent with "Notify".
 * [photoBase64] is a photo sent in the chat (a base64 JPEG); [text] is then its caption, and may be blank.
 * [reactions] is each person's emoji reaction, by user ID (one each, from [ChatReactions.CHOICES]).
 *
 * @property id message ID.
 * @property chatId chat it belongs to.
 * @property senderId sender’s profile ID.
 * @property senderName sender’s name.
 * @property text message text (may be blank for a photo).
 * @property sentAt when it was sent (epoch ms).
 * @property announcement whether it is an owner notice copied into the chat.
 * @property photoBase64 attached photo as compressed base64 JPEG, or null.
 * @property reactions emoji reactions by profile ID.
 *
 * @author Tausif Hasnine Choudhury
 */
data class ChatMessage(
    val id: String,
    val chatId: String,
    val senderId: String,
    val senderName: String,
    val text: String,
    val sentAt: Long,
    val announcement: Boolean = false,
    val photoBase64: String? = null,
    val reactions: Map<String, String> = emptyMap(),
)

/**
 * Emoji reactions to chat messages: one per person, picked from six.
 *
 * @author Tausif Hasnine Choudhury
 */
object ChatReactions {
    /** The reactions on offer, in the order they're shown. */
    val CHOICES = listOf("👍", "❤️", "😂", "😮", "⛺", "🔥")

    /**
     * [userId]'s reaction after they tap [emoji] on a message that has [reactions]: tapping the
     * one they already chose takes it off (null); any other replaces it.
     */
    fun toggle(reactions: Map<String, String>, userId: String, emoji: String): String? =
        if (reactions[userId] == emoji) null else emoji

    /** How many people chose each emoji, in [CHOICES] order, leaving out the ones nobody chose. */
    fun counts(reactions: Map<String, String>): List<Pair<String, Int>> =
        CHOICES.map { e -> e to reactions.values.count { it == e } }.filter { it.second > 0 }
}

/**
 * Photos sent in a chat.
 *
 * @author Tausif Hasnine Choudhury
 */
object ChatPhotos {
    /** What the bell list and phone notifications show for a photo. */
    const val PREVIEW = "📷 Photo"

    /** Longest side of a chat photo, in pixels (enough to read a sign or a map on a phone). */
    const val MAX_SIDE = 1080

    /** Largest photo a message can carry, in base64 characters; a Firestore document stops at 1 MB. */
    const val MAX_CHARS = 900_000

    /** The line shown for a message with [text] and, if [hasPhoto], a photo: "📷 Photo", or "📷 Photo · caption". */
    fun preview(text: String, hasPhoto: Boolean): String = when {
        !hasPhoto -> text
        text.isBlank() -> PREVIEW
        else -> "$PREVIEW · $text"
    }
}

/**
 * Who may type in a campsite conversation: a guest messages the owner about a reservation they
 * have (US 01.14.01), and the owner messages a guest reserving their campsite (US 02.12.01).
 *
 * @author Tausif Hasnine Choudhury
 */
object ChatRules {
    /**
     * The owner can message anyone who joined their lottery, selected or not; the entrant can only
     * reply once selected (won). [entry] is the entrant's entry in the lottery.
     */
    fun canSend(chat: Chat, userId: String, entry: WaitlistEntry?): Boolean {
        if (userId == chat.ownerId) return true
        return userId == chat.entrantId && entry != null && entry.entrantId == chat.entrantId && entry.status == EntryStatus.WON
    }

    /**
     * The guest's entry that lets them talk in [chat]: their win at that campsite in any of its
     * lotteries, an upcoming booking first, not only the lottery the conversation was last about.
     * A guest who wasn't selected in one lottery but booked through a later one can still message
     * the owner (US 01.14.01). Without a win, their entry in the conversation's lottery, if any.
     */
    fun entryFor(chat: Chat, entries: List<WaitlistEntry>): WaitlistEntry? {
        // The conversation's own lottery is at its campsite; other lotteries count when they're there too.
        val here = entries.filter {
            it.entrantId == chat.entrantId && (Paths.keyOf(it.lotteryId) == Paths.keyOf(chat.lotteryKey) ||
                it.campsiteId == chat.campsiteId || Paths.campsiteOf(it.lotteryId) == chat.campsiteId)
        }
        return here.filter { it.status == EntryStatus.WON }.maxWithOrNull(compareBy<WaitlistEntry> { it.isBooked }.thenBy { it.checkInDay ?: 0L })
            ?: here.firstOrNull { Paths.keyOf(it.lotteryId) == Paths.keyOf(chat.lotteryKey) }
    }

    /** [chat] tied to [entry]'s lottery when it's a win, so the security rules check the right one. */
    fun tiedTo(chat: Chat, entry: WaitlistEntry?): Chat =
        if (entry != null && entry.status == EntryStatus.WON) chat.copy(lotteryKey = Paths.keyOf(entry.lotteryId)) else chat
}

/**
 * One row in the bell's WhatsApp-style list: a conversation or an app update.
 *
 * @property key stable key for the list.
 * @property title who or what the row is about.
 * @property subtitle campsite or context line.
 * @property preview latest message or notification text.
 * @property at time of the latest activity (epoch ms).
 * @property unread number of unread messages.
 * @property notification the notification the row shows, or null for a chat.
 *
 * @author Tausif Hasnine Choudhury
 */
data class InboxRow(
    val key: String,
    val title: String,
    val subtitle: String,
    val preview: String,
    val at: Long,
    val unread: Int,
    /** The conversation to open, or null for an app update. */
    val chatId: String?,
    val notification: AppNotification? = null,
)

/**
 * The bell list for [userId]: every conversation and app update, newest first.
 *
 * @author Tausif Hasnine Choudhury
 */
fun buildInbox(userId: String, chats: List<Chat>, notifications: List<AppNotification>): List<InboxRow> {
    val chatRows = chats.filter { userId == it.ownerId || userId == it.entrantId }.map { c ->
        val asOwner = userId == c.ownerId
        InboxRow(
            key = "chat:${c.id}",
            title = if (asOwner) c.entrantName else "${c.campsiteName} – from ${c.ownerName}",
            subtitle = if (asOwner) c.campsiteName else "",
            preview = c.lastText, at = c.lastAt, unread = c.unreadCount(userId), chatId = c.id,
        )
    }
    val noteRows = notifications.map { n -> InboxRow("note:${n.id}", n.title, "", n.body, n.createdAt, if (n.read) 0 else 1, null, n) }
    return (chatRows + noteRows).sortedByDescending { it.at }
}

/**
 * The red badge on the bell: hidden at 0, the count up to 9, then "9+".
 *
 * @author Tausif Hasnine Choudhury
 */
fun bellBadge(rows: List<InboxRow>): String? {
    val total = rows.sumOf { it.unread }
    return when { total <= 0 -> null; total > 9 -> "9+"; else -> total.toString() }
}

/**
 * The conversation to announce in the top banner, or null: one that gained unread messages from
 * someone else, other than the one open on screen. [before] is null on the first load, so old
 * unread messages don't pop up when the app starts.
 *
 * @author Tausif Hasnine Choudhury
 */
fun newMessageBanner(before: List<Chat>?, after: List<Chat>, userId: String, openChatId: String?): Chat? {
    if (before == null) return null
    val old = before.associateBy { it.id }
    return after
        .filter { it.id != openChatId && it.lastSenderId != userId && it.unreadCount(userId) > (old[it.id]?.unreadCount(userId) ?: 0) }
        .maxByOrNull { it.lastAt }
}

/**
 * Who an owner's announcement goes to.
 *
 * @property label name shown when choosing who receives a notice.
 *
 * @author Tausif Hasnine Choudhury
 */
enum class Audience(val label: String) {
    ALL("Everyone"),
    WINNERS("Winners"),
    NOT_SELECTED("Not selected"),
    WAITING("Waiting for the draw");

    /** Whether [entry] is in this audience. */
    fun includes(entry: WaitlistEntry): Boolean = when (this) {
        ALL -> true
        WINNERS -> entry.status == EntryStatus.WON
        NOT_SELECTED -> entry.status == EntryStatus.LOST
        WAITING -> entry.status == EntryStatus.WAITING
    }
}

/**
 * A message an owner sent to (part of) a lottery's waiting list, kept as the sent log.
 *
 * @property id notice ID.
 * @property lotteryId lottery whose waiting list it went to.
 * @property campsiteId campsite of that lottery.
 * @property campsiteName its name.
 * @property ownerId owner who sent it.
 * @property text the notice.
 * @property audience who it went to.
 * @property recipientCount how many people received it.
 * @property sentAt when it was sent (epoch ms).
 *
 * @author Tausif Hasnine Choudhury
 */
data class Announcement(
    val id: String,
    val lotteryId: String,
    val campsiteId: String,
    val campsiteName: String,
    val ownerId: String,
    val text: String,
    val audience: Audience,
    val recipientCount: Int,
    val sentAt: Long,
)

/**
 * A campsite flagged to the admins.
 *
 * @property id report ID.
 * @property campsiteId campsite reported.
 * @property campsiteName its name.
 * @property reporterId profile ID of the person who reported it.
 * @property reporterName their name.
 * @property reason why they reported it.
 * @property createdAt when it was reported (epoch ms).
 *
 * @author Tausif Hasnine Choudhury
 */
data class Report(
    val id: String,
    val campsiteId: String,
    val campsiteName: String,
    val reporterId: String,
    val reporterName: String,
    val reason: String,
    val createdAt: Long,
)

/** Reasons offered when reporting a campsite. */
val REPORT_REASONS = listOf("Misleading listing", "Inappropriate photo", "Unsafe or closed", "Owner behaviour", "Spam or scam", "Other")

/**
 * Observable social data and moderation commands. Firestore implementations enforce access using
 * server rules; the in-memory implementation is a test double, not an authorization boundary.
 * Observer subscriptions must be cancelled when their owning screen or controller is destroyed.
 *
 * @author Tausif Hasnine Choudhury
 */
interface SocialRepository {
    /** Emits a campsite's ratings, newest first. */
    fun observeRatings(campsiteId: String): Flow<List<Rating>>

    /** Saves (or replaces) [rating] and updates the campsite's average. */
    suspend fun rate(rating: Rating)

    /**
     * Removes [userId]'s rating of [campsiteId] (and its review) for breaking the app policy
     * (US 03.09.01, admins only). The campsite's average and count are worked out again without it.
     */
    suspend fun removeRating(campsiteId: String, userId: String)

    /**
     * Removes the written review on [userId]'s rating of [campsiteId] for breaking the app policy
     * (US 03.10.01, admins only); their stars stay, so the average doesn't change.
     */
    suspend fun removeReview(campsiteId: String, userId: String)

    /** Emits whether [userId] follows [campsiteId]. */
    fun observeFollowing(campsiteId: String, userId: String): Flow<Boolean>

    /** Starts or stops following a campsite ("notify me when a lottery opens"). */
    suspend fun setFollowing(campsiteId: String, userId: String, userName: String, follow: Boolean, now: Long)

    /**
     * Tells every follower of [lottery]'s campsite that it opened (owner, after creating it).
     * @return how many people were told.
     */
    suspend fun notifyFollowers(lottery: Lottery, now: Long): Int

    /** Emits the chats where [userId] is the owner or the guest, newest first. */
    fun observeChatsFor(userId: String): Flow<List<Chat>>

    /** Emits every chat (admin logs). */
    fun observeAllChats(): Flow<List<Chat>>

    /** Emits one chat, or null before its first message. */
    fun observeChat(chatId: String): Flow<Chat?>

    /** Emits a chat's messages, oldest first. */
    fun observeMessages(chatId: String): Flow<List<ChatMessage>>

    /**
     * Sends [text] in [chat] (creating it with the first message), with [photoBase64] attached if
     * given; [text] is then the photo's caption and may be blank.
     */
    suspend fun sendMessage(chat: Chat, senderId: String, senderName: String, text: String, now: Long, photoBase64: String? = null)

    /** Marks [chatId] read for [userId]. */
    suspend fun markChatRead(chatId: String, userId: String)

    /** Sets [userId]'s reaction to message [messageId] in [chatId] to [emoji], or takes it off if null. */
    suspend fun react(chatId: String, messageId: String, userId: String, emoji: String?)

    /**
     * Sends an owner's [text] to the [audience] of a lottery's waiting list (US 02.07.x notify)
     * and logs it.
     * @return how many people it went to.
     */
    suspend fun sendAnnouncement(lottery: Lottery, audience: Audience, text: String, now: Long): Int

    /** Emits a lottery's sent announcements, newest first. */
    fun observeAnnouncements(lotteryId: String): Flow<List<Announcement>>

    /** Emits every announcement [ownerId] has sent, across all their lotteries, newest first. */
    fun observeAnnouncementsByOwner(ownerId: String): Flow<List<Announcement>>

    /** Emits every announcement (admin logs). */
    fun observeAllAnnouncements(): Flow<List<Announcement>>

    /** Emits every notification sent to anyone (admin logs). */
    fun observeAllNotifications(): Flow<List<AppNotification>>

    /** Flags a campsite to the admins. */
    suspend fun report(report: Report)

    /** Emits every open report, newest first. */
    fun observeReports(): Flow<List<Report>>

    /** Clears the reports about [campsiteId] (admin dismissed them or removed the campsite). */
    suspend fun dismissReports(campsiteId: String)

    /** Sends [profile] an admin warning and counts it on their profile. */
    suspend fun warn(profile: UserProfile, text: String, now: Long)
}
