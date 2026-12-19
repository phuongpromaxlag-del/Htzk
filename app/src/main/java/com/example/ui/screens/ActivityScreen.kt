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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.data.ActivityNotification
import com.example.data.UiState
import com.example.ui.components.HtzkEmptyState
import com.example.ui.components.formatRelativeTimeVi
import com.example.ui.i18n.tr
import com.example.ui.theme.HtzkCoral
import com.example.ui.theme.HtzkCyan
import com.example.ui.theme.HtzkMint

@Composable
fun ActivityScreen(
    notificationsState: UiState<List<ActivityNotification>>,
    onMarkRead: (String) -> Unit,
    onMarkAllRead: (List<ActivityNotification>) -> Unit,
    onOpenPostId: (String) -> Unit,
    onOpenActorProfile: (String) -> Unit,
    onOpenChat: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var unreadOnly by remember { mutableStateOf(false) }

    val notifications = (notificationsState as? UiState.Success)?.data ?: emptyList()
    val unreadCount = notifications.count { !it.read }
    val visibleList = if (unreadOnly) notifications.filter { !it.read } else notifications

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 96.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = tr("Thông báo", "Notifications"),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = if (unreadCount > 0) {
                            tr("$unreadCount thông báo chưa đọc", "$unreadCount unread notifications")
                        } else {
                            tr("Bạn đã xem hết thông báo", "You're all caught up")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (unreadCount > 0) {
                    TextButton(
                        onClick = { onMarkAllRead(notifications) },
                        modifier = Modifier.testTag("mark_all_read_button")
                    ) {
                        Icon(Icons.Outlined.DoneAll, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(tr("Đọc tất cả", "Mark all"))
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = !unreadOnly,
                    onClick = { unreadOnly = false },
                    label = { Text(tr("Tất cả (${notifications.size})", "All (${notifications.size})")) },
                    modifier = Modifier.testTag("notif_filter_all")
                )
                FilterChip(
                    selected = unreadOnly,
                    onClick = { unreadOnly = true },
                    label = { Text(tr("Chưa đọc ($unreadCount)", "Unread ($unreadCount)")) },
                    modifier = Modifier.testTag("notif_filter_unread")
                )
            }
        }

        when (notificationsState) {
            is UiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 64.dp),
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
                            text = "Không thể tải thông báo: ${notificationsState.message}",
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }

            is UiState.Success -> {
                if (visibleList.isEmpty()) {
                    item {
                        HtzkEmptyState(
                            title = if (unreadOnly) "Không còn thông báo chưa đọc" else "Chưa có hoạt động nào",
                            subtitle = "Khi thành viên thích, bình luận hoặc theo dõi bạn, thông báo sẽ xuất hiện tại đây."
                        )
                    }
                } else {
                    items(visibleList, key = { it.id }) { notif ->
                        NotificationRow(
                            notification = notif,
                            onClick = {
                                if (!notif.read) onMarkRead(notif.id)
                                when {
                                    notif.type == "message" || notif.type == "call" -> onOpenChat(notif.actorId)
                                    notif.targetPostId.isNotBlank() -> onOpenPostId(notif.targetPostId)
                                    notif.type == "follow" -> onOpenActorProfile(notif.actorId)
                                }
                            },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationRow(
    notification: ActivityNotification,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (icon, tint) = when (notification.type) {
        "like" -> Icons.Outlined.FavoriteBorder to HtzkCoral
        "comment" -> Icons.Outlined.ChatBubbleOutline to HtzkCyan
        "follow" -> Icons.Outlined.PersonAdd to HtzkMint
        "message" -> Icons.AutoMirrored.Outlined.Chat to HtzkCyan
        "call" -> Icons.Outlined.Call to HtzkMint
        else -> Icons.Outlined.AutoAwesome to HtzkCyan
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("notification_item_${notification.id}"),
        shape = RoundedCornerShape(16.dp),
        color = if (notification.read) {
            MaterialTheme.colorScheme.surface
        } else {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (notification.read) {
                MaterialTheme.colorScheme.outlineVariant
            } else {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            }
        )
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = notification.type,
                    tint = tint,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                            append(notification.actorName)
                        }
                        append(" ")
                        append(notification.message)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = formatRelativeTimeVi(notification.createdAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!notification.read) {
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(HtzkCyan)
                )
            }
        }
    }
}
