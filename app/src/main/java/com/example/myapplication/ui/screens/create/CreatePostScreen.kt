package com.example.myapplication.ui.screens.create

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.myapplication.data.model.FoodType
import com.example.myapplication.data.model.RecipeInfo
import com.example.myapplication.data.model.RestaurantInfo
import com.example.myapplication.ui.components.DEFAULT_AVATAR_URL
import com.example.myapplication.ui.theme.DarkBackground
import com.example.myapplication.ui.theme.DarkBorder
import com.example.myapplication.ui.theme.DarkSurface
import com.example.myapplication.ui.theme.FoodieGreen
import com.example.myapplication.ui.theme.FoodieOrange
import com.example.myapplication.ui.theme.LateWarningRed
import com.example.myapplication.ui.theme.TextPrimary
import com.example.myapplication.ui.theme.TextSecondary
import java.io.File

private val SAMPLE_FOOD_IMAGES =
    listOf(
        "https://images.unsplash.com/photo-1565299624946-b28f40a0ae38?w=800" to "Pizza",
        "https://images.unsplash.com/photo-1546069901-ba9599a7e63c?w=800" to "Salad",
        "https://images.unsplash.com/photo-1555396273-367ea4eb4db5?w=800" to "Pasta",
        "https://images.unsplash.com/photo-1568901346375-23c9450c58cd?w=800" to "Burger",
        "https://images.unsplash.com/photo-1569718212165-3a8278d5f624?w=800" to "Ramen",
    )

private enum class CaptureTarget {
    FOOD,
    SELFIE,
}

