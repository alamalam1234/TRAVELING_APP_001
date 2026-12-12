package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.ChatMessage
import com.example.data.model.Trip
import com.example.ui.components.ClayCard
import com.example.ui.components.MonochromePill
import com.example.ui.components.MonolithTextField
import com.example.ui.theme.AshInk
import com.example.ui.theme.BasaltClay
import com.example.ui.theme.ChalkInk
import com.example.ui.theme.GraphiteClay
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SilverInk
import com.example.ui.theme.SlateClay
import com.example.viewmodel.ConciergeMessage

@Composable
fun ChatAndConciergeTab(
    trip: Trip,
    currentUserId: String,
    groupMessages: List<ChatMessage>,
    conciergeMessages: List<ConciergeMessage>,
    conciergeStreaming: Boolean,
    onSendGroupMessage: (String) -> Unit,
    onFlagMessage: (ChatMessage, String) -> Unit,
    onSendConciergeMessage: (String, Boolean) -> Unit,
    bottomSpacerHeight: androidx.compose.ui.unit.Dp
) {
    var mode by remember { mutableIntStateOf(0) } // 0 = Group Chat, 1 = Gemini Concierge
    var chatDraft by remember { mutableStateOf("") }
    var conciergeDraft by remember { mutableStateOf("") }
    var fastMode by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        // Segmented monochrome switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(BasaltClay)
                .border(1.dp, HairlineBorder, RoundedCornerShape(18.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SegmentTabButton(
                label = "Group Chat (${groupMessages.size})",
                icon = Icons.Rounded.Forum,
                selected = mode == 0,
                onClick = { mode = 0 },
                modifier = Modifier.weight(1f),
                tag = "segment_group_chat"
            )
            SegmentTabButton(
                label = "Gemini Concierge",
                icon = Icons.Rounded.AutoAwesome,
                selected = mode == 1,
                onClick = { mode = 1 },
                modifier = Modifier.weight(1f),
                tag = "segment_ai_concierge"
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (mode == 0) {
            // Member Roster Strip
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                items(trip.memberUids) { uid ->
                    val name = trip.memberNames[uid] ?: "Traveler"
                    val isAdmin = uid == trip.adminUid
                    MonochromePill(
                        label = if (isAdmin) "$name • ADMIN" else name,
                        inverted = uid == currentUserId
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                if (groupMessages.isEmpty()) {
                    item {
                        ClayCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "Room Ready for Real-Time Chat",
                                style = MaterialTheme.typography.titleMedium,
                                color = PureWhite
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Share invite code ${trip.inviteCode} so your group can coordinate here in real time.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SilverInk
                            )
                        }
                    }
                } else {
                    items(groupMessages, key = { it.id }) { msg ->
                        val mine = msg.senderUid == currentUserId
                        GroupMessageBubble(
                            message = msg,
                            isMine = mine,
                            onFlag = { onFlagMessage(msg, "Flagged Chat Message") }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = bottomSpacerHeight),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MonolithTextField(
                    value = chatDraft,
                    onValueChange = { chatDraft = it },
                    label = "Message ${trip.title}",
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        if (chatDraft.isNotBlank()) {
                            onSendGroupMessage(chatDraft)
                            chatDraft = ""
                        }
                    },
                    modifier = Modifier
                        .testTag("send_group_message_button")
                        .size(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(PureWhite)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Send group message",
                        tint = ObsidianVoid
                    )
                }
            }
        } else {
            // Gemini Concierge Header with Low-Latency Toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(GraphiteClay)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Bolt, contentDescription = null, tint = PureWhite, modifier = Modifier.size(18.dp))
                    Column {
                        Text("Low-Latency Fast Mode", style = MaterialTheme.typography.titleSmall, color = PureWhite)
                        Text(
                            text = if (fastMode) "gemini-3.5-flash-lite • instant replies" else "gemini-4-hydrogen • deeper context",
                            style = MaterialTheme.typography.labelSmall,
                            color = SilverInk
                        )
                    }
                }
                Switch(
                    checked = fastMode,
                    onCheckedChange = { fastMode = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = ObsidianVoid,
                        checkedTrackColor = PureWhite,
                        uncheckedThumbColor = SilverInk,
                        uncheckedTrackColor = BasaltClay
                    )
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Quick prompts
            val quickPrompts = listOf(
                "Best hidden coffee spots in ${trip.destination}",
                "Rainy day backup plan",
                "Local transit tips for ${trip.memberUids.size} people"
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(quickPrompts) { prompt ->
                    Text(
                        text = prompt,
                        style = MaterialTheme.typography.labelSmall,
                        color = ChalkInk,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(SlateClay)
                            .border(1.dp, HairlineBorder, CircleShape)
                            .clickable(enabled = !conciergeStreaming) {
                                onSendConciergeMessage(prompt, fastMode)
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                items(conciergeMessages, key = { it.id }) { msg ->
                    ConciergeBubble(msg)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = bottomSpacerHeight),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MonolithTextField(
                    value = conciergeDraft,
                    onValueChange = { conciergeDraft = it },
                    label = "Ask Monolith Concierge...",
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        if (conciergeDraft.isNotBlank() && !conciergeStreaming) {
                            onSendConciergeMessage(conciergeDraft, fastMode)
                            conciergeDraft = ""
                        }
                    },
                    enabled = !conciergeStreaming,
                    modifier = Modifier
                        .testTag("send_concierge_button")
                        .size(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (conciergeStreaming) SlateClay else PureWhite)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Ask Gemini Concierge",
                        tint = if (conciergeStreaming) SilverInk else ObsidianVoid
                    )
                }
            }
        }
    }
}

@Composable
private fun GroupMessageBubble(
    message: ChatMessage,
    isMine: Boolean,
    onFlag: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.84f)
                .clip(RoundedCornerShape(20.dp))
                .background(if (isMine) PureWhite else GraphiteClay)
                .border(1.dp, if (isMine) PureWhite else HairlineBorder, RoundedCornerShape(20.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = message.senderName.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isMine) Color(0xFF444444) else SilverInk
                )
                if (!isMine) {
                    Icon(
                        imageVector = Icons.Rounded.Flag,
                        contentDescription = "Flag message",
                        tint = if (message.flagged) PureWhite else AshInk,
                        modifier = Modifier
                            .size(16.dp)
                            .clickable(enabled = !message.flagged, onClick = onFlag)
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isMine) ObsidianVoid else ChalkInk
            )
            if (message.flagged) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "FLAGGED FOR ADMIN REVIEW",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isMine) ObsidianVoid else SilverInk
                )
            }
        }
    }
}

@Composable
private fun ConciergeBubble(msg: ConciergeMessage) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (msg.fromUser) Arrangement.End else Arrangement.Start
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .clip(RoundedCornerShape(20.dp))
                .background(if (msg.fromUser) PureWhite else BasaltClay)
                .border(1.dp, if (msg.fromUser) PureWhite else HairlineBorder, RoundedCornerShape(20.dp))
                .padding(14.dp)
        ) {
            Text(
                text = if (msg.fromUser) "YOU" else if (msg.fastMode) "GEMINI FAST" else "GEMINI CONCIERGE",
                style = MaterialTheme.typography.labelSmall,
                color = if (msg.fromUser) Color(0xFF444444) else SilverInk
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = msg.text,
                style = MaterialTheme.typography.bodyMedium,
                color = if (msg.fromUser) ObsidianVoid else ChalkInk
            )
        }
    }
}

@Composable
fun SegmentTabButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tag: String = ""
) {
    Row(
        modifier = modifier
            .then(if (tag.isNotBlank()) Modifier.testTag(tag) else Modifier)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) PureWhite else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) ObsidianVoid else SilverInk,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) ObsidianVoid else SilverInk,
            maxLines = 1
        )
    }
}
