package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.HtzkConstants
import com.example.data.SocialPost
import com.example.ui.components.coverDrawableFor
import com.example.ui.components.coverLabelFor
import com.example.ui.theme.HtzkCyan

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ComposePostSheet(
    editingPost: SocialPost?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (
        content: String,
        category: String,
        coverKey: String,
        mediaUrl: String,
        selectedTags: List<String>
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var content by remember(editingPost) { mutableStateOf(editingPost?.content ?: "") }
    var category by remember(editingPost) { mutableStateOf(editingPost?.category ?: "Nổi bật") }
    var coverKey by remember(editingPost) { mutableStateOf(editingPost?.coverKey ?: "none") }
    var mediaUrl by remember(editingPost) { mutableStateOf(editingPost?.mediaUrl ?: "") }
    var selectedTags by remember(editingPost) { mutableStateOf(editingPost?.tags ?: listOf("HTZKTeam")) }
    var validationError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Sheet header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Đóng")
                    }
                    Text(
                        text = if (editingPost == null) "Tạo bài viết mới" else "Chỉnh sửa bài viết",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Button(
                    onClick = {
                        val trimmedContent = content.trim()
                        val trimmedUrl = mediaUrl.trim()
                        when {
                            trimmedContent.isEmpty() -> {
                                validationError = "Vui lòng nhập nội dung bài viết."
                            }
                            trimmedUrl.isNotEmpty() && !trimmedUrl.startsWith("https://") -> {
                                validationError = "Liên kết ảnh phải bắt đầu bằng https://"
                            }
                            else -> {
                                validationError = null
                                onSubmit(trimmedContent, category, coverKey, trimmedUrl, selectedTags)
                            }
                        }
                    },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = HtzkCyan,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("submit_post_button")
                ) {
                    Text(
                        text = if (isBusy) "Đang lưu…" else if (editingPost == null) "Đăng" else "Lưu",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (validationError != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = validationError ?: "",
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            // Content input
            OutlinedTextField(
                value = content,
                onValueChange = { if (it.length <= HtzkConstants.MAX_CONTENT_LENGTH) content = it },
                placeholder = { Text("Bạn muốn chia sẻ điều gì với HTZK Team hôm nay?") },
                minLines = 4,
                maxLines = 8,
                supportingText = {
                    Text("${content.length}/${HtzkConstants.MAX_CONTENT_LENGTH}")
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("compose_post_content_input")
            )

            // Category chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Danh mục", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HtzkConstants.POST_CATEGORIES.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) },
                            modifier = Modifier.testTag("compose_category_$cat")
                        )
                    }
                }
            }

            // HTZK visual backdrop picker
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Thẻ hình thương hiệu HTZK", style = MaterialTheme.typography.labelLarge)
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    items(HtzkConstants.COVER_KEYS) { key ->
                        val selected = coverKey == key
                        val drawableRes = coverDrawableFor(key)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) HtzkCyan else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .width(104.dp)
                                .height(68.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { coverKey = key }
                                .testTag("compose_cover_$key")
                        ) {
                            if (drawableRes != null) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    Image(
                                        painter = painterResource(id = drawableRes),
                                        contentDescription = coverLabelFor(key),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.background.copy(alpha = 0.72f),
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .padding(4.dp)
                                    ) {
                                        Text(
                                            text = coverLabelFor(key),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (selected) HtzkCyan else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            } else {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "Không ảnh",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) HtzkCyan else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Optional HTTPS image URL
            OutlinedTextField(
                value = mediaUrl,
                onValueChange = { if (it.length <= HtzkConstants.MAX_URL_LENGTH) mediaUrl = it },
                label = { Text("Liên kết ảnh HTTPS (tùy chọn)") },
                leadingIcon = { Icon(Icons.Outlined.Image, contentDescription = null) },
                placeholder = { Text("https://...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("compose_media_url_input")
            )

            // Hashtag selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Gắn hashtag", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    HtzkConstants.SUGGESTED_TAGS.forEach { tag ->
                        val active = selectedTags.any { it.equals(tag, ignoreCase = true) }
                        FilterChip(
                            selected = active,
                            onClick = {
                                selectedTags = if (active) {
                                    selectedTags.filterNot { it.equals(tag, ignoreCase = true) }
                                } else {
                                    (selectedTags + tag).take(HtzkConstants.MAX_TAGS)
                                }
                            },
                            label = { Text("#$tag") }
                        )
                    }
                }
            }
        }
    }
}
