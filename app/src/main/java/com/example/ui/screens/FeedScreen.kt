package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.HtzkConstants
import com.example.data.MemberProfile
import com.example.data.SocialPost
import com.example.data.UiState
import com.example.ui.components.HtzkAvatar
import com.example.ui.components.HtzkBrandHeaderLogo
import com.example.ui.components.HtzkEmptyState
import com.example.ui.components.HtzkPostCard
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.categoryDisplayLabel
import com.example.ui.i18n.tr
import com.example.ui.theme.HtzkCoral
import com.example.ui.theme.HtzkCyan

@Composable
fun FeedScreen(
    currentUserId: String,
    postsState: UiState<List<SocialPost>>,
    profilesState: UiState<List<MemberProfile>>,
    likedPostIds: Set<String>,
    bookmarkedPostIds: Set<String>,
    selectedCategory: String,
    unreadNotificationCount: Int,
    onOpenSettings: () -> Unit,
    onSelectCategory: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenNotifications: () -> Unit,
    onCreatePost: () -> Unit,
    onOpenPost: (SocialPost) -> Unit,
    onEditPost: (SocialPost) -> Unit,
    onDeletePost: (String) -> Unit,
    onToggleLike: (SocialPost) -> Unit,
    onToggleBookmark: (String) -> Unit,
    onOpenProfile: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val categories = remember { listOf("Tất cả") + HtzkConstants.POST_CATEGORIES }
    val profiles = (profilesState as? UiState.Success)?.data ?: emptyList()
    val currentLang = LocalAppLanguage.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 96.dp)
    ) {
        // Branded top header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                HtzkBrandHeaderLogo()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onOpenSearch,
                        modifier = Modifier.testTag("feed_search_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = tr("Tìm kiếm", "Search"),
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Box {
                        IconButton(
                            onClick = onOpenNotifications,
                            modifier = Modifier.testTag("feed_notifications_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Notifications,
                                contentDescription = tr("Thông báo", "Notifications"),
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        if (unreadNotificationCount > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = (-10).dp, y = 10.dp)
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(HtzkCoral)
                            )
                        }
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("feed_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = tr("Cài đặt", "Settings"),
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }
        }

        // Featured HTZK Team Spotlight Banner
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .height(148.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .clickable(onClick = onCreatePost)
                    .testTag("feed_spotlight_banner"),
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_htzk_spotlight_1797613365388),
                        contentDescription = "HTZK Team Studio Spotlight",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    0f to Color(0xE60D0F14),
                                    0.65f to Color(0x990D0F14),
                                    1f to Color(0x400D0F14)
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = HtzkCyan.copy(alpha = 0.2f),
                            border = BorderStroke(0.5.dp, HtzkCyan)
                        ) {
                            Text(
                                text = "HTZK HUB • LIVE",
                                style = MaterialTheme.typography.labelSmall,
                                color = HtzkCyan,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tr("Chia sẻ cùng Squad", "Share with the Squad"),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = Color.White
                                )
                                Text(
                                    text = tr(
                                        "Cập nhật dự án, ý tưởng và khoảnh khắc hôm nay.",
                                        "Share projects, ideas, and moments today."
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.8f),
                                    maxLines = 2
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Button(
                                onClick = onCreatePost,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = HtzkCyan,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text(tr("Đăng bài", "Post"), style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }

        // Squad member avatar strip
        if (profiles.isNotEmpty()) {
            item {
                Column(modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)) {
                    Text(
                        text = tr("Thành viên HTZK Team", "HTZK Team Members"),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(profiles.take(15), key = { it.userId }) { member ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .width(64.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onOpenProfile(member.userId) }
                                    .padding(vertical = 4.dp)
                                    .testTag("story_member_${member.userId}")
                            ) {
                                HtzkAvatar(
                                    displayName = member.displayName,
                                    avatarUrl = member.avatarUrl,
                                    avatarData = member.avatarData,
                                    size = 54.dp,
                                    showRing = true
                                )
                                Spacer(Modifier.height(5.dp))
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

        // Category filter chips
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(categories) { category ->
                    val selected = category == selectedCategory
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectCategory(category) },
                        label = {
                            Text(
                                text = categoryDisplayLabel(category, currentLang),
                                style = MaterialTheme.typography.labelLarge
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = MaterialTheme.colorScheme.outline,
                            selectedBorderColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("category_chip_$category")
                    )
                }
            }
        }

        // Posts stream
        when (postsState) {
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
                            text = tr("Không thể tải bảng tin: ${postsState.message}", "Unable to load feed: ${postsState.message}"),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }

            is UiState.Success -> {
                val filtered = if (selectedCategory == "Tất cả") {
                    postsState.data
                } else {
                    postsState.data.filter { it.category == selectedCategory }
                }

                if (filtered.isEmpty()) {
                    val catDisplay = categoryDisplayLabel(selectedCategory, currentLang)
                    item {
                        HtzkEmptyState(
                            title = if (selectedCategory == "Tất cả") {
                                tr("Chưa có bài viết nào", "No posts yet")
                            } else {
                                tr("Chưa có bài viết mục $catDisplay", "No posts in $catDisplay yet")
                            },
                            subtitle = tr(
                                "Hãy là người đầu tiên chia sẻ câu chuyện, dự án hoặc ý tưởng cùng HTZK Team!",
                                "Be the first to share a story, project, or idea with HTZK Team!"
                            ),
                            actionLabel = tr("Tạo bài viết đầu tiên", "Create first post"),
                            onActionClick = onCreatePost
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { post ->
                        HtzkPostCard(
                            post = post,
                            isLiked = likedPostIds.contains(post.id),
                            isBookmarked = bookmarkedPostIds.contains(post.id),
                            isOwnPost = post.authorId == currentUserId,
                            onAuthorClick = { onOpenProfile(post.authorId) },
                            onPostClick = { onOpenPost(post) },
                            onLikeClick = { onToggleLike(post) },
                            onCommentClick = { onOpenPost(post) },
                            onBookmarkClick = { onToggleBookmark(post.id) },
                            onEditClick = { onEditPost(post) },
                            onDeleteClick = { onDeletePost(post.id) },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}
