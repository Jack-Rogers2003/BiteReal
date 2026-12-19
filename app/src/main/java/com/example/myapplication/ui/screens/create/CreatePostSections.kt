package com.example.myapplication.ui.screens.create

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.myapplication.data.model.FoodType
import com.example.myapplication.ui.theme.DarkBorder
import com.example.myapplication.ui.theme.DarkSurface
import com.example.myapplication.ui.theme.FoodieAmber
import com.example.myapplication.ui.theme.FoodieGreen
import com.example.myapplication.ui.theme.FoodieOrange
import com.example.myapplication.ui.theme.TextPrimary
import com.example.myapplication.ui.theme.TextSecondary

@Composable
internal fun PhotoCaptureSlot(
    imageUrl: String,
    badgeLabel: String,
    emptyPrompt: String,
    imageContentDescription: String,
    accentColor: Color,
    onCameraClick: () -> Unit,
    onGalleryClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(DarkSurface)
                    .border(1.5.dp, accentColor, RoundedCornerShape(16.dp))
                    .clickable(onClick = onCameraClick),
        ) {
            if (imageUrl.isNotBlank()) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = imageContentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Column(
                    modifier =
                        Modifier
                            .align(Alignment.Center)
                            .padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(28.dp),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(emptyPrompt, color = TextSecondary, fontSize = 12.sp)
                }
            }
            Box(
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.65f))
                        .padding(vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(badgeLabel, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Button(
                onClick = onCameraClick,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
            ) {
                Icon(Icons.Default.CameraAlt, contentDescription = "Camera", modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(3.dp))
                Text("Camera", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }

            Button(
                onClick = onGalleryClick,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = DarkBorder),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.PhotoLibrary,
                    contentDescription = "Gallery",
                    modifier = Modifier.size(14.dp),
                    tint = TextPrimary,
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text("Gallery", fontSize = 11.sp, color = TextPrimary)
            }
        }
    }
}

@Composable
internal fun FoodTypeSelector(
    selectedFoodType: FoodType,
    onSelect: (FoodType) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(DarkSurface)
                .border(1.dp, DarkBorder, RoundedCornerShape(16.dp))
                .padding(4.dp),
    ) {
        FoodTypeOption(
            label = "⚡ Just Food",
            selected = selectedFoodType == FoodType.QUICK_BITE,
            selectedBackground = FoodieAmber,
            selectedTextColor = Color.Black,
            onClick = { onSelect(FoodType.QUICK_BITE) },
            modifier = Modifier.weight(1f),
        )
        FoodTypeOption(
            label = "🍳 Recipe",
            selected = selectedFoodType == FoodType.HOMEMADE,
            selectedBackground = FoodieGreen,
            selectedTextColor = Color.White,
            onClick = { onSelect(FoodType.HOMEMADE) },
            modifier = Modifier.weight(1f),
        )
        FoodTypeOption(
            label = "🍽️ Restaurant",
            selected = selectedFoodType == FoodType.RESTAURANT,
            selectedBackground = FoodieOrange,
            selectedTextColor = Color.White,
            onClick = { onSelect(FoodType.RESTAURANT) },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun FoodTypeOption(
    label: String,
    selected: Boolean,
    selectedBackground: Color,
    selectedTextColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .clip(RoundedCornerShape(12.dp))
                .background(if (selected) selectedBackground else Color.Transparent)
                .clickable(onClick = onClick)
                .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) selectedTextColor else TextSecondary,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
        )
    }
}

@Composable
internal fun QuickBiteInfoCard(modifier: Modifier = Modifier) {
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(DarkSurface)
                .border(1.dp, DarkBorder, RoundedCornerShape(16.dp))
                .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("⚡", fontSize = 24.sp)
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = "Quick Snap Mode",
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "No recipe or restaurant details needed! Just post your food and reaction.",
                    color = TextSecondary,
                    fontSize = 12.sp,
                )
            }
        }
    }
}

