package it.historia.player.data.project

import it.historia.player.domain.project.AudioGuide
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/** L'audioguida in memoria, sempre uguale a quella su disco: la leggono il lettore e la gestione. */
class GuideRepository(
    private val editor: ProjectEditor,
    private val dispatcher: CoroutineDispatcher = singleThread()
) {
    private val _guide = MutableStateFlow<AudioGuide?>(null)

    /** `null` finché non è stata letta la prima volta. */
    val guide: StateFlow<AudioGuide?> = _guide.asStateFlow()

    suspend fun reload(): AudioGuide = edit { }.let { checkNotNull(_guide.value) }

    /** Le modifiche passano una alla volta, nell'ordine in cui arrivano. */
    suspend fun <T> edit(change: ProjectEditor.() -> T): T = withContext(dispatcher) {
        try {
            editor.change()
        } finally {
            _guide.value = editor.load()
        }
    }

    private companion object {
        @OptIn(ExperimentalCoroutinesApi::class)
        fun singleThread(): CoroutineDispatcher = Dispatchers.IO.limitedParallelism(1)
    }
}
