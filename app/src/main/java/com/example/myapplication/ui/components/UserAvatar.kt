package com.example.myapplication.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.myapplication.ui.theme.FoodieOrange

const val DEFAULT_AVATAR_URL =
    "https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=150"

@Composable
fun UserAvatar(
    photoUrl: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    borderColor: Color? = FoodieOrange,
    borderWidth: Dp = 1.5.dp,
) {
    val avatarModifier =
        modifier
            .size(size)
            .clip(CircleShape)
            .let { base ->
                if (borderColor != null) {
                    base.border(borderWidth, borderColor, CircleShape)
                } else {
                    base
                }
            }

    AsyncImage(
        model = photoUrl?.ifBlank { null } ?: DEFAULT_AVATAR_URL,
        contentDescription = contentDescription,
        modifier = avatarModifier,
        contentScale = ContentScale.Crop,
    )
}
