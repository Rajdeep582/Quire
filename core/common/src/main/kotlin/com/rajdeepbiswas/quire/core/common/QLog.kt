package com.rajdeepbiswas.quire.core.common

/**
 * Logging facade (docs/04-architecture.md §7). Never pass user content (titles, notes, diary).
 * Release builds install a sink that drops debug/info.
 */
object QLog {
    fun interface Sink {
        fun log(level: Level, tag: String, message: String, error: Throwable?)
    }

    enum class Level { Debug, Info, Warn, Error }

    @Volatile
    private var sink: Sink = Sink { _, _, _, _ -> }

    fun install(sink: Sink) {
        this.sink = sink
    }

    fun d(tag: String, message: String) = sink.log(Level.Debug, tag, message, null)
    fun i(tag: String, message: String) = sink.log(Level.Info, tag, message, null)
    fun w(tag: String, message: String, error: Throwable? = null) = sink.log(Level.Warn, tag, message, error)
    fun e(tag: String, message: String, error: Throwable? = null) = sink.log(Level.Error, tag, message, error)
}
