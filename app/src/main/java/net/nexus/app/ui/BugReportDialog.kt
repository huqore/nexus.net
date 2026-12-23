package net.nexus.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.nexus.app.R
import net.nexus.app.auth.TelegramAuthManager
import net.nexus.app.auth.TelegramUser
import net.nexus.app.data.Store
import net.nexus.app.diag.BugReport
import net.nexus.app.diag.Diag

/**
 * "Report a problem": a comment field, Send (goes to support as a ticket) and Copy (for sending by hand).
 * [afterCrash] changes the wording when it opens by itself after the app or the VPN fell over.
 */
@Composable
fun BugReportDialog(
    user: TelegramUser?,
    afterCrash: Boolean,
    onDismiss: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var comment by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }

    fun close() {
        Diag.markSeen(ctx)
        onDismiss()
    }

    fun send() {
        if (sending) return
        sending = true
        scope.launch {
            val r = BugReport.send(ctx, user, comment)
            sending = false
            Toast.makeText(ctx, r.message, Toast.LENGTH_LONG).show()
            if (r.done) close()
        }
    }
    fun copy() { BugReport.copy(ctx, comment); Toast.makeText(ctx, ctx.getString(R.string.bug_copied), Toast.LENGTH_SHORT).show() }

    val shape = RoundedCornerShape(28.dp)
    Dialog(onDismissRequest = { if (!sending) close() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier
                .padding(24.dp)
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .nxDialogSurface(shape)
                .padding(22.dp)
        ) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (NX.nexus) NexusBadge(NexusIcons.Bug, NX.md3.primary, 48.dp)
                    else Box(
                        Modifier.size(48.dp).clip(CircleShape).background(NX.accentDim),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.BugReport, null, tint = NX.accentLight, modifier = Modifier.size(26.dp))
                    }
                    Spacer(Modifier.size(14.dp))
                    Text(
                        stringResource(if (afterCrash) R.string.bug_title_crash else R.string.bug_title),
                        color = NX.text, fontSize = 19.sp, fontWeight = FontWeight.Bold, lineHeight = 24.sp,
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    stringResource(if (afterCrash) R.string.bug_body_crash else R.string.bug_body),
                    color = NX.muted2, fontSize = 14.sp, lineHeight = 20.sp,
                )
                Spacer(Modifier.height(14.dp))
                if (NX.nexus) {
                    NexusInput(comment, { comment = it.take(2_000) }, stringResource(R.string.bug_comment_hint), lines = 3)
                    Spacer(Modifier.height(16.dp))
                    NexusButton(stringResource(R.string.bug_send), NexusIcons.Send, Modifier.fillMaxWidth(), busy = sending, onClick = ::send)
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        NexusTextButton(stringResource(R.string.bug_copy), onClick = ::copy)
                        NexusTextButton(stringResource(R.string.bug_close), ink = NX.md3.onSurfaceVariant) { if (!sending) close() }
                    }
                    return@Column
                }
                OutlinedTextField(
                    value = comment,
                    onValueChange = { comment = it.take(2_000) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp),
                    placeholder = { Text(stringResource(R.string.bug_comment_hint), color = NX.muted2) },
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = NX.text, unfocusedTextColor = NX.text,
                        focusedBorderColor = NX.accent, cursorColor = NX.accent,
                    ),
                )
                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = ::send,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = NX.accent, contentColor = NX.onAccent),
                ) {
                    if (sending) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = NX.onAccent)
                    else Text(stringResource(R.string.bug_send), fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                }
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = ::copy) {
                        Text(stringResource(R.string.bug_copy), color = NX.accentLight)
                    }
                    TextButton(onClick = { if (!sending) close() }) {
                        Text(stringResource(R.string.bug_close), color = NX.muted2)
                    }
                }
            }
        }
    }
}
