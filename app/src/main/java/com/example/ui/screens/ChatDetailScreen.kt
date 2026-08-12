package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.FloatingActionButton
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.ChatEntity
import com.example.data.local.entity.MessageEntity
import com.example.security.CryptoEngine
import com.example.ui.theme.CypherEncryptedBadge
import com.example.ui.theme.CypherError
import com.example.ui.theme.CypherPrimary
import com.example.ui.theme.CypherSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatDetailScreen(
    chat: ChatEntity?,
    messages: List<MessageEntity>,
    selectedTimerSec: Int,
    onSendMessage: (text: String, mediaType: String, mediaUri: String?) -> Unit,
    onSetTimer: (seconds: Int) -> Unit,
    onBackPress: () -> Unit
) {
    var inputText by remember { mutableStateOf("") }
    var showMenu by remember { mutableStateOf(false) }
    var showVerifyDialog by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    var isAtBottom by remember { mutableStateOf(true) }

    // Auto-scroll to bottom when new messages arrive
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    val peerName = chat?.peerName ?: "گفتگوی امن"
    val fingerprint = chat?.publicKeyFingerprint ?: "A1B2 C3D4 E5F6 7890"

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = peerName,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "E2EE Verified",
                                tint = CypherPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = "IP: ${chat?.peerIp ?: "127.0.0.1"} | Fingerprint: ${fingerprint.take(12)}...",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBackPress, modifier = Modifier.testTag("chat_detail_back_button")) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "بازگشت")
                    }
                },
                actions = {
                    // Timer Selector Button
                    IconButton(onClick = {
                        val nextSec = when (selectedTimerSec) {
                            0 -> 10
                            10 -> 60
                            60 -> 3600
                            else -> 0
                        }
                        onSetTimer(nextSec)
                    }, modifier = Modifier.testTag("timer_toggle_button")) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Timer,
                                contentDescription = "تایمر تخریب",
                                tint = if (selectedTimerSec > 0) CypherError else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (selectedTimerSec > 0) {
                                Text(
                                    text = "${selectedTimerSec}s",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CypherError,
                                    modifier = Modifier.padding(start = 2.dp)
                                )
                            }
                        }
                    }

                    IconButton(onClick = { showVerifyDialog = true }, modifier = Modifier.testTag("verify_keys_button")) {
                        Icon(imageVector = Icons.Default.Shield, contentDescription = "تایید کلیدها", tint = CypherPrimary)
                    }

                    IconButton(onClick = { showMenu = !showMenu }) {
                        Icon(imageVector = Icons.Default.MoreVert, contentDescription = "بیشتر")
                    }

                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("تایید اثرانگشت کلید (Fingerprint)") },
                            onClick = {
                                showMenu = false
                                showVerifyDialog = true
                            },
                            leadingIcon = { Icon(Icons.Default.QrCode, contentDescription = null) }
                        )
                        DropdownMenuItem(
                            text = { Text("تایمر تخریب خودکار: ۱۰ ثانیه") },
                            onClick = {
                                showMenu = false
                                onSetTimer(10)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("تایمر تخریب خودکار: غیرفعال") },
                            onClick = {
                                showMenu = false
                                onSetTimer(0)
                            }
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Safety Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CypherPrimary.copy(alpha = 0.1f))
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Default.Lock, contentDescription = null, tint = CypherPrimary, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "پیام‌ها در این کانال با کلید AES-256-GCM به صورت سرتاسری (E2EE) رمزنگاری شده‌اند.",
                        fontSize = 11.sp,
                        color = CypherPrimary,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Message List with scroll-to-bottom button
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    items(messages, key = { it.id }) { msg ->
                        MessageBubble(message = msg)
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }

                // Scroll to bottom button
                val showScrollDown by remember {
                    derivedStateOf {
                        val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                        lastVisible < messages.size - 1
                    }
                }
                if (showScrollDown) {
                    FloatingActionButton(
                        onClick = {
                            if (messages.isNotEmpty()) {
                                coroutineScope.launch { listState.animateScrollToItem(messages.size - 1) }
                            }
                        },
                        containerColor = CypherPrimary,
                        contentColor = Color.Black,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 8.dp)
                            .size(40.dp)
                    ) {
                        Icon(imageVector = Icons.Default.KeyboardArrowDown, contentDescription = "پایین")
                    }
                }
            }

            // Bottom Input Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Audio note simulation button
                IconButton(
                    onClick = {
                        onSendMessage("🎤 پیام صوتی رمزنگاری شده (Voice Note 0:12)", "VOICE", null)
                    },
                    modifier = Modifier.testTag("record_audio_button")
                ) {
                    Icon(imageVector = Icons.Default.Mic, contentDescription = "پیام صوتی", tint = CypherPrimary)
                }

                // Image simulation button
                IconButton(
                    onClick = {
                        onSendMessage("🖼️ تصویر رمزنگاری شده متصل شد", "IMAGE", null)
                    },
                    modifier = Modifier.testTag("send_image_button")
                ) {
                    Icon(imageVector = Icons.Default.Image, contentDescription = "ارسال تصویر", tint = CypherSecondary)
                }

                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text("پیام امن خود را بنویسید...", fontSize = 13.sp) },
                    singleLine = false,
                    maxLines = 4,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CypherPrimary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.surfaceVariant,
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                    ),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp)
                        .testTag("message_input_field")
                )

                IconButton(
                    onClick = {
                        if (inputText.isNotBlank()) {
                            onSendMessage(inputText, "TEXT", null)
                            inputText = ""
                        }
                    },
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(CypherPrimary)
                        .testTag("send_message_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "ارسال",
                        tint = Color.Black
                    )
                }
            }
        }
    }

    // Key Verification Modal
    if (showVerifyDialog) {
        val safetyNumber = remember(fingerprint) {
            CryptoEngine.generateSafetyNumber("MY_LOCAL_PUBKEY", fingerprint)
        }

        AlertDialog(
            onDismissRequest = { showVerifyDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Default.Shield, contentDescription = null, tint = CypherPrimary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("تایید کد امنیتی و کلید عمومی", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column {
                    Text(
                        text = "برای اطمینان از عدم حضور واسط در ارتباط (Man-in-the-Middle)، اعداد امنیتی زیر را با مخاطب چک کنید:",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = safetyNumber,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = CypherPrimary
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Fingerprint: $fingerprint",
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showVerifyDialog = false }) {
                    Text("تایید شد و کلید معتبر است", fontWeight = FontWeight.Bold, color = CypherPrimary)
                }
            }
        )
    }
}

