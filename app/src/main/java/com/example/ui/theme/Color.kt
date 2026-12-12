package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// MedPath Premium Clinical Redesign Palette (Matching Reference Screenshots)
val MedPathPrimary = Color(0xFF08643F)          // Primary dark green
val MedPathPrimaryDark = Color(0xFF064B32)      // Deep green
val MedPathMint = Color(0xFFDDF5E9)             // Mint green highlight / badges
val MedPathMintLight = Color(0xFFF1FAF5)        // Light mint background
val MedPathWhite = Color(0xFFFFFFFF)            // Pure White
val MedPathTextPrimary = Color(0xFF17372A)      // Primary dark text
val MedPathTextSecondary = Color(0xFF68786F)    // Secondary text
val MedPathBorder = Color(0xFFDDE7E0)           // Subtle borders
val MedPathWarningBg = Color(0xFFFFF7E6)        // Amber/warning background
val MedPathWarningText = Color(0xFFA86308)      // Amber/warning text
val MedPathWarningBorder = Color(0xFFFDE68A)    // Amber border

// M3 Tokens mapped to MedPath Green & Mint Palette
val md_theme_light_primary = MedPathPrimary
val md_theme_light_onPrimary = Color(0xFFFFFFFF)
val md_theme_light_primaryContainer = MedPathMint
val md_theme_light_onPrimaryContainer = MedPathPrimaryDark

val md_theme_light_secondary = MedPathPrimaryDark
val md_theme_light_onSecondary = Color(0xFFFFFFFF)
val md_theme_light_secondaryContainer = MedPathMint
val md_theme_light_onSecondaryContainer = MedPathPrimaryDark

val md_theme_light_tertiary = Color(0xFF0B7D50)
val md_theme_light_onTertiary = Color(0xFFFFFFFF)
val md_theme_light_tertiaryContainer = MedPathMintLight
val md_theme_light_onTertiaryContainer = MedPathPrimaryDark

val md_theme_light_error = Color(0xFFBA1A1A)
val md_theme_light_errorContainer = Color(0xFFFFDAD6)
val md_theme_light_onError = Color(0xFFFFFFFF)
val md_theme_light_onErrorContainer = Color(0xFF410002)

val md_theme_light_background = Color(0xFFF8FAF9)
val md_theme_light_onBackground = MedPathTextPrimary
val md_theme_light_surface = Color(0xFFFFFFFF)
val md_theme_light_onSurface = MedPathTextPrimary

val md_theme_light_surfaceVariant = Color(0xFFF0F5F2)
val md_theme_light_onSurfaceVariant = MedPathTextSecondary
val md_theme_light_outline = MedPathBorder
val md_theme_light_outlineVariant = MedPathBorder

// High Contrast Theme Colors (for Low Vision Mode)
val high_contrast_primary = Color(0xFF043322)
val high_contrast_onPrimary = Color(0xFFFFFFFF)
val high_contrast_background = Color(0xFFFFFFFF)
val high_contrast_onBackground = Color(0xFF000000)
val high_contrast_surface = Color(0xFFFFFFFF)
val high_contrast_onSurface = Color(0xFF000000)
val high_contrast_outline = Color(0xFF000000)
val high_contrast_surfaceVariant = Color(0xFFE2E8F0)
val high_contrast_onSurfaceVariant = Color(0xFF000000)

// Semantic Health Indicators
val status_taken_green = MedPathPrimary
val status_taken_bg = MedPathMint
val status_taken_border = Color(0xFFBCE7D3)

val status_due_amber = MedPathWarningText
val status_due_bg = MedPathWarningBg
val status_due_border = MedPathWarningBorder

val status_alert_red = Color(0xFFDC2626)
val status_alert_bg = Color(0xFFFEF2F2)
val status_alert_border = Color(0xFFFECACA)

val brand_accent_cyan = Color(0xFF08643F)
val brand_warm_terracotta = Color(0xFFEA580C)
