package dev.helix

import android.content.ActivityNotFoundException
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun ActivitiesScreen(activities: LocalActivities, live: Boolean) {
    val context=LocalContext.current
    var kind by rememberSaveable { mutableStateOf(ActivityKind.WALK) }
    var choose by remember { mutableStateOf(false) }
    var handoff by remember { mutableStateOf("") }
    val running=activities.active
    if(running!=null) Panel {
        Text(running.kind.label,style=MaterialTheme.typography.titleLarge)
        Text(running.durationLabel,style=MaterialTheme.typography.displayMedium,fontFamily=numerals)
        Text(if(live) "Recording in Helix" else "Waiting for heart rate · timer continues",color=muted)
        running.average?.let { Text("%.0f bpm average · %s".format(it,readingCount(running.count))) }
        Button({activities.finish()},Modifier.fillMaxWidth().heightIn(min=48.dp)) { Text("Finish activity") }
        Text("Finishing keeps the live connection on.",color=muted,style=MaterialTheme.typography.bodySmall)
    } else Panel {
        Text("Record in Helix",style=MaterialTheme.typography.titleLarge)
        Text("Save a timer and heart-rate summary on this phone. This does not start the strap’s workout mode.",color=muted)
        Box {
            OutlinedButton({choose=true},Modifier.fillMaxWidth().heightIn(min=48.dp)) { Text("Activity · ${kind.label}") }
            DropdownMenu(choose,{choose=false}) {
                ActivityKind.entries.forEach { option -> DropdownMenuItem({Text(option.label)}, {kind=option;choose=false}) }
            }
        }
        Button({activities.start(kind,live)},enabled=live&&activities.ready&&activities.saving==0&&!activities.error,
            modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) { Text("Start recording") }
        if(!live) Text("Connect your strap on Home and wait for a live reading first.",color=muted)
    }
    if(activities.error) {
        Text(when(activities.problem) {
            ActivityStorageIssue.LOAD -> "Saved activities could not be opened. Retry loading."
            ActivityStorageIssue.CLEAR -> "Activities could not be deleted. Nothing has been cleared."
            else -> "Activity could not be saved. Keep Helix open and retry."
        },color=MaterialTheme.colorScheme.error)
        OutlinedButton(activities::retry,enabled=activities.saving==0) {Text("Retry")}
    } else if(activities.saving>0) Text(if(activities.ready) "Saving on your phone…" else "Loading activities…",color=muted)
    Disclosure("Start on the strap") {
        Text("Open Zepp to use its workout controls. Helix cannot yet remotely start a strap workout.")
        OutlinedButton({
            val intent=context.packageManager.getLaunchIntentForPackage(ZEPP)
            handoff=if(intent==null) "Zepp could not be opened. Open it from your phone’s app list." else try {
                context.startActivity(intent);""
            } catch (_:ActivityNotFoundException) { "Zepp could not be opened. Open it from your app list." }
            catch (_:SecurityException) { "Android blocked opening Zepp. Open it from your app list." }
        },Modifier.fillMaxWidth().heightIn(min=48.dp)) {Text("Open Zepp")}
        if(handoff.isNotEmpty())Text(handoff,color=muted)
        Text("Starting in Zepp is a separate action. Its records may appear later after syncing. Helix does not merge them with these local sessions.",color=muted,style=MaterialTheme.typography.bodySmall)
    }
    Text("Recorded in Helix",style=MaterialTheme.typography.titleLarge)
    if(activities.records.isEmpty()&&activities.ready)Text("Your finished activities will appear here.",color=muted)
    val stamp=remember { DateTimeFormatter.ofPattern("EEE d MMM · HH:mm").withZone(ZoneId.systemDefault()) }
    activities.records.forEach { item -> key(item.id) {
        Disclosure("${item.kind.label} · ${item.durationLabel}") {
            Text(stamp.format(item.started),color=muted)
            Text(if(item.end==ActivityEnd.INTERRUPTED) "Interrupted · last saved progress only" else "Finished in Helix")
            SummaryValue("Average heart rate",item.average?.let {"%.0f bpm".format(it)} ?: "No readings", note = readingCount(item.count))
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(24.dp)) {
                SummaryValue("Lowest",item.low?.let {"$it bpm"} ?: "—",modifier=Modifier.weight(1f))
                SummaryValue("Highest",item.high?.let {"$it bpm"} ?: "—",modifier=Modifier.weight(1f))
            }
            Text("Average of received readings, not time-weighted. Gaps add no readings. No distance, calorie estimate or training score is calculated.",color=muted,style=MaterialTheme.typography.bodySmall)
        }
    } }
    if(activities.records.isNotEmpty()) {
        var confirm by remember {mutableStateOf(false)}
        TextButton({confirm=true},enabled=running==null&&activities.saving==0) {Text("Delete Helix activities")}
        if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text("Delete recorded activities?")},
            text={Text("Only activities recorded in Helix are deleted. Zepp, Health Connect and technical reports stay intact.")},
            confirmButton={TextButton({confirm=false;activities.clear()}) {Text("Delete activities")}},
            dismissButton={TextButton({confirm=false}) {Text("Cancel")}})
    }
}

fun readingCount(count: Long) = if(count==1L) "1 reading" else "$count readings"
