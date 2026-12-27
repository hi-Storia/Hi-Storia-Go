package it.historia.player.ui.screens.management

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import it.historia.player.domain.about.AboutTexts
import it.historia.player.domain.about.Credit
import it.historia.player.ui.Page
import it.historia.player.ui.components.AppText
import it.historia.player.ui.components.LinkRow
import it.historia.player.ui.components.LocalTextLanguage
import it.historia.player.ui.components.SectionTitle
import it.historia.player.ui.components.SettingsPage
import it.historia.player.ui.components.Sheet
import it.historia.player.ui.components.contentEnd
import it.historia.player.ui.components.contentStart
import it.historia.player.ui.theme.HiStoriaColors
import it.historia.player.ui.theme.HiStoriaType
import it.historia.player.ui.theme.LocalScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Che versione è, chi l'ha fatta, che cosa sa di chi la usa e con quali licenze si riusa. */
@Composable
fun AboutPage(back: String, onBack: () -> Unit, onOpen: (Page) -> Unit) {
    SettingsPage(back = back, onBack = onBack, title = "Informazioni") {
        FactSheet(
            listOf(
                Fact("Versione", rememberAppVersion()),
                Fact("Pubblicata da", "Stefano Colarelli"),
                Fact("Logo e audio inclusi", "Stefano Colarelli"),
                Fact("Codice", "github.com/hi-Storia/\nHi-Storia-Go")
            )
        )
        Sheet(Modifier.padding(top = 22.dp)) {
            LinkRow("Privacy", { onOpen(Page.Privacy) }, value = "Nessun dato raccolto")
        }
        SectionTitle("Licenze", top = 26.dp)
        Sheet {
            Credit.entries.forEach { credit ->
                LinkRow(credit.title, { onOpen(Page.License(credit)) }, note = credit.role, value = credit.license)
            }
        }
    }
}

@Composable
fun PrivacyPage(back: String, onBack: () -> Unit) {
    val pieces = rememberAboutText(AboutTexts.PRIVACY)
    SettingsPage(back = back, onBack = onBack, title = "Privacy", scroll = null) { LongText(pieces) }
}

@Composable
fun LicensePage(credit: Credit, back: String, onBack: () -> Unit) {
    val pieces = rememberAboutText(credit.file)
    SettingsPage(back = back, onBack = onBack, title = credit.license, note = credit.title, scroll = null) {
        CompositionLocalProvider(LocalTextLanguage provides credit.language) { LongText(pieces) }
    }
}

@Composable
private fun rememberAboutText(file: String): List<AboutTexts.Piece> {
    val assets = LocalContext.current.assets
    val pieces by produceState(emptyList<AboutTexts.Piece>(), file) {
        value = withContext(Dispatchers.IO) {
            AboutTexts.pieces(assets.open("${AboutTexts.FOLDER}/$file").bufferedReader().use { it.readText() })
        }
    }
    return pieces
}

@Composable
private fun LongText(pieces: List<AboutTexts.Piece>) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = contentStart(),
            top = if (LocalScreen.current.landscape) 14.dp else 0.dp,
            end = contentEnd(),
            bottom = 20.dp
        ),
        verticalArrangement = Arrangement.spacedBy(17.dp)
    ) {
        items(pieces) { piece ->
            if (piece.heading) {
                AppText(
                    text = piece.text,
                    style = HiStoriaType.strong(19f, 24f),
                    color = HiStoriaColors.Night,
                    modifier = Modifier.padding(top = 7.dp).semantics { heading() },
                    balanced = true
                )
            } else {
                val item = piece.text.removePrefix("- ")
                Row(
                    modifier = Modifier.semantics(mergeDescendants = true) { },
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    if (item != piece.text) AppText("•", HiStoriaType.body(16f, 22f), HiStoriaColors.Petrol)
                    AppText(item, HiStoriaType.body(16f, 22f), HiStoriaColors.Ink)
                }
            }
        }
    }
}
