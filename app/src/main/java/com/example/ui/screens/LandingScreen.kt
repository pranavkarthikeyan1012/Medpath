package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.example.data.HealthDataManager
import com.example.ui.components.AccessibilityDialog
import com.example.ui.components.SukamWordmark
import com.example.ui.theme.*

@Composable
fun LandingScreen(navController: NavController) {
    var showAccessibilityDialog by remember { mutableStateOf(false) }
    val authSession by HealthDataManager.authSession.collectAsStateWithLifecycle()

    // Automatically restore remembered valid session
    LaunchedEffect(authSession.isLoggedIn) {
        if (authSession.isLoggedIn) {
            navController.navigate("dashboard") {
                popUpTo("landing") { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    if (showAccessibilityDialog) {
        AccessibilityDialog(onDismissRequest = { showAccessibilityDialog = false })
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.Start
        ) {
            // A. HEADER: Temporary clean text-based SUKAM (சுகம்) wordmark and Accessibility Control
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SukamWordmark(showTamil = true, showSubtitle = true)

                Surface(
                    onClick = { showAccessibilityDialog = true },
                    shape = ShapeIconBox,
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, MedPathBorder),
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("landing_accessibility_button")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "T",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = MedPathTextSecondary
                            )
                            Text(
                                text = "T",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MedPathTextSecondary
                            )
                        }
                    }
                }
            }

            // B. TAGLINE BADGE
            Surface(
                shape = ShapeTag,
                color = MedPathMint,
                modifier = Modifier.padding(bottom = 14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Verified,
                        contentDescription = null,
                        tint = MedPathPrimary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Your Health. Your History. Your Next Step.",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MedPathPrimary
                    )
                }
            }

            // C. MAIN HEADING
            Text(
                text = "Unified Digital Healthcare\nfor Citizens of Tamil Nadu.",
                fontSize = 25.sp,
                lineHeight = 31.sp,
                fontWeight = FontWeight.Bold,
                color = MedPathPrimary,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            // D. DESCRIPTION
            Text(
                text = "Organize personal clinical records under a unique SUKAM Patient ID, manage consent-driven sharing, track medicines & nutrition, and navigate hospitals and diagnostic care across Tamil Nadu.",
                fontSize = 13.5.sp,
                lineHeight = 20.sp,
                color = MedPathTextSecondary,
                modifier = Modifier.padding(bottom = 20.dp)
            )

            // E. PATIENT RECORD VAULT PREVIEW CARD (only verifiable local security claims)
            Surface(
                shape = ShapeCardLarge,
                color = MedPathMintLight,
                border = BorderStroke(1.dp, MedPathBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = null,
                                tint = MedPathPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "SUKAM Personal Health Vault",
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = MedPathTextPrimary
                            )
                        }

                        Surface(
                            shape = ShapeBadge,
                            color = MedPathMint
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .background(MedPathPrimary, RoundedCornerShape(1.dp))
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Consent Gated",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MedPathPrimary
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Row 1: Sample Clinical History preview
                    Surface(
                        shape = ShapeCard,
                        color = Color.White,
                        border = BorderStroke(1.dp, MedPathBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    shape = ShapeIconBox,
                                    color = Color.White,
                                    border = BorderStroke(1.dp, MedPathPrimary),
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = MedPathPrimary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Records & OCR Timeline",
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MedPathTextPrimary
                                    )
                                    Text(
                                        text = "On-device Room Vault • SUK-TN ID",
                                        fontSize = 11.5.sp,
                                        color = MedPathTextSecondary
                                    )
                                }
                            }

                            Surface(
                                shape = ShapeBadge,
                                color = MedPathMint
                            ) {
                                Text(
                                    text = "Local DB",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MedPathPrimary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .padding(start = 23.dp)
                            .width(1.5.dp)
                            .height(8.dp)
                            .background(MedPathBorder)
                    )

                    // Row 2: AI Care Navigation preview
                    Surface(
                        shape = ShapeCard,
                        color = Color.White,
                        border = BorderStroke(1.dp, MedPathBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    shape = ShapeIconBox,
                                    color = Color.White,
                                    border = BorderStroke(1.dp, MedPathTextSecondary),
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Sync,
                                            contentDescription = null,
                                            tint = MedPathTextSecondary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "AI Care Navigation & Safety",
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MedPathTextPrimary
                                    )
                                    Text(
                                        text = "English • தமிழ் • Regional Support",
                                        fontSize = 11.5.sp,
                                        color = MedPathTextSecondary
                                    )
                                }
                            }

                            Icon(
                                imageVector = Icons.Default.SmartToy,
                                contentDescription = null,
                                tint = MedPathTextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // F. PRIMARY BUTTON: "Sign In or Register"
            Button(
                onClick = { navController.navigate("login") },
                shape = ShapeButton,
                colors = ButtonDefaults.buttonColors(containerColor = MedPathPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("landing_sign_in_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "Sign In or Register (SUKAM ID)",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // G. SECONDARY BUTTON: "Explore Demo as Arun Kumar"
            Surface(
                onClick = {
                    HealthDataManager.loginAsDemo()
                    navController.navigate("dashboard") {
                        popUpTo("landing") { inclusive = true }
                        launchSingleTop = true
                    }
                },
                shape = ShapeButton,
                color = MedPathMint,
                border = BorderStroke(1.dp, Color(0xFFBCE7D3)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("landing_demo_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AccountCircle,
                        contentDescription = null,
                        tint = MedPathPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Explore Demo as Arun Kumar",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MedPathPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = ShapeBadge,
                        color = MedPathWarningBg,
                        border = BorderStroke(1.dp, MedPathWarningBorder)
                    ) {
                        Text(
                            text = "Sample Data",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MedPathWarningText,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // H. TERTIARY BUTTON: "Explore Tamil Nadu Healthcare Facilities"
            Surface(
                onClick = { navController.navigate("facilities") },
                shape = ShapeButton,
                color = Color.White,
                border = BorderStroke(1.dp, MedPathBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("landing_facilities_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AddBox,
                        contentDescription = null,
                        tint = MedPathPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Explore Healthcare Facilities",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MedPathTextPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // I. FOOTER (Only truthful local storage & PBKDF2 password hashing claims)
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = MedPathPrimary,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "On-Device Room Persistence • PBKDF2 Auth • Patient Consent Controls",
                        fontSize = 11.sp,
                        color = MedPathTextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "SUKAM (சுகம்) v2.0.0 Android • Tamil Nadu Citizen Health Initiative",
                    fontSize = 10.5.sp,
                    color = MedPathTextSecondary
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
