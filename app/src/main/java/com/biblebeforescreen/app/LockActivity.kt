package com.biblebeforescreen.app
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

class LockActivity : ComponentActivity() {
    private fun home() = startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        setContent { BackHandler { home() }; Lock { home(); finish() } }
    }
    @Composable fun Lock(onUnlock: () -> Unit) {
        var text by remember { mutableStateOf("Loading today's Scripture…") }
        var left by remember { mutableIntStateOf(Store.readSeconds(this)) }
        val sc = rememberScrollState()
        val ready = left == 0 && (!Store.strict(this@LockActivity) || sc.value >= sc.maxValue - 40)
        LaunchedEffect(Unit) { Thread { text = Bible.fetch(this@LockActivity, Bible.planRef(Store.plan(this@LockActivity)), Store.tr(this@LockActivity)) }.start(); while (left > 0) { delay(1000); left-- } }
        Column(Modifier.fillMaxSize().background(Color(0xFF1B1209)).statusBarsPadding().navigationBarsPadding().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(32.dp))
            Text("🔒", fontSize = 44.sp); Text("Bible Before Screen", color = Color(0xFFC9973B), fontSize = 14.sp)
            Text("Read to unlock", color = Color(0xFFE8C77A), fontSize = 28.sp)
            Spacer(Modifier.height(16.dp))
            Column(Modifier.weight(1f).verticalScroll(sc)) { Text(text, color = Color(0xFFF5E9CF), fontSize = 19.sp, lineHeight = 30.sp) }
            Button(enabled = ready, onClick = { Store.markRead(this@LockActivity); Store.advance(this@LockActivity); onUnlock() },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC9973B)), modifier = Modifier.fillMaxWidth().height(56.dp)) {
                Text(if (left > 0) "Keep reading… ${left}s" else if (!ready) "Scroll to the end to unlock" else "I've read it — unlock", color = Color.Black)
            }
            if (Store.emergencyAvailable(this@LockActivity)) TextButton(onClick = { Store.useEmergency(this@LockActivity); onUnlock() }) { Text("Emergency access (5 min, once a day)", color = Color(0xFFE8C77A), fontSize = 13.sp) }
        }
    }
}
