package dev.helix

import android.content.ActivityNotFoundException
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.records.metadata.Metadata
import java.time.*
import java.time.format.DateTimeFormatter

data class ActivityShortcut(val kind: ActivityKind, val recent: Boolean)
fun recentActivityKinds(local: List<LocalActivity>, imported: List<Workout>): List<ActivityShortcut> {
    val recent=(local.filter {it.end!=ActivityEnd.RUNNING}.map {it.started to it.kind} +
        imported.mapNotNull {w->localKind(w.type)?.let {w.start to it}})
        .sortedByDescending {it.first}.map {it.second}.distinct().take(4)
    return (recent.map {ActivityShortcut(it,true)} + ActivityKind.entries.filter {it !in recent}.map {ActivityShortcut(it,false)}).take(4)
}
// Provider metadata means passive recording OR unknown initiation, not proven workout detection.
fun Workout.passive() = method==Metadata.RECORDING_METHOD_AUTOMATICALLY_RECORDED

@Composable
fun QuickActivities(local: List<LocalActivity>, imported: List<Workout>, open: (ActivityKind)->Unit) {
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Text("Quick start",style=MaterialTheme.typography.titleLarge)
        val choices=recentActivityKinds(local,imported)
        choices.chunked(2).forEach { pair -> Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            pair.forEach { item -> OutlinedButton({open(item.kind)},Modifier.weight(1f).heightIn(min=56.dp),
                contentPadding=PaddingValues(horizontal=12.dp,vertical=10.dp)) {
                Column {Text(item.kind.label);Text(if(item.recent) "Recent" else "Suggested",color=muted,style=MaterialTheme.typography.labelSmall)}
            }}
        }}
    }
}

@Composable
fun ActivitiesScreen(activities: LocalActivities, live: Boolean, data: Snapshots = emptyMap(), energyLabel: String = "Zepp",
    now: Instant = Instant.now(), initialKind: ActivityKind? = null, connect: ()->Unit = {},
    sharing: ActivitySharing? = null, enableSharing: ()->Unit = {}, shareReport: ()->Unit = {}, initialSection: Int = 0, openEnergy: ()->Unit = {}) {
    var kind by rememberSaveable(initialKind) {mutableStateOf(initialKind ?: ActivityKind.WALK)}
    var section by rememberSaveable {mutableIntStateOf(initialSection.coerceIn(0,2))}
    val running=activities.active
    if(running!=null) Panel {
        Text(running.kind.label,style=MaterialTheme.typography.titleLarge)
        Text(running.durationLabel,style=MaterialTheme.typography.displayMedium,fontFamily=numerals)
        Text(if(live) "Recording in Helix" else "Waiting for heart rate · timer continues",color=muted)
        running.average?.let {Text("%.0f bpm average".format(it))}
        Button({activities.finish()},Modifier.fillMaxWidth().heightIn(min=48.dp)) {Text("Finish activity")}
        Text("Live heart rate stays connected.",color=muted,style=MaterialTheme.typography.bodySmall)
    } else Panel {
        Text("Start an activity",style=MaterialTheme.typography.titleLarge)
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            ActivityKind.entries.forEach {option -> FilterChip(option==kind,{kind=option},label={Text(option.label)},modifier=Modifier.heightIn(min=48.dp))}
        }
        Button({activities.start(kind,live)},enabled=live&&activities.ready&&activities.saving==0&&!activities.error,
            modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) {Text("Start ${kind.label.lowercase()}")}
        if(!live) {
            Text("Connect for live heart rate before you start.",color=muted)
            OutlinedButton(connect,Modifier.fillMaxWidth().heightIn(min=48.dp)) {Text("Connect strap")}
        }
        Text("Helix records time and heart rate. Strap workout mode stays separate.",color=muted,style=MaterialTheme.typography.bodySmall)
    }
    if(activities.error) {
        Text(when(activities.problem) {
            ActivityStorageIssue.LOAD -> "Could not open saved activities. Retry loading."
            ActivityStorageIssue.CLEAR -> "Could not delete activities. Retry to clear them."
            else -> "Could not save your activity. Keep Helix open and retry."
        },color=MaterialTheme.colorScheme.error)
        OutlinedButton(activities::retry,enabled=activities.saving==0) {Text("Retry")}
    } else if(activities.saving>0) Text(if(activities.ready) "Saving on your phone…" else "Loading activities…",color=muted)
    DailyActivityEnergy(data,now,energyLabel,openEnergy)
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        listOf("Recent","Automatic","Supported").forEachIndexed {i,title -> FilterChip(i==section,{section=i},label={Text(title)},modifier=Modifier.heightIn(min=48.dp))}
    }
    val snapshot=data[Tile.EXERCISE]
    val imported=snapshot?.first?.workouts.orEmpty()
    when(section) {
        0 -> {
            Text("Recorded in Helix",style=MaterialTheme.typography.titleLarge)
            if(activities.records.isEmpty()&&activities.ready)Text("Your finished activities will appear here.",color=muted)
            activities.records.forEach {item -> key(item.clientKey) {LocalActivityRow(item,activities.sharingEnabled)}}
            Text("From Zepp",style=MaterialTheme.typography.titleLarge)
            ImportedStatus(snapshot,now)
            imported.take(30).forEachIndexed {i,item -> key("zepp-$i-$item") {ImportedActivityRow(item)}}
            if(imported.size>30)Text("Showing the 30 most recent imported sessions.",color=muted)
        }
        1 -> {
            Text("Automatically recorded",style=MaterialTheme.typography.titleLarge)
            Text("Sessions marked automatic by Zepp. This can also mean Zepp did not know how recording began. Helix does not detect workouts yet.",color=muted)
            ImportedStatus(snapshot,now)
            val passive=imported.filter {it.passive()}
            if(passive.isEmpty())Text("No sessions marked automatic in this history. This does not prove there were no workouts.")
            passive.take(30).forEachIndexed {i,item -> key("auto-$i-$item") {ImportedActivityRow(item)}}
        }
        else -> {
            Text("Record with Helix",style=MaterialTheme.typography.titleLarge)
            Text("Timer and heart-rate summary for these activity types. No GPS, distance or calorie estimate.",color=muted)
            ActivityKind.entries.forEach {option ->
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                    Text(option.label,Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
                    TextButton({kind=option;section=0}) {Text("Choose")}
                };HorizontalDivider()
            }
            Text("Strap workout controls",style=MaterialTheme.typography.titleLarge)
            Text("Remote start and supported strap modes have not been verified. Use Zepp’s own controls for now.",color=muted)
        }
    }
    if(sharing!=null) SharingControls(activities,sharing,enableSharing,shareReport)
    ZeppHandoff()
    if(activities.records.isNotEmpty()) {
        var confirm by remember {mutableStateOf(false)}
        TextButton({confirm=true},enabled=running==null&&activities.saving==0&&!activities.sharingBusy) {Text("Delete Helix activities")}
        if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text("Delete Helix activities?")},
            text={Text("Removes local recordings. Copies already shared with Health Connect remain there. Zepp history and technical reports stay intact.")},
            confirmButton={TextButton({confirm=false;activities.clear()}) {Text("Delete activities")}},
            dismissButton={TextButton({confirm=false}) {Text("Cancel")}})
    }
}

