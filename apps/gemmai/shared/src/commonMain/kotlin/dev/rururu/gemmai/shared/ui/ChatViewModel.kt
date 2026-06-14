package dev.rururu.gemmai.shared.ui

import androidx.datastore.core.DataStore
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.rururu.core.uiModel.UiModel
import dev.rururu.gemmai.shared.ai.ChatManager
import dev.rururu.gemmai.shared.ai.GeminiLlmService
import dev.rururu.gemmai.shared.db.Conversations
import dev.rururu.gemmai.shared.db.GemmaiDatabase
import dev.rururu.gemmai.shared.db.Messages
import dev.rururu.gemmai.shared.settings.AppSettings
import dev.rururu.gemmai.shared.util.currentTimeMillis
import katana.Inject
import katana.KatanaViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ChatUiState(
  val conversations: List<Conversations> = emptyList(),
  val currentConversationId: String? = null,
  val messages: List<Messages> = emptyList(),
  val currentInput: String = "",
  val isGenerating: Boolean = false,
  val settings: AppSettings = AppSettings(),
  val availableModels: List<String> = emptyList(),
  val isSettingsDialogOpen: Boolean = false,
  val currentRoutingTier: String? = null,
  val isFetchingModels: Boolean = false,
)

sealed interface ChatUiCommand {
  data class SelectConversation(val id: String?) : ChatUiCommand

  data class DeleteConversation(val id: String) : ChatUiCommand

  data class UpdateInput(val text: String) : ChatUiCommand

  object SendMessage : ChatUiCommand

  object OpenSettingsDialog : ChatUiCommand

  object CloseSettingsDialog : ChatUiCommand

  data class UpdateSettings(val settings: AppSettings) : ChatUiCommand

  object FetchGeminiModels : ChatUiCommand

  object ClearConversationHistory : ChatUiCommand
}

sealed interface ChatUiEffect {
  data class ShowError(val message: String) : ChatUiEffect

  object ScrollToBottom : ChatUiEffect
}

