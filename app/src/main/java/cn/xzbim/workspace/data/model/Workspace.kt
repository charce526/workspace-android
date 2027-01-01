package cn.xzbim.workspace.data.model

/**
 * 工作空间 (Workspace) 领域模型
 */
data class Workspace(
    val id: String,
    val name: String,
    val serverUrl: String,
    val username: String,
    val lastUsedTime: Long = System.currentTimeMillis(),
    val isLastUsed: Boolean = false,
    val isDefault: Boolean = false,
    val notificationCountEnabled: Boolean = true,
    val orderIndex: Int = 0,
    val iconKey: String = DEFAULT_ICON_KEY
) {
    companion object {
        const val DEFAULT_ICON_KEY = "dns"
    }
}
