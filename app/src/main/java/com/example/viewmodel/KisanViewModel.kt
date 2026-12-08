package com.example.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ImageCompressionHelper
import com.example.data.KisanRepository
import com.example.data.MobileAlreadyRegisteredException
import com.example.model.ChatMessage
import com.example.model.FarmerChat
import com.example.model.FarmerPrivate
import com.example.model.FarmingType
import com.example.model.KisanPost
import com.example.model.MandiRate
import com.example.model.PostCategory
import com.example.model.PostComment
import com.example.model.PublicFarmer
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface UiEvent {
    data class ShowMessage(val text: String) : UiEvent
    data class OpenChat(val chat: FarmerChat) : UiEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
class KisanViewModel(
    private val repository: KisanRepository,
    val currentUserId: String
) : ViewModel() {

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    private val _isActionLoading = MutableStateFlow(false)
    val isActionLoading: StateFlow<Boolean> = _isActionLoading.asStateFlow()

    private val _likedPostIds = MutableStateFlow<Set<String>>(emptySet())
    val likedPostIds: StateFlow<Set<String>> = _likedPostIds.asStateFlow()

    private val _selectedPostForComments = MutableStateFlow<KisanPost?>(null)
    val selectedPostForComments: StateFlow<KisanPost?> = _selectedPostForComments.asStateFlow()

    private val _activeChatId = MutableStateFlow<String?>(null)

    private fun <T> Flow<T>.toUiStateFlow(
        tag: String,
        fallbackError: String
    ): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(tag, fallbackError, rootError)
                emit(UiState.Error(rootError.localizedMessage ?: fallbackError))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val myProfileState: StateFlow<UiState<PublicFarmer?>> =
        repository.observeMyProfile(currentUserId)
            .toUiStateFlow("ProfileVM", "Unable to load farmer profile")

    val myPrivateState: StateFlow<UiState<FarmerPrivate?>> =
        repository.observeMyPrivateInfo(currentUserId)
            .toUiStateFlow("PrivateVM", "Unable to load private profile")

    val farmersState: StateFlow<UiState<List<PublicFarmer>>> =
        repository.observePublicFarmers(currentUserId)
            .toUiStateFlow("FarmersVM", "Unable to load farmers directory")

    val postsState: StateFlow<UiState<List<KisanPost>>> =
        repository.observePosts(currentUserId)
            .toUiStateFlow("PostsVM", "Unable to load community feed")

    val chatsState: StateFlow<UiState<List<FarmerChat>>> =
        repository.observeMyChats(currentUserId)
            .toUiStateFlow("ChatsVM", "Unable to load conversations")

    val mandiRatesState: StateFlow<UiState<List<MandiRate>>> =
        repository.observeMandiRates(currentUserId)
            .toUiStateFlow("MandiVM", "Unable to load Mandi rates")

    val commentsState: StateFlow<UiState<List<PostComment>>> =
        _selectedPostForComments
            .flatMapLatest { post ->
                if (post == null) flowOf(emptyList())
                else repository.observeComments(post.id, currentUserId)
            }
            .toUiStateFlow("CommentsVM", "Unable to load comments")

    val chatMessagesState: StateFlow<UiState<List<ChatMessage>>> =
        _activeChatId
            .flatMapLatest { chatId ->
                if (chatId.isNullOrBlank()) flowOf(emptyList())
                else repository.observeChatMessages(chatId, currentUserId)
            }
            .toUiStateFlow("MessagesVM", "Unable to load chat messages")

    fun checkPostLiked(postId: String) {
        viewModelScope.launch {
            val liked = repository.isPostLikedByMe(postId)
            _likedPostIds.value = if (liked) {
                _likedPostIds.value + postId
            } else {
                _likedPostIds.value - postId
            }
        }
    }

    fun toggleLike(postId: String) {
        viewModelScope.launch {
            val result = repository.togglePostLike(postId)
            result.onSuccess { nowLiked ->
                _likedPostIds.value = if (nowLiked) {
                    _likedPostIds.value + postId
                } else {
                    _likedPostIds.value - postId
                }
            }.onFailure { err ->
                _events.emit(UiEvent.ShowMessage(err.localizedMessage ?: "Failed to update like"))
            }
        }
    }

    fun openComments(post: KisanPost) {
        _selectedPostForComments.value = post
    }

    fun closeComments() {
        _selectedPostForComments.value = null
    }

    fun addComment(postId: String, authorProfile: PublicFarmer, text: String) {
        viewModelScope.launch {
            val result = repository.addComment(postId, authorProfile, text)
            result.onFailure { err ->
                _events.emit(UiEvent.ShowMessage(err.localizedMessage ?: "Failed to send comment"))
            }
        }
    }

    fun completeOnboarding(
        displayName: String,
        digits10: String,
        state: String,
        district: String,
        village: String,
        crops: List<String>,
        farmSizeAcres: Double,
        farmingType: FarmingType,
        preferredLanguage: String,
        bio: String?,
        duplicateMobileMessage: String,
        successMessage: String
    ) {
        viewModelScope.launch {
            _isActionLoading.value = true
            val result = repository.completeFarmerOnboarding(
                displayName = displayName,
                digits10 = digits10,
                state = state,
                district = district,
                village = village,
                crops = crops,
                farmSizeAcres = farmSizeAcres,
                farmingType = farmingType,
                preferredLanguage = preferredLanguage,
                bio = bio
            )
            _isActionLoading.value = false
            result.onSuccess {
                _events.emit(UiEvent.ShowMessage(successMessage))
            }.onFailure { err ->
                val msg = if (err is MobileAlreadyRegisteredException) {
                    duplicateMobileMessage
                } else {
                    err.localizedMessage ?: "Failed to save profile"
                }
                _events.emit(UiEvent.ShowMessage(msg))
            }
        }
    }

    fun updateProfile(
        displayName: String,
        state: String,
        district: String,
        village: String,
        crops: List<String>,
        farmSizeAcres: Double,
        farmingType: FarmingType,
        preferredLanguage: String,
        bio: String?,
        successMessage: String,
        onComplete: () -> Unit
    ) {
        viewModelScope.launch {
            _isActionLoading.value = true
            val result = repository.updateFarmerProfile(
                displayName, state, district, village, crops, farmSizeAcres, farmingType, preferredLanguage, bio
            )
            _isActionLoading.value = false
            result.onSuccess {
                _events.emit(UiEvent.ShowMessage(successMessage))
                onComplete()
            }.onFailure { err ->
                _events.emit(UiEvent.ShowMessage(err.localizedMessage ?: "Failed to update profile"))
            }
        }
    }

    fun syncLanguageToProfile(languageCode: String) {
        viewModelScope.launch {
            repository.updatePreferredLanguage(languageCode)
        }
    }

    fun createPost(
        context: Context,
        authorProfile: PublicFarmer,
        category: PostCategory,
        cropTag: String,
        content: String,
        pickedImageUri: Uri?,
        successMessage: String,
        onComplete: () -> Unit
    ) {
        viewModelScope.launch {
            _isActionLoading.value = true
            val base64 = pickedImageUri?.let { ImageCompressionHelper.compressUriToBase64(context, it) }
            val result = repository.createPost(authorProfile, category, cropTag, content, base64)
            _isActionLoading.value = false
            result.onSuccess {
                _events.emit(UiEvent.ShowMessage(successMessage))
                onComplete()
            }.onFailure { err ->
                _events.emit(UiEvent.ShowMessage(err.localizedMessage ?: "Failed to publish post"))
            }
        }
    }

    fun deletePost(postId: String) {
        viewModelScope.launch {
            repository.deletePost(postId).onFailure { err ->
                _events.emit(UiEvent.ShowMessage(err.localizedMessage ?: "Failed to delete post"))
            }
        }
    }

    fun startChatWithFarmer(myProfile: PublicFarmer, peerFarmer: PublicFarmer) {
        viewModelScope.launch {
            _isActionLoading.value = true
            val result = repository.getOrCreateChat(myProfile, peerFarmer)
            _isActionLoading.value = false
            result.onSuccess { chat ->
                _activeChatId.value = chat.id
                _events.emit(UiEvent.OpenChat(chat))
            }.onFailure { err ->
                _events.emit(UiEvent.ShowMessage(err.localizedMessage ?: "Unable to open chat"))
            }
        }
    }

    fun openExistingChat(chat: FarmerChat) {
        _activeChatId.value = chat.id
    }

    fun closeChat() {
        _activeChatId.value = null
    }

    fun sendChatMessage(chat: FarmerChat, myProfile: PublicFarmer, text: String) {
        viewModelScope.launch {
            val result = repository.sendMessage(chat.id, myProfile, chat.participantUids, text)
            result.onFailure { err ->
                _events.emit(UiEvent.ShowMessage(err.localizedMessage ?: "Message failed to send"))
            }
        }
    }

    fun reportMandiRate(
        cropName: String,
        mandiName: String,
        state: String,
        district: String,
        minPrice: Long,
        modalPrice: Long,
        maxPrice: Long,
        latitude: Double,
        longitude: Double,
        successMessage: String,
        onComplete: () -> Unit
    ) {
        viewModelScope.launch {
            _isActionLoading.value = true
            val result = repository.reportMandiRate(
                cropName, mandiName, state, district, minPrice, modalPrice, maxPrice, latitude, longitude
            )
            _isActionLoading.value = false
            result.onSuccess {
                _events.emit(UiEvent.ShowMessage(successMessage))
                onComplete()
            }.onFailure { err ->
                _events.emit(UiEvent.ShowMessage(err.localizedMessage ?: "Failed to save Mandi rate"))
            }
        }
    }
}
