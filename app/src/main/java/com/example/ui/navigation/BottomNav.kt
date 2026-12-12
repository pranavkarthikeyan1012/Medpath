package com.example.ui.navigation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.MedicalInformation
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import com.example.ui.theme.MedPathBorder
import com.example.ui.theme.MedPathMint
import com.example.ui.theme.MedPathPrimary
import com.example.ui.theme.MedPathTextSecondary
import com.example.ui.theme.ShapeIconBox

private data class BottomNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val childRoutes: Set<String> = emptySet()
)

@Composable
fun SukamBottomNavigation(navController: NavController, currentRoute: String?) {
    val items = listOf(
        BottomNavItem(
            route = "dashboard",
            label = "Home",
            icon = Icons.Filled.Home
        ),
        BottomNavItem(
            route = "my_health",
            label = "My Health",
            icon = Icons.Filled.MedicalInformation,
            childRoutes = setOf(
                "timeline", "medications", "dietary", "profile_analysis",
                "ocr_scanner", "upload", "prescription", "consents"
            )
        ),
        BottomNavItem(
            route = "ai_chat",
            label = "AI Assistant",
            icon = Icons.Filled.AutoAwesome,
            childRoutes = setOf("symptom_checker")
        ),
        BottomNavItem(
            route = "healthcare",
            label = "Healthcare",
            icon = Icons.Filled.LocalHospital,
            childRoutes = setOf(
                "facilities", "emergency_hospitals", "appointments",
                "navigator", "context"
            )
        ),
        BottomNavItem(
            route = "profile",
            label = "Profile",
            icon = Icons.Outlined.Person,
            childRoutes = setOf("permissions_privacy", "about_sukam")
        )
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Color.White,
        border = BorderStroke(1.dp, MedPathBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(62.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { item ->
                val isSelected = currentRoute == item.route || currentRoute in item.childRoutes
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag("bottom_nav_${item.route}")
                        .clickable {
                            if (currentRoute != item.route) {
                                navController.navigate(item.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        }
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .clip(ShapeIconBox)
                            .background(if (isSelected) MedPathMint else Color.Transparent)
                            .padding(horizontal = 10.dp, vertical = 3.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            tint = if (isSelected) MedPathPrimary else MedPathTextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = item.label,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) MedPathPrimary else MedPathTextSecondary
                    )
                }
            }
        }
    }
}

@Composable
fun MedPathBottomNavigation(navController: NavController, currentRoute: String?) {
    SukamBottomNavigation(navController = navController, currentRoute = currentRoute)
}
