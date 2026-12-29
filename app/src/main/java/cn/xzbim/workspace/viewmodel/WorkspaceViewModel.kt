package cn.xzbim.workspace.viewmodel

import android.graphics.Bitmap
import cn.xzbim.workspace.BuildConfig
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import cn.xzbim.workspace.data.local.entity.WorkspaceNotificationStateEntity
import cn.xzbim.workspace.data.model.Workspace
import cn.xzbim.workspace.data.preferences.PageScales
import cn.xzbim.workspace.data.preferences.ThemeMode
import cn.xzbim.workspace.network.result.LoginResult
import cn.xzbim.workspace.network.result.SessionCheckResult
import cn.xzbim.workspace.repository.ManualRefreshResult
import cn.xzbim.workspace.repository.WorkspaceRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private fun handleBackgroundFailure(error: Exception) {
    if (error is CancellationException) throw error
    if (BuildConfig.DEBUG) android.util.Log.w("Workspace", error.javaClass.simpleName)
}

/**
 * 工作空间 ViewModel（处理 NocoBase 2.0+ 连接、真实登录认证、会话状态及未读站内消息同步控制）
 */
class WorkspaceViewModel(
    private val repository: WorkspaceRepository
) : ViewModel() {

    val pageScales = repository.pageScalesFlow.stateIn(
        viewModelScope, SharingStarted.Eagerly, PageScales()
    )

    fun setPageScale(workspaceId: String?, percent: Int?, onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            val saved = try {
                repository.setPageScale(workspaceId, percent)
                true
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            }
            onComplete(saved)
        }
    }

    val isInitialized: StateFlow<Boolean> = repository.isInitializedFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = false
    )

    val workspaces: StateFlow<List<Workspace>> = repository.workspacesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val notificationStates: StateFlow<Map<String, WorkspaceNotificationStateEntity>> =
        repository.notificationStatesFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyMap()
        )

    private val _isRefreshingNotifications = MutableStateFlow(false)
    val isRefreshingNotifications: StateFlow<Boolean> = _isRefreshingNotifications.asStateFlow()

    private var lastManualRefreshTime = 0L

    val floatingBallPosition: StateFlow<Pair<Boolean, Float>> = repository.floatingBallPositionFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = Pair(true, 0.96f)
    )

    val floatingBallIdleAlpha: StateFlow<Float> = repository.floatingBallIdleAlphaFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 0.65f
    )

    val autoEnterLastWorkspace: StateFlow<Boolean> = repository.autoEnterLastWorkspaceFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = false
    )

    val rememberLoginState: StateFlow<Boolean> = repository.rememberLoginStateFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = true
    )

    val themeMode: StateFlow<ThemeMode> = repository.themeModeFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ThemeMode.SYSTEM
    )

    val webViewZoomEnabled: StateFlow<Boolean> = repository.webViewZoomEnabledFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = true
    )

    val keepScreenOn: StateFlow<Boolean> = repository.keepScreenOnFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = false
    )

    val openLinksInExternalBrowser: StateFlow<Boolean> = repository.openLinksInExternalBrowserFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = false
    )

    val globalNotificationCountEnabled: StateFlow<Boolean> = repository.globalNotificationCountEnabledFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = true
    )

    private val _isOpeningWorkspace = MutableStateFlow(false)
    val isOpeningWorkspace: StateFlow<Boolean> = _isOpeningWorkspace.asStateFlow()

    private val _openingWorkspaceId = MutableStateFlow<String?>(null)
    val openingWorkspaceId: StateFlow<String?> = _openingWorkspaceId.asStateFlow()

    private var openWorkspaceJob: Job? = null

    fun refreshNotificationCountsManually(onResult: (ManualRefreshResult) -> Unit = {}) {
        if (_isRefreshingNotifications.value) return

        val now = System.currentTimeMillis()
        if (now - lastManualRefreshTime < 15000L) {
            onResult(ManualRefreshResult.COOLDOWN_ACTIVE)
            return
        }

        _isRefreshingNotifications.value = true
        lastManualRefreshTime = now

        viewModelScope.launch {
            var result = ManualRefreshResult.ALL_FAILED
            try {
                result = repository.syncNotificationCounts(isManualRefresh = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleBackgroundFailure(e)
            } finally {
                _isRefreshingNotifications.value = false
            }
            onResult(result)
        }
    }

    fun syncNotificationCountsOnStartOrForeground() {
        viewModelScope.launch {
            try {
                repository.syncNotificationCounts(isManualRefresh = false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleBackgroundFailure(e)
            }
        }
    }

    fun setAutoEnterLastWorkspace(enabled: Boolean) {
        viewModelScope.launch {
            try {
                repository.setAutoEnterLastWorkspace(enabled)
            } catch (e: Exception) {
                handleBackgroundFailure(e)
            }
        }
    }

    fun setRememberLoginState(enabled: Boolean) {
        viewModelScope.launch {
            try {
                repository.setRememberLoginState(enabled)
            } catch (e: Exception) {
                handleBackgroundFailure(e)
            }
        }
    }

    fun saveFloatingBallPosition(isRightSide: Boolean, verticalRatio: Float) {
        viewModelScope.launch {
            try {
                repository.saveFloatingBallPosition(isRightSide, verticalRatio)
            } catch (e: Exception) {
                handleBackgroundFailure(e)
            }
        }
    }

    fun saveFloatingBallIdleAlpha(alpha: Float) {
        viewModelScope.launch {
            try {
                repository.saveFloatingBallIdleAlpha(alpha)
            } catch (e: Exception) {
                handleBackgroundFailure(e)
            }
        }
    }

    fun resetFloatingBallPosition() {
        viewModelScope.launch {
            try {
                repository.resetFloatingBallPosition()
            } catch (e: Exception) {
                handleBackgroundFailure(e)
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            try {
                repository.setThemeMode(mode)
            } catch (e: Exception) {
                handleBackgroundFailure(e)
            }
        }
    }

    fun setWebViewZoomEnabled(enabled: Boolean) {
        viewModelScope.launch {
            try {
                repository.setWebViewZoomEnabled(enabled)
            } catch (e: Exception) {
                handleBackgroundFailure(e)
            }
        }
    }

    fun setKeepScreenOn(enabled: Boolean) {
        viewModelScope.launch {
            try {
                repository.setKeepScreenOn(enabled)
            } catch (e: Exception) {
                handleBackgroundFailure(e)
            }
        }
    }

    fun setOpenLinksInExternalBrowser(enabled: Boolean) {
        viewModelScope.launch {
            try {
                repository.setOpenLinksInExternalBrowser(enabled)
            } catch (e: Exception) {
                handleBackgroundFailure(e)
            }
        }
    }

    fun setGlobalNotificationCountEnabled(enabled: Boolean) {
        viewModelScope.launch {
            try {
                repository.setGlobalNotificationCountEnabled(enabled)
            } catch (e: Exception) {
                handleBackgroundFailure(e)
            }
        }
    }

    suspend fun getWorkspaceById(id: String): Workspace? {
        return repository.getWorkspace(id)
    }

    fun checkSessionAndOpen(
        workspaceId: String,
        onValid: () -> Unit,
        onExpired: () -> Unit,
        onUnavailable: () -> Unit = {}
    ) {
        if (_isOpeningWorkspace.value) return

        _isOpeningWorkspace.value = true
        _openingWorkspaceId.value = workspaceId

        openWorkspaceJob?.cancel()
        openWorkspaceJob = viewModelScope.launch {
            try {
                val result = repository.checkSession(workspaceId)
                if (result is SessionCheckResult.Valid) {
                    onValid()
                } else if (result is SessionCheckResult.ExpiredOrUnauthorized) {
                    onExpired()
                } else {
                    onUnavailable()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleBackgroundFailure(e)
                onUnavailable()
            } finally {
                _isOpeningWorkspace.value = false
                _openingWorkspaceId.value = null
            }
        }
    }

    fun signInAndSaveWorkspace(
        name: String,
        serverUrl: String,
        username: String,
        password: String,
        notificationCountEnabled: Boolean = true,
        iconKey: String = Workspace.DEFAULT_ICON_KEY,
        onResult: (LoginResult) -> Unit
    ) {
        viewModelScope.launch {
            val result = repository.signInAndSaveWorkspace(
                name = name,
                serverUrl = serverUrl,
                username = username,
                password = password,
                notificationCountEnabled = notificationCountEnabled,
                iconKey = iconKey
            )
            if (result is LoginResult.Success && result.workspaceId.isNotBlank()) {
                refreshWorkspaceLogoAsync(result.workspaceId)
            }
            onResult(result)
        }
    }

    fun reLoginAndUpdateWorkspace(
        workspaceId: String,
        password: String,
        onResult: (LoginResult) -> Unit
    ) {
        viewModelScope.launch {
            val result = repository.reLoginAndUpdateWorkspace(
                workspaceId = workspaceId,
                password = password
            )
            if (result is LoginResult.Success) {
                refreshWorkspaceLogoAsync(workspaceId)
            }
            onResult(result)
        }
    }

    fun checkSession(
        workspaceId: String,
        onResult: (SessionCheckResult) -> Unit
    ) {
        viewModelScope.launch {
            val result = repository.checkSession(workspaceId)
            onResult(result)
        }
    }

    fun updateWorkspaceWithAuth(
        id: String,
        name: String,
        serverUrl: String,
        username: String,
        password: String? = null,
        iconKey: String? = null,
        onResult: (LoginResult) -> Unit
    ) {
        viewModelScope.launch {
            val result = repository.updateWorkspaceWithAuth(
                id = id,
                name = name,
                serverUrl = serverUrl,
                username = username,
                password = password,
                iconKey = iconKey
            )
            if (result is LoginResult.Success) {
                refreshWorkspaceLogoAsync(id)
            }
            onResult(result)
        }
    }

    fun updateWorkspaceNotificationCountEnabled(id: String, enabled: Boolean) {
        viewModelScope.launch {
            try {
                repository.updateWorkspaceNotificationCountEnabled(id, enabled)
            } catch (e: Exception) {
                handleBackgroundFailure(e)
            }
        }
    }

    fun getCachedLogoInMemory(serverUrl: String): Bitmap? {
        return repository.getCachedLogoInMemory(serverUrl)
    }

    suspend fun loadCachedLogo(serverUrl: String): Bitmap? {
        return repository.loadCachedLogo(serverUrl)
    }

    suspend fun refreshAndLoadWorkspaceLogo(workspaceId: String): Bitmap? {
        return repository.refreshAndLoadWorkspaceLogo(workspaceId)
    }

    fun refreshWorkspaceLogoAsync(workspaceId: String) {
        viewModelScope.launch {
            try {
                repository.refreshWorkspaceLogo(workspaceId)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }

    fun deleteWorkspace(id: String) {
        viewModelScope.launch {
            try {
                repository.deleteWorkspace(id)
            } catch (e: Exception) {
                handleBackgroundFailure(e)
            }
        }
    }

    fun setLastUsedWorkspace(id: String) {
        viewModelScope.launch {
            try {
                repository.setLastUsedWorkspace(id)
            } catch (e: Exception) {
                handleBackgroundFailure(e)
            }
        }
    }

    fun setDefaultWorkspace(id: String) {
        viewModelScope.launch {
            try {
                repository.setDefaultWorkspace(id)
            } catch (e: Exception) {
                handleBackgroundFailure(e)
            }
        }
    }

    fun unsetDefaultWorkspace(id: String) {
        viewModelScope.launch {
            try {
                repository.unsetDefaultWorkspace(id)
            } catch (e: Exception) {
                handleBackgroundFailure(e)
            }
        }
    }

    fun reorderWorkspaces(orderedWorkspaceIds: List<String>, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            try {
                repository.reorderWorkspaces(orderedWorkspaceIds)
                onResult(true)
            } catch (e: Exception) {
                handleBackgroundFailure(e)
                onResult(false)
            }
        }
    }
}

class WorkspaceViewModelFactory(
    private val repository: WorkspaceRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(WorkspaceViewModel::class.java)) {
            return WorkspaceViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
