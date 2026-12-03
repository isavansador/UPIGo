package com.upigo.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.upigo.app.core.hardware.CameraCaptureHelper
import com.upigo.app.domain.model.ThemeMode
import com.upigo.app.ui.components.DefaultShimmerSkeleton
import com.upigo.app.ui.navigation.MainAppState
import com.upigo.app.ui.navigation.MainViewModel
import com.upigo.app.ui.navigation.UpigoNavHost
import com.upigo.app.ui.screens.intro.UpigoIntroScreen
import com.upigo.app.ui.theme.UpigoTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var cameraCaptureHelper: CameraCaptureHelper

    private val mainViewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val appState by mainViewModel.uiState.collectAsStateWithLifecycle()
            var showIntro by rememberSaveable { mutableStateOf(true) }
            val themeMode = when (val state = appState) {
                MainAppState.Loading -> ThemeMode.SYSTEM
                is MainAppState.Ready -> state.themeMode
            }

            UpigoTheme(themeMode = themeMode) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AnimatedContent(
                        targetState = showIntro,
                        transitionSpec = {
                            fadeIn(animationSpec = tween(420)) togetherWith
                                fadeOut(animationSpec = tween(420))
                        },
                        label = "upigo_intro_transition"
                    ) { isIntroVisible ->
                        if (isIntroVisible) {
                            UpigoIntroScreen(
                                onFinished = { showIntro = false }
                            )
                        } else {
                            when (val state = appState) {
                                MainAppState.Loading -> {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .statusBarsPadding()
                                    ) {
                                        DefaultShimmerSkeleton()
                                    }
                                }
                                is MainAppState.Ready -> {
                                    UpigoNavHost(
                                        isLoggedIn = state.authSession.isLoggedIn,
                                        cameraCaptureHelper = cameraCaptureHelper,
                                        onReplayIntro = { showIntro = true }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
