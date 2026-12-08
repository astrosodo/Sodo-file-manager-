package com.sodo.filemanager.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sodo.filemanager.data.Screen
import com.sodo.filemanager.ui.screens.BrowserScreen
import com.sodo.filemanager.ui.screens.SettingsScreen
import com.sodo.filemanager.ui.screens.TrashScreen
import com.sodo.filemanager.ui.theme.SodoTheme

@Composable
fun SodoApp(vm: FileManagerViewModel = viewModel()) {
    val prefs by vm.prefs.collectAsState()

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        SodoTheme(darkTheme = prefs.darkTheme, seed = prefs.seedColor) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background,
            ) {
                StoragePermissionGate {
                    AnimatedContent(
                        targetState = vm.screen,
                        transitionSpec = {
                            val forward = targetState.ordinal > initialState.ordinal
                            val direction = if (forward) 1 else -1
                            (
                                slideInHorizontally { width -> direction * width / 5 } + fadeIn()
                                ) togetherWith (
                                slideOutHorizontally { width -> -direction * width / 5 } + fadeOut()
                                )
                        },
                        label = "screen",
                    ) { screen ->
                        when (screen) {
                            Screen.BROWSER -> BrowserScreen(vm)
                            Screen.TRASH -> TrashScreen(vm)
                            Screen.SETTINGS -> SettingsScreen(vm)
                        }
                    }
                }
            }
        }
    }
}
