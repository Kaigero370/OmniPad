package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.UserProfile
import com.example.ui.theme.CobaltInk
import com.example.ui.theme.StudioGold
import com.example.util.UsernameSuggestionHelper
import com.example.viewmodel.ProfileSaveState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

data class EncodedAvatarResult(
    val bitmap: ImageBitmap,
    val base64: String
)

suspend fun decodeAndCompressAvatarBase64(
    context: Context,
    uri: Uri
): EncodedAvatarResult? = withContext(Dispatchers.IO) {
    runCatching {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        val srcW = bounds.outWidth
        val srcH = bounds.outHeight
        if (srcW <= 0 || srcH <= 0) return@runCatching null

        var sampleSize = 1
        while ((srcW / sampleSize) > 512 || (srcH / sampleSize) > 512) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return@runCatching null

        val minDim = minOf(decoded.width, decoded.height)
        val xOffset = (decoded.width - minDim) / 2
        val yOffset = (decoded.height - minDim) / 2
        val squared = Bitmap.createBitmap(decoded, xOffset, yOffset, minDim, minDim)
        if (squared != decoded) {
            decoded.recycle()
        }

        val targetDim = 256
        val scaled = if (squared.width != targetDim) {
            Bitmap.createScaledBitmap(squared, targetDim, targetDim, true).also {
                if (it != squared) squared.recycle()
            }
        } else {
            squared
        }

        var quality = 74
        var encodedBase64 = ""
        val baos = ByteArrayOutputStream()
        do {
            baos.reset()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            encodedBase64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            quality -= 10
        } while (encodedBase64.length > 150_000 && quality >= 35)

        if (encodedBase64.length > 155_000) {
            scaled.recycle()
            return@runCatching null
        }

        EncodedAvatarResult(
            bitmap = scaled.asImageBitmap(),
            base64 = encodedBase64
        )
    }.getOrNull()
}

@Composable
fun rememberDecodedAvatar(base64: String?): ImageBitmap? {
    val decoded by produceState<ImageBitmap?>(initialValue = null, key1 = base64) {
        value = if (base64.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.Default) {
                runCatching {
                    val bytes = Base64.decode(base64, Base64.DEFAULT)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                }.getOrNull()
            }
        }
    }
    return decoded
}

