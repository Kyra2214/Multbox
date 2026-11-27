package com.kyra2214.multbox.platform.webview

import java.security.MessageDigest

object BoxWebProfileIdentity {
    fun profileName(boxId: String): String {
        require(boxId.isNotBlank()) { "Box id must not be blank." }
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(boxId.toByteArray(Charsets.UTF_8))
        val stableId = digest.joinToString("") { byte ->
            "%02x".format(byte.toInt() and 0xff)
        }
        return "multbox_${stableId.take(32)}"
    }
}
