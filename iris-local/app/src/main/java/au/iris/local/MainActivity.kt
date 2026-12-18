package au.iris.local

import android.content.ComponentCallbacks2
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import au.iris.local.ui.IrisLocalApp
import au.iris.local.ui.IrisViewModel

class MainActivity : ComponentActivity() {
    private val irisViewModel: IrisViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleQuickActionIntent(intent)
        setContent {
            IrisLocalApp(viewModel = irisViewModel)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleQuickActionIntent(intent)
    }

    private fun handleQuickActionIntent(intent: Intent?) {
        val action = intent?.getStringExtra(EXTRA_QUICK_ACTION)?.trim()?.takeIf { it.isNotEmpty() }
            ?: return
        irisViewModel.triggerQuickAction(action)
        intent.removeExtra(EXTRA_QUICK_ACTION)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
            level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL ||
            level == ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN
        ) {
            irisViewModel.onSystemMemoryTrim(level)
        }
    }

    companion object {
        const val EXTRA_QUICK_ACTION = "iris_quick_action"
        const val ACTION_DICTATE = "dictate"
        const val ACTION_NOTES = "notes"
        const val ACTION_GROUNDING = "grounding"
    }
}
