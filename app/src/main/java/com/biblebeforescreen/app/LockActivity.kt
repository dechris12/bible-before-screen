package com.biblebeforescreen.app
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

class LockActivity : ComponentActivity() {
    private fun home() = startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        setContent { MaterialTheme(colorScheme = darkColorScheme(primary = Gold)) { BackHandler { home() }; Lock { home(); finish() } } }
    }

    @Composable fun Lock(onUnlock: () -> Unit) {
        val ctx = this@LockActivity
        val need = Store.chapters(ctx); val strict = Store.strict(ctx); val base = remember { Store.plan(ctx) }; val tr = Store.tr(ctx)
        var step by remember { mutableIntStateOf(0) }
        var text by remember { mutableStateOf("Loading…") }
        var left by remember { mutableIntStateOf(Store.readSeconds(ctx)) }
        val sc = rememberScrollState()
        val ready = left == 0 && (!strict || sc.value >= sc.maxValue - 40)
        LaunchedEffect(step) {
            text = "Loading…"; left = Store.readSeconds(ctx); sc.scrollTo(0)
            text = withContext(Dispatchers.IO) { Bible.render(Bible.load(ctx, base + step, tr)) }
            while (left > 0) { delay(1000); left-- }
        }
        val pulse = rememberInfiniteTransition(label = "p").animateFloat(1f, 1.12f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "s")
        Column(Modifier.fillMaxSize().background(Color(0xFF1B1209)).statusBarsPadding().navigationBarsPadding().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Filled.Lock, null, Modifier.size(46.dp).scale(pulse.value), tint = Gold)
            Text("Bible Before Screen", color = Gold, fontSize = 14.sp)
            Text("Read to unlock", color = Color(0xFFF5E9CF), fontSize = 28.sp)
            Spacer(Modifier.height(8.dp))
            Text("Chapter ${step + 1} of $need", color = Color(0xFFE8C77A), fontSize = 14.sp)
            LinearProgressIndicator(progress = { (step + if (ready) 1f else 0f) / need }, Modifier.fillMaxWidth().padding(vertical = 8.dp), color = Gold, trackColor = Color(0x33FFFFFF))
            Column(Modifier.weight(1f).verticalScroll(sc)) { Text(text, color = Color(0xFFF5E9CF), fontSize = Store.font(ctx).sp, lineHeight = (Store.font(ctx) * 1.6f).sp) }
            Spacer(Modifier.height(10.dp))
            Button(enabled = ready, modifier = Modifier.fillMaxWidth().height(58.dp), shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Color.Black, disabledContainerColor = Color(0x55C9973B), disabledContentColor = Color(0xFFF5E9CF)),
                onClick = { if (step < need - 1) step++ else { Store.markRead(ctx); Store.advance(ctx, need); onUnlock() } }) {
                Icon(if (ready && step >= need - 1) Icons.Filled.LockOpen else Icons.Filled.MenuBook, null)
                Spacer(Modifier.width(8.dp))
                Text(if (left > 0) "Keep reading… ${left}s" else if (!ready) "Scroll to the end to continue" else if (step < need - 1) "Next chapter" else "Unlock my apps", fontSize = 17.sp)
            }
            if (Store.emergencyAvailable(ctx)) TextButton(onClick = { Store.useEmergency(ctx); onUnlock() }) { Text("Emergency access (5 min, once a day)", color = Color(0xFFE8C77A), fontSize = 13.sp) }
        }
    }
}
