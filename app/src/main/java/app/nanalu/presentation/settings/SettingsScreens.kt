package app.nanalu.presentation.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.nanalu.R
import app.nanalu.domain.settings.TimeFormat

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SubScreen(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back)) } },
            )
        },
    ) { inner ->
        Column(
            Modifier.fillMaxSize().padding(inner).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) { content() }
    }
}

@Composable
fun PreferencesScreen(viewModel: SettingsViewModel, onBack: () -> Unit) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    SubScreen(stringResource(R.string.settings_title), onBack) {
        Text(stringResource(R.string.settings_time_format), style = MaterialTheme.typography.titleMedium)
        listOf(
            TimeFormat.SYSTEM to R.string.settings_time_system,
            TimeFormat.H24 to R.string.settings_time_24,
            TimeFormat.H12 to R.string.settings_time_12,
        ).forEach { (format, label) ->
            Row(
                Modifier.fillMaxWidth().selectable(selected = settings.timeFormat == format, role = Role.RadioButton, onClick = { viewModel.setTimeFormat(format) }),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = settings.timeFormat == format, onClick = null)
                Text(stringResource(label), Modifier.padding(start = 12.dp, top = 12.dp, bottom = 12.dp))
            }
        }
        Text(stringResource(R.string.settings_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun PrivacyScreen(viewModel: PrivacyViewModel, onBack: () -> Unit, onDeleted: () -> Unit, onMessage: (String) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val done = stringResource(R.string.message_all_deleted)
    val failed = stringResource(R.string.message_all_delete_failed)
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                DeleteAllEvent.DONE -> { onDeleted(); onMessage(done) }
                DeleteAllEvent.FAILED -> onMessage(failed)
            }
        }
    }
    SubScreen(stringResource(R.string.privacy_title), onBack) {
        listOf(
            R.string.privacy_data_title to R.string.privacy_data_body,
            R.string.privacy_storage_title to R.string.privacy_storage_body,
            R.string.privacy_permissions_title to R.string.privacy_permissions_body,
            R.string.privacy_backup_title to R.string.privacy_backup_body,
            R.string.privacy_delete_title to R.string.privacy_delete_body,
        ).forEach { (title, body) ->
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(body), style = MaterialTheme.typography.bodyMedium)
        }
        OutlinedButton(onClick = viewModel::requestDeleteAll, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.privacy_delete_all), color = MaterialTheme.colorScheme.error)
        }
    }
    if (state.showConfirmation) {
        AlertDialog(
            onDismissRequest = viewModel::dismiss,
            title = { Text(stringResource(R.string.privacy_confirm_title)) },
            text = { Text(stringResource(R.string.privacy_confirm_body)) },
            confirmButton = {
                TextButton(onClick = viewModel::confirmDeleteAll, enabled = !state.isDeleting) {
                    Text(stringResource(if (state.isDeleting) R.string.delete_deleting else R.string.delete_confirm), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = viewModel::dismiss, enabled = !state.isDeleting) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

@Composable
fun AboutScreen(onBack: () -> Unit, onOpenArticle: (String) -> Unit) {
    val context = LocalContext.current
    val version = remember(context) {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
    }
    SubScreen(stringResource(R.string.about_title), onBack) {
        Text(stringResource(R.string.app_name) + " " + version, style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.about_purpose), style = MaterialTheme.typography.bodyLarge)
        Text(stringResource(R.string.about_limits), style = MaterialTheme.typography.bodyMedium)
        Text(stringResource(R.string.about_credits), style = MaterialTheme.typography.bodyMedium)
        Text(
            stringResource(R.string.about_read_more),
            Modifier.clickable(onClickLabel = stringResource(R.string.about_read_more)) { onOpenArticle("limites") },
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}
