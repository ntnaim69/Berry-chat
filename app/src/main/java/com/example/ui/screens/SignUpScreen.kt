package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.MediaCodecHelper
import com.example.model.PendingSignUpDraft
import com.example.model.isValidUsernameFormat
import com.example.model.normalizeUsername
import com.example.ui.components.AuthWaveBackground
import com.example.ui.components.BerryAvatar
import com.example.ui.components.BerryLogoMark
import com.example.ui.components.BerryPrimaryGradientButton
import com.example.ui.components.BerryWordmark
import com.example.ui.components.OfflineBanner
import com.example.ui.components.Sha1DiagnosticBanner
import com.example.ui.theme.BerryBlue
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.InkNavy
import com.example.ui.theme.InkSlate
import com.example.ui.theme.LightBorder
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class HandleCheckState { IDLE, INVALID, CHECKING, AVAILABLE, TAKEN }

@Composable
fun SignUpScreen(
    isOnline: Boolean,
    isBusy: Boolean,
    verifiedEmail: String?,
    initialDraft: PendingSignUpDraft,
    errorMessage: String?,
    signingSha1: String? = null,
    onBack: (() -> Unit)?,
    onSwitchAccount: (() -> Unit)? = null,
    onCheckUsername: (suspend (String) -> Boolean)? = null,
    onSubmit: (PendingSignUpDraft) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (onBack != null) {
        BackHandler { onBack() }
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var fullName by remember(initialDraft.fullName) { mutableStateOf(initialDraft.fullName) }
    var username by remember(initialDraft.username) { mutableStateOf(initialDraft.username) }
    var phone by remember(initialDraft.phone) { mutableStateOf(initialDraft.phone) }
    var bio by remember(initialDraft.bio) { mutableStateOf(initialDraft.bio) }
    var photoData by remember(initialDraft.photoData) { mutableStateOf(initialDraft.photoData) }
    var localError by remember { mutableStateOf<String?>(null) }
    var encodingPhoto by remember { mutableStateOf(false) }
    var handleState by remember { mutableStateOf(HandleCheckState.IDLE) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                encodingPhoto = true
                localError = null
                MediaCodecHelper.encodeImageUri(
                    context = context,
                    uri = uri,
                    maxDimension = 320,
                    maxBase64Chars = MediaCodecHelper.MAX_AVATAR_BASE64_CHARS,
                ).onSuccess { encoded ->
                    photoData = encoded.base64
                }.onFailure { err ->
                    localError = err.message
                }
                encodingPhoto = false
            }
        }
    }

    LaunchedEffect(username, onCheckUsername) {
        val clean = normalizeUsername(username)
        if (clean.isEmpty()) {
            handleState = HandleCheckState.IDLE
            return@LaunchedEffect
        }
        if (!isValidUsernameFormat(clean)) {
            handleState = HandleCheckState.INVALID
            return@LaunchedEffect
        }
        if (onCheckUsername == null) {
            handleState = HandleCheckState.IDLE
            return@LaunchedEffect
        }
        handleState = HandleCheckState.CHECKING
        delay(350)
        val available = runCatching { onCheckUsername(clean) }.getOrDefault(false)
        handleState = if (available) HandleCheckState.AVAILABLE else HandleCheckState.TAKEN
    }

    val isPostAuth = verifiedEmail != null
    val fieldShape = RoundedCornerShape(24.dp)
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = Color.White,
        unfocusedContainerColor = Color.White.copy(alpha = 0.94f),
        focusedBorderColor = BerryBlue,
        unfocusedBorderColor = LightBorder,
        focusedTextColor = InkNavy,
        unfocusedTextColor = InkNavy,
        focusedLeadingIconColor = BerryBlue,
        unfocusedLeadingIconColor = InkNavy,
        focusedLabelColor = BerryBlue,
        unfocusedLabelColor = BerryBlue.copy(alpha = 0.85f),
        cursorColor = BerryBlue,
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("signup_screen"),
    ) {
        AuthWaveBackground()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            OfflineBanner(visible = !isOnline)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                if (onBack != null) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .testTag("signup_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = InkNavy,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }
                BerryLogoMark(
                    size = 64.dp,
                    glow = true,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(top = 6.dp),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 6.dp)
                    .widthIn(max = 460.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                BerryWordmark(fontSize = 26.sp, darkSurface = false)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (isPostAuth) "Complete Your Profile" else "Create Your Account",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = InkNavy,
                )
                Text(
                    text = if (isPostAuth) "Pick your unique @username to start chatting" else "Join with us and connect with friends 💙",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSlate,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Circular Upload Photo picker matching mockup
                Box(contentAlignment = Alignment.BottomEnd) {
                    Box(
                        modifier = Modifier
                            .size(96.dp)
                            .clip(CircleShape)
                            .border(2.dp, BerryBlue, CircleShape)
                            .padding(3.dp)
                            .clip(CircleShape)
                            .clickable {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (!photoData.isNullOrBlank()) {
                            BerryAvatar(
                                photoData = photoData,
                                displayName = fullName.ifBlank { "Berry" },
                                size = 90.dp,
                                borderColor = Color.White,
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(BerryBlue),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CameraAlt,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                        }
                        if (encodingPhoto) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.5f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        modifier = Modifier.testTag("signup_pick_photo_button"),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(BerryBlue)
                                .border(2.dp, Color.White, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CameraAlt,
                                contentDescription = stringResource(R.string.cd_edit_photo),
                                tint = Color.White,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
                Text(
                    text = "Upload Photo",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = InkNavy,
                )

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = fullName,
                    onValueChange = { if (it.length <= 60) fullName = it },
                    placeholder = { Text("Full Name", color = BerryBlue.copy(alpha = 0.85f)) },
                    leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    shape = fieldShape,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("signup_fullname_input"),
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = username,
                    onValueChange = { raw ->
                        val cleaned = raw.lowercase().filter { it.isLetterOrDigit() || it == '.' || it == '_' }
                        if (cleaned.length <= 24) username = cleaned
                    },
                    placeholder = { Text("Username", color = BerryBlue.copy(alpha = 0.85f)) },
                    leadingIcon = { Icon(Icons.Rounded.AlternateEmail, contentDescription = null) },
                    trailingIcon = {
                        when (handleState) {
                            HandleCheckState.CHECKING -> CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = BerryBlue,
                                modifier = Modifier.size(18.dp),
                            )
                            HandleCheckState.AVAILABLE -> Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = "Available",
                                tint = EmeraldOnline,
                            )
                            HandleCheckState.TAKEN, HandleCheckState.INVALID -> Icon(
                                Icons.Rounded.ErrorOutline,
                                contentDescription = "Unavailable",
                                tint = Color(0xFFDC2626),
                            )
                            HandleCheckState.IDLE -> Unit
                        }
                    },
                    supportingText = if (handleState != HandleCheckState.IDLE) {
                        {
                            val (text, color) = when (handleState) {
                                HandleCheckState.INVALID -> "3–24 lowercase letters, numbers, . or _" to Color(0xFFDC2626)
                                HandleCheckState.TAKEN -> "That @username is already taken." to Color(0xFFDC2626)
                                HandleCheckState.AVAILABLE -> "@${normalizeUsername(username)} is available!" to EmeraldOnline
                                HandleCheckState.CHECKING -> "Checking availability…" to InkSlate
                                HandleCheckState.IDLE -> "" to InkSlate
                            }
                            Text(text, color = color)
                        }
                    } else null,
                    isError = handleState == HandleCheckState.INVALID || handleState == HandleCheckState.TAKEN,
                    singleLine = true,
                    shape = fieldShape,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("signup_username_input"),
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Email pill (verified Gmail automatically attached)
                Surface(
                    color = Color.White.copy(alpha = 0.94f),
                    shape = fieldShape,
                    border = BorderStroke(1.dp, LightBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MailOutline,
                            contentDescription = null,
                            tint = InkNavy,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = if (isPostAuth) verifiedEmail.orEmpty() else "Email verified via Gmail on next step",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isPostAuth) InkNavy else BerryBlue.copy(alpha = 0.85f),
                            modifier = Modifier.weight(1f),
                        )
                        if (isPostAuth) {
                            Icon(
                                imageVector = Icons.Rounded.Verified,
                                contentDescription = "Verified",
                                tint = EmeraldOnline,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = phone,
                    onValueChange = { if (it.length <= 24) phone = it },
                    placeholder = { Text("Phone Number (Optional)", color = BerryBlue.copy(alpha = 0.85f)) },
                    leadingIcon = { Icon(Icons.Rounded.PhoneAndroid, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    shape = fieldShape,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("signup_phone_input"),
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = bio,
                    onValueChange = { if (it.length <= 160) bio = it },
                    placeholder = { Text("Bio (Optional)", color = BerryBlue.copy(alpha = 0.85f)) },
                    leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null) },
                    singleLine = true,
                    shape = fieldShape,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("signup_bio_input"),
                )

                val shownError = localError ?: errorMessage
                if (!shownError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        color = Color(0xFFFEE2E2),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = shownError,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF991B1B),
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                    if (!signingSha1.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Sha1DiagnosticBanner(sha1 = signingSha1)
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                BerryPrimaryGradientButton(
                    text = if (isPostAuth) "Complete Setup" else "Sign Up",
                    loading = isBusy,
                    loadingText = if (isPostAuth) "Saving…" else "Opening Gmail…",
                    enabled = !isBusy && !encodingPhoto && isOnline && handleState != HandleCheckState.CHECKING,
                    showArrow = true,
                    onClick = {
                        val cleanName = fullName.trim()
                        val cleanHandle = normalizeUsername(username)
                        when {
                            cleanName.isEmpty() -> localError = "Please enter your full name."
                            !isValidUsernameFormat(cleanHandle) ->
                                localError = "Username must be 3–24 characters (a–z, 0–9, . or _)."
                            handleState == HandleCheckState.TAKEN ->
                                localError = "Please pick a different @username."
                            else -> {
                                localError = null
                                onSubmit(
                                    PendingSignUpDraft(
                                        fullName = cleanName,
                                        username = cleanHandle,
                                        phone = phone.trim(),
                                        bio = bio.trim(),
                                        photoData = photoData,
                                    ),
                                )
                            }
                        }
                    },
                    modifier = Modifier.testTag("signup_submit_button"),
                )

                if (isPostAuth && onSwitchAccount != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(
                        onClick = onSwitchAccount,
                        modifier = Modifier.testTag("signup_switch_account_button"),
                    ) {
                        Text("Use another Gmail account", color = BerryBlue)
                    }
                } else if (!isPostAuth && onBack != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = "Already have an account?",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkNavy,
                        )
                        TextButton(onClick = onBack) {
                            Text(
                                text = "Login",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                color = BerryBlue,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
