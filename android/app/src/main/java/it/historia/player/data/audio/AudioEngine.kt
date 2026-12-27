package it.historia.player.data.audio

interface AudioEngine {
    /** Falso se il file non c'è o non si apre: allora non arriva nemmeno la fine. */
    fun playAsset(assetPath: String): Boolean
    fun setMainVolume(volume: Float)
    fun playEffectAsset(assetPath: String)
    fun playBackgroundAsset(assetPath: String)
    fun setBackgroundVolumeLevels(fullVolume: Float, duckedVolume: Float)
    fun setBackgroundDucked(ducked: Boolean)
    fun stopBackground()
    fun playbackPositionMs(): Long
    fun playbackDurationMs(): Long
    /** Chiamato quando la voce finisce, anche se finisce per un errore. */
    fun setOnPlaybackEnded(listener: (() -> Unit)?)
    fun stop()
    fun release()
}
