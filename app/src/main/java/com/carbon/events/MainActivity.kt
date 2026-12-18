/**
 * MainActivity.kt (Rayner)
 *
 * The one screen the app runs in. Each teammate fills in their own two functions
 * below; everything else lives in their own files.
 *
 * Outstanding issues: none known.
 */
package com.carbon.events

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable

/**
 * The app's single activity. It sets up the data layer, draws and notifications, then shows
 * [EventsApp]; each teammate owns two of the small functions below.
 *
 * @author Rayner Dcunha
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Draw behind the status and nav bars so the sky reaches the edges.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setupDataLayer()
        startLotteryDraws()
        setupNotifications()
        // Only on a real launch: turning the phone or tablet recreates the activity with the same
        // intent, and the campsite from that link has already been opened once.
        if (savedInstanceState == null) handleDeepLink(intent)
        setContent {
            AppTheme {
                AppNavigation()
            }
        }
    }

    // A promo QR link can arrive while the app is already open.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleDeepLink(intent)
    }

    /**
     * Connect to Firestore (or an offline demo store that saves nothing) before anything else.
     *
     * @author Vaibhav Baswala
     */
    private fun setupDataLayer() {
        AppContainer.init(this)
    }

    /**
     * Keep running the automatic draws when registration closes.
     *
     * @author Vaibhav Baswala
     */
    private fun startLotteryDraws() {
        AppContainer.startDraws()
    }

    /**
     * Our Figma colours and fonts around the whole app.
     *
     * @author Aditya Nair
     */
    @Composable
    private fun AppTheme(content: @Composable () -> Unit) {
        EventsTheme(content = content)
    }

    /**
     * Splash while the profile loads.
     *
     * @author Aditya Nair
     */
    @Composable
    private fun ShowSplash() {
        SplashScreen(usingServer = AppContainer.instance.usingServer, returningName = ReturningUser.firstName(this))
    }

    /**
     * Entrant tabs: Explore, Lotteries, Scan, Bookings, Profile.
     *
     * @author Ansh Rajput
     */
    @Composable
    private fun EntrantArea() {
        val s = LocalAppSession.current
        EntrantShell(s.container, s.requireProfile(), s.profileVm, s.deepLinkCampsiteId, s.onDeepLinkConsumed)
    }

    /**
     * Opening a promo QR link takes you to that campsite; tapping a phone notification opens
     * the campsite or chat it's about.
     *
     * @author Ansh Rajput
     */
    private fun handleDeepLink(intent: Intent?) {
        PromoLinks.handle(intent)
        NotificationTaps.handle(intent)
    }

    /**
     * Android needs a channel before we can post win / loss notifications.
     *
     * @author Suvir Duggal
     */
    private fun setupNotifications() {
        LocalNotifier.createChannel(this)
        // Results, messages and due draws also arrive while the app is closed (about every 15 min).
        BackgroundSync.schedule(this)
    }

    /**
     * Turn new draw results into phone notifications.
     *
     * @author Suvir Duggal
     */
    @Composable
    private fun LotteryAlerts() {
        NotificationEffect(LocalAppSession.current.container)
    }

    /**
     * Owner tabs: Campsites, Lotteries, Bookings, Inbox, Profile.
     *
     * @author Rayner Dcunha
     */
    @Composable
    private fun OwnerArea() {
        val s = LocalAppSession.current
        OwnerShell(s.container, s.requireProfile(), s.profileVm)
    }

    /**
     * Signed out: Welcome, sign in or create an account, then trust this phone.
     *
     * @author Rayner Dcunha
     */
    @Composable
    private fun WelcomeSetup() {
        SetupScreen(LocalAppSession.current.profileVm)
    }

    /**
     * Splash, setup, or the area for the role you're using.
     *
     * @author Tausif Hasnine Choudhury
     */
    @Composable
    private fun AppNavigation() {
        // Without Firebase nothing is saved; say so on every screen instead of pretending.
        OfflineDemoFrame(enabled = !AppContainer.instance.usingServer) {
            AppScreens()
        }
    }

    /**
     * The app's screens, with each teammate's area plugged in.
     *
     * @author Tausif Hasnine Choudhury
     */
    @Composable
    private fun AppScreens() {
        EventsApp(
            container = AppContainer.instance,
            deepLinkCampsiteId = PromoLinks.pending,
            onDeepLinkConsumed = PromoLinks::consume,
            splash = { ShowSplash() },
            setup = { WelcomeSetup() },
            alerts = { LotteryAlerts() },
            entrant = { EntrantArea() },
            owner = { OwnerArea() },
            admin = { AdminArea() },
        )
    }

    /**
     * Admin console: browse and remove campsites, browse profiles.
     *
     * @author Tausif Hasnine Choudhury
     */
    @Composable
    private fun AdminArea() {
        val s = LocalAppSession.current
        AdminShell(s.container, s.requireProfile(), s.profileVm)
    }
}
