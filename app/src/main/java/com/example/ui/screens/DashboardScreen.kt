package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.example.data.ConsentStatus
import com.example.data.HealthDataManager
import com.example.data.formatDistanceLabel
import com.example.location.NearbyHospitalFinder
import com.example.ui.components.AccessibilityDialog
import com.example.ui.components.DemoDataBadge
import com.example.ui.components.PatientAvatar
import com.example.ui.components.SukamWordmark
import com.example.ui.theme.*

@Composable
fun DashboardScreen(navController: NavController) {
    val context = LocalContext.current
    val medications by HealthDataManager.medications.collectAsStateWithLifecycle()
    val appointments by HealthDataManager.appointments.collectAsStateWithLifecycle()
    val events by HealthDataManager.medicalEvents.collectAsStateWithLifecycle()
    val profile by HealthDataManager.userProfile.collectAsStateWithLifecycle()
    val analysis by HealthDataManager.profileAnalysis.collectAsStateWithLifecycle()
    val facilities by HealthDataManager.facilities.collectAsStateWithLifecycle()
    val pharmacies by HealthDataManager.pharmacies.collectAsStateWithLifecycle()
    val activeReservation by HealthDataManager.activeEmergencyReservation.collectAsStateWithLifecycle()
    val selectedDistrict by HealthDataManager.selectedDistrict.collectAsStateWithLifecycle()
    val consents by HealthDataManager.consents.collectAsStateWithLifecycle()
    var showAccessibilityDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (NearbyHospitalFinder.hasLocationPermission(context)) {
            HealthDataManager.refreshLocationAndNearbyHospitals(context)
        }
    }

    val takenMeds = medications.count { it.isTaken }
    val totalMeds = medications.size

    // Prominent medication or next pending
    val targetMed = medications.firstOrNull { it.name.contains("Vitamin D3", ignoreCase = true) }
        ?: medications.firstOrNull { !it.isTaken }
        ?: medications.firstOrNull()

    // Primary appointment or next pending
    val targetAppointment = appointments.firstOrNull { it.specialty.contains("Nephrolog", ignoreCase = true) || it.title.contains("Nephrolog", ignoreCase = true) }
        ?: appointments.firstOrNull { !it.isCompleted }
        ?: appointments.firstOrNull()

    val nearestEmergency = facilities.minByOrNull { it.distanceKm }
    val nearestPharmacy = pharmacies.minByOrNull { it.distanceKm }

    if (showAccessibilityDialog) {
        AccessibilityDialog(onDismissRequest = { showAccessibilityDialog = false })
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF9FAF9))
            .statusBarsPadding()
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("dashboard_lazy_column")
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 10.dp, bottom = 84.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // ==============================================================
            // A. SUKAM WORDMARK & PATIENT HEADER
            // ==============================================================
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SukamWordmark(showTamil = true, showSubtitle = false)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (profile.isDemoAccount) {
                                DemoDataBadge()
                            }
                            Surface(
                                shape = ShapeTag,
                                color = MedPathMint,
                                border = BorderStroke(1.dp, MedPathBorder)
                            ) {
                                Text(
                                    text = "$selectedDistrict, TN",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MedPathPrimaryDark,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clickable { navController.navigate("profile") }
                            ) {
                                PatientAvatar(
                                    name = profile.name,
                                    photoUri = profile.profilePhotoUri,
                                    size = 46.dp
                                )
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .background(MedPathPrimary, RoundedCornerShape(2.dp))
                                        .align(Alignment.BottomEnd)
                                )
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            Column {
                                Text(
                                    text = "Welcome, ${profile.name.split(" ").firstOrNull() ?: profile.name}",
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MedPathTextPrimary
                                )

                                Spacer(modifier = Modifier.height(2.dp))

                                Surface(
                                    shape = ShapeTag,
                                    color = Color(0xFFEAF3EE),
                                    modifier = Modifier.clickable { navController.navigate("profile") }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "ID: ${profile.id} • ${profile.bloodGroup}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = MedPathTextSecondary
                                        )
                                    }
                                }
                            }
                        }

                    // Right Actions: Text-size TT button and Notification Bell
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Text-size TT
                        Surface(
                            onClick = { showAccessibilityDialog = true },
                            shape = ShapeIconBox,
                            color = Color.Transparent,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "T",
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MedPathTextSecondary
                                    )
                                    Text(
                                        text = "T",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MedPathTextSecondary
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(4.dp))

                        // Notification Bell with unread dot
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clickable {
                                    Toast
                                        .makeText(
                                            context,
                                            "1 appointment pending • 2 medications remaining today",
                                            Toast.LENGTH_SHORT
                                        )
                                        .show()
                                }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Notifications,
                                contentDescription = "Notifications",
                                tint = MedPathTextSecondary,
                                modifier = Modifier
                                    .size(22.dp)
                                    .align(Alignment.Center)
                            )
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .background(Color(0xFFE53935), RoundedCornerShape(2.dp))
                                    .align(Alignment.TopEnd)
                                    .offset(x = (-6).dp, y = 6.dp)
                            )
                        }
                    }
                    }
                }
            }

            // ==============================================================
            // B. HEALTH CONTINUITY CARD (Monitoring Index, Score, Advisory)
            // ==============================================================
            item {
                Surface(
                    shape = ShapeCardLarge,
                    color = Color.White,
                    border = BorderStroke(1.dp, MedPathBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp)
                    ) {
                        // Top Row: Trend Icon, Title, Score (86/100)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = ShapeIconBox,
                                    color = MedPathMint,
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.TrendingUp,
                                            contentDescription = null,
                                            tint = MedPathPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Health Continuity",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MedPathTextPrimary
                                    )
                                    Text(
                                        text = "Clinical monitoring index",
                                        fontSize = 11.5.sp,
                                        color = MedPathTextSecondary
                                    )
                                }
                            }

                            // Prominent Score Badge (86/100)
                            Surface(
                                shape = ShapeBadge,
                                color = MedPathMint
                            ) {
                                Row(
                                    verticalAlignment = Alignment.Bottom,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = "${analysis.continuityScore}",
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MedPathPrimary
                                    )
                                    Text(
                                        text = "/100",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MedPathPrimary,
                                        modifier = Modifier.padding(bottom = 1.dp, start = 1.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Middle Row: Status Rating & Adherence Metrics Side-by-Side
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Left Metric: Status Rating
                            Surface(
                                shape = ShapeCard,
                                color = Color(0xFFF9FAF9),
                                border = BorderStroke(1.dp, Color(0xFFEDF2EE)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(64.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Status Rating",
                                        fontSize = 11.sp,
                                        color = MedPathTextSecondary
                                    )
                                    Surface(
                                        shape = ShapeTag,
                                        color = MedPathMint
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(5.dp)
                                                    .background(MedPathPrimary, RoundedCornerShape(1.dp))
                                            )
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text(
                                                text = "Strong Continuity",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MedPathPrimary
                                            )
                                        }
                                    }
                                }
                            }

                            // Right Metric: Adherence & Progress Bar
                            Surface(
                                shape = ShapeCard,
                                color = Color(0xFFF9FAF9),
                                border = BorderStroke(1.dp, Color(0xFFEDF2EE)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(64.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Adherence",
                                            fontSize = 11.sp,
                                            color = MedPathTextSecondary
                                        )
                                        Text(
                                            text = "${analysis.adherenceScore}%",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MedPathPrimary
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { analysis.adherenceScore / 100f },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                            .clip(RoundedCornerShape(1.dp)),
                                        color = MedPathPrimary,
                                        trackColor = Color(0xFFDDE7E0)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Amber Clinical Advisory Banner
                        Surface(
                            onClick = { navController.navigate("profile_analysis") },
                            shape = ShapeCard,
                            color = MedPathWarningBg,
                            border = BorderStroke(1.dp, MedPathWarningBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = MedPathWarningText,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Clinical Advisory",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MedPathWarningText
                                    )
                                    Text(
                                        text = "1 renal surveillance marker flagged in last panel review.",
                                        fontSize = 11.5.sp,
                                        color = Color(0xFF5A4418)
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.ChevronRight,
                                    contentDescription = null,
                                    tint = MedPathWarningText,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            // ==============================================================
            // C. TODAY'S MEDICATION TRACKER (Header badge + Medication Card)
            // ==============================================================
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Section Heading Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Today's Medication Tracker",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = MedPathTextPrimary
                        )
                        Surface(
                            shape = ShapeBadge,
                            color = MedPathMint,
                            modifier = Modifier.clickable { navController.navigate("medications") }
                        ) {
                            Text(
                                text = "$takenMeds of $totalMeds logged",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MedPathPrimary,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                            )
                        }
                    }

                    // Compact Medication Card
                    if (targetMed != null) {
                        Surface(
                            shape = ShapeCardLarge,
                            color = Color.White,
                            border = BorderStroke(1.dp, MedPathBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp)
                            ) {
                                // Top row: Icon + Medicine Info + Due Badge
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = ShapeIconBox,
                                        color = Color(0xFFE8F7F0),
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.LocalHospital,
                                                contentDescription = null,
                                                tint = MedPathPrimary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(10.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = targetMed.name,
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MedPathTextPrimary
                                        )
                                        Text(
                                            text = "${targetMed.dosage} • ${if (targetMed.pillAppearance.contains("Tablet") || targetMed.pillAppearance.contains("Capsule")) "Oral Tablet" else targetMed.pillAppearance}",
                                            fontSize = 11.5.sp,
                                            color = MedPathTextSecondary
                                        )
                                    }

                                    // Due Badge
                                    Surface(
                                        shape = ShapeTag,
                                        color = Color(0xFFFFF3E0)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Schedule,
                                                contentDescription = null,
                                                tint = Color(0xFFA86308),
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = if (targetMed.isTaken) "Logged" else "Due in 45m",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = Color(0xFFA86308)
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                // Instruction strip
                                Surface(
                                    shape = ShapeCard,
                                    color = Color(0xFFF8FAF8),
                                    border = BorderStroke(1.dp, Color(0xFFEDF2EE)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Info,
                                            contentDescription = null,
                                            tint = MedPathTextSecondary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = targetMed.instruction,
                                            fontSize = 11.5.sp,
                                            color = MedPathTextSecondary
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                // Full-width Dark Green Button: "Mark Taken"
                                Button(
                                    onClick = {
                                        HealthDataManager.toggleMedicationTaken(targetMed.id)
                                    },
                                    shape = ShapeButton,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (targetMed.isTaken) Color(0xFF2E7D32) else MedPathPrimary
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (targetMed.isTaken) "Taken" else "Mark Taken",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ==============================================================
            // D. UPCOMING CLINIC VISIT (Header + Appointment Card)
            // ==============================================================
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Section Heading Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Upcoming Clinic Visit",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = MedPathTextPrimary
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { navController.navigate("appointments") }
                        ) {
                            Text(
                                text = "View Schedule",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MedPathPrimary
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = MedPathPrimary,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }

                    // Appointment Card
                    if (targetAppointment != null) {
                        Surface(
                            onClick = { navController.navigate("appointments") },
                            shape = ShapeCardLarge,
                            color = Color.White,
                            border = BorderStroke(1.dp, MedPathBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp)
                            ) {
                                // Top row: Specialty tag + Sharp Medical Icon Container
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = ShapeBadge,
                                        color = MedPathMint
                                    ) {
                                        Text(
                                            text = "Nephrology Specialist",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MedPathPrimary,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                        )
                                    }

                                    Surface(
                                        shape = ShapeIconBox,
                                        color = Color.White,
                                        border = BorderStroke(1.dp, Color(0xFFBCE7D3)),
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.MedicalServices,
                                                contentDescription = null,
                                                tint = MedPathPrimary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                Text(
                                    text = "Follow-up Consultation",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MedPathTextPrimary
                                )

                                Text(
                                    text = targetAppointment.doctorName,
                                    fontSize = 13.sp,
                                    color = MedPathTextSecondary
                                )

                                Spacer(modifier = Modifier.height(10.dp))

                                // Date Row
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.CalendarMonth,
                                        contentDescription = null,
                                        tint = MedPathTextSecondary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Monday, September 28, 2026 at 10:30 AM",
                                        fontSize = 12.sp,
                                        color = MedPathTextSecondary
                                    )
                                }

                                Spacer(modifier = Modifier.height(4.dp))

                                // Facility Location Row
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.LocationOn,
                                        contentDescription = null,
                                        tint = MedPathTextSecondary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "${targetAppointment.facilityName} • Room 304",
                                        fontSize = 12.sp,
                                        color = MedPathTextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ==============================================================
            // E. PATIENT MEDICAL TIMELINE PREVIEW (Restored to Home Dashboard)
            // ==============================================================
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Medical Timeline",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = MedPathTextPrimary
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clickable { navController.navigate("timeline") }
                                .padding(vertical = 4.dp)
                        ) {
                            Text(
                                text = "Full Timeline (${events.size})",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MedPathPrimary
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = MedPathPrimary,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }

                    Surface(
                        shape = ShapeCardLarge,
                        color = Color.White,
                        border = BorderStroke(1.dp, MedPathBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (events.isEmpty()) {
                                Text(
                                    text = "No clinical records recorded yet. Tap below to add your first visit, lab report, or prescription.",
                                    fontSize = 12.5.sp,
                                    color = MedPathTextSecondary
                                )
                            } else {
                                events.take(3).forEachIndexed { idx, evt ->
                                    if (idx > 0) {
                                        HorizontalDivider(color = Color(0xFFEDF2EE))
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { navController.navigate("timeline") },
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .padding(top = 5.dp)
                                                .size(8.dp)
                                                .background(
                                                    if (evt.severity == "Attention") MedPathWarningText else MedPathPrimary,
                                                    ShapeTag
                                                )
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = evt.type.uppercase(),
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MedPathPrimary
                                                )
                                                Text(
                                                    text = evt.date,
                                                    fontSize = 11.sp,
                                                    color = MedPathTextSecondary
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = evt.title,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MedPathTextPrimary
                                            )
                                            Text(
                                                text = evt.finding,
                                                fontSize = 11.5.sp,
                                                color = MedPathTextSecondary,
                                                maxLines = 2
                                            )
                                        }
                                    }
                                }
                            }

                            OutlinedButton(
                                onClick = { navController.navigate("timeline") },
                                shape = ShapeButton,
                                border = BorderStroke(1.dp, MedPathPrimary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Timeline,
                                    contentDescription = null,
                                    tint = MedPathPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "View Complete Medical Timeline",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MedPathPrimary
                                )
                            }
                        }
                    }
                }
            }

            // ==============================================================
            // F. NEARBY EMERGENCY & PHARMACY ACCESS
            // ==============================================================
            item {
                Surface(
                    onClick = { navController.navigate("emergency_hospitals") },
                    shape = ShapeCardLarge,
                    color = Color.White,
                    border = BorderStroke(1.dp, Color(0xFFFCA5A5)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Surface(
                                shape = ShapeIconBox,
                                color = Color(0xFFFEE2E2),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.LocalHospital,
                                        contentDescription = null,
                                        tint = Color(0xFFDC2626),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Emergency Hospitals & Care",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MedPathTextPrimary
                                )
                                val nearestSummary = when {
                                    nearestEmergency != null && nearestEmergency.hasIllustrativeBedTelemetry ->
                                        "${nearestEmergency.name} (${formatDistanceLabel(nearestEmergency.distanceKm)} • Est. ${nearestEmergency.emergencyBedsAvailable} ER beds)"
                                    nearestEmergency != null ->
                                        "Nearest: ${nearestEmergency.name} (${formatDistanceLabel(nearestEmergency.distanceKm)})"
                                    else -> "Find nearby public & private emergency units"
                                }
                                Text(
                                    text = nearestSummary,
                                    fontSize = 11.5.sp,
                                    color = MedPathTextSecondary
                                )
                                if (nearestPharmacy != null) {
                                    Text(
                                        text = "Nearest Pharmacy: ${nearestPharmacy.name} (${formatDistanceLabel(nearestPharmacy.distanceKm)})",
                                        fontSize = 11.sp,
                                        color = MedPathPrimary,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = "Open emergency hospitals",
                            tint = Color(0xFFDC2626),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // ==============================================================
            // G. BALANCED CLINICAL TOOLS GRID
            // ==============================================================
            item {
                val pendingCount = consents.count { it.status == ConsentStatus.PENDING }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Clinical Tools & Shortcuts",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MedPathTextPrimary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DashboardQuickActionButton(
                            label = "Hospitals & Rx",
                            icon = Icons.Default.LocationOn,
                            onClick = { navController.navigate("facilities") },
                            modifier = Modifier.weight(1f)
                        )
                        DashboardQuickActionButton(
                            label = "Scan Record",
                            icon = Icons.Default.DocumentScanner,
                            onClick = { navController.navigate("ocr_scanner") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DashboardQuickActionButton(
                            label = "Diet Plan",
                            icon = Icons.Default.RestaurantMenu,
                            onClick = { navController.navigate("dietary") },
                            modifier = Modifier.weight(1f)
                        )
                        DashboardQuickActionButton(
                            label = if (pendingCount > 0) "Consents ($pendingCount)" else "Consents",
                            icon = Icons.Default.PrivacyTip,
                            onClick = { navController.navigate("consents") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DashboardQuickActionButton(
                            label = "Medications",
                            icon = Icons.Default.Medication,
                            onClick = { navController.navigate("medications") },
                            modifier = Modifier.weight(1f)
                        )
                        DashboardQuickActionButton(
                            label = "Care Path",
                            icon = Icons.Default.Route,
                            onClick = { navController.navigate("navigator") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardQuickActionButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        shape = ShapeButton,
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Color.White,
            contentColor = MedPathTextPrimary
        ),
        border = BorderStroke(1.dp, MedPathBorder),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        modifier = modifier.height(48.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MedPathPrimary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = MedPathTextPrimary,
            maxLines = 1
        )
    }
}
