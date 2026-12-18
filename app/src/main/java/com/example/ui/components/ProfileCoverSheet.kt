package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MediaCodecHelper
import com.example.model.ProfileCoverId
import com.example.model.ProfileCovers
import com.example.model.profileCoverById
import com.example.ui.theme.BerryNeonCyan
import kotlinx.coroutines.launch

@Composable
fun ProfileCoverBanner(
    coverPreset: String?,
    coverData: String?,
    modifier: Modifier = Modifier,
) {
    val customBitmap = remember(coverPreset, coverData) {
        if (coverPreset == ProfileCoverId.CUSTOM && !coverData.isNullOrBlank()) {
            decodeBase64ImageBitmap(coverData)
        } else {
            null
        }
    }

    Box(modifier = modifier) {
        when {
            customBitmap != null -> Image(
                bitmap = customBitmap,
                contentDescription = stringResource(R.string.cd_profile_cover),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )

            coverPreset.isNullOrBlank() || coverPreset == ProfileCoverId.DEFAULT -> Image(
                painter = painterResource(id = R.drawable.img_profile_cover_1797486024072),
                contentDescription = stringResource(R.string.cd_profile_cover),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )

            else -> {
                val preset = profileCoverById(coverPreset)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.linearGradient(preset.colors)),
                ) {
                    // Ambient glowing nebula orbs inside gradient preset
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(end = 28.dp, top = 16.dp)
                            .size(130.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(
                                        Color.White.copy(alpha = 0.24f),
                                        Color.Transparent,
                                    ),
                                ),
                            ),
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 18.dp, bottom = 12.dp)
                            .size(150.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(
                                        preset.colors.last().copy(alpha = 0.38f),
                                        Color.Transparent,
                                    ),
                                ),
                            ),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileCoverSheet(
    currentPreset: String?,
    currentCoverData: String?,
    isBusy: Boolean,
    onSave: (preset: String, coverData: String?, onDone: () -> Unit) -> Unit,
    onError: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedPreset by remember(currentPreset) {
        mutableStateOf(currentPreset?.takeIf { it.isNotBlank() } ?: ProfileCoverId.DEFAULT)
    }
    var customData by remember(currentCoverData) { mutableStateOf(currentCoverData) }
    var encoding by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                encoding = true
                MediaCodecHelper.encodeImageUri(
                    context = context,
                    uri = uri,
                    maxDimension = 960,
                    maxBase64Chars = 200_000,
                ).onSuccess { encoded ->
                    customData = encoded.base64
                    selectedPreset = ProfileCoverId.CUSTOM
                }.onFailure {
                    onError(it.message ?: "Could not load selected background image.")
                }
                encoding = false
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 6.dp),
        ) {
            Text(
                text = "Cover Background",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = colors.onSurface,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Pick a photo from gallery or choose a cosmic gradient preset.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(14.dp))

            // Live Preview Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .border(1.dp, colors.outlineVariant, RoundedCornerShape(20.dp)),
            ) {
                ProfileCoverBanner(
                    coverPreset = selectedPreset,
                    coverData = customData,
                    modifier = Modifier.fillMaxSize(),
                )
                if (encoding) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.45f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.5.dp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Pick from Gallery & Reset buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        picker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                    enabled = !encoding && !isBusy,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("cover_pick_gallery_button"),
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Gallery Photo", maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        selectedPreset = ProfileCoverId.DEFAULT
                        customData = null
                    },
                    enabled = !encoding && !isBusy,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("cover_reset_button"),
                ) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Default", maxLines = 1)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "Presets",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = colors.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))

            LazyRow(
                contentPadding = PaddingValues(horizontal = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(ProfileCovers, key = { it.id }) { preset ->
                    val isSelected = selectedPreset == preset.id
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(74.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                selectedPreset = preset.id
                                if (preset.id != ProfileCoverId.CUSTOM) customData = null
                            }
                            .padding(vertical = 2.dp)
                            .testTag("cover_preset_${preset.id}"),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 70.dp, height = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    Brush.linearGradient(preset.colors),
                                )
                                .border(
                                    width = if (isSelected) 2.5.dp else 1.dp,
                                    color = if (isSelected) BerryNeonCyan else colors.outlineVariant,
                                    shape = RoundedCornerShape(12.dp),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.5f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) colors.primary else colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Button(
                onClick = {
                    val dataToSave = if (selectedPreset == ProfileCoverId.CUSTOM) customData else null
                    onSave(selectedPreset, dataToSave, onDismiss)
                },
                enabled = !encoding && !isBusy &&
                    (selectedPreset != ProfileCoverId.CUSTOM || !customData.isNullOrBlank()),
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = colors.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("cover_save_button"),
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        color = colors.onPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp),
                    )
                } else {
                    Text("Save Background", fontWeight = FontWeight.Bold)
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}
