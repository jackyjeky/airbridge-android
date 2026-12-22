package com.airbridge.local.storage

import java.io.File

/** Path checks for anything a client names. */
object SafePaths {

    /**
     * `baseDir/childName`, but only while it really stays inside [baseDir].
     * The separator in the prefix check matters: without it
     * `/partial_uploads_evil` would pass as inside `/partial_uploads`.
     */
    fun resolveSafeChildFile(baseDir: File, childName: String): File {
        val canonicalBase = baseDir.canonicalFile
        val canonicalTarget = File(canonicalBase, childName).canonicalFile
        if (!canonicalTarget.path.startsWith(canonicalBase.path + File.separator)) {
            throw SecurityException("Path keluar dari folder yang diizinkan: $childName")
        }
        return canonicalTarget
    }
}
