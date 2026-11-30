package com.joaoeoneves.fintrack

import android.app.Application
import android.util.Log
import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import com.joaoeoneves.fintrack.data.AppStartSyncs
import com.joaoeoneves.fintrack.ui.theme.NightModeSync
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

private const val TAG = "FinTrackApp"

// Only on the debug classpath (debugImplementation), so it is looked up by name and never reaches a release APK.
private const val DEBUG_PROVIDER_FACTORY = "com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory"

@HiltAndroidApp
class FinTrackApp : Application() {
    @Inject
    lateinit var appStartSyncs: AppStartSyncs

    override fun onCreate() {
        super.onCreate()
        installAppCheck()
        NightModeSync.restore(this)
        appStartSyncs.startAll()
    }

    /**
     * Attaches App Check tokens to Firestore and Auth requests: Play Integrity in release builds (the app is
     * installed outside Google Play, so the Firebase console must not require PLAY_RECOGNIZED), the debug provider
     * in debug builds (its token is logged once by "DebugAppCheckProvider" and registered in the console). Until
     * enforcement is switched on in the console this only reports metrics, so a failure here must never stop the
     * app: guest mode does not use Firebase at all.
     */
    private fun installAppCheck() {
        try {
            val factory =
                if (BuildConfig.DEBUG) {
                    Class
                        .forName(DEBUG_PROVIDER_FACTORY)
                        .getMethod("getInstance")
                        .invoke(null) as AppCheckProviderFactory
                } else {
                    PlayIntegrityAppCheckProviderFactory.getInstance()
                }
            // No auto-refresh: a token is only fetched when Firestore or Auth makes a request, so guest mode (which
            // never does) keeps not contacting Firebase or Play Integrity.
            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(factory, false)
        } catch (
            @Suppress("TooGenericExceptionCaught") e: Exception,
        ) {
            Log.w(TAG, "App Check not installed", e)
        }
    }
}
