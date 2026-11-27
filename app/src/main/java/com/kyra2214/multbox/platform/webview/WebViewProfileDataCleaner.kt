package com.kyra2214.multbox.platform.webview

import androidx.annotation.MainThread
import androidx.webkit.ProfileStore
import androidx.webkit.WebViewFeature
import com.kyra2214.multbox.core.box.BoxProfileDataCleaner
import com.kyra2214.multbox.core.box.ProfileCleanupResult

class WebViewProfileDataCleaner : BoxProfileDataCleaner {
    @MainThread
    override fun deleteProfile(boxId: String, generation: Int): ProfileCleanupResult {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
            return ProfileCleanupResult.Unsupported
        }

        return try {
            val store = ProfileStore.getInstance()
            val profileName = BoxWebProfileIdentity.profileName(boxId, generation)
            if (profileName !in store.getAllProfileNames()) {
                ProfileCleanupResult.RemovedOrAbsent
            } else {
                store.deleteProfile(profileName)
                if (profileName in store.getAllProfileNames()) {
                    ProfileCleanupResult.Failed("The WebView profile still exists after the delete request.")
                } else {
                    ProfileCleanupResult.RemovedOrAbsent
                }
            }
        } catch (error: IllegalStateException) {
            ProfileCleanupResult.Failed(
                error.message ?: "The Box profile is still in use or could not be released."
            )
        } catch (error: UnsupportedOperationException) {
            ProfileCleanupResult.Unsupported
        } catch (error: Exception) {
            ProfileCleanupResult.Failed(
                error.message ?: "The WebView profile could not be deleted."
            )
        }
    }
}
