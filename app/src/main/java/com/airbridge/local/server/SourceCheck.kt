package com.airbridge.local.server

/** Whether a shared file is still the one we promised to send. */
enum class SourceState { OK, MISSING, CHANGED }

/** The decision about a source file, kept pure for tests. */
object SourceCheck {

    /**
     * [exists] is the resolver's answer; [actualSize] is -1 when it does not
     * know. A changed size means the file was replaced or edited after the
     * session started, so the byte proof would not match.
     */
    fun state(exists: Boolean, declaredSize: Long, actualSize: Long): SourceState = when {
        !exists -> SourceState.MISSING
        declaredSize > 0L && actualSize > 0L && declaredSize != actualSize -> SourceState.CHANGED
        else -> SourceState.OK
    }
}