@Composable private fun LocalActivityRow(item: LocalActivity, sharing: Boolean) {
    val stamp=DateTimeFormatter.ofPattern("EEE d MMM · HH:mm").withZone(ZoneId.systemDefault())
    Disclosure("${item.kind.label} · ${item.durationLabel}") {
        Text(stamp.format(item.started),color=muted)
        Text(if(item.end==ActivityEnd.INTERRUPTED) "Interrupted · last saved progress" else "Recorded in Helix")
        SummaryValue("Average heart rate",item.average?.let {"%.0f bpm".format(it)} ?: "No readings",note=readingCount(item.count))
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(24.dp)) {
            SummaryValue("Lowest",item.low?.let {"$it bpm"} ?: "—",Modifier.weight(1f))
            SummaryValue("Highest",item.high?.let {"$it bpm"} ?: "—",Modifier.weight(1f))
        }
        Text(when {item.shared -> "Shared with Health Connect · Helix is the writer"
            item.end==ActivityEnd.INTERRUPTED -> "Incomplete sessions stay on this phone"
            item.duration==0L -> "Too short to share"
            sharing -> "Waiting to share while Helix is open"
            else -> "Only on this phone · sharing is off"},color=ice)
        Text("Average of received readings. Gaps add no readings. Calories and distance are not estimated.",color=muted,style=MaterialTheme.typography.bodySmall)
    }
}
@Composable private fun ImportedActivityRow(item: Workout) {
    val date=DateTimeFormatter.ofPattern("EEE d MMM · HH:mm").withZone(ZoneId.systemDefault())
    Disclosure("${item.label} · ${date.format(item.start)}") {
        SummaryValue("Elapsed time","${item.elapsed.toHours()}h ${item.elapsed.toMinutes()%60}m")
        Text("Zepp is the writer · wearable not verified",color=muted)
        Text(if(item.passive()) "Provider marked automatic; detection is not confirmed" else "How recording began is not established",color=muted)
        Text("Workout calories and distance are not linked by time overlap.",color=muted,style=MaterialTheme.typography.bodySmall)
    }
}
@Composable private fun ImportedStatus(value: Pair<Series?,String>?,now:Instant) {
    Text(when {
        value==null -> "Refresh history to check for Zepp sessions."
        value.second!="COMPLETE" -> "${value.second.readableActivityStatus()} · showing any previously saved sessions"
        value.first?.workouts.isNullOrEmpty() -> "No Zepp sessions in the imported window. Empty history does not mean no workouts."
        else -> "Imported ${age(value.first!!.imported,now)} · Zepp writer, device unverified"
    },color=muted)
}
private fun String.readableActivityStatus() = when(this) {
    "DENIED","REVOKED","ACCESS_ERROR" -> "Allow exercise reads in Health Connect"
    "UNSUPPORTED" -> "Exercise history is unavailable"
    else -> "History update incomplete · refresh to retry"
}