@Composable
internal fun RestaurantAttachmentForm(
    restaurantName: String,
    onRestaurantNameChange: (String) -> Unit,
    restaurantLocation: String,
    onRestaurantLocationChange: (String) -> Unit,
    cuisine: String,
    onCuisineChange: (String) -> Unit,
    restaurantPriceTier: String,
    onPriceTierChange: (String) -> Unit,
    mustTryDish: String,
    onMustTryDishChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val fieldColors =
        OutlinedTextFieldDefaults.colors(
            focusedBorderColor = FoodieOrange,
            unfocusedBorderColor = DarkBorder,
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary,
        )

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(DarkSurface)
                .border(1.dp, DarkBorder, RoundedCornerShape(16.dp))
                .padding(14.dp),
    ) {
        Text("Attach Restaurant Details 📍", color = FoodieOrange, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
            value = restaurantName,
            onValueChange = onRestaurantNameChange,
            label = { Text("Restaurant Name") },
            placeholder = { Text("e.g. Joe's Artisan Pizza") },
            modifier = Modifier.fillMaxWidth(),
            colors = fieldColors,
            shape = RoundedCornerShape(10.dp),
        )

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
            value = restaurantLocation,
            onValueChange = onRestaurantLocationChange,
            label = { Text("City or Address") },
            placeholder = { Text("e.g. Brooklyn, NY") },
            modifier = Modifier.fillMaxWidth(),
            colors = fieldColors,
            shape = RoundedCornerShape(10.dp),
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                value = cuisine,
                onValueChange = onCuisineChange,
                label = { Text("Cuisine") },
                placeholder = { Text("e.g. Italian") },
                modifier = Modifier.weight(1f),
                colors = fieldColors,
                shape = RoundedCornerShape(10.dp),
            )

            Column(modifier = Modifier.weight(1f)) {
                Text("Price Tier", color = TextSecondary, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("$", "$$", "$$$", "$$$$").forEach { tier ->
                        val isSelected = restaurantPriceTier == tier
                        Box(
                            modifier =
                                Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) FoodieGreen else DarkBorder)
                                    .clickable { onPriceTierChange(tier) }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = tier,
                                color = if (isSelected) Color.White else TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
            value = mustTryDish,
            onValueChange = onMustTryDishChange,
            label = { Text("Must Try Dish Recommendation") },
            placeholder = { Text("e.g. Spicy Rigatoni Vodka") },
            modifier = Modifier.fillMaxWidth(),
            colors = fieldColors,
            shape = RoundedCornerShape(10.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RecipeAttachmentForm(
    recipeTitle: String,
    onRecipeTitleChange: (String) -> Unit,
    cookTimeText: String,
    onCookTimeTextChange: (String) -> Unit,
    difficulty: String,
    onDifficultyChange: (String) -> Unit,
    ingredients: List<String>,
    onRemoveIngredient: (String) -> Unit,
    newIngredient: String,
    onNewIngredientChange: (String) -> Unit,
    onAddIngredient: () -> Unit,
    instructions: String,
    onInstructionsChange: (String) -> Unit,
    chefTip: String,
    onChefTipChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val fieldColors =
        OutlinedTextFieldDefaults.colors(
            focusedBorderColor = FoodieGreen,
            unfocusedBorderColor = DarkBorder,
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary,
        )

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(DarkSurface)
                .border(1.dp, DarkBorder, RoundedCornerShape(16.dp))
                .padding(14.dp),
    ) {
        Text("Attach Recipe Details 📖", color = FoodieGreen, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
            value = recipeTitle,
            onValueChange = onRecipeTitleChange,
            label = { Text("Recipe Name") },
            placeholder = { Text("e.g. Grandma's Lasagna") },
            modifier = Modifier.fillMaxWidth(),
            colors = fieldColors,
            shape = RoundedCornerShape(10.dp),
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                value = cookTimeText,
                onValueChange = onCookTimeTextChange,
                label = { Text("Cook (mins)") },
                modifier = Modifier.weight(1f),
                colors = fieldColors,
                shape = RoundedCornerShape(10.dp),
                singleLine = true,
            )

            Column(modifier = Modifier.weight(1f)) {
                Text("Difficulty", color = TextSecondary, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("Easy", "Med", "Hard").forEach { diff ->
                        val isSelected = difficulty.startsWith(diff)
                        Box(
                            modifier =
                                Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) FoodieGreen else DarkBorder)
                                    .clickable { onDifficultyChange(if (diff == "Med") "Medium" else diff) }
                                    .padding(horizontal = 6.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = diff,
                                color = if (isSelected) Color.White else TextPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text("Ingredients Tag List", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Spacer(modifier = Modifier.height(6.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ingredients.forEach { ing ->
                Box(
                    modifier =
                        Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(DarkBorder)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(text = ing, color = TextPrimary, fontSize = 12.sp)
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Remove",
                            tint = TextSecondary,
                            modifier =
                                Modifier
                                    .size(14.dp)
                                    .clickable { onRemoveIngredient(ing) },
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = newIngredient,
                onValueChange = onNewIngredientChange,
                placeholder = { Text("Add ingredient (e.g. Sourdough)", color = TextSecondary, fontSize = 12.sp) },
                modifier = Modifier.weight(1f),
                colors = fieldColors,
                shape = RoundedCornerShape(8.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(onClick = onAddIngredient) {
                Icon(Icons.Default.Add, contentDescription = "Add ingredient", tint = FoodieGreen)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
            value = instructions,
            onValueChange = onInstructionsChange,
            label = { Text("Quick Instructions / Steps") },
            placeholder = { Text("e.g. Sauté garlic, boil pasta al dente...") },
            modifier = Modifier.fillMaxWidth(),
            colors = fieldColors,
            shape = RoundedCornerShape(10.dp),
        )

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
            value = chefTip,
            onValueChange = onChefTipChange,
            label = { Text("Chef Tip / Secret Sauce") },
            placeholder = { Text("e.g. Save a cup of starchy pasta water!") },
            modifier = Modifier.fillMaxWidth(),
            colors = fieldColors,
            shape = RoundedCornerShape(10.dp),
        )
    }
}
