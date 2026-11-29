package com.biblebeforescreen.app
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Gold = Color(0xFFC9973B); val Ink = Color(0xFF1B1209); val Paper = Color(0xFFF5E9CF)
val Good = Color(0xFF2E7D32); val Bad = Color(0xFFB3261E)

/** Bumped every time the app returns to the screen, so permission states refresh. */
object Ticker { var v by mutableIntStateOf(0) }

@Composable fun BbsTheme(content: @Composable () -> Unit) = MaterialTheme(colorScheme = lightColorScheme(primary = Gold, onPrimary = Color.Black, background = Paper, surface = Paper,
    onSurface = Ink, onBackground = Ink, secondaryContainer = Gold, onSecondaryContainer = Color.Black, surfaceVariant = Color(0xFFFFFBF2), outline = Ink.copy(.45f))) {
    Surface(Modifier.fillMaxSize(), color = Paper, contentColor = Ink, content = content) }

@Composable fun Ico(v: ImageVector, tint: Color = Ink, size: Dp = 24.dp) { Icon(v, null, Modifier.size(size), tint) }

@Composable fun Panel(modifier: Modifier = Modifier, color: Color = Color.White, content: @Composable ColumnScope.() -> Unit) {
    Card(modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = color, contentColor = if (color == Ink) Paper else Ink),
        elevation = CardDefaults.cardElevation(2.dp)) { Column(Modifier.padding(16.dp), content = content) }
}

@Composable fun BigButton(text: String, icon: ImageVector? = null, enabled: Boolean = true, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(onClick, modifier.fillMaxWidth().height(54.dp), enabled = enabled, shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Color.Black, disabledContainerColor = Gold.copy(.35f), disabledContentColor = Ink.copy(.6f))) {
        if (icon != null) { Icon(icon, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)) }
        Text(text, fontSize = 16.sp) }
}
@Composable fun GhostButton(text: String, icon: ImageVector? = null, modifier: Modifier = Modifier, onClick: () -> Unit) {
    OutlinedButton(onClick, modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(16.dp), border = BorderStroke(1.5.dp, Ink.copy(.6f)),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = Ink)) {
        if (icon != null) { Icon(icon, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)) }
        Text(text, fontSize = 15.sp) }
}
@Composable fun StepHeader(icon: ImageVector, title: String, sub: String) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(shape = RoundedCornerShape(18.dp), color = Ink) { Box(Modifier.size(60.dp), contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(32.dp), tint = Gold) } }
        Text(title, fontSize = 25.sp, lineHeight = 31.sp, color = Ink)
        Text(sub, fontSize = 15.sp, lineHeight = 22.sp, color = Ink.copy(.78f))
    }
}
@Composable fun SwitchRow(title: String, sub: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text(title, fontSize = 16.sp); Text(sub, fontSize = 12.sp, color = Ink.copy(.7f)) }
        Switch(checked, onChange, colors = SwitchDefaults.colors(checkedTrackColor = Gold, checkedThumbColor = Color.White, uncheckedTrackColor = Ink.copy(.15f), uncheckedThumbColor = Ink.copy(.6f)))
    }
}
fun fmtMin(m: Int) = "%d:%02d %s".format(if (m / 60 % 12 == 0) 12 else m / 60 % 12, m % 60, if (m / 60 < 12) "AM" else "PM")
