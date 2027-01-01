package app.resolutions

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

private val sentences = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)

private fun amountMissing(sub: Sub) = sub.tracking == Tracking.AMOUNT && sub.target <= 0

@Composable
fun Form(model: AppModel, draft: Resolution) {
    var showErrors by rememberSaveable { mutableStateOf(false) }
    var asking by rememberSaveable { mutableStateOf<String?>(null) }
    val isNew = rememberSaveable { model.isNew(draft) }
    fun set(next: Resolution) { model.draft = next }
    fun leave() { if (model.draftChanged) asking = "leave" else model.draft = null }
    fun save() {
        // Une sous-résolution laissée sans titre est une ligne vide : on l'ignore.
        val clean = draft.copy(
            title = draft.title.trim(), why = draft.why.trim(),
            subs = draft.subs.filter { it.title.isNotBlank() }
                .map { it.copy(title = it.title.trim(), unit = it.unit.trim()) },
        )
        if (clean.title.isEmpty() || clean.subs.any(::amountMissing)) showErrors = true else model.saveDraft(clean)
    }
    // Pendant l'animation de sortie, le brouillon est déjà refermé.
    BackHandler(enabled = model.draft != null) { leave() }

    Scaffold(
        topBar = {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(::leave) { Icon(icon(R.drawable.cross), "Fermer") }
                Text(
                    if (isNew) "Nouvelle résolution" else "Modifier",
                    Modifier.weight(1f).padding(start = 4.dp), style = MaterialTheme.typography.titleSmall,
                )
                Button(::save, Modifier.padding(end = 12.dp), shape = look.button) { Text("Enregistrer") }
            }
        },
    ) { insets ->
        Column(
            Modifier.padding(insets).imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val noTitle = showErrors && draft.title.isBlank()
            Field(
                draft.title, { set(draft.copy(title = it)) }, "Ma résolution", Modifier.fillMaxWidth(),
                error = if (noTitle) "Donne un nom à ta résolution" else null,
                style = MaterialTheme.typography.headlineSmall,
            )
            Field(
                draft.why, { set(draft.copy(why = it)) }, "Pourquoi ? (facultatif)", Modifier.fillMaxWidth(),
            )
            val mainAllowed = canBeMain(model.all, draft)
            Choice(
                listOf(true to "Principale", false to "Secondaire"), draft.main,
                enabled = { !it || mainAllowed },
            ) { set(draft.copy(main = it)) }
            if (!mainAllowed) Hint(
                "Tu as déjà $MAX_MAIN résolutions principales. Passes-en une en secondaire pour libérer une place.",
            )

            if (draft.subs.isEmpty()) {
                Text("Quels jours ?", Modifier.padding(top = 16.dp), style = MaterialTheme.typography.titleLarge)
                DayPicker(draft.weekdays) { set(draft.copy(weekdays = it)) }
                ReminderRow("Me le rappeler", draft.reminder, default = 9 * 60) { set(draft.copy(reminder = it)) }
            }

            Text("Sous-résolutions", Modifier.padding(top = 16.dp), style = MaterialTheme.typography.titleLarge)
            draft.subs.forEach { sub ->
                key(sub.id) {
                    SubFields(
                        sub, showErrors,
                        onChange = { next -> set(draft.copy(subs = draft.subs.map { if (it.id == next.id) next else it })) },
                        onRemove = { set(draft.copy(subs = draft.subs.filter { it.id != sub.id })) },
                    )
                }
            }
            AddButton("Ajouter une sous-résolution") {
                set(draft.copy(subs = draft.subs + Sub(tracking = Tracking.DAYS, since = draft.since)))
            }
            if (!isNew) TextButton(
                { asking = "delete" }, Modifier.align(Alignment.CenterHorizontally).padding(top = 16.dp),
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text("Supprimer la résolution") }
        }
    }

    when (asking) {
        "leave" -> Confirm(
            "Quitter sans enregistrer ?", "Tes modifications seront perdues.", "Quitter", { asking = null },
        ) { model.draft = null }
        "delete" -> Confirm(
            "Supprimer cette résolution ?", "Ses sous-résolutions et leur suivi seront effacés définitivement.",
            "Supprimer", { asking = null },
        ) { model.deleteDraft() }
    }
}

@Composable
private fun Hint(text: String) = Text(
    text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
)

@Composable
private fun Confirm(title: String, text: String, action: String, onCancel: () -> Unit, onConfirm: () -> Unit) =
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onConfirm, colors = inkButton()) { Text(action) } },
        dismissButton = { TextButton(onCancel, colors = inkButton()) { Text("Annuler") } },
    )

@Composable
fun <T> Choice(
    options: List<Pair<T, String>>, selected: T, enabled: (T) -> Boolean = { true }, onSelect: (T) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clip(look.medium).background(colors.surfaceVariant)
            .padding(4.dp).selectableGroup(),
    ) {
        options.forEach { (value, label) ->
            val on = value == selected
            val fill by animateColorAsState(if (on) colors.primary else Color.Transparent, label = "choix")
            val ink by animateColorAsState(if (on) colors.onPrimary else colors.onSurface, label = "texte")
            Box(
                Modifier.weight(1f).clip(look.small).background(fill)
                    .selectable(on, enabled(value), Role.RadioButton) { onSelect(value) }.heightIn(min = 44.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label, style = MaterialTheme.typography.labelLarge, maxLines = 1,
                    color = if (enabled(value)) ink else ink.copy(alpha = 0.4f),
                )
            }
        }
    }
}

