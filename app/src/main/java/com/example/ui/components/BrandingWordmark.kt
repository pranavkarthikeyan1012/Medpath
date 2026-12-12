package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.ui.theme.*

/**
 * Clean temporary text-based SUKAM (சுகம்) wordmark as instructed until a final emblem is approved.
 */
@Composable
fun SukamWordmark(
    modifier: Modifier = Modifier,
    showTamil: Boolean = true,
    showSubtitle: Boolean = false
) {
    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                shape = ShapeIconBox,
                color = MedPathPrimary,
                modifier = Modifier.size(32.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "S",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.5.sp
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "SUKAM",
                fontSize = 19.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.2.sp,
                color = MedPathPrimary
            )
            if (showTamil) {
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    shape = ShapeTag,
                    color = MedPathMint,
                    border = BorderStroke(1.dp, status_taken_border)
                ) {
                    Text(
                        text = "சுகம்",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MedPathPrimaryDark,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
        if (showSubtitle) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Unified Digital Healthcare Platform",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium,
                color = MedPathTextSecondary
            )
        }
    }
}

@Composable
fun DemoDataBadge(
    modifier: Modifier = Modifier,
    label: String = "DEMO DATA"
) {
    Surface(
        modifier = modifier,
        shape = ShapeBadge,
        color = MedPathWarningBg,
        border = BorderStroke(1.dp, MedPathWarningBorder)
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
            color = MedPathWarningText,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun PatientIdBadge(
    patientId: String,
    modifier: Modifier = Modifier,
    copyable: Boolean = true
) {
    val context = LocalContext.current
    Surface(
        modifier = modifier
            .then(
                if (copyable) {
                    Modifier.clickable {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("SUKAM Patient ID", patientId))
                        Toast.makeText(context, "Copied Patient ID: $patientId", Toast.LENGTH_SHORT).show()
                    }
                } else Modifier
            )
            .testTag("patient_id_badge"),
        shape = ShapeBadge,
        color = MedPathMintLight,
        border = BorderStroke(1.dp, MedPathBorder)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Text(
                text = "ID: $patientId",
                fontSize = 11.5.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = MedPathPrimary
            )
            if (copyable) {
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = "Copy SUKAM Patient ID",
                    tint = MedPathPrimary,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}

@Composable
fun PatientAvatar(
    name: String,
    photoUri: String?,
    size: Dp = 56.dp,
    modifier: Modifier = Modifier
) {
    val initials = name.trim()
        .split(Regex("\\s+"))
        .mapNotNull { it.firstOrNull()?.uppercaseChar()?.toString() }
        .take(2)
        .joinToString("")
        .ifBlank { "SU" }

    Surface(
        modifier = modifier
            .size(size)
            .border(1.dp, MedPathBorder, ShapeCardLarge),
        shape = ShapeCardLarge,
        color = MedPathPrimary
    ) {
        if (!photoUri.isNullOrBlank()) {
            AsyncImage(
                model = photoUri,
                contentDescription = "Patient profile photo for $name",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(ShapeCardLarge)
            )
        } else {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                if (initials.isNotEmpty()) {
                    Text(
                        text = initials,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        style = if (size >= 52.dp) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = "Patient avatar",
                        tint = Color.White,
                        modifier = Modifier.size(size * 0.55f)
                    )
                }
            }
        }
    }
}
