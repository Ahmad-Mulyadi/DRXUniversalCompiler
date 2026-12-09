package com.derrex.universalcompiler.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.derrex.universalcompiler.data.model.AiChatMessage
import com.derrex.universalcompiler.ui.theme.JetBrainsMonoFontFamily
import com.derrex.universalcompiler.ui.theme.LocalDrxColors
import kotlinx.coroutines.delay

@Composable
fun AiAssistantContent(
    messages: List<AiChatMessage>,
    streamingText: String,
    isBusy: Boolean,
    highThinking: Boolean,
    onToggleHighThinking: (Boolean) -> Unit,
    onSendMessage: (String) -> Unit,
    onAnalyzeActive: () -> Unit,
    onClearChat: () -> Unit,
    onClose: (() -> Unit)? = null
) {
    val c = LocalDrxColors.current
    var input by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, streamingText, isBusy) {
        val total = messages.size + (if (streamingText.isNotEmpty() || isBusy) 1 else 0)
        if (total > 0) {
            listState.animateScrollToItem((total - 1).coerceAtLeast(0))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.88f)
            .background(c.bgDeep)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(c.accentMuted)
                        .border(1.dp, c.accent.copy(alpha = 0.45f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = "AI Assistant",
                        tint = c.accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = "DRX AI Build Assistant",
                        color = c.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (highThinking) "Gemini 4 Carbon • ThinkingLevel.HIGH" else "Gemini 4 Hydrogen • Fast Assist",
                        color = c.textSecondary,
                        fontSize = 11.sp,
                        fontFamily = JetBrainsMonoFontFamily
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClearChat, modifier = Modifier.testTag("ai_clear_button")) {
                    Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear AI Chat", tint = c.textSecondary)
                }
                if (onClose != null) {
                    IconButton(onClick = onClose, modifier = Modifier.testTag("ai_close_button")) {
                        Icon(Icons.Filled.Close, contentDescription = "Close AI Assistant", tint = c.textSecondary)
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(c.bgSurface)
                .border(1.dp, c.borderSubtle, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(Icons.Filled.Psychology, contentDescription = "Deep Thinking", tint = c.accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("High Thinking Mode", color = c.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Text("Uses gemini-4-carbon for complex build & JNI debugging", color = c.textSecondary, fontSize = 11.sp)
                }
            }
            Switch(
                checked = highThinking,
                onCheckedChange = onToggleHighThinking,
                modifier = Modifier.testTag("ai_high_thinking_switch")
            )
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = false,
                onClick = onAnalyzeActive,
                label = { Text("Analyze Active Project & Errors", fontSize = 12.sp) },
                colors = FilterChipDefaults.filterChipColors(labelColor = c.accent)
            )
            SuggestionChip(
                onClick = { onSendMessage("How do I deploy the DRX Cloud Run + Cloud Build worker on Google Cloud to compile .apk and .so?") },
                label = { Text("Cloud Build Setup", fontSize = 12.sp) }
            )
            SuggestionChip(
                onClick = { onSendMessage("Explain common SA-MP Pawn compiler error 017 / warning 217 and how to fix them.") },
                label = { Text("Pawn Diagnostics", fontSize = 12.sp) }
            )
        }

        if (isBusy) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = c.accent
            )
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                ChatMessageBubble(msg = msg)
            }

            if (streamingText.isNotEmpty()) {
                item(key = "streaming_bubble") {
                    StreamingAssistantBubble(streamingText = streamingText)
                }
            } else if (isBusy) {
                item(key = "thinking_bubble") {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp))
                            .background(c.bgSurface)
                            .border(1.dp, c.borderSubtle, RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = c.accent)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = if (highThinking) "DRX AI is reasoning deeply..." else "DRX AI is typing...",
                            color = c.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Ask about build errors, NDK, Pawn, Gradle...", fontSize = 13.sp) },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("ai_chat_input"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = c.accent,
                    unfocusedBorderColor = c.borderSubtle,
                    focusedContainerColor = c.bgSurface,
                    unfocusedContainerColor = c.bgSurface,
                    focusedTextColor = c.textPrimary,
                    unfocusedTextColor = c.textPrimary
                ),
                maxLines = 4
            )
            Spacer(Modifier.width(8.dp))
            IconButton(
                onClick = {
                    if (input.isNotBlank()) {
                        val toSend = input
                        input = ""
                        onSendMessage(toSend)
                    }
                },
                enabled = !isBusy && input.isNotBlank(),
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (!isBusy && input.isNotBlank()) c.accent else c.bgElevated)
                    .testTag("ai_send_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Send AI prompt",
                    tint = if (!isBusy && input.isNotBlank()) Color.White else c.textSecondary
                )
            }
        }
    }
}

@Composable
private fun ChatMessageBubble(msg: AiChatMessage) {
    val c = LocalDrxColors.current
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1800)
            copied = false
        }
    }

    if (msg.isUser) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.Bottom
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 320.dp)
                    .clip(RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp))
                    .background(c.accentMuted)
                    .border(1.dp, c.accent.copy(alpha = 0.42f), RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Person,
                        contentDescription = "Developer",
                        tint = c.accent,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "You",
                        color = c.accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(4.dp))
                DrxMarkdownText(
                    markdown = msg.text,
                    textColor = c.textPrimary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            }
        }
    } else {
        val bg = if (msg.isError) c.error.copy(alpha = 0.14f) else c.bgSurface
        val border = if (msg.isError) c.error.copy(alpha = 0.45f) else c.borderSubtle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Start
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.96f)
                    .clip(RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp))
                    .background(bg)
                    .border(1.dp, border, RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(if (msg.isError) c.error.copy(alpha = 0.2f) else c.info.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = "DRX AI",
                                tint = if (msg.isError) c.error else c.info,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = "DRX AI",
                            color = if (msg.isError) c.error else c.info,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (msg.modelUsed.isNotBlank()) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = msg.modelUsed,
                                color = c.textSecondary,
                                fontSize = 10.sp,
                                fontFamily = JetBrainsMonoFontFamily,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(c.bgElevated)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(msg.text))
                            copied = true
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = if (copied) Icons.Filled.Check else Icons.Filled.ContentCopy,
                            contentDescription = if (copied) "Copied response" else "Copy AI response",
                            tint = if (copied) c.success else c.textSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                DrxMarkdownText(
                    markdown = msg.text,
                    textColor = c.textPrimary,
                    fontSize = 13.sp,
                    lineHeight = 20.sp
                )
            }
        }
    }
}

@Composable
private fun StreamingAssistantBubble(streamingText: String) {
    val c = LocalDrxColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth(0.96f)
            .clip(RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp))
            .background(c.bgSurface)
            .border(1.dp, c.accent.copy(alpha = 0.55f), RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(
                modifier = Modifier.size(12.dp),
                strokeWidth = 2.dp,
                color = c.accent
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "DRX AI • Responding...",
                color = c.accent,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.height(6.dp))
        DrxMarkdownText(
            markdown = streamingText,
            textColor = c.textPrimary,
            fontSize = 13.sp,
            lineHeight = 20.sp
        )
    }
}
