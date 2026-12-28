package dev.helix

import android.animation.ValueAnimator
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.*
import androidx.compose.ui.semantics.clearAndSetSemantics

fun brandDisplacement(progress: Float): Float = when {
    progress < .12f -> 0f
    progress < .38f -> FastOutSlowInEasing.transform(((progress - .12f) / .26f).coerceIn(0f, 1f))
    progress < .62f -> 1f
    else -> 1f - FastOutSlowInEasing.transform(((progress - .62f) / .38f).coerceIn(0f, 1f))
}

fun brandWordAlpha(progress: Float) = LinearOutSlowInEasing.transform(((brandDisplacement(progress) - .65f)/.35f).coerceIn(0f,1f))

@Composable fun BootBrand(progress: Float) = BootBrand { progress }

@Composable
fun BootBrand(progress: () -> Float) {
    androidx.compose.ui.layout.Layout(modifier = Modifier.fillMaxSize(), content = {
        Icon(painterResource(R.drawable.ic_helix), "Helix", Modifier.size(44.dp), tint = MaterialTheme.colorScheme.onSurface)
        Text("HELIX", fontFamily = numerals, fontSize = 40.sp, letterSpacing = 4.sp, maxLines = 1)
    }) { children, constraints ->
        val icon = children[0].measure(constraints.copy(minWidth = 0, minHeight = 0))
        val gap = 12.dp.roundToPx()
        val word = children[1].measure(constraints.copy(minWidth = 0, minHeight = 0,
            maxWidth = (constraints.maxWidth - icon.width - gap).coerceAtLeast(0)))
        val left = (constraints.maxWidth - icon.width - gap - word.width) / 2
        val travel = (constraints.maxWidth - icon.width) / 2 - left
        layout(constraints.maxWidth, constraints.maxHeight) {
            icon.placeRelativeWithLayer(left, (constraints.maxHeight - icon.height) / 2) {
                translationX = travel * (1f - brandDisplacement(progress()))
            }
            word.placeRelativeWithLayer(left + icon.width + gap, (constraints.maxHeight - word.height) / 2) {
                alpha = brandWordAlpha(progress())
            }
        }
    }
}

@Composable
fun LaunchScreen(state: LaunchState, busy: Boolean, beginPermissions: () -> Unit, continueBluetooth: () -> Unit,
                 openGitHub: () -> Unit, content: @Composable () -> Unit) {
    val progress = remember { Animatable(if (state.brandDone) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!state.brandDone) {
            if (ValueAnimator.areAnimatorsEnabled()) progress.animateTo(1f, tween(900, easing = LinearEasing))
            state.brandDone = true
        }
    }
    Box(Modifier.fillMaxSize()) {
        Box(if(state.brandDone) Modifier else Modifier.clearAndSetSemantics {}) {
            SetupContent(state, busy, beginPermissions, continueBluetooth, openGitHub, content)
        }
        if (!state.brandDone) BrandOverlay { progress.value }
    }
}

@Composable
fun BrandOverlay(progress: () -> Float) {
    Box(Modifier.fillMaxSize()
        .graphicsLayer { alpha = 1f - LinearOutSlowInEasing.transform(((progress() - .82f)/.18f).coerceIn(0f,1f)) }
        .background(MaterialTheme.colorScheme.background)
        .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } }) {
        BootBrand(progress)
    }
}

@Composable
private fun SetupContent(state: LaunchState, busy: Boolean, beginPermissions: () -> Unit, continueBluetooth: () -> Unit,
                         openGitHub: () -> Unit, content: @Composable () -> Unit) {
    if (state.complete) content()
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
                Text("Helix has no backend, account or Internet permission. Its health data stays in private local storage. You can separately opt in to sharing completed activities with Health Connect, where other authorized apps may read them. Opening GitHub and sharing a report are deliberate external actions. Zepp controls its own synchronization.", color = muted)
                Text("Screenshots are allowed and may contain your health data.", color = muted)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Start live tracking when I open Helix", Modifier.weight(1f).padding(end = 12.dp))
                    Switch(state.autoConnect, { state.autoConnect = it })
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
