package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

@Composable
internal fun LogoutDialog(isGuest: Boolean, busy: Boolean, onCancel: () -> Unit, onConfirm: () -> Unit) {
    Dialog(onDismissRequest = { if (!busy) onCancel() }) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = AuthColors.White,
            shadowElevation = 20.dp,
            modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth().testTag("logout_dialog"),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(13.dp),
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp),
            ) {
                Box(
                    modifier = Modifier.size(63.dp).background(
                        Brush.linearGradient(listOf(AuthColors.Yellow, AuthColors.Orange)),
                        CircleShape,
                    ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = null,
                        tint = AuthColors.White,
                        modifier = Modifier.size(32.dp),
                    )
                }
                Text(
                    if (isGuest) "Exit Guest Mode?" else "Log Out?",
                    color = AuthColors.DeepPurple,
                    fontFamily = AuthFont,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 24.sp,
                    textAlign = TextAlign.Center,
                )
                Text(
                    if (isGuest) "End this guest session and return to Family Feast?"
                    else "Are you sure you want to log out from Family Feast?",
                    color = AuthColors.Ink,
                    fontFamily = AuthFont,
                    textAlign = TextAlign.Center,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onCancel,
                        enabled = !busy,
                        shape = CircleShape,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AuthColors.DeepPurple),
                        border = BorderStroke(1.dp, AuthColors.Line),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) {
                        Text("Cancel", fontFamily = AuthFont, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    }
                    Button(
                        onClick = onConfirm,
                        enabled = !busy,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AuthColors.PinkButton,
                            contentColor = AuthColors.White,
                        ),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("confirm_logout"),
                    ) {
                        Text(if (isGuest) "Exit" else "Logout", fontFamily = AuthFont, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}
