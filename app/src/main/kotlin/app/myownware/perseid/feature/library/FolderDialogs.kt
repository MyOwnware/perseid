package app.myownware.perseid.feature.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import app.myownware.perseid.R
import app.myownware.perseid.core.design.DesignSize
import app.myownware.perseid.core.design.PerseidSheet
import app.myownware.perseid.core.download.LibraryFolder

@Composable
internal fun FolderNameDialog(
    folders: List<LibraryFolder>,
    onDismiss: () -> Unit,
    editing: LibraryFolder? = null,
    onConfirm: (String) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(editing?.name.orEmpty()) }
    val problem = folderNameProblem(name, folders, editing)
    val confirm = { if (problem == null) onConfirm(name.trim()) }
    val title = if (editing == null) R.string.library_folder_new else R.string.library_folder_rename
    val confirmLabel = if (editing == null) R.string.library_folder_create else R.string.library_folder_rename
    val textColors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(stringResource(title)) },
        text = { FolderNameField(name, { name = it.take(FOLDER_NAME_MAX_LENGTH) }, problem, confirm) },
        confirmButton = {
            TextButton(onClick = confirm, enabled = problem == null, colors = textColors) {
                Text(stringResource(confirmLabel))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, colors = textColors) {
                Text(stringResource(R.string.download_cancel_restart))
            }
        },
    )
}

@Composable
private fun FolderNameField(
    name: String,
    onName: (String) -> Unit,
    problem: FolderNameProblem?,
    onDone: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val focus = remember { FocusRequester() }
    val taken = problem == FolderNameProblem.Taken
    OutlinedTextField(
        name,
        onName,
        Modifier.fillMaxWidth().focusRequester(focus),
        label = { Text(stringResource(R.string.library_folder_name)) },
        singleLine = true,
        isError = taken,
        supportingText = if (taken) ({ Text(stringResource(R.string.library_folder_taken)) }) else null,
        shape = MaterialTheme.shapes.small,
        colors =
            OutlinedTextFieldDefaults.colors(
                focusedBorderColor = colors.onSurface,
                focusedLabelColor = colors.onSurface,
            ),
        keyboardOptions =
            KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
    )
    LaunchedEffect(Unit) { focus.requestFocus() }
}

@Composable
internal fun ConfirmFolderDelete(
    folder: LibraryFolder,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = colors.surface,
        title = { Text(stringResource(R.string.library_folder_delete_title, folder.name)) },
        text = { Text(stringResource(R.string.library_folder_delete_message)) },
        confirmButton = {
            TextButton(onClick = onDelete, colors = ButtonDefaults.textButtonColors(contentColor = colors.error)) {
                Text(stringResource(R.string.library_delete))
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel, colors = ButtonDefaults.textButtonColors(contentColor = colors.onSurface)) {
                Text(stringResource(R.string.download_cancel_restart))
            }
        },
    )
}

@Composable
internal fun MoveToFolderSheet(
    current: Long?,
    folders: List<LibraryFolder>,
    onDismiss: () -> Unit,
    onNewFolder: () -> Unit,
    onMove: (LibraryFolder?) -> Unit,
) {
    PerseidSheet(onDismiss) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = DesignSize.Gutter)
                .padding(bottom = DesignSize.Section)
                .navigationBarsPadding(),
        ) {
            Text(
                stringResource(R.string.library_folder_move),
                Modifier.padding(bottom = DesignSize.Small),
                style = MaterialTheme.typography.titleMedium,
            )
            Column(Modifier.selectableGroup()) {
                val none = stringResource(R.string.library_folder_none)
                FolderChoice(R.drawable.ic_video_library, none, current == null) { onMove(null) }
                for (folder in folders) {
                    FolderChoice(R.drawable.ic_folder, folder.name, current == folder.id) { onMove(folder) }
                }
            }
            val newFolder = stringResource(R.string.library_folder_new)
            FolderChoice(R.drawable.ic_create_new_folder, newFolder, null, onNewFolder)
        }
    }
}

@Composable
private fun FolderChoice(
    icon: Int,
    label: String,
    selected: Boolean?,
    onClick: () -> Unit,
) {
    val base = Modifier.fillMaxWidth().heightIn(min = DesignSize.TouchTarget)
    val clickable =
        if (selected == null) {
            base.clickable(onClick = onClick)
        } else {
            base.selectable(selected, role = Role.RadioButton, onClick = onClick)
        }
    Row(
        clickable,
        horizontalArrangement = Arrangement.spacedBy(DesignSize.RowGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), contentDescription = null)
        Text(label, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (selected == true) Icon(painterResource(R.drawable.ic_check), contentDescription = null)
    }
}
