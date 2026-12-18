/**
 * BookingRules.kt (Vaibhav)
 *
 * Rules for winners booking their nights, for owners changing a published lottery, and for
 * keeping one campsite's lotteries within its size: a spot is one campsite place for one night.
 *
 * Outstanding issues: none known.
 */
package com.carbon.events


/**
 * Why booking a winner's dates was refused.
 *
 * @property message what the guest is told.
 *
 * @author Vaibhav Baswala
 */
enum class BookingError(val message: String) {
    NOT_A_WINNER("Only lottery winners can book dates."),
    ALREADY_BOOKED("You've already booked your dates for this lottery."),
    NO_BOOKING_PERIOD("The owner hasn't set a booking period for this lottery yet."),
    BAD_RANGE("Check-out must be after check-in."),
    OUTSIDE_PERIOD("Pick nights inside the booking period."),
    TOO_LONG("You can book at most ${BookingPolicy.MAX_NIGHTS} nights."),
    TAKEN("Some of those nights are already fully booked by other winners."),
}

/**
 * Thrown by repositories when a booking breaks a [BookingPolicy] rule.
 *
 * @property error why the booking was refused.
 *
 * @author Vaibhav Baswala
 */
class BookingException(val error: BookingError) : Exception(error.message)

/**
 * Rules for lottery winners booking their nights (minimal reservation flow for US 02.06.01, US 02.07.01/02).
 *
 * @author Vaibhav Baswala
 */
object BookingPolicy {
    /** Longest stay any winner can book; each campsite can set a lower limit. */
    const val MAX_NIGHTS = 14

    /** Whether the stays [aIn]..[aOut] and [bIn]..[bOut] share a night (check-out days are free). */
    fun overlaps(aIn: Long, aOut: Long, bIn: Long, bOut: Long): Boolean = aIn < bOut && bIn < aOut

    /**
     * Checks whether a winner may book [checkInDay] to [checkOutDay].
     *
     * @param lottery the lottery the entrant won.
     * @param entry the entrant's own entry, or null if they are not on the list.
     * @param checkInDay first night (day number).
     * @param checkOutDay check-out day (day number).
     * @param others every winner's entry for this lottery (the entrant's own is ignored).
     * @return null if allowed, otherwise the reason it is not.
     */
    fun check(lottery: Lottery, entry: WaitlistEntry?, checkInDay: Long, checkOutDay: Long, others: List<WaitlistEntry>): BookingError? {
        val start = lottery.bookingStartDay
        val end = lottery.bookingEndDay
        return when {
            entry == null || entry.status != EntryStatus.WON -> BookingError.NOT_A_WINNER
            entry.isBooked -> BookingError.ALREADY_BOOKED
            start == null || end == null -> BookingError.NO_BOOKING_PERIOD
            checkOutDay <= checkInDay -> BookingError.BAD_RANGE
            checkInDay < start || checkOutDay > end -> BookingError.OUTSIDE_PERIOD
            checkOutDay - checkInDay > MAX_NIGHTS -> BookingError.TOO_LONG
            (checkInDay until checkOutDay).any { it in takenNights(others.filter { o -> o.entrantId != entry.entrantId }, lottery.spots) } ->
                BookingError.TAKEN
            else -> null
        }
    }

    /**
     * Day numbers of the nights the given winners have fully booked: [spots] of them (the
     * lottery's places a night) already stay that night.
     */
    fun takenNights(entries: List<WaitlistEntry>, spots: Int = 1): Set<Long> =
        entries.mapNotNull { it.toReservation() }.flatMap { it.nightDays() }.groupingBy { it }.eachCount()
            .filterValues { it >= spots.coerceAtLeast(1) }.keys
}

/**
 * One campsite can run several lotteries at once, even for the same nights, as long as their
 * spots fit: on any night, the spots of the lotteries offering it add up to at most the
 * campsite's size ([Campsite.maxOccupancy]). Each lottery's winners then book within its own
 * spots, so the campsite is never over-booked.
 *
 * @author Vaibhav Baswala
 */
object StayPeriods {
    /**
     * The most spots other lotteries at [lottery]'s campsite take on any one night of its stay
     * period. A spot is one campsite place for one night: each winner books one place.
     */
    fun spotsTaken(lottery: Lottery, others: List<Lottery>): Int {
        if (!lottery.hasBookingPeriod) return 0
        val sharing = others.filter {
            it.id != lottery.id && it.campsiteId == lottery.campsiteId && it.hasBookingPeriod &&
                BookingPolicy.overlaps(lottery.bookingStartDay!!, lottery.bookingEndDay!!, it.bookingStartDay!!, it.bookingEndDay!!)
        }
        if (sharing.isEmpty()) return 0
        return (lottery.bookingStartDay!! until lottery.bookingEndDay!!).maxOf { night ->
            sharing.filter { night >= it.bookingStartDay!! && night < it.bookingEndDay!! }.sumOf { it.spots }
        }
    }

    /**
     * Why [lottery] doesn't fit at its campsite of [size] places, or null if it does: on nights it
     * shares with other lotteries there, their spots and its own can't add up to more than [size].
     * A null [size] (campsite unknown) isn't checked.
     */
    fun problem(lottery: Lottery, others: List<Lottery>, size: Int?): String? {
        if (size == null || !lottery.hasBookingPeriod) return null
        val taken = spotsTaken(lottery, others)
        if (taken + lottery.spots <= size) return null
        val left = (size - taken).coerceAtLeast(0)
        return if (left == 0) "${lottery.campsiteName} is already full on some of these nights: other lotteries there take all $size spots. Pick other stay dates."
        else "${lottery.campsiteName} has $size spots a night and other lotteries already take $taken on some of these nights, so this lottery can have at most $left there."
    }

    /** Throws [LotteryEditException] if [lottery] doesn't fit at its campsite of [size] places. */
    fun requireRoom(lottery: Lottery, others: List<Lottery>, size: Int?) {
        problem(lottery, others, size)?.let { throw LotteryEditException(it) }
    }
}

/**
 * Why an owner's lottery change was refused (US 02.04.06).
 *
 * @author Vaibhav Baswala
 */
class LotteryEditException(message: String) : Exception(message)

/**
 * Rules for updating a lottery listing after it has been published (US 02.04.06).
 *
 * @author Vaibhav Baswala
 */
object LotteryEditPolicy {
    /**
     * Checks whether [current] may be changed to [updated] at time [now].
     *
     * @return null if allowed, otherwise a message explaining why not.
     */
    fun check(current: Lottery, updated: Lottery, now: Long): String? = when {
        current.status == LotteryStatus.DRAWN -> "Winners have been drawn, so this lottery can no longer be changed."
        updated.campsiteId != current.campsiteId -> "A lottery can't be moved to another campsite."
        now >= current.registrationStart && updated.registrationStart != current.registrationStart ->
            "Registration has already opened, so its start can't change."
        updated.registrationEnd <= now -> "The closing time must be in the future."
        updated.registrationEnd <= updated.registrationStart -> "Closing must be after opening."
        updated.winnerCount < 1 -> "Draw at least 1 winner."
        updated.waitlistCap != null && updated.waitlistCap < current.entrantCount ->
            "The cap can't be below the ${current.entrantCount} people already on the waitlist."
        else -> null
    }
}
