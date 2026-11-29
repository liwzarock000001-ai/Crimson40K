package com.example.ui.menu

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.ui.theme.BorderSteel
import com.example.ui.theme.CardSlate
import com.example.ui.theme.CrimsonDeep
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.DividerIron
import com.example.ui.theme.DriftingEmbersBackdrop
import com.example.ui.theme.EmeraldBorder
import com.example.ui.theme.EmeraldBuff
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.GrimdarkBevelPanel
import com.example.ui.theme.ImperialGold
import com.example.ui.theme.InputDark
import com.example.ui.theme.PanelIronTop
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.VoidObsidian
import com.example.ui.theme.WarmAmber
import com.example.ui.theme.grimdarkBevelShape
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

private const val AUTH_PREFS_NAME = "crimson_auth_prefs"
private const val KEY_PENDING_COMMANDER_NAME = "pending_commander_name"
private const val KEY_LAST_COMMANDER_PREFIX = "last_commander_name_"
private const val KEY_SAVED_QUICK_NAME = "saved_quick_name"
private const val KEY_SAVED_EMAIL = "saved_auth_email"

internal fun resolveSignedInCommanderName(context: Context, user: FirebaseUser): String {
    val prefs = context.getSharedPreferences(AUTH_PREFS_NAME, Context.MODE_PRIVATE)
    val savedForUid = prefs.getString("$KEY_LAST_COMMANDER_PREFIX${user.uid}", null)
    val pending = prefs.getString(KEY_PENDING_COMMANDER_NAME, null)
    return (user.displayName?.takeIf { it.isNotBlank() }
        ?: savedForUid?.takeIf { it.isNotBlank() }
        ?: pending?.takeIf { it.isNotBlank() }
        ?: user.email?.substringBefore('@')
        ?: "Commander")
        .trim()
        .ifBlank { "Commander" }
        .take(20)
}

private fun saveCommanderNameForAuth(context: Context, name: String, uid: String? = null) {
    val clean = name.trim().ifBlank { "Commander" }.take(20)
    context.getSharedPreferences(AUTH_PREFS_NAME, Context.MODE_PRIVATE).edit().apply {
        putString(KEY_PENDING_COMMANDER_NAME, clean)
        putString(KEY_SAVED_QUICK_NAME, clean)
        if (!uid.isNullOrBlank()) {
            putString("$KEY_LAST_COMMANDER_PREFIX$uid", clean)
        }
        apply()
    }
}

private fun clearPendingCommanderName(context: Context) {
    context.getSharedPreferences(AUTH_PREFS_NAME, Context.MODE_PRIVATE).edit()
        .remove(KEY_PENDING_COMMANDER_NAME)
        .apply()
}

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@SuppressLint("DiscouragedApi")
private fun resolveDefaultWebClientId(context: Context): String? {
    val generatedId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
    if (generatedId != 0) {
        runCatching { context.getString(generatedId) }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?.let { return it }
    }
    return runCatching { context.getString(R.string.firebase_web_client_id) }
        .getOrNull()
        ?.takeIf { it.isNotBlank() }
}

fun attemptAutoGoogleSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val clientId = resolveDefaultWebClientId(context) ?: run {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    val activity = context.findActivity() ?: context
    scope.launch {
        try {
            val cred = withTimeout(10000L) {
                credentialManager.getCredential(activity, request).credential
            }
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                clearPendingCommanderName(context)
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                withContext(Dispatchers.Main) {
                    onAuthSuccess()
                }
            } else {
                withContext(Dispatchers.Main) {
                    onUnauthenticated()
                }
            }
        } catch (_: Exception) {
            withContext(Dispatchers.Main) {
                onUnauthenticated()
            }
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val clientId = resolveDefaultWebClientId(context) ?: run {
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found")
        return
    }
    val activity = context.findActivity()
    if (activity == null) {
        onAuthError("Unable to locate foreground Activity for Google Sign-In.")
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
                clearPendingCommanderName(context)
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                withContext(Dispatchers.Main) {
                    onAuthSuccess()
                }
            } else {
                withContext(Dispatchers.Main) {
                    onAuthError("Unexpected credential type returned.")
                }
            }
        } catch (e: TimeoutCancellationException) {
            Log.w("Auth", "Google Sign-In timed out or Play Services unresponsive: ${e.message}", e)
            withContext(Dispatchers.Main) {
                onAuthError("Google Play Services is not responding. Please update Google Play Services or try Quick Login.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            withContext(Dispatchers.Main) {
                onAuthCancelled()
            }
        } catch (e: NoCredentialException) {
            Log.w("Auth", "No Google credentials found on device: ${e.message}", e)
            withContext(Dispatchers.Main) {
                onAuthError("No Google account available on this device. Please use Quick Login or Game Account.")
            }
        } catch (e: GetCredentialException) {
            Log.e("Auth", "Google Sign-In credential error (${e.type}): ${e.message}", e)
            withContext(Dispatchers.Main) {
                val detail = e.localizedMessage?.takeIf { it.isNotBlank() } ?: "Play Services unresponsive"
                onAuthError("Google Sign-In failed (${e.type}): $detail")
            }
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            withContext(Dispatchers.Main) {
                onAuthError(e.localizedMessage ?: "Google Sign-In failed")
            }
        }
    }
}

