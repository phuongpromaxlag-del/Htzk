package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ActivityNotification
import com.example.data.FollowingRecord
import com.example.data.MemberProfile
import com.example.data.PostComment
import com.example.data.SocialPost
import com.example.data.SocialRepository
import com.example.data.UiState
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class SocialViewModel(
    private val repository: SocialRepository,
    val currentUserId: String,
    currentUser: FirebaseUser?
) : ViewModel() {

    private val _selectedCategory = MutableStateFlow("Tất cả")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _activePostId = MutableStateFlow("")
    val activePostId: StateFlow<String> = _activePostId.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    init {
        if (currentUser != null) {
            viewModelScope.launch {
                repository.ensureUserInitialized(currentUser)
                    .onFailure { _feedbackMessage.value = "Không thể khởi tạo hồ sơ: ${it.localizedMessage ?: "Lỗi mạng"}" }
            }
        }
    }

    private fun <T> Flow<T>.asUiStateFlow(tag: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $tag", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Không thể tải dữ liệu."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val postsState: StateFlow<UiState<List<SocialPost>>> =
        repository.observePosts(currentUserId).asUiStateFlow("posts")

    val profilesState: StateFlow<UiState<List<MemberProfile>>> =
        repository.observeProfiles(currentUserId).asUiStateFlow("profiles")

    val myProfileState: StateFlow<UiState<MemberProfile?>> =
        repository.observeMyProfile(currentUserId).asUiStateFlow("myProfile")

    val likedPostIds: StateFlow<Set<String>> =
        repository.observeLikedPostIds(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(emptySet())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    val bookmarkedPostIds: StateFlow<Set<String>> =
        repository.observeBookmarkedPostIds(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(emptySet())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    val followingState: StateFlow<List<FollowingRecord>> =
        repository.observeFollowing(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val notificationsState: StateFlow<UiState<List<ActivityNotification>>> =
        repository.observeNotifications(currentUserId).asUiStateFlow("notifications")

    val activeCommentsState: StateFlow<UiState<List<PostComment>>> =
        _activePostId
            .flatMapLatest { postId ->
                if (postId.isBlank()) flowOf(emptyList())
                else repository.observeComments(currentUserId, postId)
            }
            .asUiStateFlow("comments")

    fun selectCategory(category: String) {
        _selectedCategory.value = category
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun openComments(postId: String) {
        _activePostId.value = postId
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun currentProfileOrFallback(): MemberProfile {
        val loaded = (myProfileState.value as? UiState.Success)?.data
        return loaded ?: MemberProfile(
            userId = currentUserId,
            displayName = "Thành viên HTZK",
            handle = "htzk_${currentUserId.take(6).lowercase()}",
            role = "Thành viên",
            coverKey = "hero"
        )
    }

    fun createPost(
        content: String,
        category: String,
        coverKey: String,
        mediaUrl: String,
        selectedTags: List<String>,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.createPost(
                author = currentProfileOrFallback(),
                content = content,
                category = category,
                coverKey = coverKey,
                mediaUrl = mediaUrl,
                selectedTags = selectedTags
            ).onSuccess {
                _feedbackMessage.value = "Đã đăng bài viết lên cộng đồng HTZK Team!"
                onSuccess()
            }.onFailure {
                _feedbackMessage.value = it.localizedMessage ?: "Không thể đăng bài viết."
            }
            _isBusy.value = false
        }
    }

    fun updatePost(
        postId: String,
        content: String,
        category: String,
        coverKey: String,
        mediaUrl: String,
        selectedTags: List<String>,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updatePost(
                postId = postId,
                content = content,
                category = category,
                coverKey = coverKey,
                mediaUrl = mediaUrl,
                selectedTags = selectedTags
            ).onSuccess {
                _feedbackMessage.value = "Đã cập nhật bài viết."
                onSuccess()
            }.onFailure {
                _feedbackMessage.value = it.localizedMessage ?: "Không thể cập nhật bài viết."
            }
            _isBusy.value = false
        }
    }

    fun deletePost(postId: String) {
        viewModelScope.launch {
            val currentCount = currentProfileOrFallback().postCount
            repository.deletePost(postId, currentCount)
                .onSuccess { _feedbackMessage.value = "Đã xóa bài viết." }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Không thể xóa bài viết." }
        }
    }

    fun toggleLike(post: SocialPost) {
        val alreadyLiked = likedPostIds.value.contains(post.id)
        viewModelScope.launch {
            repository.toggleLike(post, currentProfileOrFallback(), alreadyLiked)
                .onFailure { _feedbackMessage.value = "Không thể cập nhật lượt thích." }
        }
    }

    fun toggleBookmark(postId: String) {
        val alreadyBookmarked = bookmarkedPostIds.value.contains(postId)
        viewModelScope.launch {
            repository.toggleBookmark(postId, alreadyBookmarked)
                .onSuccess {
                    _feedbackMessage.value = if (alreadyBookmarked) "Đã bỏ lưu bài viết." else "Đã lưu bài viết."
                }
                .onFailure { _feedbackMessage.value = "Không thể cập nhật danh sách đã lưu." }
        }
    }

    fun addComment(post: SocialPost, text: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.addComment(post, currentProfileOrFallback(), text)
                .onSuccess { onSuccess() }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Không thể gửi bình luận." }
            _isBusy.value = false
        }
    }

    fun deleteComment(post: SocialPost, commentId: String) {
        viewModelScope.launch {
            repository.deleteComment(post, commentId)
                .onFailure { _feedbackMessage.value = "Không thể xóa bình luận." }
        }
    }

    fun toggleFollow(target: MemberProfile) {
        if (target.userId == currentUserId) return
        val currentlyFollowing = followingState.value.any { it.targetUserId == target.userId }
        viewModelScope.launch {
            repository.toggleFollow(target, currentProfileOrFallback(), currentlyFollowing)
                .onSuccess {
                    _feedbackMessage.value = if (currentlyFollowing) {
                        "Đã bỏ theo dõi ${target.displayName}."
                    } else {
                        "Đang theo dõi ${target.displayName}."
                    }
                }
                .onFailure { _feedbackMessage.value = "Không thể cập nhật theo dõi." }
        }
    }

    fun updateProfile(
        profile: MemberProfile,
        avatarData: String? = null,
        coverData: String? = null,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateProfile(
                displayName = profile.displayName,
                handle = profile.handle,
                bio = profile.bio,
                role = profile.role,
                coverKey = profile.coverKey,
                workplace = profile.workplace,
                education = profile.education,
                currentCity = profile.currentCity,
                hometown = profile.hometown,
                relationship = profile.relationship,
                website = profile.website,
                socialLinks = profile.socialLinks,
                birthday = profile.birthday,
                phone = profile.phone,
                featuredNote = profile.featuredNote,
                hobbies = profile.hobbies,
                avatarData = avatarData,
                coverData = coverData
            ).onSuccess {
                _feedbackMessage.value = "Đã lưu trang cá nhân HTZK Team."
                onSuccess()
            }.onFailure {
                _feedbackMessage.value = it.localizedMessage ?: "Không thể cập nhật hồ sơ."
            }
            _isBusy.value = false
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(notificationId)
        }
    }

    fun markAllNotificationsRead(notifications: List<ActivityNotification>) {
        val unreadIds = notifications.filter { !it.read }.map { it.id }
        if (unreadIds.isEmpty()) return
        viewModelScope.launch {
            repository.markAllNotificationsRead(unreadIds)
                .onSuccess { _feedbackMessage.value = "Đã đánh dấu tất cả là đã đọc." }
        }
    }

    private companion object {
        const val TAG = "HtzkSocialVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
