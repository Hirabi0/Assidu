package app.resolutions

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val model = viewModel<AppModel>()
            AppTheme(model.style, model.light) {
                // La barre d'état suit le thème choisi, pas celui du téléphone.
                val night = MaterialTheme.colorScheme.background.luminance() < 0.5f
                SideEffect {
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = !night
                        isAppearanceLightNavigationBars = !night
                    }
                }
                LifecycleResumeEffect(Unit) {
                    model.refreshDate()
                    onPauseOrDispose { }
                }
                // Gardés ici pour retrouver les onglets au même endroit en revenant du formulaire.
                val scroll = rememberLazyListState()
                val dayScroll = rememberLazyListState()
                AnimatedContent(
                    targetState = model.draft,
                    modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
                    contentKey = { it != null },
                    transitionSpec = {
                        if (targetState != null) (fadeIn() + slideInVertically { it / 12 }) togetherWith fadeOut()
                        else fadeIn() togetherWith (fadeOut() + slideOutVertically { it / 12 })
                    },
                    label = "écran",
                ) { draft -> if (draft == null) Tabs(model, dayScroll, scroll) else Form(model, draft) }
            }
        }
    }
}
