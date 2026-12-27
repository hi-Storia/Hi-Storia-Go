package it.historia.player.ui.screens.management

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import it.historia.player.ui.components.AppText
import it.historia.player.ui.components.Sheet
import it.historia.player.ui.components.contentEnd
import it.historia.player.ui.components.contentStart
import it.historia.player.ui.theme.HiStoriaColors
import it.historia.player.ui.theme.HiStoriaType

/** La nota sopra il tasto in fondo alla pagina. */
@Composable
internal fun FooterNote(text: String, modifier: Modifier = Modifier) {
    if (text.isNotEmpty()) AppText(text, HiStoriaType.body(16f, 21f), HiStoriaColors.Muted, modifier)
}

/** Una cosa da sapere, che non si regola: il nome e quello che vale adesso. */
internal class Fact(val name: String, val value: String, val warning: Boolean = false)

@Composable
internal fun FactSheet(facts: List<Fact>) {
    Sheet {
        facts.forEachIndexed { index, fact ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) { }
                    .padding(
                        start = contentStart(),
                        top = if (index == 0) 9.dp else 7.dp,
                        end = contentEnd(),
                        bottom = 8.dp
                    ),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AppText(fact.name, HiStoriaType.body(16f, 21f), HiStoriaColors.Muted)
                Box(Modifier.weight(1f), contentAlignment = Alignment.TopEnd) {
                    BasicText(
                        text = fact.value,
                        style = HiStoriaType.body(16f, 21f, weight = if (fact.warning) 850 else 650)
                            .copy(color = HiStoriaColors.Night, textAlign = TextAlign.End),
                        modifier = if (fact.warning) {
                            Modifier.background(HiStoriaColors.Yellow).padding(horizontal = 7.dp)
                        } else {
                            Modifier
                        }
                    )
                }
            }
        }
    }
}

/** La versione dell'app installata, com'è scritta nel suo pacchetto. */
@Composable
internal fun rememberAppVersion(): String {
    val context = LocalContext.current
    return remember(context) {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
    }
}
