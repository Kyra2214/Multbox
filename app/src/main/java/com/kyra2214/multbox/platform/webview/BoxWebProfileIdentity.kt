package com.kyra2214.multbox.platform.webview

import java.security.MessageDigest

object BoxWebProfileIdentity {
    fun profileName(boxId: String, generation: Int = 0): String {
        require(boxId.isNotBlank()) { "Box id must not be blank." }
        require(generation >= 0) { "Profile generation must be non-negative." }
        val digest = MessageDigest.getInstance("SHA-256")
            .digest((if (generation == 0) boxId else "$boxId#$generation").toByteArray(Charsets.UTF_8))
        val stableId = digest.joinToString("") { byte ->
            "%02x".format(byte.toInt() and 0xff)
        }
        return "multbox_${stableId.take(32)}"
    }
}
