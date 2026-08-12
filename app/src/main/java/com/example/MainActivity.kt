package com.example

import android.os.Bundle
import androidx.activity.compose.BackHandler
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Message
import androidx.compose.material.icons.filled.Router
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.components.PinLockOverlay
import com.example.ui.screens.BackendCodeScreen
import com.example.ui.screens.ChatDetailScreen
import com.example.ui.screens.ChatListScreen
import com.example.ui.screens.LocalP2PScreen
import com.example.ui.screens.SecuritySettingsScreen
import com.example.ui.theme.CypherPrimary
import com.example.ui.theme.CypherTheme
import com.example.ui.viewmodel.ChatViewModel

enum class MainScreenTab {
    CHATS, SECURITY
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            CypherTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    CypherApp()
                }
            }
        }
    }
}

@Composable
fun CypherApp(viewModel: ChatViewModel = viewModel()) {
    val context = LocalContext.current

    val isLocked by viewModel.isLocked.collectAsStateWithLifecycle()
    val userPin by viewModel.userPin.collectAsStateWithLifecycle()
    val myUserCode by viewModel.myUserCode.collectAsStateWithLifecycle()
    val allChats by viewModel.allChats.collectAsStateWithLifecycle()
    val serverIp by viewModel.p2pIpAddress.collectAsStateWithLifecycle()
    val isServerRunning by viewModel.isServerRunning.collectAsStateWithLifecycle()
    val selectedChatId by viewModel.selectedChatId.collectAsStateWithLifecycle()
    val currentMessages by viewModel.currentChatMessages.collectAsStateWithLifecycle()
    val selectedTimerSec by viewModel.selectedSelfDestructSec.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
    val isConnectedToServer by viewModel.isConnectedToServer.collectAsStateWithLifecycle()
    val centralServerUrl by viewModel.centralServerUrl.collectAsStateWithLifecycle()

    var activeTab by remember { mutableStateOf(MainScreenTab.CHATS) }

    // Handle back button: if in chat -> go to list, if in list -> exit app
    BackHandler(enabled = selectedChatId != null) {
        viewModel.selectChat(null)
    }

    LaunchedEffect(toastMessage) {
        toastMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearToast()
        }
    }

    if (isLocked) {
        PinLockOverlay(
            onVerifyPin = { inputPin ->
                viewModel.verifyPin(inputPin)
            },
            onPanicTriggered = {
                viewModel.triggerPanicWipe()
            }
        )
    } else {
        Scaffold(
            bottomBar = {
                if (selectedChatId == null || activeTab != MainScreenTab.CHATS) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = CypherPrimary,
                        modifier = Modifier.testTag("main_navigation_bar")
                    ) {
                        NavigationBarItem(
                            selected = activeTab == MainScreenTab.CHATS,
                            onClick = { activeTab = MainScreenTab.CHATS },
                            icon = { Icon(imageVector = Icons.Default.Message, contentDescription = "گفتگوها") },
                            label = { Text("گفتگوها", fontSize = 11.sp, fontWeight = FontWeight.Medium) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = CypherPrimary,
                                indicatorColor = CypherPrimary.copy(alpha = 0.2f)
                            ),
                            modifier = Modifier.testTag("nav_chats_tab")
                        )
                        NavigationBarItem(
                            selected = activeTab == MainScreenTab.SECURITY,
                            onClick = { activeTab = MainScreenTab.SECURITY },
                            icon = { Icon(imageVector = Icons.Default.Lock, contentDescription = "امنیت و کد اختصاصی") },
                            label = { Text("امنیت و کد اختصاصی", fontSize = 11.sp, fontWeight = FontWeight.Medium) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = CypherPrimary,
                                indicatorColor = CypherPrimary.copy(alpha = 0.2f)
                            ),
                            modifier = Modifier.testTag("nav_security_tab")
                        )
                    }
                }
            }
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                when (activeTab) {
                    MainScreenTab.CHATS -> {
                        if (selectedChatId == null) {
                            ChatListScreen(
                                chats = allChats,
                                serverIp = serverIp,
                                myUserCode = myUserCode,
                                isServerRunning = isServerRunning,
                                isConnectedToServer = isConnectedToServer,
                                centralServerUrl = centralServerUrl,
                                onSelectChat = { chatId ->
                                    viewModel.selectChat(chatId)
                                },
                                onAddNewPeer = { name, code ->
                                    viewModel.createNewPeerChat(name, code)
                                },
                                onPanicWipe = {
                                    viewModel.triggerPanicWipe()
                                },
                                onUpdateServerUrl = { url ->
                                    viewModel.updateCentralServerUrl(url)
                                }
                            )
                        } else {
                            val activeChat = allChats.find { it.chatId == selectedChatId }
                            ChatDetailScreen(
                                chat = activeChat,
                                messages = currentMessages,
                                selectedTimerSec = selectedTimerSec,
                                onSendMessage = { text, mediaType, mediaUri ->
                                    viewModel.sendMessage(text, mediaType, mediaUri)
                                },
                                onSetTimer = { seconds ->
                                    viewModel.setSelfDestructTimer(seconds)
                                },
                                onBackPress = {
                                    viewModel.selectChat(null)
                                }
                            )
                        }
                    }
                    MainScreenTab.SECURITY -> {
                        SecuritySettingsScreen(
                            currentPin = userPin,
                            myUserCode = myUserCode,
                            onUpdatePin = { newPin ->
                                viewModel.setPinCode(newPin)
                            },
                            onPanicWipe = {
                                viewModel.triggerPanicWipe()
                            }
                        )
                    }
                }
            }
        }
    }
}
