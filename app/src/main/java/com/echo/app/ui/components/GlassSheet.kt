package com.echo.app.ui.components

import android.os.Build
import android.view.WindowManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import com.echo.app.ui.theme.EchoColors
import com.echo.app.ui.theme.Glass
import com.echo.app.ui.theme.glass

/**
 * Bottom sheet drawn as dark glass. On Android 12+ it asks the system to blur what is
 * behind the sheet's window (cheap, done by the compositor). Older versions get the
 * same look with a plain dark scrim.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun GlassSheet(
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.Transparent,
        scrimColor = Color.Black.copy(alpha = 0.45f),
        shape = Glass.SheetShape,
        dragHandle = null,
    ) {
        WindowBlurBehind(radiusPx = 40)
        Column(
            Modifier
                .fillMaxWidth()
                .background(EchoColors.Black.copy(alpha = 0.55f), Glass.SheetShape)
                .glass(Glass.SheetShape, fill = 0.10f)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp),
        ) {
            Box(
                Modifier
                    .padding(bottom = 16.dp)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(EchoColors.White40)
                    .align(androidx.compose.ui.Alignment.CenterHorizontally),
            )
            content()
        }
    }
}

@Composable
private fun WindowBlurBehind(radiusPx: Int) {
    if (Build.VERSION.SDK_INT < 31) return
    val view = LocalView.current
    SideEffect { applyBlur(view, radiusPx) }
}

@androidx.annotation.RequiresApi(31)
private fun applyBlur(view: android.view.View, radiusPx: Int) {
    try {
        val dialogWindow = (view.parent as? DialogWindowProvider)?.window
        if (dialogWindow != null) {
            dialogWindow.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            dialogWindow.attributes = dialogWindow.attributes.also { it.blurBehindRadius = radiusPx }
            return
        }
        val root = view.rootView
        val lp = root.layoutParams as? WindowManager.LayoutParams ?: return
        if (lp.blurBehindRadius == radiusPx) return
        lp.flags = lp.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
        lp.blurBehindRadius = radiusPx
        root.context.getSystemService(WindowManager::class.java).updateViewLayout(root, lp)
    } catch (_: Exception) {
        // Blur is decoration only. Ignore any window that refuses it.
    }
}
