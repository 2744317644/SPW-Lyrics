package dev.gaboron.spwlyrics.diagnostics

/**
 * Minimal standalone logging facade retained for shared modules originally written for the SPW
 * plugin host. Messages are routed to the JVM system logger instead of the plugin log files.
 */
internal object PluginLog {
    private val logger = System.getLogger("SPW Lyrics")

    fun info(event: String) {
        logger.log(System.Logger.Level.INFO, event)
    }

    inline fun detail(event: () -> String) {
        // Detailed provider diagnostics are intentionally disabled in the standalone app.
    }

    inline fun debug(event: () -> String) {
        // Debug diagnostics are intentionally disabled in the standalone app.
    }

    fun warning(event: String, failure: Throwable? = null) {
        if (failure != null) {
            logger.log(System.Logger.Level.WARNING, event, failure)
        } else {
            logger.log(System.Logger.Level.WARNING, event)
        }
    }

    fun taskFailure(event: String, failure: Throwable) {
        if (failure is InterruptedException || failure is java.util.concurrent.CancellationException ||
            Thread.currentThread().isInterrupted) return
        warning(event, failure)
    }

    fun hostWarning(event: String, failure: Throwable? = null) {
        warning(event, failure)
    }
}
