package io.github.payne10.mypolar

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.visible
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import io.github.payne10.mypolar.ui.insights.InsightsScreen
import io.github.payne10.mypolar.ui.manage.ManageScreen
import io.github.payne10.mypolar.ui.onboarding.OnboardingScreen
import io.github.payne10.mypolar.ui.safety.SafetyScreen
import io.github.payne10.mypolar.ui.theme.MyPolarTheme
import io.github.payne10.mypolar.ui.timeline.TimelineScreen
import io.github.payne10.mypolar.ui.today.TodayScreen
import io.github.payne10.mypolar.reminders.HealthSyncWorker

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Keep the Health Connect pull alive even if the user never opens Manage.
        HealthSyncWorker.ensureDailySchedule(this)
        setContent {
            val prefs = remember { getSharedPreferences("mypolar_prefs", Context.MODE_PRIVATE) }
            var dynamicColor by remember { mutableStateOf(prefs.getBoolean("dynamic_color", false)) }
            var showSteps by remember { mutableStateOf(prefs.getBoolean("show_steps", true)) }
            MyPolarTheme(dynamicColor = dynamicColor) {
                MyPolarRoot(
                    dynamicColor = dynamicColor,
                    onDynamicColorChange = { value ->
                        prefs.edit().putBoolean("dynamic_color", value).apply()
                        dynamicColor = value
                    },
                    showSteps = showSteps,
                    onShowStepsChange = { value ->
                        prefs.edit().putBoolean("show_steps", value).apply()
                        showSteps = value
                    },
                )
            }
        }
    }
}

@Composable
private fun MyPolarRoot(
    dynamicColor: Boolean,
    onDynamicColorChange: (Boolean) -> Unit,
    showSteps: Boolean,
    onShowStepsChange: (Boolean) -> Unit,
) {
    SystemBarStyle()
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("mypolar_prefs", Context.MODE_PRIVATE) }
    var onboarded by remember { mutableStateOf(prefs.getBoolean("onboarding_done", false)) }

    if (!onboarded) {
        OnboardingScreen(onDone = {
            prefs.edit().putBoolean("onboarding_done", true).apply()
            onboarded = true
        })
    } else {
        MyPolarApp(dynamicColor, onDynamicColorChange, showSteps, onShowStepsChange)
    }
}

/** Keeps status/nav bar icons legible in both light and dark mode. */
@Composable
private fun SystemBarStyle() {
    val isDark = isSystemInDarkTheme()
    val view = LocalView.current
    SideEffect {
        val activity = generateSequence(view.context) { (it as? ContextWrapper)?.baseContext }
            .firstOrNull { it is Activity } as? Activity
        activity?.window?.let { window ->
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !isDark
                isAppearanceLightNavigationBars = !isDark
            }
        }
    }
}

@Composable
fun MyPolarApp(
    dynamicColor: Boolean,
    onDynamicColorChange: (Boolean) -> Unit,
    showSteps: Boolean,
    onShowStepsChange: (Boolean) -> Unit,
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                    label = { Text("Today") },
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Filled.DateRange, contentDescription = null) },
                    label = { Text("Timeline") },
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.AutoMirrored.Filled.List, contentDescription = null) },
                    label = { Text("Insights") },
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Filled.Info, contentDescription = null) },
                    label = { Text("Safety") },
                )
                NavigationBarItem(
                    selected = selectedTab == 4,
                    onClick = { selectedTab = 4 },
                    icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                    label = { Text("Manage") },
                )
            }
        }
    ) { innerPadding ->
        // All tabs stay composed (visibility-gated) so switching is instant and
        // scroll positions survive.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            TodayScreen(modifier = Modifier.fillMaxSize().visible(selectedTab == 0))
            TimelineScreen(modifier = Modifier.fillMaxSize().visible(selectedTab == 1))
            InsightsScreen(modifier = Modifier.fillMaxSize().visible(selectedTab == 2), showSteps = showSteps, visible = selectedTab == 2)
            SafetyScreen(modifier = Modifier.fillMaxSize().visible(selectedTab == 3))
            ManageScreen(
                dynamicColor = dynamicColor,
                onDynamicColorChange = onDynamicColorChange,
                showSteps = showSteps,
                onShowStepsChange = onShowStepsChange,
                modifier = Modifier.fillMaxSize().visible(selectedTab == 4),
            )
        }
    }
}