fun onQuickSignInClicked(
    context: Context,
    commanderName: String,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope
) {
    val cleanName = commanderName.trim().ifBlank { "Commander" }.take(20)
    saveCommanderNameForAuth(context, cleanName)
    scope.launch {
        try {
            val result = Firebase.auth.signInAnonymously().await()
            val user = result.user
            if (user != null) {
                saveCommanderNameForAuth(context, cleanName, user.uid)
                runCatching {
                    val profile = UserProfileChangeRequest.Builder()
                        .setDisplayName(cleanName)
                        .build()
                    user.updateProfile(profile).await()
                }
            }
            withContext(Dispatchers.Main) {
                onAuthSuccess()
            }
        } catch (e: FirebaseAuthException) {
            Log.e("Auth", "Quick Sign-In failed (${e.errorCode}): ${e.message}", e)
            withContext(Dispatchers.Main) {
                onAuthError("Quick Login failed (${e.errorCode}): ${e.localizedMessage ?: "Unable to sign in."}")
            }
        } catch (e: Exception) {
            Log.e("Auth", "Quick Sign-In failed", e)
            withContext(Dispatchers.Main) {
                onAuthError(e.localizedMessage ?: "Quick Login failed.")
            }
        }
    }
}

fun onEmailAuthClicked(
    context: Context,
    isRegisterMode: Boolean,
    commanderName: String,
    email: String,
    password: String,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope
) {
    val cleanEmail = email.trim()
    if (cleanEmail.isBlank() || !cleanEmail.contains("@") || !cleanEmail.contains(".")) {
        onAuthError("Please enter a valid email address.")
        return
    }
    if (isRegisterMode && password.length < 6) {
        onAuthError("Password must be at least 6 characters.")
        return
    }
    if (!isRegisterMode && password.isBlank()) {
        onAuthError("Please enter your password.")
        return
    }

    val cleanName = commanderName.trim()
        .ifBlank { cleanEmail.substringBefore('@') }
        .ifBlank { "Commander" }
        .take(20)

    context.getSharedPreferences(AUTH_PREFS_NAME, Context.MODE_PRIVATE).edit()
        .putString(KEY_SAVED_EMAIL, cleanEmail)
        .apply()

    if (isRegisterMode) {
        saveCommanderNameForAuth(context, cleanName)
    } else {
        clearPendingCommanderName(context)
    }

    scope.launch {
        try {
            val result = if (isRegisterMode) {
                Firebase.auth.createUserWithEmailAndPassword(cleanEmail, password).await()
            } else {
                Firebase.auth.signInWithEmailAndPassword(cleanEmail, password).await()
            }
            val user = result.user
            if (isRegisterMode && user != null) {
                saveCommanderNameForAuth(context, cleanName, user.uid)
                runCatching {
                    val profile = UserProfileChangeRequest.Builder()
                        .setDisplayName(cleanName)
                        .build()
                    user.updateProfile(profile).await()
                }
            }
            withContext(Dispatchers.Main) {
                onAuthSuccess()
            }
        } catch (e: FirebaseAuthWeakPasswordException) {
            withContext(Dispatchers.Main) {
                onAuthError("Password is too weak. Use at least 6 characters.")
            }
        } catch (e: FirebaseAuthUserCollisionException) {
            withContext(Dispatchers.Main) {
                onAuthError("This email is already registered. Switch to LOGIN to sign in.")
            }
        } catch (e: FirebaseAuthInvalidUserException) {
            withContext(Dispatchers.Main) {
                onAuthError("No account found for this email. Switch to REGISTER to create one.")
            }
        } catch (e: FirebaseAuthInvalidCredentialsException) {
            withContext(Dispatchers.Main) {
                onAuthError("Incorrect email or password.")
            }
        } catch (e: FirebaseAuthException) {
            Log.e("Auth", "Email Auth failed (${e.errorCode}): ${e.message}", e)
            withContext(Dispatchers.Main) {
                onAuthError("Game Account error (${e.errorCode}): ${e.localizedMessage ?: "Authentication failed."}")
            }
        } catch (e: Exception) {
            Log.e("Auth", "Email Auth failed", e)
            withContext(Dispatchers.Main) {
                onAuthError(e.localizedMessage ?: "Game Account sign-in failed.")
            }
        }
    }
}

