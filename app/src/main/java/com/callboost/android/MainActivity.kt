package com.callboost.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.callboost.android.presentation.CallBoostDestination
import com.callboost.android.presentation.CallBoostUiState
import com.callboost.android.presentation.CallBoostViewModel
import com.callboost.android.presentation.dashboard.DashboardScreen
import com.callboost.android.presentation.diagnostics.DiagnosticsScreen
import com.callboost.android.presentation.onboarding.OnboardingScreen
import com.callboost.android.presentation.profiles.ProfilesScreen
import com.callboost.android.presentation.settings.SettingsScreen
import com.callboost.android.ui.theme.CallBoostBackground
import com.callboost.android.ui.theme.CallBoostError
import com.callboost.android.ui.theme.CallBoostPrimaryAccent
import com.callboost.android.ui.theme.CallBoostPrimaryContainer
import com.callboost.android.ui.theme.CallBoostSurface
import com.callboost.android.ui.theme.CallBoostTextPrimary
import com.callboost.android.ui.theme.CallBoostTextSecondary
import com.callboost.android.ui.theme.CallBoostTheme
import com.callboost.android.ui.theme.CallBoostMotion
import com.callboost.android.ui.theme.rememberReducedMotion

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CallBoostTheme {
                val callBoostViewModel: CallBoostViewModel = viewModel()
                val uiState by callBoostViewModel.uiState.collectAsStateWithLifecycle()

                CallBoostRootApp(
                    uiState = uiState,
                    viewModel = callBoostViewModel
                )
            }
        }
    }
}