@Composable
fun CreatePostScreen(
    isLoading: Boolean,
    isDemoMode: Boolean = false,
    onBack: () -> Unit,
    onSubmitPost: (
        foodImageUri: String,
        selfieImageUri: String,
        caption: String,
        foodType: FoodType,
        restaurantInfo: RestaurantInfo?,
        recipeInfo: RecipeInfo?,
        locationTag: String,
    ) -> Unit,
) {
    val context = LocalContext.current

    var foodImageUrl by rememberSaveable(isDemoMode) {
        mutableStateOf(if (isDemoMode) SAMPLE_FOOD_IMAGES[0].first else "")
    }
    var selfieImageUrl by rememberSaveable(isDemoMode) {
        mutableStateOf(if (isDemoMode) DEFAULT_AVATAR_URL else "")
    }
    var pendingCaptureTargetName by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingPhotoUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var photoValidationError by remember { mutableStateOf<String?>(null) }
    var caption by rememberSaveable { mutableStateOf("") }
    var selectedFoodType by rememberSaveable { mutableStateOf(FoodType.QUICK_BITE) }

    // Restaurant details state
    var restaurantName by remember { mutableStateOf("") }
    var restaurantLocation by remember { mutableStateOf("") }
    var restaurantPriceTier by remember { mutableStateOf("$$") }
    val restaurantRating by remember { mutableIntStateOf(5) }
    var mustTryDish by remember { mutableStateOf("") }
    var cuisine by remember { mutableStateOf("") }

    // Recipe details state
    var recipeTitle by remember { mutableStateOf("") }
    val prepTimeMinutes by remember { mutableIntStateOf(15) }
    var cookTimeText by remember { mutableStateOf("20") }
    var difficulty by remember { mutableStateOf("Easy") }
    var newIngredient by remember { mutableStateOf("") }
    val ingredients = remember { mutableStateListOf("Garlic", "Extra Virgin Olive Oil", "Fresh Basil") }
    var instructions by remember { mutableStateOf("") }
    var chefTip by remember { mutableStateOf("") }

    fun createTempPhotoUri(prefix: String): Uri {
        val file = File(context.cacheDir, "${prefix}_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    val takePictureLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.TakePicture(),
        ) { success ->
            val capturedUri = pendingPhotoUriString
            val target = pendingCaptureTargetName?.let { runCatching { CaptureTarget.valueOf(it) }.getOrNull() }
            if (success && (!capturedUri.isNullOrBlank()) && (target != null)) {
                photoValidationError = null
                when (target) {
                    CaptureTarget.FOOD -> foodImageUrl = capturedUri
                    CaptureTarget.SELFIE -> selfieImageUrl = capturedUri
                }
            }
            pendingPhotoUriString = null
            pendingCaptureTargetName = null
        }

    fun startCameraCapture(target: CaptureTarget) {
        val prefix = if (target == CaptureTarget.FOOD) "camera_food" else "camera_selfie"
        val uri = createTempPhotoUri(prefix)
        pendingCaptureTargetName = target.name
        pendingPhotoUriString = uri.toString()
        takePictureLauncher.launch(uri)
    }

    val cameraPermissionLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission(),
        ) { granted ->
            val target = pendingCaptureTargetName?.let { runCatching { CaptureTarget.valueOf(it) }.getOrNull() }
            if (granted) {
                photoValidationError = null
                target?.let(::startCameraCapture)
            } else {
                pendingCaptureTargetName = null
                photoValidationError = "Camera permission is required to snap live photos. You can still pick from Gallery."
            }
        }

    fun launchCameraWithPermission(target: CaptureTarget) {
        val hasPermission =
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        if (hasPermission) {
            photoValidationError = null
            startCameraCapture(target)
        } else {
            pendingCaptureTargetName = target.name
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val foodGalleryPicker =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.GetContent(),
        ) { uri: Uri? ->
            uri?.let {
                photoValidationError = null
                foodImageUrl = it.toString()
            }
        }

    val selfieGalleryPicker =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.GetContent(),
        ) { uri: Uri? ->
            uri?.let {
                photoValidationError = null
                selfieImageUrl = it.toString()
            }
        }

    Scaffold(
        containerColor = DarkBackground,
        topBar = {
            TopAppBar(
                title = { Text("Daily Food Moment", fontWeight = FontWeight.Bold, color = TextPrimary) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkBackground),
            )
        },
    ) { innerPadding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
        ) {
            Text(
                text = "📸 Dual Food Snaps",
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PhotoCaptureSlot(
                    imageUrl = foodImageUrl,
                    badgeLabel = "Food Plate (Main)",
                    emptyPrompt = "Tap to snap food",
                    imageContentDescription = "Food Preview",
                    accentColor = FoodieOrange,
                    onCameraClick = { launchCameraWithPermission(CaptureTarget.FOOD) },
                    onGalleryClick = { foodGalleryPicker.launch("image/*") },
                    modifier = Modifier.weight(1.3f),
                )

                PhotoCaptureSlot(
                    imageUrl = selfieImageUrl,
                    badgeLabel = "Your Reaction",
                    emptyPrompt = "Tap for selfie",
                    imageContentDescription = "Selfie Preview",
                    accentColor = FoodieGreen,
                    onCameraClick = { launchCameraWithPermission(CaptureTarget.SELFIE) },
                    onGalleryClick = { selfieGalleryPicker.launch("image/*") },
                    modifier = Modifier.weight(1f),
                )
            }

            photoValidationError?.let { errorMsg ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = errorMsg,
                    color = LateWarningRed,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
            }

            if (isDemoMode) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Use Camera, pick from Gallery, or choose a demo preset:",
                    color = TextSecondary,
                    fontSize = 12.sp,
                )

                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SAMPLE_FOOD_IMAGES.forEach { (url, label) ->
                        Box(
                            modifier =
                                Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (foodImageUrl == url) FoodieOrange.copy(alpha = 0.2f) else DarkSurface)
                                    .border(1.dp, if (foodImageUrl == url) FoodieOrange else DarkBorder, RoundedCornerShape(12.dp))
                                    .clickable {
                                        photoValidationError = null
                                        foodImageUrl = url
                                    }.padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Text(text = label, color = if (foodImageUrl == url) FoodieOrange else TextPrimary, fontSize = 12.sp)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(text = "Caption", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = caption,
                onValueChange = { caption = it },
                placeholder = { Text("What did you eat? How was it?", color = TextSecondary) },
                modifier = Modifier.fillMaxWidth(),
                colors =
                    OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = FoodieOrange,
                        unfocusedBorderColor = DarkBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedContainerColor = DarkSurface,
                        unfocusedContainerColor = DarkSurface,
                    ),
                shape = RoundedCornerShape(12.dp),
            )

            Spacer(modifier = Modifier.height(20.dp))

            Text(text = "Food Details (Optional)", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Spacer(modifier = Modifier.height(8.dp))

            FoodTypeSelector(
                selectedFoodType = selectedFoodType,
                onSelect = { selectedFoodType = it },
            )

            Spacer(modifier = Modifier.height(16.dp))

            when (selectedFoodType) {
                FoodType.QUICK_BITE -> {
                    QuickBiteInfoCard()
                }

                FoodType.RESTAURANT -> {
                    RestaurantAttachmentForm(
                        restaurantName = restaurantName,
                        onRestaurantNameChange = { restaurantName = it },
                        restaurantLocation = restaurantLocation,
                        onRestaurantLocationChange = { restaurantLocation = it },
                        cuisine = cuisine,
                        onCuisineChange = { cuisine = it },
                        restaurantPriceTier = restaurantPriceTier,
                        onPriceTierChange = { restaurantPriceTier = it },
                        mustTryDish = mustTryDish,
                        onMustTryDishChange = { mustTryDish = it },
                    )
                }

                FoodType.HOMEMADE -> {
                    RecipeAttachmentForm(
                        recipeTitle = recipeTitle,
                        onRecipeTitleChange = { recipeTitle = it },
                        cookTimeText = cookTimeText,
                        onCookTimeTextChange = { input -> cookTimeText = input.filter(Char::isDigit).take(4) },
                        difficulty = difficulty,
                        onDifficultyChange = { difficulty = it },
                        ingredients = ingredients,
                        onRemoveIngredient = { ingredients.remove(it) },
                        newIngredient = newIngredient,
                        onNewIngredientChange = { newIngredient = it },
                        onAddIngredient = {
                            if (newIngredient.isNotBlank()) {
                                ingredients.add(newIngredient.trim())
                                newIngredient = ""
                            }
                        },
                        instructions = instructions,
                        onInstructionsChange = { instructions = it },
                        chefTip = chefTip,
                        onChefTipChange = { chefTip = it },
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = {
                    if (foodImageUrl.isBlank() || selfieImageUrl.isBlank()) {
                        photoValidationError = "Please capture or pick both a food photo and a reaction photo before publishing."
                        return@Button
                    }

                    val restaurant =
                        if (selectedFoodType == FoodType.RESTAURANT) {
                            RestaurantInfo(
                                name = restaurantName.ifBlank { "Local Favorite" },
                                location = restaurantLocation,
                                priceTier = restaurantPriceTier,
                                rating = restaurantRating,
                                mustTryDish = mustTryDish,
                                cuisine = cuisine,
                            )
                        } else {
                            null
                        }

                    val recipe =
                        if (selectedFoodType == FoodType.HOMEMADE) {
                            RecipeInfo(
                                title = recipeTitle.ifBlank { "Home Cooked Special" },
                                prepTimeMinutes = prepTimeMinutes,
                                cookTimeMinutes = cookTimeText.toIntOrNull() ?: 20,
                                difficulty = difficulty,
                                ingredients = ingredients.toList(),
                                instructions = instructions,
                                chefTip = chefTip,
                            )
                        } else {
                            null
                        }

                    onSubmitPost(
                        foodImageUrl,
                        selfieImageUrl,
                        caption,
                        selectedFoodType,
                        restaurant,
                        recipe,
                        if (selectedFoodType == FoodType.RESTAURANT) restaurantLocation else "Home Kitchen",
                    )
                },
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                colors = ButtonDefaults.buttonColors(containerColor = FoodieOrange),
                shape = RoundedCornerShape(16.dp),
                enabled = !isLoading,
            ) {
                if (isLoading) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                } else {
                    Icon(Icons.Default.Check, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Publish Daily Bite 🎉",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                    )
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
