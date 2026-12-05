package ae.gov.rta.shail.ui

import ae.gov.rta.shail.auth.AuthBrowser
import ae.gov.rta.shail.auth.AuthCancelledException
import ae.gov.rta.shail.auth.AuthFailedException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import platform.AuthenticationServices.ASPresentationAnchor
import platform.AuthenticationServices.ASWebAuthenticationPresentationContextProvidingProtocol
import platform.AuthenticationServices.ASWebAuthenticationSession
import platform.AuthenticationServices.ASWebAuthenticationSessionErrorCodeCanceledLogin
import platform.Foundation.NSURL
import platform.UIKit.UIApplication
import platform.UIKit.UIWindow
import platform.darwin.NSObject
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Authorization step of the OIDC flow on iOS: ASWebAuthenticationSession (system browser, shared SSO cookies). */
class IosAuthBrowser : AuthBrowser {
    private var session: ASWebAuthenticationSession? = null
    private val anchorProvider = AnchorProvider()

    override suspend fun authorize(authorizationUrl: String, redirectUri: String): String = withContext(Dispatchers.Main) {
        suspendCancellableCoroutine { cont ->
            val url = NSURL.URLWithString(authorizationUrl)
                ?: return@suspendCancellableCoroutine cont.resumeWithException(AuthFailedException("Invalid authorization URL"))
            val webSession = ASWebAuthenticationSession(
                uRL = url,
                callbackURLScheme = redirectUri.substringBefore(':'),
            ) { callbackUrl, error ->
                session = null
                when {
                    callbackUrl?.absoluteString != null -> cont.resume(callbackUrl.absoluteString!!)
                    error?.code == ASWebAuthenticationSessionErrorCodeCanceledLogin -> cont.resumeWithException(AuthCancelledException())
                    else -> cont.resumeWithException(AuthFailedException(error?.localizedDescription ?: "Sign-in failed"))
                }
            }
            webSession.presentationContextProvider = anchorProvider
            webSession.prefersEphemeralWebBrowserSession = false
            session = webSession
            cont.invokeOnCancellation { webSession.cancel() }
            if (!webSession.start()) {
                session = null
                cont.resumeWithException(AuthFailedException("Could not start the sign-in session"))
            }
        }
    }

    private class AnchorProvider : NSObject(), ASWebAuthenticationPresentationContextProvidingProtocol {
        @Suppress("DEPRECATION")
        override fun presentationAnchorForWebAuthenticationSession(session: ASWebAuthenticationSession): ASPresentationAnchor =
            UIApplication.sharedApplication.keyWindow ?: UIWindow()
    }
}
