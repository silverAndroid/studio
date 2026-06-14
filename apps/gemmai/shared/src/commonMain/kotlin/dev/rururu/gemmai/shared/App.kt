@file:OptIn(ExperimentalMaterial3Api::class)

package dev.rururu.gemmai.shared

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.rememberDrawerState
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.rururu.gemmai.shared.db.Messages
import dev.rururu.gemmai.shared.settings.AppSettings
import dev.rururu.gemmai.shared.ui.ChatUiCommand
import dev.rururu.gemmai.shared.ui.ChatUiEffect
import dev.rururu.gemmai.shared.ui.ChatUiState
import dev.rururu.gemmai.shared.ui.ChatViewModel
import katana.KatanaApp
import katana.katanaViewModel
import kotlinx.coroutines.flow.collectLatest

private val DarkPurple = Color(0xFF10002B)
private val DeepSpace = Color(0xFF150A21)
private val NeonPurple = Color(0xFF9D4EDD)
private val ElectricBlue = Color(0xFF00F5D4)
private val SoftLavender = Color(0xFFE0AAFF)
private val SlateDark = Color(0xFF240046)

private val ChatColorScheme =
  darkColorScheme(
    primary = NeonPurple,
    secondary = SlateDark,
    background = DarkPurple,
    surface = SlateDark,
    onPrimary = Color.White,
    onSecondary = SoftLavender,
    onBackground = SoftLavender,
    onSurface = Color.White,
  )