@Composable fun DailyActivityEnergy(data: Snapshots,now:Instant,source:String,open:()->Unit) {
    val snapshot=data[Tile.ACTIVE_CALORIES]
    val point=snapshot?.first?.today(now,ZoneId.systemDefault())?.takeUnless {it.missing}
    Panel {
        Text("Active energy today",style=MaterialTheme.typography.titleLarge)
        if(point!=null) {
            Text("${"%.0f".format(point.value)} kcal",fontFamily=numerals,style=MaterialTheme.typography.headlineLarge,color=Tile.ACTIVE_CALORIES.tone())
            Text("$source · imported ${age(snapshot.first!!.imported,now)}",color=muted)
            if(snapshot.second!="COMPLETE")Text("Retained data · latest update incomplete",color=MaterialTheme.colorScheme.error)
        } else Text(when(data.availability(Tile.ACTIVE_CALORIES).cause) {
            Availability.PERMISSION -> "Allow active-energy reads in Health Connect."
            Availability.FAILED,Availability.UNVERIFIED,Availability.WITHHELD -> "A reliable daily total is unavailable. Check history in Diagnostics."
            Availability.UNSUPPORTED -> "Active energy is unavailable from Health Connect."
            else -> "No recorded total for today from $source."
        },color=muted)
        Text("Movement energy, not total daily burn or calories for a particular workout.",color=muted,style=MaterialTheme.typography.bodySmall)
        TextButton(open) {Text("Energy trend & source")}
    }
}
@Composable private fun SharingControls(activities:LocalActivities,sharing:ActivitySharing,enable:()->Unit,share:()->Unit) {
    Disclosure("Sharing & connections") {ActivityConnections(activities,sharing,enable,share)}
}
@Composable internal fun ActivityConnections(activities:LocalActivities,sharing:ActivitySharing,enable:()->Unit,share:()->Unit) {
    val context=LocalContext.current
    var settingsError by remember {mutableStateOf(false)}
        Text("Health Connect",style=MaterialTheme.typography.titleMedium)
        Text("Optionally share completed Helix sessions: type and start/end times only. Helix is the writer. Includes your saved completed sessions; heart-rate values, calories and routes are not shared.",color=muted)
        Text(if(activities.sharingBusy) "Sharing finished sessions…" else sharing.outcome.label())
        if(!activities.sharingEnabled) Button(enable,enabled=activities.ready&&!activities.sharingBusy,modifier=Modifier.heightIn(min=48.dp)) {Text("Enable Health Connect sharing")}
        else {
            OutlinedButton(enable,enabled=!activities.sharingBusy) {Text("Check sharing permission")}
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                TextButton(sharing::retry,enabled=!activities.sharingBusy) {Text("Retry sharing")}
                TextButton(sharing::disable) {Text("Turn off")}
            }
            Text("Turning off stops future sharing. Copies in Health Connect stay there; manage or delete them in Android’s Health Connect settings.",color=muted,style=MaterialTheme.typography.bodySmall)
        }
        if(sharing.reportFailed) {Text("Could not save the technical sharing report. Retry when storage is available.",color=MaterialTheme.colorScheme.error);TextButton(sharing::retry) {Text("Retry report save")}}
        if(sharing.file!=null)OutlinedButton(share,enabled=!activities.sharingBusy) {Text("Share activity report (.txt)")}
        TextButton({settingsError=runCatching {context.startActivity(android.content.Intent(androidx.health.connect.client.HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS))}.isFailure}) {Text("Open Health Connect settings")}
        if(settingsError)Text("Open Health Connect from Android Settings to manage shared records.",color=muted)
        Text("Amazfit sync · not available",style=MaterialTheme.typography.titleMedium)
        Text("Amazfit import is not implemented. No supported Helio workout-import interface has been established; Health Connect sharing does not confirm a copy in Zepp.",color=muted)
}
@Composable private fun ZeppHandoff() {
    val context=LocalContext.current
    var message by remember {mutableStateOf("")}
    Disclosure("Use Zepp’s workout controls") {
        Text("Open Zepp for strap-side recording. This is a separate action and does not sync a Helix recording to Amazfit.",color=muted)
        OutlinedButton({
            val intent=context.packageManager.getLaunchIntentForPackage(ZEPP)
            message=if(intent==null) "Open Zepp from your app list." else try {context.startActivity(intent);""}
            catch(_:ActivityNotFoundException) {"Open Zepp from your app list."}
            catch(_:SecurityException) {"Android blocked opening Zepp. Open it from your app list."}
        },Modifier.heightIn(min=48.dp)) {Text("Open Zepp")}
        if(message.isNotEmpty())Text(message,color=muted)
    }
}
fun readingCount(count: Long) = if(count==1L) "1 reading" else "$count readings"
