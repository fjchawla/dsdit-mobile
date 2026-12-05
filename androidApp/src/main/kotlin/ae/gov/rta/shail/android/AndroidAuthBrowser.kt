package ae.gov.rta.shail.android

import ae.gov.rta.shail.auth.AuthBrowser
import ae.gov.rta.shail.auth.AuthCancelledException
import ae.gov.rta.shail.auth.AuthFailedException
import android.app.Activity
import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import kotlinx.coroutines.CompletableDeferred
import java.lang.ref.WeakReference

/**
 * Authorization step of the OIDC flow on Android: a Custom Tab opens Keycloak, and Keycloak redirects to
 * `ae.gov.rta.shail:/oauth2redirect`, which [MainActivity] (singleTask) receives in onNewIntent.
 */
class AndroidAuthBrowser : AuthBrowser {
    private var activity: WeakReference<Activity>? = null
    private var pending: CompletableDeferred<String>? = null
    private var browserOpen = false

    fun attach(activity: Activity) {
        this.activity = WeakReference(activity)
    }

    override suspend fun authorize(authorizationUrl: String, redirectUri: String): String {
        val host = activity?.get() ?: throw AuthFailedException("No activity to open the browser from")
        pending?.cancel()
        val deferred = CompletableDeferred<String>()
        pending = deferred
        try {
            CustomTabsIntent.Builder().setShowTitle(true).build().launchUrl(host, Uri.parse(authorizationUrl))
            browserOpen = true
        } catch (e: ActivityNotFoundException) {
            pending = null
            throw AuthFailedException("No browser available", e)
        }
        return deferred.await()
    }

    /** Redirect received from Keycloak. */
    fun onRedirect(uri: Uri) {
        browserOpen = false
        pending?.complete(uri.toString())
        pending = null
    }

    /** The activity came back without a redirect: the customer closed the Custom Tab. */
    fun onResumed() {
        if (browserOpen) {
            browserOpen = false
            pending?.completeExceptionally(AuthCancelledException())
            pending = null
        }
    }
}
