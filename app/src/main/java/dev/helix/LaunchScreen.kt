package dev.helix

import android.animation.ValueAnimator
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.*

@Composable
fun BootBrand(progress: Float) {
    val displaced = when {
        progress < .15f -> 0f
        progress < .35f -> (progress - .15f) / .20f
        progress < .72f -> 1f
        else -> ((1f - progress) / .28f).coerceIn(0f,1f)
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text("HELIX", fontFamily = numerals, fontSize = 46.sp, letterSpacing = 5.sp,
            modifier = Modifier.offset(x = 24.dp).graphicsLayer { alpha = displaced })
        Icon(painterResource(R.drawable.ic_helix), contentDescription = "Helix",
            modifier = Modifier.size(56.dp).offset(x = (-76 * displaced).dp), tint = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
fun LaunchScreen(state: LaunchState, busy: Boolean, beginPermissions: () -> Unit, continueBluetooth: () -> Unit,
                 openGitHub: () -> Unit, content: @Composable () -> Unit) {
    if (!state.brandDone) {
        val progress = remember { Animatable(0f) }
        LaunchedEffect(Unit) {
            if (ValueAnimator.areAnimatorsEnabled()) progress.animateTo(1f, tween(1250, easing = LinearEasing))
            state.brandDone = true
        }
        BootBrand(progress.value)
    } else if (state.complete) content()
    else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.Center) {
        Icon(painterResource(R.drawable.ic_helix), null, Modifier.size(48.dp), tint = lime)
        Spacer(Modifier.height(24.dp))
        when (state.step) {
            SetupStep.INTRO -> {
                Text("YOUR STRAP. YOUR DATA.", style = MaterialTheme.typography.headlineLarge)
                Spacer(Modifier.height(16.dp))
                Text("Meet Helix, an MIT open-source project for a better Amazfit Helio Strap experience.")
                Text("Explore the code on GitHub. Share ideas and report problems there, keeping personal health data out of public issues.", color = muted)
                TextButton(openGitHub) { Text("VIEW PROJECT ON GITHUB") }
                Button({ state.step = SetupStep.PRIVACY }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("GET STARTED") }
            }
            SetupStep.PRIVACY -> {
                Text("PRIVATE BY DESIGN", style = MaterialTheme.typography.headlineLarge)
                Spacer(Modifier.height(16.dp))
                Text("Health Connect read access imports history from the apps you permit. Nearby devices access finds the strap and receives live heart rate. Notifications let you stop collection outside Helix.")
                Spacer(Modifier.height(12.dp))
                Text("Helix has no backend, account or Internet permission. Its health data stays in private local storage. Opening GitHub and sharing a report are deliberate external actions. Zepp controls its own synchronization.", color = muted)
                Text("Screenshots are allowed and may contain your health data.", color = muted)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(state.autoConnect, { state.autoConnect = it })
                    Text("Start live tracking when I open Helix", Modifier.padding(start = 12.dp))
                }
                Button(beginPermissions, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("CONTINUE TO PERMISSIONS") }
            }
            SetupStep.HEALTH -> {
                Text("HISTORY ACCESS", style = MaterialTheme.typography.headlineLarge)
                Text("Choose the Health Connect reads you want to allow. Missing reads can be enabled later.")
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                else Button(continueBluetooth, Modifier.fillMaxWidth()) { Text("CONTINUE") }
            }
            SetupStep.BLUETOOTH -> {
                Text("CONNECT YOUR STRAP", style = MaterialTheme.typography.headlineLarge)
                Text("Allow Nearby devices for live heart rate. You can use history even if Bluetooth permission is denied.")
                Button(continueBluetooth, Modifier.fillMaxWidth()) { Text("CONTINUE") }
            }
            else -> Unit
        }
    }
}
