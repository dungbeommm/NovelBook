package com.novel.book.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import com.novel.book.app.engine.auth.GoogleAuthCoordinator

/**
 * Activity trong suốt nhận redirect URI sau khi người dùng xác nhận OAuth Google trên Chrome Custom Tabs.
 */
class GoogleOAuthCallbackActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        GoogleAuthCoordinator.deliverOAuthRedirect(intent?.data)
        finish()
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        GoogleAuthCoordinator.deliverOAuthRedirect(intent?.data)
        finish()
    }
}