@Composable
fun ProfileAvatarBadge(
    displayName: String,
    photoBitmap: ImageBitmap?,
    sizeDp: Dp = 36.dp,
    showEditIndicator: Boolean = false,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val initials = remember(displayName) {
        val clean = displayName.trim().substringBefore("@")
        val parts = clean.split(Regex("\\s+")).filter { it.isNotBlank() }
        when {
            parts.size >= 2 -> "${parts[0].first().uppercaseChar()}${parts[1].first().uppercaseChar()}"
            clean.isNotEmpty() -> clean.take(2).uppercase()
            else -> "IN"
        }
    }

    val clickableModifier = if (onClick != null) {
        modifier
            .minimumInteractiveComponentSize()
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Profile for $displayName, tap to edit" }
    } else {
        modifier
    }

    Box(
        modifier = clickableModifier,
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(sizeDp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(CobaltInk, StudioGold)
                    )
                )
                .border(1.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (photoBitmap != null) {
                Image(
                    bitmap = photoBitmap,
                    contentDescription = "Profile photo of $displayName",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = initials,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
        if (showEditIndicator) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size((sizeDp.value * 0.34f).coerceIn(14f, 28f).dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size((sizeDp.value * 0.2f).coerceIn(9f, 16f).dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProfileEditorSheet(
    currentDisplayName: String,
    currentProfile: UserProfile?,
    saveState: ProfileSaveState,
    onDismiss: () -> Unit,
    onClearSaveState: () -> Unit,
    onSaveProfile: (displayName: String, updatePhoto: Boolean, photoBase64: String?) -> Unit,
    onSignOut: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val initialName = currentProfile?.displayName?.takeIf { it.isNotBlank() } ?: currentDisplayName
    var nameInput by remember(initialName) { mutableStateOf(initialName.take(30)) }

    val existingBitmap = rememberDecodedAvatar(currentProfile?.photoBase64)
    var pendingPhotoUpdate by remember { mutableStateOf(false) }
    var pendingPhotoBase64 by remember { mutableStateOf<String?>(null) }
    var pendingPreviewBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var processingPhoto by remember { mutableStateOf(false) }

    val shownBitmap = if (pendingPhotoUpdate) pendingPreviewBitmap else existingBitmap
    val hasPhoto = if (pendingPhotoUpdate) pendingPhotoBase64 != null else !currentProfile?.photoBase64.isNullOrBlank()

    LaunchedEffect(saveState) {
        if (saveState is ProfileSaveState.Success) {
            onClearSaveState()
            onDismiss()
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                processingPhoto = true
                val encoded = decodeAndCompressAvatarBase64(context, uri)
                processingPhoto = false
                if (encoded != null) {
                    pendingPhotoUpdate = true
                    pendingPhotoBase64 = encoded.base64
                    pendingPreviewBitmap = encoded.bitmap
                } else {
                    onShowMessage("Could not process that photo. Please try another image.")
                }
            }
        }
    }

    val normalizedPreview = remember(nameInput) {
        UsernameSuggestionHelper.normalizeProfileHandle(nameInput)
    }
    val isNameValid = remember(nameInput) {
        UsernameSuggestionHelper.isValidDisplayName(nameInput)
    }

    ModalBottomSheet(
        onDismissRequest = {
            onClearSaveState()
            onDismiss()
        },
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Creator Profile",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Customize your unique Inkfolio name and studio photo",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Avatar Upload Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        ProfileAvatarBadge(
                            displayName = nameInput.ifBlank { currentDisplayName },
                            photoBitmap = shownBitmap,
                            sizeDp = 96.dp,
                            showEditIndicator = true,
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.testTag("profile_avatar_preview")
                        )
                        if (processingPhoto) {
                            CircularProgressIndicator(modifier = Modifier.size(36.dp))
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !processingPhoto && saveState != ProfileSaveState.Saving,
                            modifier = Modifier.testTag("upload_profile_photo_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PhotoLibrary,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (hasPhoto) "Change Photo" else "Upload Photo")
                        }

                        if (hasPhoto) {
                            TextButton(
                                onClick = {
                                    pendingPhotoUpdate = true
                                    pendingPhotoBase64 = null
                                    pendingPreviewBitmap = null
                                },
                                enabled = !processingPhoto && saveState != ProfileSaveState.Saving,
                                modifier = Modifier.testTag("remove_profile_photo_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Remove profile photo",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Remove")
                            }
                        }
                    }
                }
            }

            // Profile Name Input
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { updated ->
                        nameInput = updated.take(30)
                        if (saveState is ProfileSaveState.NameTaken || saveState is ProfileSaveState.Error) {
                            onClearSaveState()
                        }
                    },
                    label = { Text("Profile name") },
                    placeholder = { Text("Enter a unique name (3–30 chars)") },
                    leadingIcon = {
                        Icon(Icons.Default.AlternateEmail, contentDescription = null)
                    },
                    singleLine = true,
                    isError = (nameInput.isNotBlank() && !isNameValid) || saveState is ProfileSaveState.NameTaken,
                    supportingText = {
                        when {
                            nameInput.isNotBlank() && !isNameValid -> {
                                Text("Use 3–30 characters including at least 3 letters or numbers.")
                            }
                            normalizedPreview.isNotBlank() -> {
                                Text("Unique Studio ID: @$normalizedPreview")
                            }
                            else -> {
                                Text("Your profile name is reserved across all Inkfolio creators.")
                            }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_name_input")
                )
            }

            // Taken Name Error + Related Available Suggestions
            if (saveState is ProfileSaveState.NameTaken) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_name_taken_error")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ErrorOutline,
                                contentDescription = "Name unavailable",
                                tint = MaterialTheme.colorScheme.error
                            )
                            Column {
                                Text(
                                    text = "\"${saveState.attemptedName}\" is already taken",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Text(
                                    text = "Pick an available related name below or try another name:",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }

                        if (saveState.suggestions.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                saveState.suggestions.forEachIndexed { index, suggestion ->
                                    SuggestionChip(
                                        onClick = {
                                            nameInput = suggestion
                                            onClearSaveState()
                                        },
                                        label = {
                                            Text(
                                                text = suggestion,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        modifier = Modifier.testTag("profile_suggestion_chip_$index")
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (saveState is ProfileSaveState.Error) {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = saveState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Button(
                onClick = {
                    onSaveProfile(
                        nameInput.trim(),
                        pendingPhotoUpdate,
                        pendingPhotoBase64
                    )
                },
                enabled = isNameValid && !processingPhoto && saveState != ProfileSaveState.Saving,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_profile_button")
            ) {
                if (saveState == ProfileSaveState.Saving) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("Checking & Saving…")
                } else {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Save Profile")
                }
            }

            HorizontalDivider()

            OutlinedButton(
                onClick = {
                    onClearSaveState()
                    onDismiss()
                    onSignOut()
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("profile_sign_out_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Logout,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("Sign Out")
            }
        }
    }
}