@KatanaViewModel
class ChatViewModel
@Inject
constructor(
  private val chatManager: ChatManager,
  private val database: GemmaiDatabase,
  private val dataStore: DataStore<AppSettings>,
  private val geminiLlmService: GeminiLlmService,
) : ViewModel(), UiModel<ChatUiState, ChatUiCommand, ChatUiEffect> {

  override val scope: CoroutineScope
    get() = viewModelScope

  private val _uiState = MutableStateFlow(ChatUiState())
  override val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

  private val _uiEffects = Channel<ChatUiEffect>(Channel.BUFFERED)
  override val uiEffects: Flow<ChatUiEffect> = _uiEffects.receiveAsFlow()

  private val queries = database.GemmaiDatabaseQueries

  init {
    loadSettings()
    loadConversations()
  }

  private fun generateId(): String =
    (1..16)
      .map { "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789".random() }
      .joinToString("")

  private fun loadSettings() {
    viewModelScope.launch {
      dataStore.data.collect { settings -> _uiState.update { it.copy(settings = settings) } }
    }
  }

  private fun loadConversations() {
    viewModelScope.launch {
      val list = queries.getConversations().executeAsList()
      _uiState.update { state ->
        state.copy(
          conversations = list,
          currentConversationId = state.currentConversationId ?: list.firstOrNull()?.id,
        )
      }
      loadMessagesForCurrent()
    }
  }

  private fun loadMessagesForCurrent() {
    val convId = _uiState.value.currentConversationId
    if (convId == null) {
      _uiState.update { it.copy(messages = emptyList()) }
      return
    }
    viewModelScope.launch {
      val msgs = queries.getMessagesForConversation(convId).executeAsList()
      _uiState.update { it.copy(messages = msgs) }
      _uiEffects.send(ChatUiEffect.ScrollToBottom)
    }
  }

  override fun sendCommand(command: ChatUiCommand) {
    when (command) {
      is ChatUiCommand.SelectConversation -> {
        _uiState.update { it.copy(currentConversationId = command.id) }
        loadMessagesForCurrent()
      }

      is ChatUiCommand.DeleteConversation -> {
        viewModelScope.launch {
          queries.deleteConversation(command.id)
          val current = _uiState.value.currentConversationId
          val updatedId = if (current == command.id) null else current
          _uiState.update { it.copy(currentConversationId = updatedId) }
          loadConversations()
        }
      }

      is ChatUiCommand.UpdateInput -> {
        _uiState.update { it.copy(currentInput = command.text) }
      }

      is ChatUiCommand.SendMessage -> {
        sendMessage()
      }

      is ChatUiCommand.OpenSettingsDialog -> {
        _uiState.update { it.copy(isSettingsDialogOpen = true) }
        sendCommand(ChatUiCommand.FetchGeminiModels)
      }

      is ChatUiCommand.CloseSettingsDialog -> {
        _uiState.update { it.copy(isSettingsDialogOpen = false) }
      }

      is ChatUiCommand.UpdateSettings -> {
        viewModelScope.launch { dataStore.updateData { command.settings } }
      }

      is ChatUiCommand.FetchGeminiModels -> {
        fetchGeminiModels()
      }

      is ChatUiCommand.ClearConversationHistory -> {
        val convId = _uiState.value.currentConversationId
        if (convId != null) {
          viewModelScope.launch {
            queries.clearMessagesForConversation(convId)
            loadMessagesForCurrent()
          }
        }
      }
    }
  }

  private fun sendMessage() {
    val input = _uiState.value.currentInput.trim()
    if (input.isEmpty() || _uiState.value.isGenerating) return

    viewModelScope.launch {
      var convId = _uiState.value.currentConversationId
      val now = currentTimeMillis()

      if (convId == null) {
        // Create new conversation
        val newConvId = generateId()
        val title = if (input.length > 20) input.take(20) + "..." else input
        queries.insertConversation(newConvId, title, now)
        convId = newConvId
        _uiState.update { it.copy(currentConversationId = newConvId) }
        loadConversations()
      }

      // 1. Insert user message
      val userMsgId = generateId()
      queries.insertMessage(userMsgId, convId, "user", input, null, now)
      _uiState.update { it.copy(currentInput = "") }
      loadMessagesForCurrent()

      // 2. Insert empty assistant message
      val assistantMsgId = generateId()
      queries.insertMessage(assistantMsgId, convId, "assistant", "", null, now + 1)
      loadMessagesForCurrent()

      _uiState.update { it.copy(isGenerating = true, currentRoutingTier = null) }

      var responseText = ""
      var lastTier: String? = null

      try {
        chatManager.generate(input).collect { chunk ->
          if (chunk.error != null) {
            _uiEffects.send(ChatUiEffect.ShowError(chunk.error))
            responseText += "\n[Error: ${chunk.error}]"
            queries.updateMessageContent(
              responseText,
              chunk.routingTier ?: lastTier,
              assistantMsgId,
            )
          } else {
            if (chunk.routingTier != null) {
              lastTier = chunk.routingTier
              _uiState.update { it.copy(currentRoutingTier = chunk.routingTier) }
            }
            if (chunk.text.isNotEmpty()) {
              responseText += chunk.text
              queries.updateMessageContent(
                responseText,
                chunk.routingTier ?: lastTier,
                assistantMsgId,
              )
              loadMessagesForCurrent()
            }
          }
        }
      } catch (e: Exception) {
        _uiEffects.send(ChatUiEffect.ShowError(e.message ?: "Unknown error"))
      } finally {
        _uiState.update { it.copy(isGenerating = false) }
        loadMessagesForCurrent()
      }
    }
  }

  private fun fetchGeminiModels() {
    if (_uiState.value.isFetchingModels) return
    _uiState.update { it.copy(isFetchingModels = true) }
    viewModelScope.launch {
      val models = geminiLlmService.fetchModels()
      if (models.isNotEmpty()) {
        _uiState.update { state ->
          state.copy(availableModels = models.map { it.name }, isFetchingModels = false)
        }
      } else {
        _uiState.update { it.copy(isFetchingModels = false) }
      }
    }
  }
}
