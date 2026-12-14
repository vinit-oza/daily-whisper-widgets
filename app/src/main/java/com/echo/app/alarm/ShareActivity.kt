package com.echo.app.alarm

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.lifecycle.lifecycleScope
import androidx.activity.ComponentActivity
import com.echo.app.container
import com.echo.app.share.Sharing
import kotlinx.coroutines.launch

/** Invisible activity: lets a notification's Share button open the chooser (Android 12 blocks receivers doing that). */
class ShareActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getLongExtra(Notifier.EXTRA_QUOTE, -1)
        lifecycleScope.launch {
            container.quotes.byId(id)?.let { Sharing.shareText(this@ShareActivity, it) }
            finish()
        }
    }
}
