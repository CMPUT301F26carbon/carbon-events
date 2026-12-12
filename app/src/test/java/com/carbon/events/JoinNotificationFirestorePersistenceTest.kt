/*
 * JoinNotificationFirestorePersistenceTest.kt (Rayner)
 *
 * Purpose: Joining a lottery's waiting list against the security rules on the local Firebase
 * emulators, never the production project (enabled only when FIRESTORE_EMULATOR and AUTH_EMULATOR
 * are set): the entrant's phone files the "You joined" notice in their notifications, and can't
 * file one for a waiting list they aren't on or in someone else's notifications (US 01.02.01), and
 * opening the notifications marks it read, which takes it off the bell's count. Also that a lottery's
 * optional photo is saved with it and read back.
 *
 * AI use: written with AI assistance (Claude Opus 5.5, Anthropic, December 1, 2026). Prompt: "Write
 * tests for the notification sent when someone joins a lottery." Reviewed, edited and run by Team Carbon.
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

/** Maya Chen joining an owner's open lottery, and Liam Okafor, who hasn't joined it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@LooperMode(LooperMode.Mode.INSTRUMENTATION_TEST)
class JoinNotificationFirestorePersistenceTest {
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

    private fun openLottery(owner: Who): Pair<String, String> {
        val now = System.currentTimeMillis()
        val site = call { owner.store.createCampsite(Campsite("", owner.id, "Parks Lodge", "Bow River $tag", "Banff, AB", maxOccupancy = 6, createdAt = now)) }
        val lotId = call { owner.store.createLottery(Lottery("", site, "Bow River $tag", owner.id, now - 1_000, now + 3_600_000, winnerCount = 1)) }
        return site to lotId
    }

    @Test fun joining_filesTheJoinedNotice() {
        assumeTrue(System.getenv("FIRESTORE_EMULATOR") != null && System.getenv("AUTH_EMULATOR") != null)
        val owner = Who("Parks Lodge").signUp(Role.OWNER, "dev-owner-$tag")
        val (site, lotId) = openLottery(owner)
        val maya = Who("Maya Chen").signUp(device = "dev-maya-$tag")
        val joined = attempt { maya.store.joinWaitlist(lotId, maya.id, maya.name, System.currentTimeMillis()) }
        step("Maya joins the waiting list", joined.isSuccess, joined.exceptionOrNull()?.message ?: "")
        val notes = call { maya.store.observeNotifications(maya.id).first { l -> l.any { it.type == NotificationType.JOINED } } }
        val note = notes.single { it.type == NotificationType.JOINED }
        step("the notice is in her notifications", note.lotteryId == lotId && note.campsiteId == site && note.title == "You joined Bow River $tag", note.title)
    }

    @Test fun aJoinedNotice_onlyForAWaitingListYoureOn_andOnlyForYourself() {
        assumeTrue(System.getenv("FIRESTORE_EMULATOR") != null && System.getenv("AUTH_EMULATOR") != null)
        val owner = Who("Parks Lodge").signUp(Role.OWNER, "dev-owner2-$tag")
        val (site, lotId) = openLottery(owner)
        val maya = Who("Maya Chen").signUp(device = "dev-maya2-$tag")
        val liam = Who("Liam Okafor").signUp(device = "dev-liam-$tag")
        val now = System.currentTimeMillis()
        val fake = AppNotification("", liam.id, NotificationType.JOINED, "You joined Bow River", "You're on the waiting list.", lotId, site, now)
        val notOn = attempt { liam.db.collection("users").document(liam.id).collection("notifications").add(fake.toMap()).await() }
        step("someone not on the waiting list can't file one", denied(notOn), notOn.exceptionOrNull()?.message ?: "allowed!")
        call { maya.store.joinWaitlist(lotId, maya.id, maya.name, System.currentTimeMillis()) }
        val toOther = attempt { maya.db.collection("users").document(liam.id).collection("notifications").add(fake.toMap()).await() }
        step("an entrant can't file one in someone else's notifications", denied(toOther), toOther.exceptionOrNull()?.message ?: "allowed!")
    }

    @Test fun readingTheNotice_marksItRead_soTheBellCountDrops() {
        assumeTrue(System.getenv("FIRESTORE_EMULATOR") != null && System.getenv("AUTH_EMULATOR") != null)
        val owner = Who("Parks Lodge").signUp(Role.OWNER, "dev-owner3-$tag")
        val (_, lotId) = openLottery(owner)
        val maya = Who("Maya Chen").signUp(device = "dev-maya3-$tag")
        call { maya.store.joinWaitlist(lotId, maya.id, maya.name, System.currentTimeMillis()) }
        val before = call { maya.store.observeNotifications(maya.id).first { l -> l.any { it.type == NotificationType.JOINED } } }
        step("one unread on the bell", bellBadge(buildInbox(maya.id, emptyList(), before)) == "1")
        val read = attempt { maya.store.markAllRead(maya.id) }
        step("marking read is allowed", read.isSuccess, read.exceptionOrNull()?.message ?: "")
        val after = call { maya.store.observeNotifications(maya.id).first { l -> l.none { !it.read } } }
        step("nothing left on the bell", bellBadge(buildInbox(maya.id, emptyList(), after)) == null)
    }

    @Test fun aLotterysPhoto_isSavedWithIt_andReadBack() {
        assumeTrue(System.getenv("FIRESTORE_EMULATOR") != null && System.getenv("AUTH_EMULATOR") != null)
        val owner = Who("Parks Lodge").signUp(Role.OWNER, "dev-owner4-$tag")
        val now = System.currentTimeMillis()
        val site = call { owner.store.createCampsite(Campsite("", owner.id, "Parks Lodge", "Bow River $tag", "Banff, AB", maxOccupancy = 6, createdAt = now)) }
        val photo = "/9j/4AAQSkZJRgABAQ" + "A".repeat(2_000)
        val withPhoto = attempt { owner.store.createLottery(Lottery("", site, "Bow River $tag", owner.id, now - 1_000, now + 3_600_000, winnerCount = 1, imageBase64 = photo)) }
        step("a lottery with a photo is saved", withPhoto.isSuccess, withPhoto.exceptionOrNull()?.message ?: "")
        val back = call { owner.store.observeLottery(withPhoto.getOrThrow()).first { it != null } }
        step("its photo comes back", back?.imageBase64 == photo)
        val without = call { owner.store.createLottery(Lottery("", site, "Bow River later $tag", owner.id, now + 7_200_000, now + 9_000_000, winnerCount = 1)) }
        step("one without a photo has none", call { owner.store.observeLottery(without).first { it != null } }?.imageBase64 == null)
    }
}
