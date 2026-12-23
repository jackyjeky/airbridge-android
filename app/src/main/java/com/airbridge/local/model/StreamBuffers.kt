package com.airbridge.local.model

/**
 * The one I/O buffer size of the transfer paths, in bytes. 256 KB is the
 * measured sweet spot for local Wi-Fi: big enough to keep the socket busy,
 * small enough to stay well inside memory on a cheap phone.
 */
object StreamBuffers {

    const val IO_BYTES = 256 * 1024

    /**
     * A larger buffer for writes into MediaStore / scoped storage: 512 KB keeps
     * the FUSE overhead down on the upload path while downloads stay at 256 KB.
     */
    const val UPLOAD_BYTES = 512 * 1024

    /** A fresh buffer for one stream, allocated once and reused in its loop. */
    fun newBuffer(): ByteArray = ByteArray(IO_BYTES)
}
