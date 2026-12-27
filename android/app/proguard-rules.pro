# Regole per R8, che nella release toglie il codice inutilizzato. Le librerie portano le proprie.

# Il codice è pubblico: i nomi restano leggibili, e con loro gli errori segnalati.
-dontobfuscate
-keepattributes SourceFile,LineNumberTable

# Le pagine aperte sono salvate da Android come oggetti serializzati e ricostruite per nome.
-keep class it.historia.player.** implements java.io.Serializable { *; }