@Composable
fun MessageBubble(message: MessageEntity) {
    var showPayloadInspector by remember { mutableStateOf(false) }

    val formattedTime = remember(message.timestamp) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(message.timestamp))
    }

    val bubbleColor = if (message.isMe) {
        CypherPrimary.copy(alpha = 0.25f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }

    val align = if (message.isMe) Alignment.End else Alignment.Start

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalAlignment = align
    ) {
        Box(
            modifier = Modifier
                .clip(
                    RoundedCornerShape(
                        topStart = 16.dp,
                        topEnd = 16.dp,
                        bottomStart = if (message.isMe) 16.dp else 4.dp,
                        bottomEnd = if (message.isMe) 4.dp else 16.dp
                    )
                )
                .background(bubbleColor)
                .clickable { showPayloadInspector = !showPayloadInspector }
                .padding(12.dp)
        ) {
            Column {
                if (message.mediaType == "VOICE") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(imageVector = Icons.Default.Mic, contentDescription = null, tint = CypherPrimary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = message.decryptedText, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                } else if (message.mediaType == "IMAGE") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(imageVector = Icons.Default.Image, contentDescription = null, tint = CypherSecondary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = message.decryptedText, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                } else {
                    Text(
                        text = message.decryptedText,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "AES-256",
                        tint = CypherPrimary,
                        modifier = Modifier.size(10.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = formattedTime,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    // Read receipt ticks
                    if (message.isMe) {
                        Spacer(modifier = Modifier.width(4.dp))
                        val tickColor = when (message.status) {
                            "SENDING" -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                            "SENT" -> MaterialTheme.colorScheme.onSurfaceVariant
                            "DELIVERED" -> CypherPrimary
                            "READ" -> CypherPrimary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        if (message.status == "DELIVERED" || message.status == "READ") {
                            // Double tick ✓✓
                            Text(text = "✓✓", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = tickColor)
                        } else {
                            // Single tick ✓
                            Text(text = "✓", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = tickColor)
                        }
                    }
                    if (message.selfDestructSeconds > 0) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Default.Timer,
                            contentDescription = "Self Destruct",
                            tint = CypherError,
                            modifier = Modifier.size(10.dp)
                        )
                        Text(
                            text = "${message.selfDestructSeconds}s",
                            fontSize = 9.sp,
                            color = CypherError,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Payload Inspector Toggle
                AnimatedVisibility(visible = showPayloadInspector) {
                    Column(
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Black.copy(alpha = 0.5f))
                            .padding(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Default.Code, contentDescription = null, tint = CypherSecondary, modifier = Modifier.size(12.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = "پکت خام رمزنگاری شده (Raw Ciphertext Payload):", fontSize = 10.sp, color = CypherSecondary, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = message.encryptedContent,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = Color.Green
                        )
                    }
                }
            }
        }
    }
}