private data class NavDestinationSpec(
    val destination: CallBoostDestination,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val NAV_ITEMS = listOf(
    NavDestinationSpec(
        destination = CallBoostDestination.DASHBOARD,
        selectedIcon = Icons.Filled.Dashboard,
        unselectedIcon = Icons.Outlined.Dashboard
    ),
    NavDestinationSpec(
        destination = CallBoostDestination.PROFILES,
        selectedIcon = Icons.Filled.GraphicEq,
        unselectedIcon = Icons.Outlined.GraphicEq
    ),
    NavDestinationSpec(
        destination = CallBoostDestination.DIAGNOSTICS,
        selectedIcon = Icons.Filled.Analytics,
        unselectedIcon = Icons.Outlined.Analytics
    ),
    NavDestinationSpec(
        destination = CallBoostDestination.PERMISSIONS,
        selectedIcon = Icons.Filled.Security,
        unselectedIcon = Icons.Outlined.Security
    ),
    NavDestinationSpec(
        destination = CallBoostDestination.SETTINGS,
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings
    )
)

@Composable
fun CallBoostRootApp(
    uiState: CallBoostUiState,
    viewModel: CallBoostViewModel
) {
    var currentDestination by rememberSaveable { mutableStateOf(CallBoostDestination.DASHBOARD) }
    val haptics = LocalHapticFeedback.current
    val reducedMotion = rememberReducedMotion()

    // Mandatory BackHandler for non-home destinations
    BackHandler(enabled = currentDestination != CallBoostDestination.DASHBOARD) {
        currentDestination = CallBoostDestination.DASHBOARD
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = CallBoostBackground,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useNavigationRail) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(0.5.dp)
                                .background(Color.White.copy(alpha = 0.08f))
                        )
                        NavigationBar(
                            containerColor = CallBoostSurface.copy(alpha = 0.88f),
                            tonalElevation = 0.dp
                        ) {
                            NAV_ITEMS.forEach { item ->
                                val isSelected = currentDestination == item.destination
                                val showMissingPermBadge =
                                    item.destination == CallBoostDestination.PERMISSIONS &&
                                        !uiState.permissions.allCoreGranted

                                NavigationBarItem(
                                    selected = isSelected,
                                    onClick = {
                                        if (!isSelected) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            currentDestination = item.destination
                                        }
                                    },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (showMissingPermBadge) {
                                                Badge(containerColor = CallBoostError) {
                                                    Text("${uiState.permissions.missingCount}")
                                                }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (isSelected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.destination.label
                                        )
                                    }
                                },
                                label = {
                                    Text(
                                        text = item.destination.label,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = CallBoostPrimaryAccent,
                                    selectedTextColor = CallBoostTextPrimary,
                                    indicatorColor = CallBoostPrimaryContainer,
                                    unselectedIconColor = CallBoostTextSecondary,
                                    unselectedTextColor = CallBoostTextSecondary
                                ),
                                modifier = Modifier.testTag("nav_${item.destination.route}")
                            )
                        }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = CallBoostSurface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        NAV_ITEMS.forEach { item ->
                            val isSelected = currentDestination == item.destination
                            NavigationRailItem(
                                selected = isSelected,
                                onClick = { currentDestination = item.destination },
                                icon = {
                                    Icon(
                                        imageVector = if (isSelected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.destination.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = item.destination.label,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = CallBoostPrimaryAccent,
                                    selectedTextColor = CallBoostTextPrimary,
                                    indicatorColor = CallBoostPrimaryContainer,
                                    unselectedIconColor = CallBoostTextSecondary,
                                    unselectedTextColor = CallBoostTextSecondary
                                ),
                                modifier = Modifier.testTag("rail_${item.destination.route}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(modifier = Modifier.widthIn(max = 720.dp)) {
                        AnimatedContent(
                            targetState = currentDestination,
                            transitionSpec = {
                                if (reducedMotion) {
                                    fadeIn(animationSpec = tween(150)) togetherWith
                                        fadeOut(animationSpec = tween(120))
                                } else {
                                    (fadeIn(animationSpec = CallBoostMotion.fluidSpring()) +
                                        scaleIn(
                                            initialScale = 0.985f,
                                            animationSpec = CallBoostMotion.fluidSpring()
                                        )) togetherWith fadeOut(animationSpec = tween(120))
                                }
                            },
                            label = "screenTransition"
                        ) { destination ->
                            when (destination) {
                                CallBoostDestination.DASHBOARD -> DashboardScreen(
                                    uiState = uiState,
                                    onNavigate = { currentDestination = it },
                                    onToggleMonitoring = viewModel::setMonitoringEnabled,
                                    onToggleSimDetection = viewModel::setSimDetectionEnabled,
                                    onToggleVoipDetection = viewModel::setVoipDetectionEnabled,
                                    onToggleExperimentalDsp = viewModel::setExperimentalDspEnabled,
                                    onToggleManualCallSession = viewModel::toggleManualCallSession,
                                    onSetCallVolumeIndex = viewModel::setCallVolumeIndexDirect,
                                    onMaximizeCallVolume = viewModel::maximizePermittedCallVolumeNow,
                                    onRestorePreCallVolume = viewModel::restorePreCallVolumeNow,
                                    onSelectProfileShortcut = viewModel::selectActiveProfileTab
                                )

                                CallBoostDestination.PROFILES -> ProfilesScreen(
                                    selectedCategory = uiState.settings.selectedProfile,
                                    activeRouteCategory = uiState.activeDeviceCategory,
                                    profiles = uiState.profiles,
                                    experimentalDspMasterEnabled = uiState.settings.experimentalDspEnabled,
                                    dspState = uiState.dspState,
                                    onSelectCategory = viewModel::selectActiveProfileTab,
                                    onUpdateProfile = viewModel::updateProfile,
                                    onSetExperimentalDspMaster = viewModel::setExperimentalDspEnabled,
                                    onRunSession0Probe = viewModel::runGlobalSession0CompatibilityProbe,
                                    onToggleVoiceTestPlayer = viewModel::toggleInternalVoiceTestPlayer
                                )

                                CallBoostDestination.DIAGNOSTICS -> DiagnosticsScreen(
                                    uiState = uiState,
                                    onRefreshDiagnostics = viewModel::refreshPermissionsAndHardwareState,
                                    onRunSession0Probe = viewModel::runGlobalSession0CompatibilityProbe,
                                    onTriggerDiagnosticSimState = viewModel::triggerDiagnosticSimStateTransition,
                                    onClearLogs = viewModel::clearDiagnosticLogs
                                )

                                CallBoostDestination.PERMISSIONS -> OnboardingScreen(
                                    permissions = uiState.permissions,
                                    onRefreshPermissions = viewModel::refreshPermissionsAndHardwareState
                                )

                                CallBoostDestination.SETTINGS -> SettingsScreen(
                                    settings = uiState.settings,
                                    profiles = uiState.profiles,
                                    onToggleMonitoring = viewModel::setMonitoringEnabled,
                                    onToggleSimDetection = viewModel::setSimDetectionEnabled,
                                    onToggleVoipDetection = viewModel::setVoipDetectionEnabled,
                                    onToggleExperimentalDsp = viewModel::setExperimentalDspEnabled,
                                    onToggleNotifications = viewModel::setNotificationEnabled,
                                    onResetProfiles = viewModel::resetAllProfilesToDefault
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
