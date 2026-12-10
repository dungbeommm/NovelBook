package com.novel.book.app

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import com.novel.book.app.engine.auth.GoogleAuthCoordinator

/**
 * Activity trong suốt nhận redirect URI sau khi người dùng xác nhận OAuth Google trên Chrome Custom Tabs.
 */
class GoogleOAuthCallbackActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        deliverRedirect(intent?.data)
        finish()
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        deliverRedirect(intent?.data)
        finish()
    }

    private fun deliverRedirect(uri: Uri?) {
        if (uri == null) return
        val expected = Uri.parse(GoogleAuthCoordinator.getOAuthRedirectUri(this))
        if (uri.scheme == expected.scheme &&
            uri.encodedAuthority == expected.encodedAuthority &&
            uri.encodedPath == expected.encodedPath
        ) {
            GoogleAuthCoordinator.deliverOAuthRedirect(uri)
        }
    }
}