@KatanaApp
@Composable
fun App(modifier: Modifier = Modifier) {
  val viewModel: ChatViewModel = katanaViewModel()
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val snackbarHostState = remember { SnackbarHostState() }
  val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
  val scope = rememberCoroutineScope()
  val listState = rememberLazyListState()

  LaunchedEffect(viewModel) {
    viewModel.uiEffects.collectLatest { effect ->
      when (effect) {
        is ChatUiEffect.ShowError -> {
          snackbarHostState.showSnackbar(effect.message)
        }

        is ChatUiEffect.ScrollToBottom -> {
          val count = state.messages.size
          if (count > 0) {
            listState.animateScrollToItem(count - 1)
          }
        }
      }
    }
  }

  MaterialTheme(colorScheme = ChatColorScheme) {
    ModalNavigationDrawer(
      drawerState = drawerState,
      drawerContent = {
        ModalDrawerSheet(modifier = Modifier.width(300.dp), drawerContainerColor = DeepSpace) {
          Spacer(Modifier.height(16.dp))
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              "Conversations",
              style = MaterialTheme.typography.titleMedium,
              color = Color.White,
              fontWeight = FontWeight.Bold,
            )
            IconButton(
              onClick = { viewModel.sendCommand(ChatUiCommand.SelectConversation(null)) }
            ) {
              Icon(Icons.Default.Add, contentDescription = "New Chat", tint = ElectricBlue)
            }
          }
          Divider(modifier = Modifier.padding(vertical = 8.dp), color = SlateDark)
          LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(state.conversations) { conversation ->
              val isSelected = state.currentConversationId == conversation.id
              val bgColor = if (isSelected) NeonPurple.copy(alpha = 0.2f) else Color.Transparent
              Row(
                modifier =
                  Modifier.fillMaxWidth()
                    .background(bgColor)
                    .clickable {
                      viewModel.sendCommand(ChatUiCommand.SelectConversation(conversation.id))
                    }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  conversation.title,
                  style = MaterialTheme.typography.bodyMedium,
                  color = if (isSelected) Color.White else SoftLavender,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f),
                )
                IconButton(
                  onClick = {
                    viewModel.sendCommand(ChatUiCommand.DeleteConversation(conversation.id))
                  }
                ) {
                  Icon(
                    Icons.Default.Delete,
                    contentDescription = "Delete",
                    tint = Color.Red.copy(alpha = 0.7f),
                    modifier = Modifier.size(20.dp),
                  )
                }
              }
            }
          }
        }
      },
    ) {
      Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
          CenterAlignedTopAppBar(
            title = {
              Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Gemmai", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 20.sp)
                AnimatedVisibility(state.currentRoutingTier != null) {
                  val tier = state.currentRoutingTier
                  if (tier != null) {
                    val color =
                      when (tier) {
                        "On-Device" -> ElectricBlue
                        "Desktop" -> NeonPurple
                        else -> SoftLavender
                      }
                    Text(
                      "Tier: $tier",
                      fontSize = 11.sp,
                      color = color,
                      fontWeight = FontWeight.SemiBold,
                    )
                  }
                }
              }
            },
            navigationIcon = {
              IconButton(
                onClick = {
                  if (drawerState.isClosed) {
                    scope.launch { drawerState.open() }
                  } else {
                    scope.launch { drawerState.close() }
                  }
                }
              ) {
                Icon(Icons.Default.Menu, contentDescription = "Menu", tint = Color.White)
              }
            },
            actions = {
              IconButton(onClick = { viewModel.sendCommand(ChatUiCommand.OpenSettingsDialog) }) {
                Icon(Icons.Default.Settings, contentDescription = "Settings", tint = Color.White)
              }
            },
            colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = DarkPurple),
          )
        },
      ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding).background(DarkPurple)) {
          // Message feed
          LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            items(state.messages) { message -> MessageBubble(message) }
            if (state.isGenerating) {
              item {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = ElectricBlue,
                    strokeWidth = 2.dp,
                  )
                  Spacer(Modifier.width(8.dp))
                  Text(
                    "Thinking...",
                    style = MaterialTheme.typography.bodySmall,
                    color = SoftLavender,
                  )
                }
              }
            }
          }

          // Input field
          Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            TextField(
              value = state.currentInput,
              onValueChange = { viewModel.sendCommand(ChatUiCommand.UpdateInput(it)) },
              modifier = Modifier.weight(1f).clip(RoundedCornerShape(24.dp)),
              placeholder = { Text("Ask anything...", color = SoftLavender.copy(alpha = 0.6f)) },
              colors =
                TextFieldDefaults.colors(
                  focusedContainerColor = SlateDark,
                  unfocusedContainerColor = SlateDark,
                  focusedIndicatorColor = Color.Transparent,
                  unfocusedIndicatorColor = Color.Transparent,
                  focusedTextColor = Color.White,
                  unfocusedTextColor = Color.White,
                ),
              maxLines = 4,
            )
            Spacer(Modifier.width(8.dp))
            FloatingActionButton(
              onClick = { viewModel.sendCommand(ChatUiCommand.SendMessage) },
              containerColor = NeonPurple,
              contentColor = Color.White,
              shape = RoundedCornerShape(24.dp),
            ) {
              Icon(Icons.Default.Send, contentDescription = "Send")
            }
          }
        }
      }

      if (state.isSettingsDialogOpen) {
        SettingsDialog(
          state = state,
          onDismiss = { viewModel.sendCommand(ChatUiCommand.CloseSettingsDialog) },
          onSave = { viewModel.sendCommand(ChatUiCommand.UpdateSettings(it)) },
        )
      }
    }
  }
}

@Composable
fun MessageBubble(message: Messages, modifier: Modifier = Modifier) {
  val isUser = message.role == "user"
  val alignment = if (isUser) Alignment.End else Alignment.Start
  val bubbleColor =
    if (isUser) {
      Brush.horizontalGradient(listOf(NeonPurple, Color(0xFF7B2CBF)))
    } else {
      Brush.horizontalGradient(listOf(SlateDark, SlateDark))
    }
  val textColor = Color.White

  Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = alignment) {
    Box(
      modifier =
        Modifier.clip(
            RoundedCornerShape(
              topStart = 16.dp,
              topEnd = 16.dp,
              bottomStart = if (isUser) 16.dp else 2.dp,
              bottomEnd = if (isUser) 2.dp else 16.dp,
            )
          )
          .background(bubbleColor)
          .padding(12.dp)
    ) {
      Text(text = message.content, color = textColor, fontSize = 15.sp)
    }
    if (!isUser && message.routingTierUsed != null) {
      Text(
        text = "Processed via ${message.routingTierUsed}",
        style = MaterialTheme.typography.bodySmall,
        color = SoftLavender.copy(alpha = 0.6f),
        modifier = Modifier.padding(start = 4.dp, top = 2.dp),
      )
    }
  }
}