/** Sept jours à activer ou non ; il en reste toujours au moins un. */
@Composable
private fun DayPicker(selected: Set<Int>, onChange: (Set<Int>) -> Unit) = Column {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth()) {
        for (day in 1..7) {
            val on = day in selected
            val fill by animateColorAsState(if (on) colors.primary else colors.surfaceVariant, label = "jour")
            val name = scheduleText(setOf(day))
            Box(
                Modifier.weight(1f).heightIn(min = 48.dp).clip(look.round)
                    .toggleable(on, role = Role.Checkbox) {
                        val next = if (it) selected + day else selected - day
                        if (next.isNotEmpty()) onChange(next)
                    }
                    .semantics { contentDescription = name },
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(42.dp).clip(look.round).background(fill), contentAlignment = Alignment.Center) {
                    Text(
                        name.take(1), style = MaterialTheme.typography.labelLarge,
                        color = if (on) colors.onPrimary else colors.onSurfaceVariant,
                    )
                }
            }
        }
    }
    Text(scheduleText(selected), Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodyLarge)
}

@Composable
private fun SubFields(sub: Sub, showErrors: Boolean, onChange: (Sub) -> Unit, onRemove: () -> Unit) {
    Column(Modifier.padding(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Field(
                sub.title, { onChange(sub.copy(title = it)) }, "Sous-résolution", Modifier.weight(1f),
            )
            IconButton(onRemove) { Icon(icon(R.drawable.cross), "Retirer ${sub.title}") }
        }
        Choice(
            listOf(
                Tracking.DAYS to "Jours", Tracking.HABIT to "Semaine",
                Tracking.AMOUNT to "Quantité", Tracking.CHECK to "Une fois",
            ),
            sub.tracking,
        ) { onChange(sub.copy(tracking = it)) }
        Hint(
            when (sub.tracking) {
                Tracking.DAYS -> "À cocher les jours que tu choisis."
                Tracking.HABIT -> "Un nombre de fois par semaine, les jours que tu veux."
                Tracking.AMOUNT -> "Un total à atteindre dans l'année."
                Tracking.CHECK -> "À cocher une seule fois, quand c'est fait pour de bon."
            },
        )
        when (sub.tracking) {
            Tracking.CHECK -> Unit
            Tracking.DAYS -> DayPicker(sub.weekdays) { onChange(sub.copy(weekdays = it)) }
            Tracking.AMOUNT -> AmountFields(sub, showErrors && amountMissing(sub) && sub.title.isNotBlank(), onChange)
            Tracking.HABIT -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${sub.perWeek} fois par semaine", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                IconButton({ onChange(sub.copy(perWeek = sub.perWeek - 1)) }, enabled = sub.perWeek > 1) {
                    Icon(icon(R.drawable.minus), "Une fois de moins")
                }
                IconButton({ onChange(sub.copy(perWeek = sub.perWeek + 1)) }, enabled = sub.perWeek < 7) {
                    Icon(icon(R.drawable.plus), "Une fois de plus")
                }
            }
        }
        if (sub.tracking == Tracking.DAYS || sub.tracking == Tracking.HABIT) {
            ReminderRow("Me le rappeler", sub.reminder, default = 9 * 60) { onChange(sub.copy(reminder = it)) }
        }
    }
}

@Composable
private fun AmountFields(sub: Sub, missing: Boolean, onChange: (Sub) -> Unit) {
    // Le texte tapé est gardé tel quel : « 2, » est un passage obligé avant « 2,5 ».
    var target by rememberSaveable { mutableStateOf(if (sub.target > 0) format(sub.target) else "") }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Field(
            target, { target = it; onChange(sub.copy(target = parse(it) ?: 0.0)) }, "Objectif", Modifier.weight(1f),
            error = if (missing) "Écris un nombre" else null, example = "12", singleLine = true,
            keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        Field(
            sub.unit, { onChange(sub.copy(unit = it)) }, "Unité", Modifier.weight(1f),
            example = "livres", singleLine = true, keyboard = KeyboardOptions.Default,
        )
    }
}

/** Champ plein, sans trait : le fond suffit à le délimiter. */
@Composable
private fun Field(
    value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier,
    error: String? = null, example: String? = null, singleLine: Boolean = false,
    style: TextStyle = MaterialTheme.typography.bodyLarge, keyboard: KeyboardOptions = sentences,
) {
    val colors = MaterialTheme.colorScheme
    TextField(
        value, onChange, modifier, textStyle = style, singleLine = singleLine, keyboardOptions = keyboard,
        label = { Text(label) }, isError = error != null,
        placeholder = example?.let { { Text(it) } }, supportingText = error?.let { { Text(it) } },
        shape = look.medium,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = colors.surfaceContainerLowest, unfocusedContainerColor = colors.surfaceContainerLowest,
            errorContainerColor = colors.surfaceContainerLowest,
            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
        ),
    )
}
