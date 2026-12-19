package com.example.ui.screens

import android.net.Uri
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.HtzkConstants
import com.example.data.MemberProfile
import com.example.ui.components.HtzkAvatar
import com.example.ui.components.coverDrawableFor
import com.example.ui.components.coverLabelFor
import com.example.util.decodeBase64ToBitmap
import com.example.util.encodeImageToBase64
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditProfileSheet(
    initial: MemberProfile,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (profile: MemberProfile, avatarData: String?, coverData: String?) -> Unit,
    onShowFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by remember { mutableStateOf(initial.displayName) }
    var handle by remember { mutableStateOf(initial.handle) }
    var bio by remember { mutableStateOf(initial.bio) }
    var featuredNote by remember { mutableStateOf(initial.featuredNote) }
    var selectedRole by remember { mutableStateOf(initial.role) }
    var selectedCoverKey by remember { mutableStateOf(initial.coverKey.ifBlank { "hero" }) }
    var workplace by remember { mutableStateOf(initial.workplace) }
    var education by remember { mutableStateOf(initial.education) }
    var currentCity by remember { mutableStateOf(initial.currentCity) }
    var hometown by remember { mutableStateOf(initial.hometown) }
    var relationship by remember { mutableStateOf(initial.relationship) }
    var website by remember { mutableStateOf(initial.website) }
    var socialLinks by remember { mutableStateOf(initial.socialLinks) }
    var birthday by remember { mutableStateOf(initial.birthday) }
    var phone by remember { mutableStateOf(initial.phone) }
    val hobbies = remember { mutableStateListOf<String>().apply { addAll(initial.hobbies) } }
    var customHobby by remember { mutableStateOf("") }

    var pendingAvatarData by remember { mutableStateOf<String?>(null) }
    var pendingCoverData by remember { mutableStateOf<String?>(null) }
    var isEncoding by remember { mutableStateOf(false) }

    val avatarPreviewData = pendingAvatarData ?: initial.avatarData
    val coverPreviewData = pendingCoverData ?: initial.coverData
    val coverBitmap = remember(coverPreviewData) {
        if (coverPreviewData.isNotBlank()) decodeBase64ToBitmap(coverPreviewData) else null
    }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isEncoding = true
            encodeImageToBase64(
                context = context,
                uri = uri,
                maxDimension = 384,
                maxBase64Chars = HtzkConstants.MAX_AVATAR_BASE64_CHARS - 10_000
            ).onSuccess { encoded ->
                pendingAvatarData = encoded.base64
            }.onFailure {
                onShowFeedback(it.localizedMessage ?: "Không thể chọn ảnh đại diện.")
            }
            isEncoding = false
        }
    }

    val coverPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isEncoding = true
            encodeImageToBase64(
                context = context,
                uri = uri,
                maxDimension = 800,
                maxBase64Chars = HtzkConstants.MAX_COVER_BASE64_CHARS - 15_000
            ).onSuccess { encoded ->
                pendingCoverData = encoded.base64
            }.onFailure {
                onShowFeedback(it.localizedMessage ?: "Không thể chọn ảnh bìa.")
            }
            isEncoding = false
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("edit_profile_sheet")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            // Sticky sheet header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = "Đóng")
                }
                Text(
                    text = "Chỉnh sửa trang cá nhân",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                TextButton(
                    onClick = {
                        val updated = initial.copy(
                            displayName = name.trim(),
                            handle = handle.trim(),
                            bio = bio.trim(),
                            role = selectedRole,
                            coverKey = selectedCoverKey,
                            workplace = workplace.trim(),
                            education = education.trim(),
                            currentCity = currentCity.trim(),
                            hometown = hometown.trim(),
                            relationship = relationship.trim(),
                            website = website.trim(),
                            socialLinks = socialLinks.trim(),
                            birthday = birthday.trim(),
                            phone = phone.trim(),
                            featuredNote = featuredNote.trim(),
                            hobbies = hobbies.toList()
                        )
                        onSave(updated, pendingAvatarData, pendingCoverData)
                    },
                    enabled = !isBusy && !isEncoding && name.trim().isNotEmpty(),
                    modifier = Modifier.testTag("save_profile_button")
                ) {
                    Text(if (isBusy) "Đang lưu…" else "Lưu")
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (isEncoding) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text("Đang tối ưu hình ảnh…", style = MaterialTheme.typography.bodySmall)
                    }
                }

                // Cover photo editor
                SectionLabel("Ảnh bìa")
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                        .clickable {
                            coverPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                ) {
                    if (coverBitmap != null) {
                        Image(
                            bitmap = coverBitmap.asImageBitmap(),
                            contentDescription = "Ảnh bìa đã chọn",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        val res = coverDrawableFor(selectedCoverKey) ?: R.drawable.img_htzk_hero_1797613363728
                        Image(
                            painter = painterResource(id = res),
                            contentDescription = "Ảnh bìa mặc định",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.Black.copy(alpha = 0.62f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Outlined.CameraAlt,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Text("Đổi ảnh bìa", style = MaterialTheme.typography.labelMedium, color = Color.White)
                        }
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HtzkConstants.PROFILE_COVER_KEYS.forEach { key ->
                        FilterChip(
                            selected = selectedCoverKey == key && coverPreviewData.isBlank(),
                            onClick = {
                                selectedCoverKey = key
                                pendingCoverData = ""
                            },
                            label = { Text(coverLabelFor(key), style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                }

                // Avatar editor
                SectionLabel("Ảnh đại diện")
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    HtzkAvatar(
                        displayName = name.ifBlank { initial.displayName },
                        avatarUrl = initial.avatarUrl,
                        avatarData = avatarPreviewData,
                        size = 76.dp,
                        showRing = true
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Button(
                            onClick = {
                                avatarPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !isEncoding,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Chọn từ thư viện")
                        }
                        if (avatarPreviewData.isNotBlank()) {
                            TextButton(onClick = { pendingAvatarData = "" }) {
                                Text("Dùng ảnh mặc định")
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SectionLabel("Thông tin cơ bản")

                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= HtzkConstants.MAX_DISPLAY_NAME_LENGTH) name = it },
                    label = { Text("Tên hiển thị") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_profile_name_input")
                )
                OutlinedTextField(
                    value = handle,
                    onValueChange = { if (it.length <= HtzkConstants.MAX_HANDLE_LENGTH) handle = it },
                    label = { Text("Tên người dùng (@handle)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = bio,
                    onValueChange = { if (it.length <= HtzkConstants.MAX_BIO_LENGTH) bio = it },
                    label = { Text("Tiểu sử (${bio.length}/${HtzkConstants.MAX_BIO_LENGTH})") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth().testTag("edit_profile_bio_input")
                )
                OutlinedTextField(
                    value = featuredNote,
                    onValueChange = { if (it.length <= HtzkConstants.MAX_NOTE_LENGTH) featuredNote = it },
                    label = { Text("Ghi chú nổi bật / Trạng thái ngắn") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Vai trò trong HTZK Team", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HtzkConstants.MEMBER_ROLES.forEach { role ->
                        FilterChip(
                            selected = selectedRole == role,
                            onClick = { selectedRole = role },
                            label = { Text(role, style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SectionLabel("Chi tiết giới thiệu (kiểu Facebook)")

                OutlinedTextField(
                    value = workplace,
                    onValueChange = { if (it.length <= HtzkConstants.MAX_WORKPLACE_LENGTH) workplace = it },
                    label = { Text("Nơi làm việc / Chức danh") },
                    placeholder = { Text("Ví dụ: Designer tại HTZK Team") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = education,
                    onValueChange = { if (it.length <= HtzkConstants.MAX_EDUCATION_LENGTH) education = it },
                    label = { Text("Học vấn") },
                    placeholder = { Text("Ví dụ: Đại học Bách Khoa") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = currentCity,
                    onValueChange = { if (it.length <= HtzkConstants.MAX_CITY_LENGTH) currentCity = it },
                    label = { Text("Tỉnh / Thành phố hiện tại") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = hometown,
                    onValueChange = { if (it.length <= HtzkConstants.MAX_CITY_LENGTH) hometown = it },
                    label = { Text("Quê quán") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Tình trạng mối quan hệ", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HtzkConstants.RELATIONSHIP_OPTIONS.forEach { option ->
                        FilterChip(
                            selected = relationship == option,
                            onClick = { relationship = option },
                            label = {
                                Text(
                                    text = option.ifBlank { "Không hiển thị" },
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SectionLabel("Liên hệ & Liên kết xã hội")

                OutlinedTextField(
                    value = phone,
                    onValueChange = { if (it.length <= HtzkConstants.MAX_PHONE_LENGTH) phone = it },
                    label = { Text("Số điện thoại công khai (tùy chọn)") },
                    supportingText = { Text("Cho phép thành viên gọi nhanh qua ứng dụng điện thoại.") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = birthday,
                    onValueChange = { if (it.length <= HtzkConstants.MAX_BIRTHDAY_LENGTH) birthday = it },
                    label = { Text("Ngày sinh") },
                    placeholder = { Text("Ví dụ: 15/08/2001") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = website,
                    onValueChange = { if (it.length <= HtzkConstants.MAX_URL_LENGTH) website = it },
                    label = { Text("Trang web (https://…)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = socialLinks,
                    onValueChange = { if (it.length <= HtzkConstants.MAX_SOCIAL_LENGTH) socialLinks = it },
                    label = { Text("Mạng xã hội khác (FB / GitHub / TikTok…)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SectionLabel("Sở thích (${hobbies.size}/${HtzkConstants.MAX_HOBBIES})")

                if (hobbies.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        hobbies.forEach { hobby ->
                            InputChip(
                                selected = true,
                                onClick = { hobbies.remove(hobby) },
                                label = { Text(hobby) },
                                trailingIcon = {
                                    Icon(Icons.Outlined.Close, contentDescription = "Bỏ $hobby", modifier = Modifier.size(16.dp))
                                }
                            )
                        }
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    HtzkConstants.SUGGESTED_HOBBIES
                        .filter { suggestion -> hobbies.none { it.equals(suggestion, ignoreCase = true) } }
                        .forEach { suggestion ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    if (hobbies.size < HtzkConstants.MAX_HOBBIES) {
                                        hobbies.add(suggestion)
                                    }
                                },
                                label = { Text("+ $suggestion", style = MaterialTheme.typography.labelMedium) }
                            )
                        }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = customHobby,
                        onValueChange = { if (it.length <= HtzkConstants.MAX_HOBBY_LENGTH) customHobby = it },
                        placeholder = { Text("Thêm sở thích khác…") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                val cleaned = customHobby.trim()
                                if (cleaned.isNotEmpty() && hobbies.size < HtzkConstants.MAX_HOBBIES &&
                                    hobbies.none { it.equals(cleaned, ignoreCase = true) }
                                ) {
                                    hobbies.add(cleaned)
                                    customHobby = ""
                                }
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.Add, contentDescription = "Thêm sở thích", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = {
                        val updated = initial.copy(
                            displayName = name.trim(),
                            handle = handle.trim(),
                            bio = bio.trim(),
                            role = selectedRole,
                            coverKey = selectedCoverKey,
                            workplace = workplace.trim(),
                            education = education.trim(),
                            currentCity = currentCity.trim(),
                            hometown = hometown.trim(),
                            relationship = relationship.trim(),
                            website = website.trim(),
                            socialLinks = socialLinks.trim(),
                            birthday = birthday.trim(),
                            phone = phone.trim(),
                            featuredNote = featuredNote.trim(),
                            hobbies = hobbies.toList()
                        )
                        onSave(updated, pendingAvatarData, pendingCoverData)
                    },
                    enabled = !isBusy && !isEncoding && name.trim().isNotEmpty(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Text(if (isBusy) "Đang lưu trang cá nhân…" else "Lưu tất cả thay đổi")
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold
    )
}
