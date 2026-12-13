package com.symphonysimper.launcher

import android.app.WallpaperManager
import android.content.ContentProviderOperation.newInsert
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Process
import android.os.SystemClock
import android.os.UserManager
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.CommonDataKinds.StructuredName
import android.provider.ContactsContract.Data
import android.provider.ContactsContract.RawContacts
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.platform.io.PlatformTestStorageRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneId

private const val TIMEOUT = 20_000L
private const val SETTLE = 2_000L
private const val WALLPAPER_TRIES = 3

private val DOCK = listOf(
    "com.google.android.dialer/com.google.android.dialer.extensions.GoogleDialtactsActivity",
    "com.google.android.apps.messaging/com.google.android.apps.messaging.ui.ConversationListActivity",
    "com.android.chrome/com.google.android.apps.chrome.Main",
    "com.google.android.apps.photos/com.google.android.apps.photos.home.HomeActivity",
)

private val HIDDEN = setOf(
    "com.android.stk/com.android.stk.StkMain",
    "com.google.android.apps.safetyhub/com.google.android.apps.safetyhub.LauncherActivity",
    "com.google.android.googlequicksearchbox/com.google.android.googlequicksearchbox.VoiceSearchActivity",
    "app.lawnchair.lawnicons/app.lawnchair.lawnicons.MainActivity",
    "com.symphonysimper.launcher.debug/com.symphonysimper.launcher.MainActivity",
)

