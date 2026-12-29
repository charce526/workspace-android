package cn.xzbim.workspace.ui.workspace.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Task
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Warehouse
import androidx.compose.material.icons.filled.Factory
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Architecture
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Work
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.ui.graphics.vector.ImageVector
import cn.xzbim.workspace.data.model.Workspace

data class WorkspaceIconOption(
    val key: String,
    val label: String,
    val icon: ImageVector
)

/**
 * 工作空间内置可选图标目录
 */
object WorkspaceIconCatalog {

    val options: List<WorkspaceIconOption> = listOf(
        WorkspaceIconOption(Workspace.DEFAULT_ICON_KEY, "默认", Icons.Default.Dns),
        WorkspaceIconOption("business", "企业", Icons.Default.Business),
        WorkspaceIconOption("dashboard", "工作台", Icons.Default.Dashboard),
        WorkspaceIconOption("folder", "项目", Icons.Default.Folder),
        WorkspaceIconOption("people", "团队", Icons.Default.People),
        WorkspaceIconOption("shopping_cart", "订单", Icons.Default.ShoppingCart),
        WorkspaceIconOption("inventory", "资产", Icons.Default.Inventory2),
        WorkspaceIconOption("analytics", "报表", Icons.Default.BarChart),
        WorkspaceIconOption("engineering", "工程", Icons.Default.Engineering),
        WorkspaceIconOption("account_balance", "财务", Icons.Default.AccountBalance),
        WorkspaceIconOption("support_agent", "工单", Icons.Default.SupportAgent),
        WorkspaceIconOption("build", "运维", Icons.Default.Build),
        WorkspaceIconOption("home", "住宅", Icons.Default.Home),
        WorkspaceIconOption("work", "办公", Icons.Default.Work),
        WorkspaceIconOption("apartment", "楼宇", Icons.Default.Apartment),
        WorkspaceIconOption("construction", "施工", Icons.Default.Construction),
        WorkspaceIconOption("architecture", "设计", Icons.Default.Architecture),
        WorkspaceIconOption("layers", "模型", Icons.Default.Layers),
        WorkspaceIconOption("factory", "工厂", Icons.Default.Factory),
        WorkspaceIconOption("warehouse", "仓库", Icons.Default.Warehouse),
        WorkspaceIconOption("localshipping", "物流", Icons.Default.LocalShipping),
        WorkspaceIconOption("store", "门店", Icons.Default.Store),
        WorkspaceIconOption("school", "教育", Icons.Default.School),
        WorkspaceIconOption("localhospital", "医疗", Icons.Default.LocalHospital),
        WorkspaceIconOption("science", "研发", Icons.Default.Science),
        WorkspaceIconOption("computer", "设备", Icons.Default.Computer),
        WorkspaceIconOption("cloud", "云端", Icons.Default.Cloud),
        WorkspaceIconOption("public", "网站", Icons.Default.Public),
        WorkspaceIconOption("security", "安全", Icons.Default.Security),
        WorkspaceIconOption("verified", "验收", Icons.Default.Verified),
        WorkspaceIconOption("event", "日程", Icons.Default.Event),
        WorkspaceIconOption("task", "任务", Icons.Default.Task),
        WorkspaceIconOption("description", "文档", Icons.Default.Description),
        WorkspaceIconOption("forum", "沟通", Icons.Default.Forum),
        WorkspaceIconOption("star", "收藏", Icons.Default.Star),
        WorkspaceIconOption("pets", "个人", Icons.Default.Pets)
    )

    private val optionMap: Map<String, WorkspaceIconOption> = options.associateBy { it.key }

    // 旧记录仅有图标名，自定义颜色以 #RRGGBB 后缀保存。
    private val hex = Regex("[0-9a-fA-F]{6}")

    fun colorHex(key: String?): String? =
        key?.substringAfter('#', "")?.takeIf(hex::matches)?.uppercase()

    fun encode(key: String, color: String): String =
        normalizeKey(key) + if (hex.matches(color)) "#" + color.uppercase() else ""

    fun normalizeKey(key: String?): String {
        val trimmed = key?.substringBefore('#')?.trim().orEmpty()
        return if (trimmed in optionMap) trimmed else Workspace.DEFAULT_ICON_KEY
    }

    fun resolve(key: String?): WorkspaceIconOption {
        return optionMap[normalizeKey(key)] ?: options.first()
    }
}
