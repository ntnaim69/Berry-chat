package com.example.admin.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.admin.data.AdminGoogleAuthHelper
import com.example.admin.data.AdminRepository
import com.example.admin.model.AdminAppConfig
import com.example.admin.model.AdminUserProfile
import com.example.admin.model.LoadState
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

class AdminViewModel(
    private val adminUid: String,
    private val repository: AdminRepository,
) : ViewModel() {

    private val _appConfig = MutableStateFlow(AdminAppConfig.Default)
    val appConfig: StateFlow<AdminAppConfig> = _appConfig.asStateFlow()

    private val _usersState = MutableStateFlow<LoadState<List<AdminUserProfile>>>(LoadState.Loading)
    val usersState: StateFlow<LoadState<List<AdminUserProfile>>> = _usersState.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _updatingUserIds = MutableStateFlow<Set<String>>(emptySet())
    val updatingUserIds: StateFlow<Set<String>> = _updatingUserIds.asStateFlow()

    private val _snackbar = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbar: SharedFlow<String> = _snackbar.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.observeAppConfig()
                .catch { err -> emitMessage(err.message ?: "Could not sync app config.") }
                .collect { cfg -> _appConfig.value = cfg }
        }
        refreshUsers()
    }

    fun refreshAll() {
        viewModelScope.launch {
            repository.fetchAppConfig()
                .onSuccess { _appConfig.value = it }
                .onFailure { emitMessage(it.message ?: "Could not reload config.") }
        }
        refreshUsers()
    }

    fun refreshUsers() {
        viewModelScope.launch {
            if (_usersState.value !is LoadState.Success) {
                _usersState.value = LoadState.Loading
            }
            repository.fetchUsers()
                .onSuccess { list -> _usersState.value = LoadState.Success(list) }
                .onFailure { err ->
                    val msg = err.message ?: "Could not load users."
                    _usersState.value = LoadState.Error(msg)
                }
        }
    }

    fun saveAppConfig(config: AdminAppConfig) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            repository.saveAppConfig(adminUid, config)
                .onSuccess { emitMessage("Changes saved & synced to Berry Chat.") }
                .onFailure { emitMessage(it.message ?: "Could not save changes.") }
            _isSaving.value = false
        }
    }

    fun setUserDiscoverable(uid: String, discoverable: Boolean) {
        if (_updatingUserIds.value.contains(uid)) return
        viewModelScope.launch {
            _updatingUserIds.value = _updatingUserIds.value + uid
            repository.setUserDiscoverable(uid, discoverable)
                .onSuccess {
                    val current = (_usersState.value as? LoadState.Success)?.data
                    if (current != null) {
                        _usersState.value = LoadState.Success(
                            current.map { if (it.uid == uid) it.copy(discoverable = discoverable) else it },
                        )
                    }
                    emitMessage(if (discoverable) "User is now visible in search." else "User hidden from search.")
                }
                .onFailure { emitMessage(it.message ?: "Could not update user visibility.") }
            _updatingUserIds.value = _updatingUserIds.value - uid
        }
    }

    fun setUserBanned(uid: String, banned: Boolean, reason: String?) {
        if (uid == adminUid && banned) {
            emitMessage("You cannot ban your own admin account.")
            return
        }
        if (_updatingUserIds.value.contains(uid)) return
        val cleanReason = if (banned) reason?.trim()?.take(200)?.ifEmpty { null } else null
        viewModelScope.launch {
            _updatingUserIds.value = _updatingUserIds.value + uid
            repository.setUserBanned(uid, banned, cleanReason)
                .onSuccess {
                    val current = (_usersState.value as? LoadState.Success)?.data
                    if (current != null) {
                        _usersState.value = LoadState.Success(
                            current.map {
                                if (it.uid == uid) it.copy(banned = banned, banReason = cleanReason) else it
                            },
                        )
                    }
                    emitMessage(if (banned) "User has been banned." else "User has been unbanned.")
                }
                .onFailure { emitMessage(it.message ?: "Could not update ban status.") }
            _updatingUserIds.value = _updatingUserIds.value - uid
        }
    }

    fun signOut(context: Context) {
        viewModelScope.launch {
            AdminGoogleAuthHelper.signOutGoogle(context)
        }
    }

    fun emitMessage(message: String) {
        _snackbar.tryEmit(message)
    }

    class Factory(
        private val adminUid: String,
        private val repository: AdminRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AdminViewModel(adminUid, repository) as T
        }
    }
}
