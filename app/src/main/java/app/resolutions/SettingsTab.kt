package app.resolutions

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp

@Composable
fun SettingsTab(model: AppModel) = Column(
    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 20.dp),
) {
    Text("Paramètres", style = MaterialTheme.typography.displaySmall)
    SectionTitle("Style")
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        StyleCard("Élégant", "Un cadran de montre, des tons sobres.", Style.ELEGANT, model)
        StyleCard("Jeu vidéo", "Des pixels, de l'XP et des niveaux à passer.", Style.GAME, model)
    }
    SectionTitle("Rappels")
    Column(Modifier.fillMaxWidth().panel().padding(horizontal = 20.dp, vertical = 12.dp)) {
        ReminderRow("Rappel quotidien", model.evening, default = 20 * 60) { model.remindEvening(it) }
        Detail("Seulement s'il te reste des choses à cocher. Pour un rappel à part, modifie une résolution.")
        if (model.evening != null || model.all.any { it.reminder != null || it.subs.any { sub -> sub.reminder != null } }) {
            ReminderProblems()
        }
    }
    SectionTitle("Luminosité")
    Choice(
        listOf(Light.AUTO to "Auto", Light.LIGHT to "Clair", Light.DARK to "Sombre"), model.light,
    ) { model.choose(it) }
    Text(
        "Auto suit le réglage de ton téléphone.", Modifier.padding(top = 10.dp),
        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Un style, montré par un vrai morceau d'écran dessiné avec lui. */
@Composable
private fun StyleCard(name: String, text: String, style: Style, model: AppModel) {
    val selected = model.style == style
    val edge = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surfaceVariant
    Column(
        Modifier.fillMaxWidth().clip(look.large).background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .border(if (selected) 3.dp else 1.dp, edge, look.large)
            .selectable(selected, role = Role.RadioButton) { model.choose(style) }.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            if (selected) Text("Choisi", style = MaterialTheme.typography.labelLarge)
        }
        Detail(text)
        AppTheme(style, model.light) {
            Column(
                Modifier.padding(top = 10.dp).fillMaxWidth().clip(look.medium)
                    .background(MaterialTheme.colorScheme.background).padding(12.dp).clearAndSetSemantics { },
            ) {
                Row(
                    Modifier.fillMaxWidth().panel().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Lire chaque soir", style = MaterialTheme.typography.titleLarge, color = hue(0))
                        Gauge(0.6, hue(0), 4.dp)
                    }
                    Tick(true, hue(0))
                }
            }
        }
    }
}
