package cn.xzbim.workspace.ui.settings

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import cn.xzbim.workspace.R
import cn.xzbim.workspace.data.preferences.PageScales
import cn.xzbim.workspace.ui.theme.AppSwitch
import cn.xzbim.workspace.viewmodel.WorkspaceViewModel
import kotlin.math.roundToInt

@Composable
internal fun PageScaleRow(viewModel: WorkspaceViewModel, workspaceId: String?) {
    val scales by viewModel.pageScales.collectAsState()
    var open by remember(workspaceId) { mutableStateOf(false) }
    val percent = workspaceId?.let { scales.effective(it) } ?: scales.global
    ListItem(
        modifier = Modifier.clickable { open = true },
        headlineContent = {
            Text(stringResource(if (workspaceId == null) R.string.scale_global else R.string.scale_space))
        },
        supportingContent = {
            Text(when {
                workspaceId == null -> stringResource(R.string.scale_description)
                scales.overrideFor(workspaceId) == null -> stringResource(R.string.scale_follow, scales.global)
                else -> stringResource(R.string.scale_independent)
            })
        },
        trailingContent = { Text("$percent%", color = MaterialTheme.colorScheme.primary) }
    )
    if (open) PageScaleDialog(viewModel, workspaceId, onDismiss = { open = false })
}

@Composable
internal fun PageScaleDialog(
    viewModel: WorkspaceViewModel,
    workspaceId: String?,
    onDismiss: () -> Unit,
    onSaved: () -> Unit = onDismiss,
    onPreview: (Int) -> Unit = {}
) {
    val scales by viewModel.pageScales.collectAsState()
    val context = LocalContext.current.applicationContext
    val range = PageScales.range
    var draft by remember(workspaceId) {
        mutableStateOf(if (workspaceId == null) scales.global else scales.overrideFor(workspaceId))
    }
    var saving by remember { mutableStateOf(false) }
    val percent = draft ?: scales.global
    fun choose(value: Int?) {
        if (saving) return
        draft = value
        onPreview(value ?: scales.global)
    }

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = {
            Text(stringResource(if (workspaceId == null) R.string.scale_global else R.string.scale_space))
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (workspaceId != null) {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(
                            value = draft == null,
                            enabled = !saving,
                            role = Role.Switch,
                            onValueChange = { follow -> choose(if (follow) null else percent) }
                        ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(stringResource(R.string.scale_follow, scales.global), Modifier.weight(1f))
                        AppSwitch(checked = draft == null, onCheckedChange = null)
                    }
                } else {
                    Text(stringResource(R.string.scale_description))
                }
                Row(
                    Modifier.fillMaxWidth().padding(top = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { choose(percent - range.step) }, enabled = !saving && percent > range.first) {
                        Icon(Icons.Default.Remove, stringResource(R.string.scale_down))
                    }
                    Text("$percent%", style = MaterialTheme.typography.headlineMedium)
                    IconButton(onClick = { choose(percent + range.step) }, enabled = !saving && percent < range.last) {
                        Icon(Icons.Default.Add, stringResource(R.string.scale_up))
                    }
                }
                Slider(
                    value = percent.toFloat(),
                    enabled = !saving,
                    onValueChange = {
                        choose(range.first + ((it - range.first) / range.step).roundToInt() * range.step)
                    },
                    valueRange = range.first.toFloat()..range.last.toFloat(),
                    steps = range.count() - 2
                )
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    for (preset in listOf(70, 80, 90, 100)) {
                        FilterChip(
                            selected = draft == preset,
                            enabled = !saving,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            border = if (draft == preset) null else BorderStroke(
                                1.dp, MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            onClick = { choose(preset) },
                            label = { Text("$preset%") }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !saving, onClick = {
                saving = true
                viewModel.setPageScale(workspaceId, draft) { saved ->
                    saving = false
                    if (saved) {
                        onSaved()
                    } else {
                        Toast.makeText(context, R.string.scale_error, Toast.LENGTH_SHORT).show()
                    }
                }
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            TextButton(enabled = !saving, onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}
