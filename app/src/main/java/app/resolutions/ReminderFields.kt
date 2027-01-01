package app.resolutions

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect

/** Un interrupteur et, une fois activé, l'heure à toucher pour la changer. */
@Composable
fun ReminderRow(label: String, minutes: Int?, default: Int, onChange: (Int?) -> Unit) {
    val context = LocalContext.current
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    var picking by rememberSaveable { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clip(look.small).toggleable(minutes != null, role = Role.Switch) { on ->
            onChange(if (on) default else null)
            if (on && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && Reminders.mustAsk(context)) {
                ask.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.heightIn(min = 52.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        if (minutes != null) Text(
            clock(minutes),
            Modifier.padding(end = 8.dp).clip(look.small)
                .clickable(onClickLabel = "Changer l'heure", role = Role.Button) { picking = true }
                .padding(horizontal = 12.dp, vertical = 12.dp),
            style = MaterialTheme.typography.titleLarge,
        )
        Switch(minutes != null, null)
    }
    if (picking && minutes != null) TimeDialog(minutes, { picking = false }) { onChange(it); picking = false }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(minutes: Int, onClose: () -> Unit, onSave: (Int) -> Unit) {
    val state = rememberTimePickerState(minutes / 60, minutes % 60, is24Hour = true)
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("À quelle heure ?") },
        text = { TimePicker(state) },
        confirmButton = { TextButton({ onSave(state.hour * 60 + state.minute) }, colors = inkButton()) { Text("Valider") } },
        dismissButton = { TextButton(onClose, colors = inkButton()) { Text("Annuler") } },
    )
}

/** Ce qui empêche les rappels d'arriver, ou d'arriver à l'heure, avec le bouton pour y remédier. */
@Composable
fun ReminderProblems() {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(Reminders.allowed(context)) }
    var punctual by remember { mutableStateOf(Reminders.punctual(context)) }
    LifecycleResumeEffect(Unit) {
        allowed = Reminders.allowed(context)
        punctual = Reminders.punctual(context)
        onPauseOrDispose { }
    }
    if (!allowed) Problem("Android bloque les notifications d'Assidu.", "Autoriser les notifications") {
        context.startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
        )
    }
    else if (!punctual && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Problem("Pour économiser la batterie, Android peut retarder les rappels.", "Recevoir à l'heure exacte") {
            context.startActivity(
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.fromParts("package", context.packageName, null)),
            )
        }
    }
}

@Composable
private fun Problem(text: String, action: String, onClick: () -> Unit) = Column(Modifier.padding(top = 8.dp)) {
    Detail(text)
    TextButton(onClick, contentPadding = PaddingValues(0.dp)) {
        Text(action, color = MaterialTheme.colorScheme.onSurface)
    }
}
