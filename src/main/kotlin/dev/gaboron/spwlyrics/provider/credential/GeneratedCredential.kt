package dev.gaboron.spwlyrics.provider.credential

import dev.gaboron.spwlyrics.provider.ProviderHttpClient

/**
 * Standalone build replacement for the credential class that the upstream plugin build generates from
 * private provisioning material. Without that provisioning LrcShare stays unavailable, exactly like an
 * official build produced without credentials.
 */
internal class GeneratedCredential private constructor() {
    companion object {
        @JvmStatic
        fun available(): Boolean = false

        @JvmStatic
        fun identity(): String = ""

        @JvmStatic
        fun request(http: ProviderHttpClient, path: String, session: String?): String =
            throw IllegalStateException("此构建未包含 LrcShare 凭据。")
    }
}
