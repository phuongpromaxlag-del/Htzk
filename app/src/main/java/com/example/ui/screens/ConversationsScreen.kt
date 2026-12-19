package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CallRecord
import com.example.data.Conversation
import com.example.data.MemberProfile
import com.example.data.UiState
import com.example.ui.components.HtzkAvatar
import com.example.ui.components.HtzkEmptyState
import com.example.ui.components.formatRelativeTimeVi
import com.example.ui.i18n.tr
import com.example.ui.theme.HtzkCyan
import com.example.ui.theme.HtzkMint

@Composable
fun ConversationsScreen(
    currentUserId: String,
    conversationsState: UiState<List<Conversation>>,
    calls: List<CallRecord>,
    allProfiles: List<MemberProfile>,
    onOpenChat: (String) -> Unit,
    onStartCall: (MemberProfile, String) -> Unit,
    onOpenProfile: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    val normalized = searchQuery.trim().lowercase()

    val otherMembers = remember(allProfiles, currentUserId, normalized) {
        allProfiles
            .filter { it.userId != currentUserId }
            .filter {
                normalized.isEmpty() ||
                    it.displayName.lowercase().contains(normalized) ||
                    it.handle.lowercase().contains(normalized) ||
                    it.role.lowercase().contains(normalized)
            }
    }

    val profilesById = remember(allProfiles) { allProfiles.associateBy { it.userId } }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 96.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(
                    text = tr("Tin nhắn", "Messages"),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = tr(
                        "Nhắn tin, gọi điện, gửi ảnh và tệp trực tiếp cùng thành viên HTZK Team",
                        "Chat, call, and share photos or files with HTZK Team members"
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(tr("Tìm thành viên hoặc cuộc trò chuyện…", "Search members or conversations…")) },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Outlined.Close, contentDescription = tr("Xóa tìm kiếm", "Clear search"))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chat_search_input")
                )
            }
        }

        // Quick member strip to start new chat or call
        if (otherMembers.isNotEmpty()) {
            item {
                Column(modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)) {
                    Text(
                        text = "Bắt đầu nhanh (${otherMembers.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(otherMembers.take(20), key = { "quick_${it.userId}" }) { member ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .width(68.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onOpenChat(member.userId) }
                                    .padding(vertical = 4.dp)
                                    .testTag("quick_chat_member_${member.userId}")
                            ) {
                                Box {
                                    HtzkAvatar(
                                        displayName = member.displayName,
                                        avatarUrl = member.avatarUrl,
                                        avatarData = member.avatarData,
                                        size = 54.dp,
                                        showRing = true
                                    )
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.background)
                                            .padding(2.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(CircleShape)
                                                .background(HtzkMint)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = member.displayName.substringBefore(" "),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Conversations list
        item {
            Text(
                text = "Cuộc trò chuyện gần đây",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )
        }

        when (conversationsState) {
            is UiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            is UiState.Error -> {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Text(
                            text = "Không thể tải tin nhắn: ${conversationsState.message}",
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }

            is UiState.Success -> {
                val filtered = conversationsState.data.filter { conv ->
                    val name = conv.otherName(currentUserId).lowercase()
                    val handle = conv.otherHandle(currentUserId).lowercase()
                    normalized.isEmpty() || name.contains(normalized) || handle.contains(normalized)
                }

                if (filtered.isEmpty()) {
                    item {
                        HtzkEmptyState(
                            title = if (normalized.isEmpty()) "Chưa có cuộc trò chuyện nào" else "Không tìm thấy cuộc trò chuyện",
                            subtitle = "Chọn một thành viên ở danh sách phía trên để nhắn tin, gửi ảnh, gửi tệp hoặc gọi điện."
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { conv ->
                        val otherId = conv.otherUserId(currentUserId)
                        val member = profilesById[otherId]
                        val displayName = member?.displayName?.ifBlank { conv.otherName(currentUserId) }
                            ?: conv.otherName(currentUserId).ifBlank { "Thành viên HTZK" }
                        val avatarUrl = member?.avatarUrl?.ifBlank { conv.otherAvatar(currentUserId) }
                            ?: conv.otherAvatar(currentUserId)
                        val avatarData = member?.avatarData ?: ""
                        val handle = member?.handle ?: conv.otherHandle(currentUserId)

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onOpenChat(otherId) }
                                .testTag("conversation_item_${conv.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable { onOpenProfile(otherId) }
                                ) {
                                    HtzkAvatar(
                                        displayName = displayName,
                                        avatarUrl = avatarUrl,
                                        avatarData = avatarData,
                                        size = 48.dp,
                                        showRing = false
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = displayName,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = formatRelativeTimeVi(conv.updatedAt),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(Modifier.height(3.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        when (conv.lastMessageType) {
                                            "image" -> Icon(
                                                Icons.Outlined.Image,
                                                contentDescription = null,
                                                tint = HtzkCyan,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            "file" -> Icon(
                                                Icons.Outlined.AttachFile,
                                                contentDescription = null,
                                                tint = HtzkCyan,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            "call" -> Icon(
                                                Icons.Outlined.Call,
                                                contentDescription = null,
                                                tint = HtzkMint,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                        val prefix = if (conv.lastSenderId == currentUserId) "Bạn: " else ""
                                        Text(
                                            text = "$prefix${conv.lastMessageText}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                val targetMember = member ?: MemberProfile(
                                    userId = otherId,
                                    displayName = displayName,
                                    handle = handle,
                                    avatarUrl = avatarUrl
                                )
                                IconButton(
                                    onClick = { onStartCall(targetMember, "voice") },
                                    modifier = Modifier.testTag("conv_voice_call_$otherId")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Call,
                                        contentDescription = "Gọi thoại cho $displayName",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onStartCall(targetMember, "video") },
                                    modifier = Modifier.testTag("conv_video_call_$otherId")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Videocam,
                                        contentDescription = "Gọi video cho $displayName",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Recent call logs
        if (calls.isNotEmpty() && normalized.isEmpty()) {
            item {
                Text(
                    text = "Lịch sử cuộc gọi",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 6.dp)
                )
            }
            items(calls.take(6), key = { "call_hist_${it.id}" }) { call ->
                val otherId = call.otherId(currentUserId)
                val isCaller = call.callerId == currentUserId
                val statusLabel = when (call.status) {
                    "ringing" -> if (isCaller) "Đang đổ chuông…" else "Cuộc gọi đến"
                    "accepted" -> "Đang trò chuyện"
                    "declined" -> "Đã từ chối"
                    else -> if (call.durationSeconds > 0L) "Đã gọi • ${call.durationSeconds} giây" else "Cuộc gọi nhỡ / kết thúc"
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 3.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onOpenChat(otherId) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(
                                    if (call.status == "declined") MaterialTheme.colorScheme.errorContainer
                                    else MaterialTheme.colorScheme.primaryContainer
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (call.callType == "video") Icons.Outlined.Videocam else Icons.Outlined.Call,
                                contentDescription = null,
                                tint = if (call.status == "declined") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = call.otherName(currentUserId).ifBlank { "Thành viên HTZK" },
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${if (call.callType == "video") "Video" else "Thoại"} • $statusLabel",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = formatRelativeTimeVi(call.createdAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
