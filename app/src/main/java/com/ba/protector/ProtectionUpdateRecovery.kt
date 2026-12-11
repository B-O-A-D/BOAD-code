package com.ba.protector

internal object ProtectionUpdateRecovery {
    private val retryDelaysMs = longArrayOf(500L, 1_000L, 2_000L)

    /** Keep retries within the package-replacement broadcast's foreground-start window. */
    fun run(
        tryRestore: () -> Boolean,
        schedule: (delayMs: Long, retry: () -> Unit) -> Unit,
        finish: () -> Unit,
    ) {
        fun attempt(index: Int) {
            if (tryRestore() || index == retryDelaysMs.size) {
                finish()
            } else {
                schedule(retryDelaysMs[index]) { attempt(index + 1) }
            }
        }
        attempt(0)
    }
}
