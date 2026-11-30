/*
 * SlotsNoticeFirestorePersistenceTest.kt (Vaibhav)
 *
 * Purpose: The slots update after a winner books, on the local Firebase emulators, never the
 * production project (enabled only when FIRESTORE_EMULATOR and AUTH_EMULATOR are set): every
 * winner and the owner are told how many slots are booked and left, and someone who isn't a
 * winner can't send one.
 *
 * AI use: written with AI assistance (Claude Opus 5.5, Anthropic, November 30, 2026). Prompt: "Write
 * emulator tests for the slots-booked notice." Reviewed, edited and run by Team Carbon.
 *
 * Outstanding issues: none known.
 */
package com.carbon.events

import androidx.test.core.app.ApplicationProvider
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode
import java.util.UUID

/** Parks Lodge with a 6-guest campsite and a two-week stay period, and its winners booking. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@LooperMode(LooperMode.Mode.INSTRUMENTATION_TEST)
class SlotsNoticeFirestorePersistenceTest {
    private val tag = UUID.randomUUID().toString().take(6)
    private val pw = "campfire8"
    private fun step(name: String, ok: Boolean, detail: String = "") = assertTrue(if (detail.isBlank()) name else "$name — $detail", ok)
    private fun <T> call(block: suspend () -> T): T = runBlocking(Dispatchers.IO) { withTimeout(30_000) { block() } }
    private fun <T> attempt(block: suspend () -> T): Result<T> = runCatching { call(block) }

    inner class Who(val name: String) {
        val db: FirebaseFirestore; val auth: FirebaseAuthStore; val store: FirestoreEventsStore
        lateinit var id: String
        val email = "${name.lowercase().replace(" ", "")}-$tag@example.com"
        init {
            val o = FirebaseOptions.Builder().setProjectId("demo-carbon-events").setApplicationId("1:1:android:1").setApiKey("emulator-only").build()
            val app = FirebaseApp.initializeApp(ApplicationProvider.getApplicationContext(), o, "flow-${UUID.randomUUID()}")
            db = FirebaseFirestore.getInstance(app)
            val (h, p) = System.getenv("FIRESTORE_EMULATOR")!!.split(":"); db.useEmulator(h, p.toInt())
            db.firestoreSettings = FirebaseFirestoreSettings.Builder().setLocalCacheSettings(MemoryCacheSettings.newBuilder().build()).build()
            val fa = FirebaseAuth.getInstance(app); val (ah, ap) = System.getenv("AUTH_EMULATOR")!!.split(":"); fa.useEmulator(ah, ap.toInt())
            auth = FirebaseAuthStore(fa); store = FirestoreEventsStore(db)
        }
        fun signUp(role: Role = Role.ENTRANT, device: String? = null): Who {
            val acc = call { auth.signUp(email, pw) }
            id = call { store.createProfile(UserProfile("", name, email, activeRole = role, authUid = acc.uid, createdAt = System.currentTimeMillis()),
                device?.let { TrustedDevice(it, "", "Pixel", System.currentTimeMillis()) }) }
            return this
        }
    }

    private fun denied(r: Result<*>) = (r.exceptionOrNull() as? FirebaseFirestoreException)?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED

    @Test fun aWinnerBooking_tellsEveryWinnerAndTheOwnerTheSlotsLeft() {
        assumeTrue(System.getenv("FIRESTORE_EMULATOR") != null && System.getenv("AUTH_EMULATOR") != null)
        val now = System.currentTimeMillis()
        val owner = Who("Parks Lodge").signUp(Role.OWNER, "dev-owner-$tag")
        val maya = Who("Maya Chen").signUp()
        val sam = Who("Sam Park").signUp()
        val lee = Who("Lee Wong").signUp()
        val site = call { owner.store.createCampsite(Campsite("", owner.id, "Parks Lodge", "Bow River $tag", "Banff, AB", maxOccupancy = 6, createdAt = now)) }
        val today = dayOf(now)
        val closes = now + 4_000L
        val lotteryId = call { owner.store.createLottery(Lottery("", site, "Bow River $tag", owner.id, now - 1_000, closes, 2, bookingStartDay = today + 5, bookingEndDay = today + 19, spots = 2)) }
        listOf(maya, sam).forEach { g -> call { g.store.joinWaitlist(lotteryId, g.id, g.name, System.currentTimeMillis()) } }
        while (System.currentTimeMillis() < closes + 1_500) Thread.sleep(250)
        call { owner.store.runDrawIfDue(lotteryId, System.currentTimeMillis()) }

        val booked = attempt { maya.store.bookDates(lotteryId, maya.id, today + 6, today + 8, System.currentTimeMillis(), 4, true) }
        step("Maya books 4 guests for 2 nights", booked.isSuccess, booked.exceptionOrNull()?.message ?: "")
        for (who in listOf(maya, sam, owner)) {
            val n = call { who.store.observeNotifications(who.id).first { list -> list.any { it.type == NotificationType.SLOTS } } }.single { it.type == NotificationType.SLOTS }
            // A slot is one campsite place for one night: 2 nights out of 2 spots × 14 nights.
            step("${who.name} is told 2 slots booked · 26 left", n.body == "2 slots booked · 26 left.", n.body)
        }

        val forged = attempt {
            lee.db.collection("users").document(sam.id).collection("notifications").add(
                AppNotification("", sam.id, NotificationType.SLOTS, "Bow River · bookings", "0 slots left.", lotteryId, site, System.currentTimeMillis()).toMap(),
            ).await()
        }
        step("someone who isn't a winner can't send one", (forged.exceptionOrNull() as? FirebaseFirestoreException)?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED, forged.exceptionOrNull()?.message ?: "allowed!")
    }
}