@RunWith(AndroidJUnit4::class)
class StoreScreens {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instrumentation)
    private val context = instrumentation.targetContext
    private val app = context.packageName
    private val searchField = By.pkg(app).clazz("android.widget.EditText")

    @Before
    fun setUpPhone() {
        check(Build.HARDWARE == "ranchu") { "This test changes the wallpaper, clock and contacts, so it only runs on an emulator" }
        shell("pm grant $app android.permission.READ_CONTACTS")
        shell("cmd package set-home-activity $app/${MainActivity::class.java.name}")
        shell("pm create-user --profileOf 0 --user-type android.os.usertype.profile.PRIVATE Private")
        shell("settings put global auto_time 0")
        shell("settings put global sysui_demo_allowed 1")
        statusBar("enter")
        instrumentation.uiAutomation.adoptShellPermissionIdentity()
        context.getSystemService(UserManager::class.java).apply {
            requestQuietModeEnabled(true, userProfiles.single { it != Process.myUserHandle() })
        }
        waitFor("Wi-Fi, which the status bar shows") { onWifi() }
        listOf("Priya Raman", "Maya Lopez").forEach(::addContact)
        instrumentation.runOnMainSync {
            LauncherApp.instance.prefs.apply {
                initialized = true
                welcomed = true
                dock = DOCK
                hidden = HIDDEN
                contacts = true
                contactMessage = true
                themedIcons = true
            }
        }
    }

    @Test
    fun capture() {
        scene("dunes", Mode.Dark)
        screenshot("home-dunes-dark")

        scene("tide", Mode.Light)
        find(searchField).click()
        find(By.pkg("com.google.android.inputmethod.latin"))
        SystemClock.sleep(SETTLE)
        find(searchField).text = "ma"
        find(By.text("Maya Lopez"))
        screenshot("search-tide-light")
        scene("tide", Mode.Dark)
        screenshot("home-tide-dark")

        scene("bloom", Mode.Light)
        val x = device.displayWidth / 2
        device.swipe(x, device.displayHeight * 3 / 4, x, device.displayHeight / 6, 30)
        find(By.text("Aegis"))
        screenshot("drawer-bloom-light")
        scene("bloom", Mode.Dark)
        screenshot("home-bloom-dark")

        scene("moss", Mode.Dark)
        screenshot("home-moss-dark")
        scene("moss", Mode.Light)
        context.startActivity(Intent(context, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        find(By.text("Style")).click()
        find(By.text("Themed icons"))
        screenshot("style-moss-light")
    }

    private enum class Mode(val asset: String, val night: String) { Light("light", "no"), Dark("dark", "yes") }

    private fun scene(name: String, mode: Mode) {
        shell("cmd uimode night ${mode.night}")
        setWallpaper("$name-${mode.asset}")
        device.wakeUp()
        shell("wm dismiss-keyguard")
        device.pressHome()
        find(searchField)
        waitFor("the launcher in ${mode.asset} mode") { launcherIsDark() == (mode == Mode.Dark) }
        SystemClock.sleep(SETTLE)
    }

    /** SystemUI holds back a new wallpaper's colors while the screen is on, and sometimes misses them. */
    private fun setWallpaper(name: String) {
        val picture = instrumentation.context.assets.open("wallpapers/$name.png").use(BitmapFactory::decodeStream)
        val before = systemTheme()
        repeat(WALLPAPER_TRIES) {
            device.wakeUp()
            WallpaperManager.getInstance(context).setBitmap(picture)
            device.sleep()
            if (comesTrue { systemTheme() != before }) return
        }
        error("Android didn't take its colors from $name")
    }

    private fun systemTheme() = shell("settings get secure theme_customization_overlay_packages")

    private fun screenshot(name: String) {
        // SystemUI ignores these until it has finished switching to demo mode.
        statusBar("clock -e hhmm 1008")
        statusBar("battery -e level 100 -e plugged false")
        statusBar("network -e wifi show -e level 4 -e fully true")
        statusBar("network -e mobile hide")
        statusBar("notifications -e visible false")
        // The launcher's clock reads the real time, so it's set to match the status bar.
        val time = LocalDate.now().atTime(10, 8).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        shell("cmd alarm set-time $time")
        SystemClock.sleep(SETTLE)
        PlatformTestStorageRegistry.getInstance().openOutputFile("$name.png").use {
            instrumentation.uiAutomation.takeScreenshot().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    private fun statusBar(command: String) = shell("am broadcast -a com.android.systemui.demo -e command $command")

    private fun addContact(name: String) {
        val contact = newInsert(RawContacts.CONTENT_URI).withValue(RawContacts.ACCOUNT_NAME, null).build()
        val details = mapOf(
            StructuredName.CONTENT_ITEM_TYPE to (StructuredName.DISPLAY_NAME to name),
            Phone.CONTENT_ITEM_TYPE to (Phone.NUMBER to "555 0100"),
        ).map { (type, field) ->
            newInsert(Data.CONTENT_URI).withValueBackReference(Data.RAW_CONTACT_ID, 0)
                .withValue(Data.MIMETYPE, type).withValue(field.first, field.second).build()
        }
        context.contentResolver.applyBatch(ContactsContract.AUTHORITY, ArrayList(listOf(contact) + details))
    }

    private fun find(selector: BySelector): UiObject2 =
        checkNotNull(device.wait(Until.findObject(selector), TIMEOUT)) { "$selector isn't on the screen" }

    private fun waitFor(what: String, condition: () -> Boolean) = check(comesTrue(condition)) { "Still waiting for $what" }

    private fun comesTrue(condition: () -> Boolean): Boolean {
        val deadline = SystemClock.uptimeMillis() + TIMEOUT
        while (!condition()) {
            if (SystemClock.uptimeMillis() > deadline) return false
            SystemClock.sleep(200)
        }
        return true
    }

    private fun launcherIsDark(): Boolean? {
        var dark: Boolean? = null
        instrumentation.runOnMainSync {
            dark = ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED)
                .singleOrNull()?.resources?.configuration?.isNightModeActive
        }
        return dark
    }

    private fun onWifi(): Boolean = context.getSystemService(ConnectivityManager::class.java)
        .run { getNetworkCapabilities(activeNetwork) }
        ?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true

    private fun shell(command: String) = device.executeShellCommand(command)
}
