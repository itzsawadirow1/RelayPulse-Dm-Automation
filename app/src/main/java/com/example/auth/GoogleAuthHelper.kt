package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import android.webkit.CookieManager
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.worker.ScheduledPulseWorker
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

object GoogleAuthHelper {

    private fun webClientId(context: Context): String? {
        val resourceId = context.resources.getIdentifier(
            "default_web_client_id",
            "string",
            context.packageName,
        )
        if (resourceId == 0) return null
        return context.getString(resourceId).takeIf { it.isNotBlank() }
    }

    private fun signInErrorMessage(error: Throwable): String {
        val firebaseError = error as? FirebaseAuthException
        return when {
            error is FirebaseAuthInvalidUserException ->
                "حساب Google هذا غير متاح حاليًا أو تم تعطيله."
            error is FirebaseAuthInvalidCredentialsException ||
                firebaseError?.errorCode == "ERROR_INVALID_CREDENTIAL" ->
                "تعذر التحقق من اعتماد Google. أعد المحاولة أو حدّث ساعة الجهاز."
            firebaseError?.errorCode == "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL" ->
                "هذا البريد مرتبط بطريقة دخول أخرى. جرّب حسابًا آخر أو راجع إعدادات Firebase."
            firebaseError?.errorCode == "ERROR_NETWORK_REQUEST_FAILED" ||
                error::class.java.simpleName.contains("Network") ->
                "تعذر الاتصال بالشبكة. افحص الإنترنت وأعد المحاولة."
            error::class.java.simpleName.contains("NoCredential") ||
                error.message?.contains("no credentials", ignoreCase = true) == true ->
                "لا يوجد حساب Google متاح على الجهاز. أضف حسابًا في إعدادات Google ثم أعد المحاولة."
            else -> error.localizedMessage
                ?.takeIf { it.isNotBlank() }
                ?.let { "فشل تسجيل الدخول: $it" }
                ?: "فشل تسجيل الدخول بحساب Google"
        }
    }

    fun attemptAutoSignIn(
        context: Context,
        credentialManager: CredentialManager,
        onAuthSuccess: () -> Unit,
        onUnauthenticated: () -> Unit,
        scope: CoroutineScope,
    ) {
        if (Firebase.auth.currentUser != null) {
            onAuthSuccess()
            return
        }
        val clientId = webClientId(context)
        if (clientId == null) {
            onUnauthenticated()
            return
        }
        val activity = context.findActivity() ?: context
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()
        scope.launch {
            try {
                val cred = credentialManager.getCredential(activity, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    Firebase.auth.signInWithCredential(
                        GoogleAuthProvider.getCredential(token, null)
                    ).await()
                    onAuthSuccess()
                } else {
                    onUnauthenticated()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: GetCredentialCancellationException) {
                onUnauthenticated()
            } catch (e: Exception) {
                Log.w("Auth", "Silent Google Sign-In unavailable", e)
                onUnauthenticated()
            }
        }
    }

    fun onGoogleSignInClicked(
        context: Context,
        credentialManager: CredentialManager,
        onAuthSuccess: () -> Unit,
        onAuthError: (String) -> Unit,
        onAuthCancelled: () -> Unit = {},
        scope: CoroutineScope,
    ) {
        val clientId = webClientId(context)
        if (clientId == null) {
            onAuthError("إعداد تسجيل الدخول غير مكتمل")
            return
        }
        val activity = context.findActivity()
        if (activity == null) {
            onAuthError("تعذر العثور على شاشة نشطة لتسجيل الدخول")
            return
        }
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()
        scope.launch {
            try {
                val cred = credentialManager.getCredential(activity, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    Firebase.auth.signInWithCredential(
                        GoogleAuthProvider.getCredential(token, null)
                    ).await()
                    onAuthSuccess()
                } else {
                    onAuthError("نوع بيانات الاعتماد غير مدعوم")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: GetCredentialCancellationException) {
                Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
                onAuthCancelled()
            } catch (e: Exception) {
                Log.e("Auth", "Google Sign-In failed", e)
                onAuthError(signInErrorMessage(e))
            }
        }
    }

    fun signOut(
        context: Context,
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onSignOutComplete: () -> Unit = {},
    ) {
        scope.launch {
            withContext(NonCancellable) {
                try {
                    ScheduledPulseWorker.cancelScheduler(context.applicationContext)
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                    CookieManager.getInstance().apply {
                        removeAllCookies(null)
                        flush()
                    }
                } catch (e: Exception) {
                    Log.w("Auth", "Failed to clear credential state: ${e.message}")
                } finally {
                    Firebase.auth.signOut()
                    onSignOutComplete()
                }
            }
        }
    }
}
