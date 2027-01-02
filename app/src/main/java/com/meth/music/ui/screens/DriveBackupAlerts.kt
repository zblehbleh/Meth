package com.meth.music.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.meth.music.R
import com.meth.music.ui.components.MethAlertDialog
import com.meth.music.data.backup.DriveBackup
import com.meth.music.data.backup.RemoteDevice
import com.meth.music.ui.components.ConfirmationAlert
import com.meth.music.ui.components.TextValueAlert
import dev.chrisbanes.haze.HazeState

/**
 * The questions Google Drive backup asks — disconnect, remove a device,
 * restore as one, rename this phone — as the one piece of state the app's
 * root holds for them. One holder rather than four `remember`s: the root
 * composable is already as large as the JVM lets a method be.
 */
@Stable
class DriveBackupAlerts {
    var disconnect by mutableStateOf(false)
    var remove by mutableStateOf<RemoteDevice?>(null)
    var restore by mutableStateOf<RemoteDevice?>(null)

    /** This phone's device name being edited, or null. */
    var renaming by mutableStateOf<String?>(null)
}

/**
 * Draws whichever of [alerts] is up, in the app's frosted alert like every
 * other confirmation — which is why it lives at the root, where [hazeState]
 * is, rather than on the pages that raise them.
 *
 * [onRestoreStarted] lets the root step back from the device chooser to the
 * backup page, where the progress bar shows the restore running.
 */
@Composable
fun DriveBackupAlertsHost(
    alerts: DriveBackupAlerts,
    hazeState: HazeState,
    onRestoreStarted: () -> Unit,
) {
    val context = LocalContext.current

    if (alerts.disconnect) {
        ConfirmationAlert(
            hazeState = hazeState,
            title = stringResource(R.string.drive_disconnect_confirm_title),
            description = stringResource(R.string.drive_disconnect_confirm_body),
            confirmLabel = stringResource(R.string.disconnect),
            onConfirm = {
                DriveBackup.clearResult()
                DriveBackup.disconnect(context)
                alerts.disconnect = false
            },
            onDismiss = { alerts.disconnect = false },
        )
    }

    alerts.remove?.let { device ->
        val mine = device.deviceId == DriveBackup.settings.value.identity.deviceId
        ConfirmationAlert(
            hazeState = hazeState,
            title = stringResource(R.string.drive_remove_confirm_title, device.name),
            description = stringResource(
                if (mine) R.string.drive_delete_mine_body else R.string.drive_remove_confirm_body,
            ),
            confirmLabel = stringResource(R.string.delete),
            onConfirm = {
                DriveBackup.remove(context, device)
                alerts.remove = null
            },
            onDismiss = { alerts.remove = null },
        )
    }

    alerts.restore?.let { device ->
        if (device.manifest.credentials != null) {
            var password by remember(device.deviceId) { mutableStateOf("") }
            var error by remember(device.deviceId) { mutableStateOf<String?>(null) }
            MethAlertDialog(
                onDismissRequest = { alerts.restore = null },
                title = { Text(stringResource(R.string.drive_restore_password_title)) },
                text = {
                    Column {
                        Text(stringResource(R.string.drive_restore_password_text, device.name))
                        Spacer(Modifier.height(10.dp))
                        if (error != null) {
                            Text(
                                text = error!!,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(bottom = 6.dp),
                            )
                        }
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text(stringResource(R.string.backup_password)) },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        if (password.isBlank()) {
                            error = context.getString(R.string.backup_password_short)
                        } else {
                            DriveBackup.clearResult()
                            DriveBackup.restoreAs(context, device, password)
                            alerts.restore = null
                            onRestoreStarted()
                        }
                    }) {
                        Text(stringResource(R.string.drive_restore_action))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { alerts.restore = null }) {
                        Text(stringResource(R.string.cancel))
                    }
                },
            )
        } else {
            ConfirmationAlert(
                hazeState = hazeState,
                title = stringResource(R.string.drive_restore_confirm_title, device.name),
                description = stringResource(R.string.drive_restore_confirm_body, device.name),
                confirmLabel = stringResource(R.string.drive_restore_action),
                onConfirm = {
                    DriveBackup.clearResult()
                    DriveBackup.restoreAs(context, device)
                    alerts.restore = null
                    onRestoreStarted()
                },
                onDismiss = { alerts.restore = null },
            )
        }
    }

    alerts.renaming?.let { name ->
        TextValueAlert(
            hazeState = hazeState,
            title = stringResource(R.string.drive_rename_title),
            message = stringResource(R.string.drive_rename_message),
            placeholder = DriveBackup.deviceName(),
            value = name,
            onValueChange = { alerts.renaming = it.take(60) },
            onSave = {
                DriveBackup.rename(name)
                alerts.renaming = null
            },
            onDismiss = { alerts.renaming = null },
            saveEnabled = name.isNotBlank(),
        )
    }
}
