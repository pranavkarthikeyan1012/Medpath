package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * MedPath Sleek Sharp-Edged Clinical Design System Shapes.
 * Replaces heavy rounded corners, pill shapes, and circular blobs with
 * precise geometric forms (2-6dp subtle radii) inspired by premium clinical
 * and high-precision fintech dashboards.
 */
val MedPathShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(4.dp),
    large = RoundedCornerShape(6.dp),
    extraLarge = RoundedCornerShape(8.dp)
)

// Precise geometric shape tokens
val ShapeTag = RoundedCornerShape(3.dp)
val ShapeBadge = RoundedCornerShape(3.dp)
val ShapeIconBox = RoundedCornerShape(3.dp)
val ShapeButton = RoundedCornerShape(4.dp)
val ShapeCard = RoundedCornerShape(4.dp)
val ShapeCardLarge = RoundedCornerShape(6.dp)
val ShapeInput = RoundedCornerShape(4.dp)
val ShapeDialog = RoundedCornerShape(6.dp)