fun signOutGoogleAccount(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onCleanupBeforeSignOut: suspend () -> Unit = {},
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            runCatching { onCleanupBeforeSignOut() }
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}

private enum class AuthBusyMethod {
    NONE,
    QUICK,
    GOOGLE,
    EMAIL
}

@Composable
fun CoopGoogleAuthScreen(
    onBackToMenu: () -> Unit,
    onAuthSuccess: () -> Unit
) {
    BackHandler { onBackToMenu() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) {
        runCatching { CredentialManager.create(context) }.getOrNull()
    }
    val authPrefs = remember(context) {
        context.getSharedPreferences(AUTH_PREFS_NAME, Context.MODE_PRIVATE)
    }

    var busyMethod by remember { mutableStateOf(AuthBusyMethod.NONE) }
    var isCheckingSilent by remember { mutableStateOf(credentialManager != null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var commanderName by remember {
        mutableStateOf(authPrefs.getString(KEY_SAVED_QUICK_NAME, "Commander") ?: "Commander")
    }
    var isRegisterMode by remember { mutableStateOf(false) }
    var emailInput by remember {
        mutableStateOf(authPrefs.getString(KEY_SAVED_EMAIL, "") ?: "")
    }
    var passwordInput by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    val isBusy = busyMethod != AuthBusyMethod.NONE

    LaunchedEffect(credentialManager) {
        if (credentialManager == null) {
            isCheckingSilent = false
            return@LaunchedEffect
        }
        attemptAutoGoogleSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isCheckingSilent = false
                onAuthSuccess()
            },
            onUnauthenticated = {
                isCheckingSilent = false
            },
            scope = scope
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF171D28), VoidObsidian),
                    radius = 1400f
                )
            )
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_setup_banner),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = 0.16f,
            modifier = Modifier.matchParentSize()
        )
        DriftingEmbersBackdrop(modifier = Modifier.fillMaxSize())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .displayCutoutPadding()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Compact Top Command Header
            GrimdarkBevelPanel(
                cut = 6.dp,
                borderColor = ImperialGold.copy(alpha = 0.75f),
                topColor = PanelIronTop,
                bottomColor = VoidObsidian,
                accentBarColor = TacticalCyan,
                showRivets = false,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onBackToMenu,
                        shape = grimdarkBevelShape(4.dp),
                        border = BorderStroke(1.dp, BorderSteel),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = InputDark,
                            contentColor = TextPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .height(36.dp)
                            .testTag("coop_return_menu_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("MENU", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ONLINE CO-OP COMMAND ACCESS",
                            style = MaterialTheme.typography.titleSmall,
                            color = ImperialGold,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Quick Login (fast), Game Account (Email/Password), or Google Sign-In",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Icon(Icons.Default.Public, contentDescription = null, tint = TacticalCyan, modifier = Modifier.size(22.dp))
                }
            }

            errorMessage?.let { err ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CutCornerShape(5.dp))
                        .background(CrimsonDeep.copy(alpha = 0.85f))
                        .border(1.dp, CrimsonSoft, CutCornerShape(5.dp))
                        .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = CrimsonSoft, modifier = Modifier.size(16.dp))
                    Text(
                        text = err,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { errorMessage = null },
                        modifier = Modifier
                            .size(30.dp)
                            .testTag("dismiss_auth_error")
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Dismiss auth error",
                            tint = TextMuted,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                val isWide = maxWidth >= 560.dp
                if (isWide) {
                    Row(
                        modifier = Modifier
                            .widthIn(max = 880.dp)
                            .fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickAndGoogleCard(
                            commanderName = commanderName,
                            onCommanderNameChange = { commanderName = it.take(20) },
                            busyMethod = busyMethod,
                            isBusy = isBusy,
                            isCheckingSilent = isCheckingSilent,
                            onQuickSignIn = {
                                errorMessage = null
                                busyMethod = AuthBusyMethod.QUICK
                                onQuickSignInClicked(
                                    context = context,
                                    commanderName = commanderName,
                                    onAuthSuccess = {
                                        busyMethod = AuthBusyMethod.NONE
                                        onAuthSuccess()
                                    },
                                    onAuthError = { msg ->
                                        busyMethod = AuthBusyMethod.NONE
                                        errorMessage = msg
                                    },
                                    scope = scope
                                )
                            },
                            onGoogleSignIn = {
                                if (credentialManager == null) {
                                    errorMessage = "Google Credential Manager is unavailable on this device. Use Quick Login or Game Account."
                                    return@QuickAndGoogleCard
                                }
                                errorMessage = null
                                busyMethod = AuthBusyMethod.GOOGLE
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    onAuthSuccess = {
                                        busyMethod = AuthBusyMethod.NONE
                                        onAuthSuccess()
                                    },
                                    onAuthError = { msg ->
                                        busyMethod = AuthBusyMethod.NONE
                                        errorMessage = msg
                                    },
                                    scope = scope,
                                    onAuthCancelled = {
                                        busyMethod = AuthBusyMethod.NONE
                                    }
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )

                        GameAccountCard(
                            isRegisterMode = isRegisterMode,
                            onToggleMode = { register ->
                                errorMessage = null
                                isRegisterMode = register
                            },
                            commanderName = commanderName,
                            onCommanderNameChange = { commanderName = it.take(20) },
                            email = emailInput,
                            onEmailChange = { emailInput = it },
                            password = passwordInput,
                            onPasswordChange = { passwordInput = it },
                            passwordVisible = passwordVisible,
                            onTogglePasswordVisible = { passwordVisible = !passwordVisible },
                            isLoading = busyMethod == AuthBusyMethod.EMAIL,
                            isBusy = isBusy,
                            onSubmit = {
                                errorMessage = null
                                busyMethod = AuthBusyMethod.EMAIL
                                onEmailAuthClicked(
                                    context = context,
                                    isRegisterMode = isRegisterMode,
                                    commanderName = commanderName,
                                    email = emailInput,
                                    password = passwordInput,
                                    onAuthSuccess = {
                                        busyMethod = AuthBusyMethod.NONE
                                        onAuthSuccess()
                                    },
                                    onAuthError = { msg ->
                                        busyMethod = AuthBusyMethod.NONE
                                        errorMessage = msg
                                    },
                                    scope = scope
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickAndGoogleCard(
                            commanderName = commanderName,
                            onCommanderNameChange = { commanderName = it.take(20) },
                            busyMethod = busyMethod,
                            isBusy = isBusy,
                            isCheckingSilent = isCheckingSilent,
                            onQuickSignIn = {
                                errorMessage = null
                                busyMethod = AuthBusyMethod.QUICK
                                onQuickSignInClicked(
                                    context = context,
                                    commanderName = commanderName,
                                    onAuthSuccess = {
                                        busyMethod = AuthBusyMethod.NONE
                                        onAuthSuccess()
                                    },
                                    onAuthError = { msg ->
                                        busyMethod = AuthBusyMethod.NONE
                                        errorMessage = msg
                                    },
                                    scope = scope
                                )
                            },
                            onGoogleSignIn = {
                                if (credentialManager == null) {
                                    errorMessage = "Google Credential Manager is unavailable on this device. Use Quick Login or Game Account."
                                    return@QuickAndGoogleCard
                                }
                                errorMessage = null
                                busyMethod = AuthBusyMethod.GOOGLE
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    onAuthSuccess = {
                                        busyMethod = AuthBusyMethod.NONE
                                        onAuthSuccess()
                                    },
                                    onAuthError = { msg ->
                                        busyMethod = AuthBusyMethod.NONE
                                        errorMessage = msg
                                    },
                                    scope = scope,
                                    onAuthCancelled = {
                                        busyMethod = AuthBusyMethod.NONE
                                    }
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        )

                        GameAccountCard(
                            isRegisterMode = isRegisterMode,
                            onToggleMode = { register ->
                                errorMessage = null
                                isRegisterMode = register
                            },
                            commanderName = commanderName,
                            onCommanderNameChange = { commanderName = it.take(20) },
                            email = emailInput,
                            onEmailChange = { emailInput = it },
                            password = passwordInput,
                            onPasswordChange = { passwordInput = it },
                            passwordVisible = passwordVisible,
                            onTogglePasswordVisible = { passwordVisible = !passwordVisible },
                            isLoading = busyMethod == AuthBusyMethod.EMAIL,
                            isBusy = isBusy,
                            onSubmit = {
                                errorMessage = null
                                busyMethod = AuthBusyMethod.EMAIL
                                onEmailAuthClicked(
                                    context = context,
                                    isRegisterMode = isRegisterMode,
                                    commanderName = commanderName,
                                    email = emailInput,
                                    password = passwordInput,
                                    onAuthSuccess = {
                                        busyMethod = AuthBusyMethod.NONE
                                        onAuthSuccess()
                                    },
                                    onAuthError = { msg ->
                                        busyMethod = AuthBusyMethod.NONE
                                        errorMessage = msg
                                    },
                                    scope = scope
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickAndGoogleCard(
    commanderName: String,
    onCommanderNameChange: (String) -> Unit,
    busyMethod: AuthBusyMethod,
    isBusy: Boolean,
    isCheckingSilent: Boolean,
    onQuickSignIn: () -> Unit,
    onGoogleSignIn: () -> Unit,
    modifier: Modifier = Modifier
) {
    GrimdarkBevelPanel(
        cut = 8.dp,
        borderColor = EmeraldBorder,
        topColor = CardSlate,
        bottomColor = VoidObsidian,
        accentBarColor = EmeraldBuff,
        showRivets = false,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Default.Bolt, contentDescription = null, tint = EmeraldBuff, modifier = Modifier.size(18.dp))
                Text(
                    text = "QUICK LOGIN (INSTANT ACCESS)",
                    style = MaterialTheme.typography.titleSmall,
                    color = EmeraldBuff,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = "Enter your Commander Name and jump straight into Online Co-op rooms without email.",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )

            OutlinedTextField(
                value = commanderName,
                onValueChange = onCommanderNameChange,
                label = { Text("Commander Name", style = MaterialTheme.typography.labelSmall) },
                leadingIcon = {
                    Icon(Icons.Default.Person, contentDescription = null, tint = EmeraldBuff, modifier = Modifier.size(18.dp))
                },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = EmeraldBorder,
                    unfocusedBorderColor = BorderSteel,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedContainerColor = InputDark,
                    unfocusedContainerColor = InputDark
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("coop_quick_name_input")
            )

            Button(
                onClick = onQuickSignIn,
                enabled = !isBusy,
                shape = grimdarkBevelShape(6.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldSurface,
                    contentColor = EmeraldBuff
                ),
                border = BorderStroke(1.5.dp, EmeraldBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("coop_quick_signin_button")
            ) {
                if (busyMethod == AuthBusyMethod.QUICK) {
                    CircularProgressIndicator(
                        color = EmeraldBuff,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("ENTERING COMMAND LINK...", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                } else {
                    Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("QUICK LOGIN (PLAY NOW)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HorizontalDivider(modifier = Modifier.weight(1f), color = DividerIron)
                Text("OR", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                HorizontalDivider(modifier = Modifier.weight(1f), color = DividerIron)
            }

            OutlinedButton(
                onClick = onGoogleSignIn,
                enabled = !isBusy,
                shape = grimdarkBevelShape(6.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = PanelIronTop,
                    contentColor = TacticalCyan
                ),
                border = BorderStroke(1.dp, TacticalCyan.copy(alpha = 0.75f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .testTag("coop_google_signin_button")
            ) {
                if (busyMethod == AuthBusyMethod.GOOGLE || isCheckingSilent) {
                    CircularProgressIndicator(
                        color = TacticalCyan,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (busyMethod == AuthBusyMethod.GOOGLE) "AUTHENTICATING GOOGLE..." else "CHECKING GOOGLE...",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                } else {
                    Icon(Icons.Default.Public, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("SIGN IN WITH GOOGLE", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun GameAccountCard(
    isRegisterMode: Boolean,
    onToggleMode: (Boolean) -> Unit,
    commanderName: String,
    onCommanderNameChange: (String) -> Unit,
    email: String,
    onEmailChange: (String) -> Unit,
    password: String,
    onPasswordChange: (String) -> Unit,
    passwordVisible: Boolean,
    onTogglePasswordVisible: () -> Unit,
    isLoading: Boolean,
    isBusy: Boolean,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier
) {
    GrimdarkBevelPanel(
        cut = 8.dp,
        borderColor = ImperialGold.copy(alpha = 0.85f),
        topColor = CardSlate,
        bottomColor = VoidObsidian,
        accentBarColor = ImperialGold,
        showRivets = false,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.AccountCircle, contentDescription = null, tint = ImperialGold, modifier = Modifier.size(18.dp))
                    Text(
                        text = "GAME ACCOUNT",
                        style = MaterialTheme.typography.titleSmall,
                        color = ImperialGold,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        modifier = Modifier
                            .height(30.dp)
                            .clip(CutCornerShape(4.dp))
                            .background(if (!isRegisterMode) ImperialGold.copy(alpha = 0.22f) else InputDark)
                            .border(1.dp, if (!isRegisterMode) ImperialGold else BorderSteel, CutCornerShape(4.dp))
                            .clickable(enabled = !isBusy) { onToggleMode(false) }
                            .padding(horizontal = 10.dp)
                            .testTag("coop_email_mode_login"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "LOGIN",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (!isRegisterMode) ImperialGold else TextMuted,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Box(
                        modifier = Modifier
                            .height(30.dp)
                            .clip(CutCornerShape(4.dp))
                            .background(if (isRegisterMode) TacticalCyan.copy(alpha = 0.22f) else InputDark)
                            .border(1.dp, if (isRegisterMode) TacticalCyan else BorderSteel, CutCornerShape(4.dp))
                            .clickable(enabled = !isBusy) { onToggleMode(true) }
                            .padding(horizontal = 10.dp)
                            .testTag("coop_email_mode_register"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "REGISTER",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isRegisterMode) TacticalCyan else TextMuted,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (isRegisterMode) {
                OutlinedTextField(
                    value = commanderName,
                    onValueChange = onCommanderNameChange,
                    label = { Text("Commander Name", style = MaterialTheme.typography.labelSmall) },
                    leadingIcon = {
                        Icon(Icons.Default.Person, contentDescription = null, tint = TacticalCyan, modifier = Modifier.size(18.dp))
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = TacticalCyan,
                        unfocusedBorderColor = BorderSteel,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedContainerColor = InputDark,
                        unfocusedContainerColor = InputDark
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("coop_register_name_input")
                )
            }

            OutlinedTextField(
                value = email,
                onValueChange = onEmailChange,
                label = { Text("Email", style = MaterialTheme.typography.labelSmall) },
                placeholder = { Text("commander@example.com", color = TextMuted) },
                leadingIcon = {
                    Icon(Icons.Default.Email, contentDescription = null, tint = ImperialGold, modifier = Modifier.size(18.dp))
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ImperialGold,
                    unfocusedBorderColor = BorderSteel,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedContainerColor = InputDark,
                    unfocusedContainerColor = InputDark
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("coop_email_input")
            )

            OutlinedTextField(
                value = password,
                onValueChange = onPasswordChange,
                label = {
                    Text(
                        text = if (isRegisterMode) "Password (min 6 chars)" else "Password",
                        style = MaterialTheme.typography.labelSmall
                    )
                },
                leadingIcon = {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = ImperialGold, modifier = Modifier.size(18.dp))
                },
                trailingIcon = {
                    IconButton(onClick = onTogglePasswordVisible) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = if (passwordVisible) "Hide password" else "Show password",
                            tint = TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                },
                singleLine = true,
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ImperialGold,
                    unfocusedBorderColor = BorderSteel,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedContainerColor = InputDark,
                    unfocusedContainerColor = InputDark
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("coop_password_input")
            )

            Button(
                onClick = onSubmit,
                enabled = !isBusy,
                shape = grimdarkBevelShape(6.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF332611),
                    contentColor = WarmAmber
                ),
                border = BorderStroke(1.5.dp, ImperialGold),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("coop_email_auth_button")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        color = WarmAmber,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isRegisterMode) "CREATING ACCOUNT..." else "SIGNING IN...",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                } else {
                    Text(
                        text = if (isRegisterMode) "CREATE GAME ACCOUNT" else "LOGIN WITH GAME ACCOUNT",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
