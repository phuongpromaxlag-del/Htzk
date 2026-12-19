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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import com.example.ui.components.HtzkEmptyState
import com.example.ui.components.HtzkPostCard
import com.example.ui.components.HtzkRoleBadge
import com.example.ui.components.formatCompactCount
import com.example.ui.i18n.tr
import com.example.ui.theme.HtzkCoral
import com.example.ui.theme.HtzkCyan

@Composable
fun ExploreScreen(
    currentUserId: String,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    postsState: UiState<List<SocialPost>>,
    profilesState: UiState<List<MemberProfile>>,
    followingIds: Set<String>,
    likedPostIds: Set<String>,
    bookmarkedPostIds: Set<String>,
    onToggleFollow: (MemberProfile) -> Unit,
    onStartChat: (String) -> Unit,
    onOpenProfile: (String) -> Unit,
    onOpenPost: (SocialPost) -> Unit,
    onEditPost: (SocialPost) -> Unit,
    onDeletePost: (String) -> Unit,
    onToggleLike: (SocialPost) -> Unit,
    onToggleBookmark: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val allPosts = (postsState as? UiState.Success)?.data ?: emptyList()
    val allProfiles = (profilesState as? UiState.Success)?.data ?: emptyList()

    val totalLikes = remember(allPosts) { allPosts.sumOf { it.likeCount } }
    val normalizedQuery = searchQuery.trim().lowercase().removePrefix("#")

    val matchedProfiles = remember(allProfiles, normalizedQuery) {
        if (normalizedQuery.isEmpty()) allProfiles
        else allProfiles.filter {
            it.displayName.lowercase().contains(normalizedQuery) ||
                it.handle.lowercase().contains(normalizedQuery) ||
                it.role.lowercase().contains(normalizedQuery)
        }
    }

    val matchedPosts = remember(allPosts, normalizedQuery) {
        if (normalizedQuery.isEmpty()) allPosts.take(10)
        else allPosts.filter { post ->
            post.content.lowercase().contains(normalizedQuery) ||
                post.authorName.lowercase().contains(normalizedQuery) ||
                post.category.lowercase().contains(normalizedQuery) ||
                post.tags.any { it.lowercase().contains(normalizedQuery) }
        }
    }

    val trendingTags = remember(allPosts) {
        val dynamic = allPosts.flatMap { it.tags }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .map { it.key }
        (dynamic + HtzkConstants.SUGGESTED_TAGS).distinctBy { it.lowercase() }.take(8)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 96.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(
                    text = tr("Khám phá", "Explore"),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = tr(
                        "Tìm kiếm thành viên, chủ đề và sự kiện của HTZK Team",
                        "Discover HTZK Team members, topics, and events"
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("Tìm bài viết, #hashtag hoặc thành viên…") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Xóa từ khóa")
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
                        .testTag("explore_search_input")
                )
            }
        }

        // Community stats strip
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile("Thành viên", formatCompactCount(allProfiles.size.toLong()), HtzkCyan, Modifier.weight(1f))
                MetricTile("Bài viết", formatCompactCount(allPosts.size.toLong()), HtzkCoral, Modifier.weight(1f))
                MetricTile("Tương tác", formatCompactCount(totalLikes), MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
            }
        }

        // Featured HTZK Gear/Event card (only when not actively searching)
        if (normalizedQuery.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .height(136.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { onSearchQueryChange("SuKien") },
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Image(
                            painter = painterResource(id = R.drawable.img_htzk_event_1797613363460),
                            contentDescription = "Sự kiện và thử thách HTZK Team",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color(0x550D0F14), Color(0xE00D0F14))
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(16.dp)
                        ) {
                            Text(
                                text = "CHỦ ĐỀ NỔI BẬT",
                                style = MaterialTheme.typography.labelSmall,
                                color = HtzkCyan
                            )
                            Text(
                                text = "Setup góc làm việc & dự án HTZK",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }

        // Trending hashtags
        item {
            Column(modifier = Modifier.padding(top = 4.dp)) {
                Text(
                    text = "Hashtag thịnh hành",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(trendingTags) { tag ->
                        val active = normalizedQuery == tag.lowercase()
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSearchQueryChange(if (active) "" else tag) }
                                .testTag("trending_tag_$tag")
                        ) {
                            Text(
                                text = "#$tag",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
            }
        }

        // Member directory
        item {
            Text(
                text = "Thành viên cộng đồng (${matchedProfiles.size})",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 6.dp)
            )
        }

        if (matchedProfiles.isEmpty()) {
            item {
                Text(
                    text = "Chưa tìm thấy thành viên phù hợp.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        } else {
            items(matchedProfiles.take(12), key = { "member_${it.userId}" }) { member ->
                val isSelf = member.userId == currentUserId
                val isFollowing = followingIds.contains(member.userId)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onOpenProfile(member.userId) }
                        .testTag("explore_member_card_${member.userId}")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HtzkAvatar(
                            displayName = member.displayName,
                            avatarUrl = member.avatarUrl,
                            avatarData = member.avatarData,
                            size = 46.dp,
                            showRing = member.role != "Thành viên"
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = member.displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                HtzkRoleBadge(role = member.role)
                            }
                            Text(
                                text = "@${member.handle} • ${member.followerCount} người theo dõi",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (!isSelf) {
                            IconButton(
                                onClick = { onStartChat(member.userId) },
                                modifier = Modifier.testTag("explore_chat_button_${member.userId}")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.Chat,
                                    contentDescription = "Nhắn tin cho ${member.displayName}",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            if (isFollowing) {
                                OutlinedButton(
                                    onClick = { onToggleFollow(member) },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("follow_button_${member.userId}")
                                ) {
                                    Text("Đang theo dõi", style = MaterialTheme.typography.labelMedium)
                                }
                            } else {
                                Button(
                                    onClick = { onToggleFollow(member) },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    contentPadding = PaddingValues(horizontal = 14.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("follow_button_${member.userId}")
                                ) {
                                    Text("Theo dõi", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Matched posts
        item {
            Text(
                text = if (normalizedQuery.isEmpty()) "Bài viết mới nhất" else "Kết quả bài viết (${matchedPosts.size})",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 6.dp)
            )
        }

        if (matchedPosts.isEmpty()) {
            item {
                HtzkEmptyState(
                    title = "Không có bài viết phù hợp",
                    subtitle = "Hãy thử từ khóa khác hoặc bỏ bộ lọc hashtag."
                )
            }
        } else {
            items(matchedPosts, key = { "explore_post_${it.id}" }) { post ->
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

@Composable
private fun MetricTile(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = accent,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
