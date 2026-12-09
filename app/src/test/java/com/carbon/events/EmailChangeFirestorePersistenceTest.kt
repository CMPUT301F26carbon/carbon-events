/*
 * EmailChangeFirestorePersistenceTest.kt (Tausif)
 *
 * Purpose: Changing the sign-in email against the local Firebase emulators, never the production
 * project (enabled only when FIRESTORE_EMULATOR and AUTH_EMULATOR are set): the change takes effect
 * straight away with no link to open, the new email signs in and the old one doesn't, and an email
 * someone else already uses is refused (US 01.07.03).
 *
 * AI use: written with AI assistance (Claude Opus 5.5, Anthropic, December 2, 2026). Prompt: "Write
 * tests for changing the sign-in email straight away." Reviewed, edited and run by Team Carbon.
 *
 * Outstanding issues: none known.
 */
package com.carbon.events

import androidx.test.core.app.ApplicationProvider
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode
import java.util.UUID

/** Maya Chen moving her sign-in to a new address, and Liam Okafor, who already has one. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@LooperMode(LooperMode.Mode.INSTRUMENTATION_TEST)
class EmailChangeFirestorePersistenceTest {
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

    @Test fun aNewEmail_takesEffectStraightAway_andSignsIn() {
        assumeTrue(System.getenv("FIRESTORE_EMULATOR") != null && System.getenv("AUTH_EMULATOR") != null)
        val maya = Who("Maya Chen").signUp(device = "dev-maya-$tag")
        val moved = "maya.chen-$tag@example.com"
        val linkNeeded = attempt { maya.auth.changeEmail(moved) }
        step("the change goes through", linkNeeded.isSuccess, linkNeeded.exceptionOrNull()?.message ?: "")
        step("no link to open", linkNeeded.getOrNull() == false)
        maya.auth.signOut()
        val viaNew = attempt { maya.auth.signIn(moved, pw) }
        step("the new email signs in", viaNew.isSuccess, viaNew.exceptionOrNull()?.message ?: "")
        maya.auth.signOut()
        step("the old email no longer does", attempt { maya.auth.signIn(maya.email, pw) }.isFailure)
    }

    @Test fun anEmailSomeoneElseUses_isRefused() {
        assumeTrue(System.getenv("FIRESTORE_EMULATOR") != null && System.getenv("AUTH_EMULATOR") != null)
        val liam = Who("Liam Okafor").signUp(device = "dev-liam-$tag")
        val maya = Who("Maya Chen").signUp(device = "dev-maya2-$tag")
        val taken = attempt { maya.auth.changeEmail(liam.email) }
        step("refused as taken", (taken.exceptionOrNull() as? AuthException)?.error == AuthError.EMAIL_TAKEN, taken.toString())
    }
}
