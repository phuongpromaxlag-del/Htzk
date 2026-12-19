package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FollowingRecord
import com.example.data.MemberProfile
import com.example.data.SocialPost
import com.example.data.UiState
import com.example.ui.components.HtzkAvatar
import com.example.ui.components.HtzkEmptyState
import com.example.ui.components.HtzkPostCard
import com.example.ui.components.HtzkRoleBadge
import com.example.ui.components.coverDrawableFor
import com.example.ui.components.formatCompactCount
import com.example.ui.i18n.tr
import com.example.ui.theme.HtzkCyan
import com.example.util.decodeBase64ToBitmap
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    currentUserId: String,
    targetUserId: String,
    isNestedRoute: Boolean,
    profile: MemberProfile?,
    postsState: UiState<List<SocialPost>>,
    allProfiles: List<MemberProfile>,
    likedPostIds: Set<String>,
    bookmarkedPostIds: Set<String>,
    followingList: List<FollowingRecord>,
    isBusy: Boolean,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onCreatePost: () -> Unit,
    onStartChat: (String) -> Unit,
    onStartCall: (MemberProfile, String) -> Unit,
    onUpdateProfile: (MemberProfile, String?, String?, () -> Unit) -> Unit,
    onToggleFollow: (MemberProfile) -> Unit,
    onOpenPost: (SocialPost) -> Unit,
    onEditPost: (SocialPost) -> Unit,
    onDeletePost: (String) -> Unit,
    onToggleLike: (SocialPost) -> Unit,
    onToggleBookmark: (String) -> Unit,
    onOpenProfile: (String) -> Unit,
    onShowFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (isNestedRoute) {
        BackHandler(onBack = onBack)
    }

    val context = LocalContext.current
    val isOwnProfile = targetUserId == currentUserId
    val fallbackName = tr("Thành viên HTZK", "HTZK Member")
    val loadingName = tr("Đang tải…", "Loading…")
    val displayProfile = profile ?: MemberProfile(
        userId = targetUserId,
        displayName = if (isOwnProfile) fallbackName else loadingName,
        handle = "htzk_${targetUserId.take(6).lowercase()}",
        bio = "",
        role = "Thành viên",
        coverKey = "hero"
    )
    val isFollowing = followingList.any { it.targetUserId == targetUserId }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showEditSheet by remember { mutableStateOf(false) }

    val allPosts = (postsState as? UiState.Success)?.data ?: emptyList()
    val userPosts = remember(allPosts, targetUserId) {
        allPosts.filter { it.authorId == targetUserId }
    }
    val savedPosts = remember(allPosts, bookmarkedPostIds) {
        allPosts.filter { bookmarkedPostIds.contains(it.id) }
    }

    val postsTabLabel = tr("Bài viết (${userPosts.size})", "Posts (${userPosts.size})")
    val aboutTabLabel = tr("Giới thiệu", "About")
    val savedTabLabel = tr("Đã lưu (${savedPosts.size})", "Saved (${savedPosts.size})")
    val followingTabLabel = tr("Theo dõi (${followingList.size})", "Following (${followingList.size})")
    val tabTitles = if (isOwnProfile) {
        listOf(postsTabLabel, aboutTabLabel, savedTabLabel, followingTabLabel)
    } else {
        listOf(postsTabLabel, aboutTabLabel)
    }

    val coverBitmap = remember(displayProfile.coverData) {
        if (displayProfile.coverData.isNotBlank()) decodeBase64ToBitmap(displayProfile.coverData) else null
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 96.dp)
    ) {
        // Facebook-style cover + overlapping avatar
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(172.dp)
                        .clickable(enabled = isOwnProfile) { showEditSheet = true }
                ) {
                    if (coverBitmap != null) {
                        Image(
                            bitmap = coverBitmap.asImageBitmap(),
                            contentDescription = "Ảnh bìa của ${displayProfile.displayName}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        val coverRes = coverDrawableFor(displayProfile.coverKey) ?: R.drawable.img_htzk_hero_1797613363728
                        Image(
                            painter = painterResource(id = coverRes),
                            contentDescription = "Ảnh bìa của ${displayProfile.displayName}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Black.copy(alpha = 0.22f), Color.Black.copy(alpha = 0.45f))
                                )
                            )
                    )
                    if (isNestedRoute) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(8.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.5f))
                                .testTag("profile_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Quay lại",
                                tint = Color.White
                            )
                        }
                    } else if (isOwnProfile) {
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.5f))
                                .testTag("profile_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = tr("Cài đặt", "Settings"),
                                tint = Color.White
                            )
                        }
                    }

                    if (isOwnProfile) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(10.dp)
                                .size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Outlined.CameraAlt,
                                    contentDescription = "Đổi ảnh bìa",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                // Overlapping avatar + camera badge
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(104.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.background)
                            .padding(4.dp)
                            .clickable(enabled = isOwnProfile) { showEditSheet = true }
                    ) {
                        HtzkAvatar(
                            displayName = displayProfile.displayName,
                            avatarUrl = displayProfile.avatarUrl,
                            avatarData = displayProfile.avatarData,
                            size = 96.dp,
                            showRing = true
                        )
                    }
                    if (isOwnProfile) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(2.dp, MaterialTheme.colorScheme.background),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(34.dp)
                                .clickable { showEditSheet = true }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Outlined.CameraAlt,
                                    contentDescription = "Đổi ảnh đại diện",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                // Featured note bubble (FB/Messenger style)
                if (displayProfile.featuredNote.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 132.dp, end = 16.dp, bottom = 10.dp)
                    ) {
                        Text(
                            text = "“${displayProfile.featuredNote}”",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Identity + bio + FB-style action buttons
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = displayProfile.displayName,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (displayProfile.role != "Thành viên") {
                        Icon(
                            imageVector = Icons.Filled.Verified,
                            contentDescription = "Thành viên nòng cốt HTZK",
                            tint = HtzkCyan,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    HtzkRoleBadge(role = displayProfile.role)
                }
                Text(
                    text = "@${displayProfile.handle}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )

                if (displayProfile.bio.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = displayProfile.bio,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(Modifier.height(12.dp))

                // FB-style primary action row
                if (isOwnProfile) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onCreatePost,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("profile_create_post_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(tr("Đăng bài", "Post"), maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { showEditSheet = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1.35f)
                                .height(48.dp)
                                .testTag("edit_profile_button")
                        ) {
                            Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(tr("Chỉnh sửa hồ sơ", "Edit profile"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onStartChat(displayProfile.userId) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1.1f)
                                .height(48.dp)
                                .testTag("profile_message_button")
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(tr("Nhắn tin", "Message"))
                        }
                        OutlinedButton(
                            onClick = { onStartCall(displayProfile, "voice") },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("profile_call_button")
                        ) {
                            Icon(Icons.Outlined.Call, contentDescription = tr("Gọi điện", "Call"), modifier = Modifier.size(18.dp))
                        }
                        OutlinedButton(
                            onClick = { onToggleFollow(displayProfile) },
                            shape = RoundedCornerShape(12.dp),
                            colors = if (!isFollowing) {
                                ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary)
                            } else {
                                ButtonDefaults.outlinedButtonColors()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("profile_follow_button")
                        ) {
                            Text(if (isFollowing) tr("Đang theo dõi", "Following") else tr("Theo dõi", "Follow"), maxLines = 1)
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Stats bar
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        ProfileStat(tr("Bài viết", "Posts"), formatCompactCount(userPosts.size.toLong()))
                        ProfileStat(tr("Người theo dõi", "Followers"), formatCompactCount(displayProfile.followerCount))
                        ProfileStat(tr("Đang theo dõi", "Following"), formatCompactCount(displayProfile.followingCount))
                    }
                }
            }
        }

        // Sub-tabs
        item {
            ScrollableTabRow(
                selectedTabIndex = selectedTab.coerceIn(0, tabTitles.lastIndex),
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.primary,
                edgePadding = 12.dp,
                indicator = { tabPositions ->
                    val idx = selectedTab.coerceIn(0, tabPositions.lastIndex)
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[idx]),
                        color = MaterialTheme.colorScheme.primary
                    )
                },
                modifier = Modifier.padding(top = 4.dp)
            ) {
                tabTitles.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1
                            )
                        },
                        modifier = Modifier.testTag("profile_tab_$index")
                    )
                }
            }
        }

        // Tab content
        when (selectedTab) {
            0 -> {
                // Quick FB-style Intro preview card at top of Posts tab
                item {
                    ProfileIntroCard(
                        profile = displayProfile,
                        isOwnProfile = isOwnProfile,
                        compact = true,
                        onEditClick = { showEditSheet = true },
                        onOpenWebsite = { url ->
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                                .onFailure { onShowFeedback("Không mở được liên kết.") }
                        },
                        onDialPhone = { phone ->
                            val clean = phone.filter { it.isDigit() || it == '+' }
                            if (clean.isNotBlank()) {
                                runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean"))) }
                                    .onFailure { onShowFeedback("Không mở được trình gọi điện.") }
                            }
                        },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }

                if (userPosts.isEmpty()) {
                    item {
                        HtzkEmptyState(
                            title = "Chưa có bài viết nào",
                            subtitle = if (isOwnProfile) "Chia sẻ câu chuyện đầu tiên của bạn với HTZK Team!" else "Thành viên này chưa đăng bài viết nào."
                        )
                    }
                } else {
                    items(userPosts, key = { "profile_post_${it.id}" }) { post ->
                        HtzkPostCard(
                            post = post,
                            isLiked = likedPostIds.contains(post.id),
                            isBookmarked = bookmarkedPostIds.contains(post.id),
                            isOwnPost = post.authorId == currentUserId,
                            onAuthorClick = {},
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

            1 -> {
                item {
                    ProfileIntroCard(
                        profile = displayProfile,
                        isOwnProfile = isOwnProfile,
                        compact = false,
                        onEditClick = { showEditSheet = true },
                        onOpenWebsite = { url ->
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                                .onFailure { onShowFeedback("Không mở được liên kết.") }
                        },
                        onDialPhone = { phone ->
                            val clean = phone.filter { it.isDigit() || it == '+' }
                            if (clean.isNotBlank()) {
                                runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean"))) }
                                    .onFailure { onShowFeedback("Không mở được trình gọi điện.") }
                            }
                        },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    )
                }
            }

            2 -> {
                if (savedPosts.isEmpty()) {
                    item {
                        HtzkEmptyState(
                            title = "Chưa có bài viết đã lưu",
                            subtitle = "Nhấn biểu tượng dấu trang trên bất kỳ bài viết nào để lưu lại xem sau."
                        )
                    }
                } else {
                    items(savedPosts, key = { "saved_post_${it.id}" }) { post ->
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

            3 -> {
                if (followingList.isEmpty()) {
                    item {
                        HtzkEmptyState(
                            title = "Chưa theo dõi ai",
                            subtitle = "Khám phá các thành viên HTZK Team và nhấn Theo dõi để kết nối!"
                        )
                    }
                } else {
                    items(followingList, key = { "following_${it.targetUserId}" }) { record ->
                        val member = allProfiles.firstOrNull { it.userId == record.targetUserId }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onOpenProfile(record.targetUserId) }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                HtzkAvatar(
                                    displayName = member?.displayName ?: record.targetName,
                                    avatarUrl = member?.avatarUrl ?: "",
                                    avatarData = member?.avatarData ?: "",
                                    size = 44.dp,
                                    showRing = true
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = member?.displayName ?: record.targetName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "@${member?.handle ?: record.targetHandle}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (member != null) {
                                    OutlinedButton(
                                        onClick = { onToggleFollow(member) },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text("Bỏ theo dõi", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditSheet) {
        EditProfileSheet(
            initial = displayProfile,
            isBusy = isBusy,
            onDismiss = { showEditSheet = false },
            onSave = { updated, avatarData, coverData ->
                onUpdateProfile(updated, avatarData, coverData) {
                    showEditSheet = false
                }
            },
            onShowFeedback = onShowFeedback
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileIntroCard(
    profile: MemberProfile,
    isOwnProfile: Boolean,
    compact: Boolean,
    onEditClick: () -> Unit,
    onOpenWebsite: (String) -> Unit,
    onDialPhone: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val joinedLabel = remember(profile.createdAt) {
        val date = profile.createdAt?.toDate()
        if (date != null) {
            "Tham gia ${SimpleDateFormat("MM/yyyy", Locale("vi", "VN")).format(date)}"
        } else {
            "Thành viên HTZK Team"
        }
    }

    val hasDetails = profile.workplace.isNotBlank() ||
        profile.education.isNotBlank() ||
        profile.currentCity.isNotBlank() ||
        profile.hometown.isNotBlank() ||
        profile.relationship.isNotBlank() ||
        profile.website.isNotBlank() ||
        profile.socialLinks.isNotBlank() ||
        profile.birthday.isNotBlank() ||
        profile.phone.isNotBlank() ||
        profile.hobbies.isNotEmpty()

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Giới thiệu",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (isOwnProfile) {
                    OutlinedButton(
                        onClick = onEditClick,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Cập nhật", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            if (profile.workplace.isNotBlank()) {
                IntroRow(Icons.Outlined.WorkOutline, "Làm việc tại ${profile.workplace}")
            }
            if (profile.education.isNotBlank()) {
                IntroRow(Icons.Outlined.School, "Học tại ${profile.education}")
            }
            if (profile.currentCity.isNotBlank()) {
                IntroRow(Icons.Outlined.Home, "Sống tại ${profile.currentCity}")
            }
            if (profile.hometown.isNotBlank()) {
                IntroRow(Icons.Outlined.LocationOn, "Đến từ ${profile.hometown}")
            }
            if (profile.relationship.isNotBlank()) {
                IntroRow(Icons.Outlined.FavoriteBorder, profile.relationship)
            }
            if (!compact || profile.birthday.isNotBlank()) {
                if (profile.birthday.isNotBlank()) {
                    IntroRow(Icons.Outlined.Cake, "Sinh nhật: ${profile.birthday}")
                }
            }
            if (profile.phone.isNotBlank()) {
                IntroRow(
                    icon = Icons.Outlined.Phone,
                    text = profile.phone,
                    highlight = true,
                    onClick = { onDialPhone(profile.phone) }
                )
            }
            if (profile.website.startsWith("https://")) {
                IntroRow(
                    icon = Icons.Outlined.Language,
                    text = profile.website,
                    highlight = true,
                    onClick = { onOpenWebsite(profile.website) }
                )
            }
            if (profile.socialLinks.isNotBlank()) {
                IntroRow(Icons.Outlined.Share, profile.socialLinks)
            }
            IntroRow(Icons.Outlined.Schedule, joinedLabel)

            if (profile.hobbies.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    text = "Sở thích",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    profile.hobbies.forEach { hobby ->
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = hobby,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            if (!hasDetails && isOwnProfile) {
                Text(
                    text = "Thêm nơi làm việc, học vấn, quê quán, sở thích và ảnh bìa để trang cá nhân chi tiết hơn.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun IntroRow(
    icon: ImageVector,
    text: String,
    highlight: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick)
                else Modifier
            )
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ProfileStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
