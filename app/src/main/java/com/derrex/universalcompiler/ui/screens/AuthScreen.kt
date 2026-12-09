package com.derrex.universalcompiler.ui.screens

import android.content.Context
import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.derrex.universalcompiler.R
import com.derrex.universalcompiler.ui.components.DrxGlassCard
import com.derrex.universalcompiler.ui.components.DrxStatusPill
import com.derrex.universalcompiler.ui.theme.DrxUniversalTheme
import com.derrex.universalcompiler.ui.theme.JetBrainsMonoFontFamily
import com.derrex.universalcompiler.ui.theme.LocalDrxColors
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

@Composable
fun AuthScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isBusy by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        isBusy = true
        attemptAutoSignIn(
            context = context,
            onError = { msg -> statusMessage = msg }
        )
        isBusy = false
    }

    DrxUniversalTheme {
        val c = LocalDrxColors.current
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(c.bgDeep)
                .windowInsetsPadding(WindowInsets.systemBars)
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            DrxGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_drx_foreground_1796784618887),
                        contentDescription = "DRX Universal Compiler",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                    DrxStatusPill("CLOUD BUILD & SYNC GATE", c.accent)
                    Text(
                        text = "DRX UNIVERSAL COMPILER",
                        color = c.textPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Sign in with Google to synchronize projects, Cloud Build history (.APK/.AAB/.SO/.AMX), and Cloud Run worker authentication.",
                        color = c.textSecondary,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )

                    DrxGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.CloudDone, contentDescription = null, tint = c.success, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Firestore Project & Build Sync", color = c.textPrimary, fontSize = 12.sp)
                            }
                            androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Security, contentDescription = null, tint = c.info, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Firebase ID Token Auth for Cloud Run API", color = c.textPrimary, fontSize = 12.sp)
                            }
                        }
                    }

                    if (!statusMessage.isNullOrBlank()) {
                        Text(
                            text = statusMessage!!,
                            color = c.warning,
                            fontSize = 12.sp,
                            fontFamily = JetBrainsMonoFontFamily,
                            textAlign = TextAlign.Center
                        )
                    }

                    Button(
                        onClick = {
                            scope.launch {
                                isBusy = true
                                statusMessage = null
                                onGoogleSignInClicked(
                                    context = context,
                                    onError = { msg -> statusMessage = msg }
                                )
                                isBusy = false
                            }
                        },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("google_sign_in_btn")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = androidx.compose.ui.graphics.Color.White
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("Authenticating...", fontSize = 14.sp)
                        } else {
                            Icon(Icons.Filled.Login, contentDescription = "Sign in with Google", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Continue with Google", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Text(
                        text = "v3.0.0 • DerreX Cloud Build Environment",
                        color = c.textSecondary,
                        fontSize = 11.sp,
                        fontFamily = JetBrainsMonoFontFamily
                    )
                }
            }
        }
    }
}

private suspend fun attemptAutoSignIn(
    context: Context,
    onError: (String?) -> Unit
) {
    try {
        val credentialManager = CredentialManager.create(context)
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setAutoSelectEnabled(true)
            .setServerClientId(context.getString(R.string.default_web_client_id))
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()
        val result = credentialManager.getCredential(context, request)
        val cred = result.credential
        if (cred is CustomCredential && cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
            Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(googleCred.idToken, null)).await()
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: NoCredentialException) {
        // Silent auto-sign-in skipped when no prior authorized Google account exists on device
    } catch (e: GetCredentialCancellationException) {
        onError(null)
    } catch (e: GetCredentialException) {
        Log.d("DrxAuth", "Auto sign-in skipped: ${e.message}")
    } catch (e: Exception) {
        Log.w("DrxAuth", "Auto sign-in failed", e)
    }
}

private suspend fun onGoogleSignInClicked(
    context: Context,
    onError: (String?) -> Unit
) {
    try {
        val credentialManager = CredentialManager.create(context)
        val signInOption = GetSignInWithGoogleOption.Builder(
            context.getString(R.string.default_web_client_id)
        ).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()
        val result = credentialManager.getCredential(context, request)
        val cred = result.credential
        if (cred is CustomCredential && cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
            val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
            Firebase.auth.signInWithCredential(firebaseCred).await()
        } else {
            onError("Unsupported credential type received.")
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: GetCredentialCancellationException) {
        onError(null)
    } catch (e: NoCredentialException) {
        onError("No Google account found on device. Add a Google account in device settings and retry.")
    } catch (e: GetCredentialException) {
        Log.e("DrxAuth", "Google Sign-In failed", e)
        onError("Sign-in failed: ${e.localizedMessage ?: "Credential error"}")
    } catch (e: Exception) {
        Log.e("DrxAuth", "Firebase sign-in failed", e)
        onError("Authentication failed: ${e.localizedMessage ?: "Unknown error"}")
    }
}

suspend fun signOutDrxAccount(context: Context) {
    withContext(NonCancellable) {
        runCatching {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        }
        Firebase.auth.signOut()
    }
}
