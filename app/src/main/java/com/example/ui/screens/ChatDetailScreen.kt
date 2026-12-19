package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PhoneForwarded
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.ChatMessage
import com.example.data.HtzkConstants
import com.example.data.MemberProfile
import com.example.data.UiState
import com.example.ui.components.HtzkAvatar
import com.example.ui.components.formatRelativeTimeVi
import com.example.ui.theme.HtzkCyan
import com.example.ui.theme.HtzkMint
import com.example.util.decodeBase64ToBitmap
import com.example.util.encodeFileToBase64
import com.example.util.encodeImageToBase64
import com.example.util.writeBase64ToUri
import kotlinx.coroutines.launch

@Composable
fun ChatDetailScreen(
    currentUserId: String,
    myProfile: MemberProfile,
    otherProfile: MemberProfile,
    conversationId: String,
    messagesState: UiState<List<ChatMessage>>,
    isSending: Boolean,
    onBack: () -> Unit,
    onOpenProfile: (String) -> Unit,
    onStartCall: (MemberProfile, String) -> Unit,
    onSendMessage: (
        type: String,
        text: String,
        attachmentUrl: String,
        attachmentName: String,
        attachmentSize: String,
        attachmentMime: String,
        attachmentData: String,
        onSuccess: () -> Unit
    ) -> Unit,
    onDeleteMessage: (String, String) -> Unit,
    onShowFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var messageText by remember { mutableStateOf("") }
    var isProcessingMedia by remember { mutableStateOf(false) }
    var previewImageMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var showLinkDialog by remember { mutableStateOf(false) }
    var messageToSave by remember { mutableStateOf<ChatMessage?>(null) }
    var messageToDelete by remember { mutableStateOf<ChatMessage?>(null) }

    val messages = (messagesState as? UiState.Success)?.data ?: emptyList()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    // Zero-permission Photo Picker for sending images
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isProcessingMedia = true
            encodeImageToBase64(
                context = context,
                uri = uri,
                maxDimension = 720,
                maxBase64Chars = HtzkConstants.MAX_ATTACHMENT_BASE64_CHARS - 20_000
            ).onSuccess { encoded ->
                onSendMessage(
                    "image",
                    "Đã gửi một hình ảnh",
                    "",
                    encoded.displayName,
                    encoded.sizeLabel,
                    "image/jpeg",
                    encoded.base64
                ) {}
            }.onFailure {
                onShowFeedback(it.localizedMessage ?: "Không thể gửi ảnh này.")
            }
            isProcessingMedia = false
        }
    }

    // Zero-permission SAF OpenDocument for sending small files (<= 175KB directly)
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isProcessingMedia = true
            encodeFileToBase64(
                context = context,
                uri = uri,
                maxRawBytes = 175_000
            ).onSuccess { encoded ->
                onSendMessage(
                    "file",
                    "Đã gửi tệp: ${encoded.displayName}",
                    "",
                    encoded.displayName,
                    encoded.sizeLabel,
                    encoded.mimeType,
                    encoded.base64
                ) {}
            }.onFailure {
                onShowFeedback(it.localizedMessage ?: "Không thể đọc tệp đã chọn.")
            }
            isProcessingMedia = false
        }
    }

    // Zero-permission SAF CreateDocument for saving received files
    val saveFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { targetUri: Uri? ->
        val pending = messageToSave
        messageToSave = null
        if (targetUri == null || pending == null || pending.attachmentData.isBlank()) return@rememberLauncherForActivityResult
        scope.launch {
            writeBase64ToUri(context, targetUri, pending.attachmentData)
                .onSuccess { onShowFeedback("Đã lưu tệp ${pending.attachmentName}") }
                .onFailure { onShowFeedback("Không thể lưu tệp xuống máy.") }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Top chat header
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("chat_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Quay lại",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onOpenProfile(otherProfile.userId) }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HtzkAvatar(
                            displayName = otherProfile.displayName,
                            avatarUrl = otherProfile.avatarUrl,
                            avatarData = otherProfile.avatarData,
                            size = 40.dp,
                            showRing = otherProfile.role != "Thành viên"
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = otherProfile.displayName.ifBlank { "Thành viên HTZK" },
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${otherProfile.role} • @${otherProfile.handle}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Real ACTION_DIAL button when the member shared a phone number
                    if (otherProfile.phone.isNotBlank()) {
                        IconButton(
                            onClick = {
                                val cleanPhone = otherProfile.phone.filter { it.isDigit() || it == '+' }
                                if (cleanPhone.isNotBlank()) {
                                    val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleanPhone"))
                                    runCatching { context.startActivity(dialIntent) }
                                        .onFailure { onShowFeedback("Không mở được ứng dụng gọi điện.") }
                                }
                            },
                            modifier = Modifier.testTag("chat_dial_phone_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PhoneForwarded,
                                contentDescription = "Gọi qua số điện thoại",
                                tint = HtzkMint
                            )
                        }
                    }

                    IconButton(
                        onClick = { onStartCall(otherProfile, "voice") },
                        modifier = Modifier.testTag("chat_voice_call_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Call,
                            contentDescription = "Gọi thoại HTZK",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = { onStartCall(otherProfile, "video") },
                        modifier = Modifier.testTag("chat_video_call_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Videocam,
                            contentDescription = "Gọi video HTZK",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }

        // Messages stream
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (messagesState) {
                is UiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }

                is UiState.Error -> {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Không thể tải tin nhắn: ${messagesState.message}",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                is UiState.Success -> {
                    if (messages.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize().padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                HtzkAvatar(
                                    displayName = otherProfile.displayName,
                                    avatarUrl = otherProfile.avatarUrl,
                                    avatarData = otherProfile.avatarData,
                                    size = 72.dp,
                                    showRing = true
                                )
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = "Bắt đầu trò chuyện với ${otherProfile.displayName}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Gửi tin nhắn, hình ảnh, tệp (≤ 175 KB trực tiếp hoặc liên kết HTTPS) hay gọi điện ngay.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(messages, key = { it.id }) { msg ->
                                ChatMessageBubble(
                                    message = msg,
                                    isMine = msg.senderId == currentUserId,
                                    onPreviewImage = { previewImageMessage = msg },
                                    onDownloadFile = {
                                        if (msg.attachmentData.isNotBlank()) {
                                            messageToSave = msg
                                            saveFileLauncher.launch(msg.attachmentName.ifBlank { "htzk_file" })
                                        } else if (msg.attachmentUrl.startsWith("https://")) {
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(msg.attachmentUrl)))
                                            }.onFailure { onShowFeedback("Không mở được liên kết.") }
                                        }
                                    },
                                    onDeleteClick = {
                                        if (msg.senderId == currentUserId) {
                                            messageToDelete = msg
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            if (isProcessingMedia) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text("Đang chuẩn bị ảnh/tệp…", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        // Composer bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = messageText,
                        onValueChange = { if (it.length <= HtzkConstants.MAX_MESSAGE_LENGTH) messageText = it },
                        placeholder = { Text("Nhắn tin…") },
                        maxLines = 4,
                        shape = RoundedCornerShape(22.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_message_input")
                    )
                    Spacer(Modifier.width(6.dp))
                    IconButton(
                        onClick = {
                            val clean = messageText.trim()
                            if (clean.isNotEmpty()) {
                                onSendMessage("text", clean, "", "", "", "", "") {
                                    messageText = ""
                                }
                            }
                        },
                        enabled = !isSending && messageText.trim().isNotEmpty(),
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                if (messageText.trim().isNotEmpty()) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceContainerHigh
                            )
                            .testTag("chat_send_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Gửi tin nhắn",
                            tint = if (messageText.trim().isNotEmpty()) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 8.dp, end = 8.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !isProcessingMedia && !isSending,
                        modifier = Modifier.testTag("chat_pick_image_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Image,
                            contentDescription = "Gửi hình ảnh",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    IconButton(
                        onClick = { filePickerLauncher.launch(arrayOf("*/*")) },
                        enabled = !isProcessingMedia && !isSending,
                        modifier = Modifier.testTag("chat_pick_file_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AttachFile,
                            contentDescription = "Gửi tệp đính kèm",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    IconButton(
                        onClick = { showLinkDialog = true },
                        enabled = !isProcessingMedia && !isSending,
                        modifier = Modifier.testTag("chat_attach_link_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Link,
                            contentDescription = "Gửi liên kết tệp HTTPS",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "Ảnh • Tệp ≤175 KB • HTTPS",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    // Full-screen image preview dialog
    val preview = previewImageMessage
    if (preview != null) {
        Dialog(
            onDismissRequest = { previewImageMessage = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.94f))
                    .clickable { previewImageMessage = null }
            ) {
                val bitmap = remember(preview.attachmentData) { decodeBase64ToBitmap(preview.attachmentData) }
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = preview.attachmentName.ifBlank { "Ảnh xem trước" },
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().padding(16.dp)
                    )
                } else if (preview.attachmentUrl.startsWith("https://")) {
                    AsyncImage(
                        model = preview.attachmentUrl,
                        contentDescription = preview.attachmentName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().padding(16.dp)
                    )
                }
                IconButton(
                    onClick = { previewImageMessage = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.6f))
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = "Đóng ảnh", tint = Color.White)
                }
                if (preview.attachmentData.isNotBlank()) {
                    Button(
                        onClick = {
                            messageToSave = preview
                            saveFileLauncher.launch(preview.attachmentName.ifBlank { "htzk_image.jpg" })
                        },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 28.dp)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Lưu ảnh về máy")
                    }
                }
            }
        }
    }

    // Send HTTPS file/media link dialog (for files larger than 175KB)
    if (showLinkDialog) {
        var linkUrl by remember { mutableStateOf("") }
        var linkTitle by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showLinkDialog = false },
            title = { Text("Gửi liên kết tệp / ảnh lớn") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Tệp nhỏ (≤ 175 KB) có thể gửi trực tiếp bằng nút ghim. Với video hoặc tệp lớn, hãy dán liên kết HTTPS (Google Drive, Dropbox…).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = linkTitle,
                        onValueChange = { if (it.length <= 100) linkTitle = it },
                        label = { Text("Tên tệp / mô tả ngắn") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = linkUrl,
                        onValueChange = { if (it.length <= HtzkConstants.MAX_URL_LENGTH) linkUrl = it },
                        label = { Text("Liên kết https://…") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = linkUrl.trim()
                        val title = linkTitle.trim().ifBlank { "Tài liệu HTZK Team" }
                        showLinkDialog = false
                        onSendMessage("file", "Đã gửi liên kết: $title", trimmed, title, "HTTPS", "text/uri-list", "") {}
                    },
                    enabled = linkUrl.trim().startsWith("https://")
                ) {
                    Text("Gửi liên kết")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLinkDialog = false }) { Text("Hủy") }
            }
        )
    }

    // Confirm delete own message
    val delTarget = messageToDelete
    if (delTarget != null) {
        AlertDialog(
            onDismissRequest = { messageToDelete = null },
            title = { Text("Thu hồi tin nhắn?") },
            text = { Text("Tin nhắn này sẽ bị xóa khỏi cuộc trò chuyện.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteMessage(conversationId, delTarget.id)
                        messageToDelete = null
                    }
                ) { Text("Xóa") }
            },
            dismissButton = {
                TextButton(onClick = { messageToDelete = null }) { Text("Hủy") }
            }
        )
    }
}

@Composable
private fun ChatMessageBubble(
    message: ChatMessage,
    isMine: Boolean,
    onPreviewImage: () -> Unit,
    onDownloadFile: () -> Unit,
    onDeleteClick: () -> Unit
) {
    if (message.type == "call") {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Surface(
                shape = RoundedCornerShape(99.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Call,
                        contentDescription = null,
                        tint = HtzkMint,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "${message.text} • ${formatRelativeTimeVi(message.createdAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        return
    }

    val containerColor = if (isMine) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val contentColor = if (isMine) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
        ) {
            if (isMine) {
                IconButton(
                    onClick = onDeleteClick,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Thu hồi tin nhắn",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(
                    topStart = 18.dp,
                    topEnd = 18.dp,
                    bottomStart = if (isMine) 18.dp else 4.dp,
                    bottomEnd = if (isMine) 4.dp else 18.dp
                ),
                color = containerColor,
                modifier = Modifier.widthIn(max = 280.dp)
            ) {
                when (message.type) {
                    "image" -> {
                        val bitmap = remember(message.attachmentData) {
                            decodeBase64ToBitmap(message.attachmentData)
                        }
                        Column(
                            modifier = Modifier
                                .clickable(onClick = onPreviewImage)
                                .padding(6.dp)
                        ) {
                            if (bitmap != null) {
                                Image(
                                    bitmap = bitmap.asImageBitmap(),
                                    contentDescription = message.attachmentName.ifBlank { "Hình ảnh" },
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(190.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                            } else if (message.attachmentUrl.startsWith("https://")) {
                                AsyncImage(
                                    model = message.attachmentUrl,
                                    contentDescription = message.attachmentName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(190.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                            }
                            if (message.attachmentSize.isNotBlank()) {
                                Text(
                                    text = "${message.attachmentName.ifBlank { "Hình ảnh" }} • ${message.attachmentSize}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = contentColor.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    "file" -> {
                        Row(
                            modifier = Modifier
                                .clickable(onClick = onDownloadFile)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(contentColor.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (message.attachmentData.isNotBlank()) Icons.Outlined.Download else Icons.Outlined.OpenInNew,
                                    contentDescription = "Tải hoặc mở tệp",
                                    tint = contentColor,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f, fill = false)) {
                                Text(
                                    text = message.attachmentName.ifBlank { "Tệp đính kèm" },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = contentColor,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (message.attachmentData.isNotBlank()) {
                                        "${message.attachmentSize} • Chạm để lưu"
                                    } else {
                                        "Liên kết HTTPS • Chạm để mở"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = contentColor.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }

                    else -> {
                        Text(
                            text = message.text,
                            style = MaterialTheme.typography.bodyLarge,
                            color = contentColor,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = formatRelativeTimeVi(message.createdAt),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 6.dp)
        )
    }
}
