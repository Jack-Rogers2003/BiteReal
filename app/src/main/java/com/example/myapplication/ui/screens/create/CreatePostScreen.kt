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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.myapplication.data.model.FoodType
import com.example.myapplication.data.model.RecipeInfo
import com.example.myapplication.data.model.RestaurantInfo
import com.example.myapplication.ui.theme.DarkBackground
import com.example.myapplication.ui.theme.DarkBorder
import com.example.myapplication.ui.theme.DarkSurface
import com.example.myapplication.ui.theme.FoodieAmber
import com.example.myapplication.ui.theme.FoodieGreen
import com.example.myapplication.ui.theme.FoodieOrange
import com.example.myapplication.ui.theme.TextPrimary
import com.example.myapplication.ui.theme.TextSecondary
import java.io.File

// High quality food sample presets for quick one-tap testing
private val SAMPLE_FOOD_IMAGES =
    listOf(
        "https://images.unsplash.com/photo-1565299624946-b28f40a0ae38?w=800" to "Pizza",
        "https://images.unsplash.com/photo-1546069901-ba9599a7e63c?w=800" to "Salad",
        "https://images.unsplash.com/photo-1555396273-367ea4eb4db5?w=800" to "Pasta",
        "https://images.unsplash.com/photo-1568901346375-23c9450c58cd?w=800" to "Burger",
        "https://images.unsplash.com/photo-1569718212165-3a8278d5f624?w=800" to "Ramen",
    )

private val SAMPLE_SELFIE_IMAGES =
    listOf(
        "https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=400",
        "https://images.unsplash.com/photo-1507003211169-0a1dd7228f2d?w=400",
        "https://images.unsplash.com/photo-1517841905240-472988babdf9?w=400",
    )

private enum class CaptureTarget {
    FOOD,
    SELFIE,
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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

    var foodImageUrl by rememberSaveable(isDemoMode) { mutableStateOf(if (isDemoMode) SAMPLE_FOOD_IMAGES[0].first else "") }
    var selfieImageUrl by rememberSaveable(isDemoMode) { mutableStateOf(if (isDemoMode) SAMPLE_SELFIE_IMAGES[0] else "") }
    var pendingCaptureTargetName by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingPhotoUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var photoValidationError by remember { mutableStateOf<String?>(null) }
    var caption by rememberSaveable { mutableStateOf("") }
    var selectedFoodType by rememberSaveable { mutableStateOf(FoodType.QUICK_BITE) }

    // Restaurant details state
    var restaurantName by remember { mutableStateOf("") }
    var restaurantLocation by remember { mutableStateOf("") }
    var restaurantPriceTier by remember { mutableStateOf("$$") }
    var restaurantRating by remember { mutableIntStateOf(5) }
    var mustTryDish by remember { mutableStateOf("") }
    var cuisine by remember { mutableStateOf("") }

