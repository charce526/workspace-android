package cn.xzbim.workspace.ui.workspace.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import cn.xzbim.workspace.ui.theme.AppShapes

private val palette = listOf(
    "2563EB" to "蓝色", "0891B2" to "青色", "059669" to "绿色",
    "EA580C" to "橙色", "DC2626" to "红色", "DB2777" to "粉色",
    "7C3AED" to "紫色", "64748B" to "灰色"
)

private fun String.toIconColor() = Color(0xFF000000L or toLong(16))

private fun Color.contrastColor() = if (luminance() > 0.179f) Color.Black else Color.White

@Composable
internal fun WorkspaceIconPreview(key: String) {
    val option = WorkspaceIconCatalog.resolve(key)
    val custom = WorkspaceIconCatalog.colorHex(key)?.toIconColor()
    val colors = MaterialTheme.colorScheme
    val card = colors.surfaceContainerHigh
    val background = if (card.luminance() > 0.5f) {
        colors.onSurface.copy(alpha = 0.06f).compositeOver(card)
    } else colors.surfaceContainerLow
    Surface(
        shape = AppShapes.small,
        color = background,
        modifier = Modifier.size(48.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(option.icon, option.label, Modifier.size(28.dp), tint = custom ?: colors.primary)
        }
    }
}

@Composable
fun WorkspaceIconPicker(
    selectedKey: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    var open by rememberSaveable { mutableStateOf(false) }
    Surface(
        onClick = { open = true },
        enabled = enabled,
        shape = AppShapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            WorkspaceIconPreview(selectedKey)
            Spacer(Modifier.weight(1f))
            Icon(Icons.Default.Edit, "修改图标", Modifier.size(20.dp))
        }
    }
    if (open && enabled) {
        IconDialog(selectedKey, onDismiss = { open = false }) {
            onSelect(it)
            open = false
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IconDialog(initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var icon by rememberSaveable(initial) { mutableStateOf(WorkspaceIconCatalog.resolve(initial).key) }
    var hex by rememberSaveable(initial) { mutableStateOf(WorkspaceIconCatalog.colorHex(initial).orEmpty()) }
    val key = WorkspaceIconCatalog.encode(icon, hex)
    val valid = hex.isEmpty() || hex.length == 6
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { WorkspaceIconPreview(key) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("图标颜色", Modifier.weight(1f))
                    TextButton(onClick = { hex = "" }) {
                        Text(if (hex.isEmpty()) "✓ 跟随主题" else "跟随主题")
                    }
                }
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly,
                    maxItemsInEachRow = 4) {
                    palette.forEach { (value, label) ->
                        val color = value.toIconColor()
                        Surface(
                            selected = hex == value,
                            onClick = { hex = value },
                            modifier = Modifier.size(48.dp).padding(7.dp).semantics { contentDescription = label },
                            shape = CircleShape,
                            color = color
                        ) {
                            if (hex == value) Icon(Icons.Default.Check, null, Modifier.padding(5.dp),
                                tint = color.contrastColor())
                        }
                    }
                }
                OutlinedTextField(
                    value = hex,
                    onValueChange = { input ->
                        val digits = input.trim().removePrefix("#")
                        if (digits.length <= 6 && digits.all { it in "0123456789abcdefABCDEF" }) {
                            hex = digits.uppercase()
                        }
                    },
                    label = { Text("自定义颜色（RRGGBB）") },
                    prefix = { Text("#") },
                    singleLine = true,
                    isError = !valid,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("选择图标", Modifier.padding(vertical = 12.dp))
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly,
                    maxItemsInEachRow = 5, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    WorkspaceIconCatalog.options.forEach { option ->
                        val active = icon == option.key
                        Surface(
                            selected = active,
                            onClick = { icon = option.key },
                            shape = AppShapes.small,
                            color = if (active) MaterialTheme.colorScheme.primaryContainer
                                else Color.Transparent,
                            border = if (active) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(option.icon, option.label, Modifier.padding(11.dp),
                                tint = if (active) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = { onConfirm(key) }) { Text("确定") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}