@Composable
fun SettingsDialog(state: ChatUiState, onDismiss: () -> Unit, onSave: (AppSettings) -> Unit) {
  var desktopUrl by remember { mutableStateOf(state.settings.desktopLlmUrl) }
  var desktopModel by remember { mutableStateOf(state.settings.desktopModelName) }
  var geminiKey by remember { mutableStateOf(state.settings.geminiApiKey) }
  var geminiModel by remember { mutableStateOf(state.settings.geminiModelName) }
  var onDevicePath by remember { mutableStateOf(state.settings.onDeviceModelPath) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("AI Fallback Settings", fontWeight = FontWeight.Bold, color = Color.White) },
    containerColor = DeepSpace,
    text = {
      Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        OutlinedTextField(
          value = onDevicePath,
          onValueChange = { onDevicePath = it },
          label = { Text("On-Device Model (GGUF)", color = SoftLavender) },
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedBorderColor = ElectricBlue,
              unfocusedBorderColor = SlateDark,
              focusedLabelColor = ElectricBlue,
              unfocusedLabelColor = SoftLavender,
              focusedTextColor = Color.White,
              unfocusedTextColor = Color.White,
            ),
          modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
          value = desktopUrl,
          onValueChange = { desktopUrl = it },
          label = { Text("Desktop Server Endpoint", color = SoftLavender) },
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedBorderColor = NeonPurple,
              unfocusedBorderColor = SlateDark,
              focusedLabelColor = NeonPurple,
              unfocusedLabelColor = SoftLavender,
              focusedTextColor = Color.White,
              unfocusedTextColor = Color.White,
            ),
          modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
          value = desktopModel,
          onValueChange = { desktopModel = it },
          label = { Text("Desktop Model Name", color = SoftLavender) },
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedBorderColor = NeonPurple,
              unfocusedBorderColor = SlateDark,
              focusedLabelColor = NeonPurple,
              unfocusedLabelColor = SoftLavender,
              focusedTextColor = Color.White,
              unfocusedTextColor = Color.White,
            ),
          modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
          value = geminiKey,
          onValueChange = { geminiKey = it },
          label = { Text("Gemini API Key", color = SoftLavender) },
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedBorderColor = NeonPurple,
              unfocusedBorderColor = SlateDark,
              focusedLabelColor = NeonPurple,
              unfocusedLabelColor = SoftLavender,
              focusedTextColor = Color.White,
              unfocusedTextColor = Color.White,
            ),
          modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
          value = geminiModel,
          onValueChange = { geminiModel = it },
          label = { Text("Gemini Model Name", color = SoftLavender) },
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedBorderColor = NeonPurple,
              unfocusedBorderColor = SlateDark,
              focusedLabelColor = NeonPurple,
              unfocusedLabelColor = SoftLavender,
              focusedTextColor = Color.White,
              unfocusedTextColor = Color.White,
            ),
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      TextButton(
        onClick = {
          onSave(
            AppSettings(
              desktopLlmUrl = desktopUrl,
              desktopModelName = desktopModel,
              geminiApiKey = geminiKey,
              geminiModelName = geminiModel,
              onDeviceModelPath = onDevicePath,
            )
          )
          onDismiss()
        }
      ) {
        Text("Save", color = ElectricBlue)
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = SoftLavender) } },
  )
}