    // Recipe details state
    var recipeTitle by remember { mutableStateOf("") }
    var prepTimeMinutes by remember { mutableIntStateOf(15) }
    var cookTimeMinutes by remember { mutableIntStateOf(20) }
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
            if (success && !capturedUri.isNullOrBlank() && target != null) {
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
                target?.let { startCameraCapture(it) }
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

    // Gallery Launchers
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
                // Main Food Image Column
                Column(modifier = Modifier.weight(1.3f)) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(170.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(DarkSurface)
                                .border(1.5.dp, FoodieOrange, RoundedCornerShape(16.dp))
                                .clickable { launchCameraWithPermission(CaptureTarget.FOOD) },
                    ) {
                        if (foodImageUrl.isNotBlank()) {
                            AsyncImage(
                                model = foodImageUrl,
                                contentDescription = "Food Preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Column(
                                modifier = Modifier.align(Alignment.Center).padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Icon(Icons.Default.CameraAlt, contentDescription = null, tint = FoodieOrange, modifier = Modifier.size(28.dp))
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("Tap to snap food", color = TextSecondary, fontSize = 12.sp)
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
                            Text("Food Plate (Main)", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Action buttons: Camera vs Gallery
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Button(
                            onClick = { launchCameraWithPermission(CaptureTarget.FOOD) },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = FoodieOrange),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding =
                                androidx.compose.foundation.layout
                                    .PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = "Camera", modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Camera", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = { foodGalleryPicker.launch("image/*") },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = DarkBorder),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding =
                                androidx.compose.foundation.layout
                                    .PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = "Gallery", modifier = Modifier.size(14.dp), tint = TextPrimary)
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Gallery", fontSize = 11.sp, color = TextPrimary)
                        }
                    }
                }

                // Selfie / Reaction Image Column
                Column(modifier = Modifier.weight(1f)) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(170.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(DarkSurface)
                                .border(1.5.dp, FoodieGreen, RoundedCornerShape(16.dp))
                                .clickable { launchCameraWithPermission(CaptureTarget.SELFIE) },
                    ) {
                        if (selfieImageUrl.isNotBlank()) {
                            AsyncImage(
                                model = selfieImageUrl,
                                contentDescription = "Selfie Preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Column(
                                modifier = Modifier.align(Alignment.Center).padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Icon(Icons.Default.CameraAlt, contentDescription = null, tint = FoodieGreen, modifier = Modifier.size(26.dp))
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("Tap for selfie", color = TextSecondary, fontSize = 12.sp)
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
                            Text("Your Reaction", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Action buttons: Camera vs Gallery
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Button(
                            onClick = { launchCameraWithPermission(CaptureTarget.SELFIE) },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = FoodieGreen),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding =
                                androidx.compose.foundation.layout
                                    .PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = "Camera", modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Camera", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = { selfieGalleryPicker.launch("image/*") },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = DarkBorder),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding =
                                androidx.compose.foundation.layout
                                    .PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = "Gallery", modifier = Modifier.size(14.dp), tint = TextPrimary)
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Gallery", fontSize = 11.sp, color = TextPrimary)
                        }
                    }
                }
            }

            photoValidationError?.let { errorMsg ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = errorMsg,
                    color = Color(0xFFFF6B6B),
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

                // Presets for demo testing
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

            // Caption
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

            // Food Type Selector: Quick Snap (No Attachment) vs Homemade Recipe vs Restaurant
            Text(text = "Food Details (Optional)", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(DarkSurface)
                        .border(1.dp, DarkBorder, RoundedCornerShape(16.dp))
                        .padding(4.dp),
            ) {
                // Quick Snap / No Attachment
                Box(
                    modifier =
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selectedFoodType == FoodType.QUICK_BITE) FoodieAmber else Color.Transparent)
                            .clickable { selectedFoodType = FoodType.QUICK_BITE }
                            .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "⚡ Just Food",
                        color = if (selectedFoodType == FoodType.QUICK_BITE) Color.Black else TextSecondary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                    )
                }

                // Homemade Recipe Button
                Box(
                    modifier =
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selectedFoodType == FoodType.HOMEMADE) FoodieGreen else Color.Transparent)
                            .clickable { selectedFoodType = FoodType.HOMEMADE }
                            .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "🍳 Recipe",
                        color = if (selectedFoodType == FoodType.HOMEMADE) Color.White else TextSecondary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                    )
                }

                // Restaurant Button
                Box(
                    modifier =
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selectedFoodType == FoodType.RESTAURANT) FoodieOrange else Color.Transparent)
                            .clickable { selectedFoodType = FoodType.RESTAURANT }
                            .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "🍽️ Restaurant",
                        color = if (selectedFoodType == FoodType.RESTAURANT) Color.White else TextSecondary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // ATTACHMENT DETAILS ACCORDING TO SELECTION
            when (selectedFoodType) {
                FoodType.QUICK_BITE -> {
                    // No attachments needed!
                    Box(
                        modifier =
                            Modifier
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
                FoodType.RESTAURANT -> {
                    // Restaurant form
                    Column(
                        modifier =
                            Modifier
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
                            onValueChange = { restaurantName = it },
                            label = { Text("Restaurant Name") },
                            placeholder = { Text("e.g. Joe's Artisan Pizza") },
                            modifier = Modifier.fillMaxWidth(),
                            colors =
                                OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = FoodieOrange,
                                    unfocusedBorderColor = DarkBorder,
                                    focusedTextColor = TextPrimary,
                                    unfocusedTextColor = TextPrimary,
                                ),
                            shape = RoundedCornerShape(10.dp),
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedTextField(
                            value = restaurantLocation,
                            onValueChange = { restaurantLocation = it },
                            label = { Text("City or Address") },
                            placeholder = { Text("e.g. Brooklyn, NY") },
                            modifier = Modifier.fillMaxWidth(),
                            colors =
                                OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = FoodieOrange,
                                    unfocusedBorderColor = DarkBorder,
                                    focusedTextColor = TextPrimary,
                                    unfocusedTextColor = TextPrimary,
                                ),
                            shape = RoundedCornerShape(10.dp),
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedTextField(
                                value = cuisine,
                                onValueChange = { cuisine = it },
                                label = { Text("Cuisine") },
                                placeholder = { Text("e.g. Italian") },
                                modifier = Modifier.weight(1f),
                                colors =
                                    OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = FoodieOrange,
                                        unfocusedBorderColor = DarkBorder,
                                        focusedTextColor = TextPrimary,
                                        unfocusedTextColor = TextPrimary,
                                    ),
                                shape = RoundedCornerShape(10.dp),
                            )

                            // Price tier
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
                                                    .clickable { restaurantPriceTier = tier }
                                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                        ) {
                                            Text(tier, color = if (isSelected) Color.White else TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedTextField(
                            value = mustTryDish,
                            onValueChange = { mustTryDish = it },
                            label = { Text("Must Try Dish Recommendation") },
                            placeholder = { Text("e.g. Spicy Rigatoni Vodka") },
                            modifier = Modifier.fillMaxWidth(),
                            colors =
                                OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = FoodieOrange,
                                    unfocusedBorderColor = DarkBorder,
                                    focusedTextColor = TextPrimary,
                                    unfocusedTextColor = TextPrimary,
                                ),
                            shape = RoundedCornerShape(10.dp),
                        )
                    }
                }
                FoodType.HOMEMADE -> {
                    // Homemade recipe form
                    Column(
                        modifier =
                            Modifier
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
                            onValueChange = { recipeTitle = it },
                            label = { Text("Recipe Name") },
                            placeholder = { Text("e.g. Grandma's Lasagna") },
                            modifier = Modifier.fillMaxWidth(),
                            colors =
                                OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = FoodieGreen,
                                    unfocusedBorderColor = DarkBorder,
                                    focusedTextColor = TextPrimary,
                                    unfocusedTextColor = TextPrimary,
                                ),
                            shape = RoundedCornerShape(10.dp),
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Prep & Cook Time & Difficulty
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedTextField(
                                value = "$cookTimeMinutes",
                                onValueChange = { cookTimeMinutes = it.toIntOrNull() ?: 15 },
                                label = { Text("Cook (mins)") },
                                modifier = Modifier.weight(1f),
                                colors =
                                    OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = FoodieGreen,
                                        unfocusedBorderColor = DarkBorder,
                                        focusedTextColor = TextPrimary,
                                        unfocusedTextColor = TextPrimary,
                                    ),
                                shape = RoundedCornerShape(10.dp),
                            )

                            // Difficulty selector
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
                                                    .clickable { difficulty = if (diff == "Med") "Medium" else diff }
                                                    .padding(horizontal = 6.dp, vertical = 6.dp),
                                        ) {
                                            Text(diff, color = if (isSelected) Color.White else TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Ingredients List & Quick Add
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
                                                    .clickable { ingredients.remove(ing) },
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
                                onValueChange = { newIngredient = it },
                                placeholder = { Text("Add ingredient (e.g. Sourdough)", color = TextSecondary, fontSize = 12.sp) },
                                modifier = Modifier.weight(1f),
                                colors =
                                    OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = FoodieGreen,
                                        unfocusedBorderColor = DarkBorder,
                                        focusedTextColor = TextPrimary,
                                        unfocusedTextColor = TextPrimary,
                                    ),
                                shape = RoundedCornerShape(8.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            IconButton(
                                onClick = {
                                    if (newIngredient.isNotBlank()) {
                                        ingredients.add(newIngredient.trim())
                                        newIngredient = ""
                                    }
                                },
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Add ingredient", tint = FoodieGreen)
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedTextField(
                            value = instructions,
                            onValueChange = { instructions = it },
                            label = { Text("Quick Instructions / Steps") },
                            placeholder = { Text("e.g. Sauté garlic, boil pasta al dente...") },
                            modifier = Modifier.fillMaxWidth(),
                            colors =
                                OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = FoodieGreen,
                                    unfocusedBorderColor = DarkBorder,
                                    focusedTextColor = TextPrimary,
                                    unfocusedTextColor = TextPrimary,
                                ),
                            shape = RoundedCornerShape(10.dp),
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedTextField(
                            value = chefTip,
                            onValueChange = { chefTip = it },
                            label = { Text("Chef Tip / Secret Sauce") },
                            placeholder = { Text("e.g. Save a cup of starchy pasta water!") },
                            modifier = Modifier.fillMaxWidth(),
                            colors =
                                OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = FoodieGreen,
                                    unfocusedBorderColor = DarkBorder,
                                    focusedTextColor = TextPrimary,
                                    unfocusedTextColor = TextPrimary,
                                ),
                            shape = RoundedCornerShape(10.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Submit Button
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
                                cookTimeMinutes = cookTimeMinutes,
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
