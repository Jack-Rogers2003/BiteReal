package com.example.myapplication.ui.screens.memories

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.myapplication.data.model.FoodPost
import com.example.myapplication.data.model.FoodType
import com.example.myapplication.data.repository.FirebaseFoodRepository
import com.example.myapplication.ui.components.DualPhotoCard
import com.example.myapplication.ui.components.FoodAttachmentDetails
import com.example.myapplication.ui.theme.DarkBackground
import com.example.myapplication.ui.theme.DarkBorder
import com.example.myapplication.ui.theme.DarkSurface
import com.example.myapplication.ui.theme.DarkSurfaceElevated
import com.example.myapplication.ui.theme.FoodieGreen
import com.example.myapplication.ui.theme.FoodieOrange
import com.example.myapplication.ui.theme.StreakFire
import com.example.myapplication.ui.theme.TextPrimary
import com.example.myapplication.ui.theme.TextSecondary
import com.example.myapplication.ui.theme.TextTertiary
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private data class CalendarDay(
    val dayNumber: Int,
    val dateString: String,
    val post: FoodPost?,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemoriesScreen(
    memories: List<FoodPost>,
    streakCount: Int,
    onBack: () -> Unit,
) {
    var selectedPost by remember { mutableStateOf<FoodPost?>(null) }
    val sheetState =
        rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        )

    // Build the last 14 days calendar
    val calendarDays =
        remember(memories) {
            val list = mutableListOf<CalendarDay>()
            val cal = Calendar.getInstance()
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)

            repeat(14) {
                val dateStr = sdf.format(cal.time)
                val dayNum = cal[Calendar.DAY_OF_MONTH]
                val matchingPost = memories.find { it.dateString == dateStr }
                list.add(CalendarDay(dayNumber = dayNum, dateString = dateStr, post = matchingPost))
                cal.add(Calendar.DAY_OF_YEAR, -1)
            }
            list
        }

    Scaffold(
        containerColor = DarkBackground,
        topBar = {
            TopAppBar(
                title = { Text("Food Memories & History 🗓️", fontWeight = FontWeight.Bold, color = TextPrimary) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkBackground),
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            // Streak & Stats Header
            item {
                StreakSummaryCard(streakCount = streakCount, totalMemories = memories.size)
                Spacer(modifier = Modifier.height(20.dp))
            }

            // Calendar View Header
            item {
                Text(
                    text = "Calendar Log (Last 14 Days)",
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                )
                Spacer(modifier = Modifier.height(10.dp))

                // Grid of Days
                CalendarGrid(
                    days = calendarDays,
                    onDayClick = { day ->
                        day.post?.let { selectedPost = it }
                    },
                )

                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = "Past Daily Bites Timeline",
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            // Timeline items
            if (memories.isEmpty()) {
                item {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "No memories yet. Post your Daily Bite to start your food journey!",
                            color = TextSecondary,
                            textAlign = TextAlign.Center,
                            fontSize = 14.sp,
                        )
                    }
                }
            } else {
                items(memories, key = { it.id }) { memory ->
                    MemoryTimelineCard(
                        post = memory,
                        onClick = { selectedPost = memory },
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }

        // Memory detail sheet
        selectedPost?.let { post ->
            ModalBottomSheet(
                onDismissRequest = { selectedPost = null },
                sheetState = sheetState,
                containerColor = DarkSurfaceElevated,
            ) {
                MemoryDetailContent(post = post, onClose = { selectedPost = null })
            }
        }
    }
}

@Composable
fun StreakSummaryCard(
    streakCount: Int,
    totalMemories: Int,
) {
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(DarkSurface)
                .border(1.dp, DarkBorder, RoundedCornerShape(20.dp))
                .padding(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier =
                        Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(StreakFire.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.LocalFireDepartment,
                        contentDescription = "Streak",
                        tint = StreakFire,
                        modifier = Modifier.size(30.dp),
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column {
                    Text(
                        text = "$streakCount Day Foodie Streak!",
                        color = Color.White,
                        fontWeight = FontWeight.Black,
                        fontSize = 17.sp,
                    )
                    Text(
                        text = "Consistency is the spice of life ✨",
                        color = TextSecondary,
                        fontSize = 12.sp,
                    )
                }
            }

            Box(
                modifier =
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(DarkBorder)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = totalMemories.toString(), color = FoodieOrange, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(text = "Total Bites", color = TextSecondary, fontSize = 10.sp)
                }
            }
        }
    }
}

@Composable
private fun CalendarGrid(
    days: List<CalendarDay>,
    onDayClick: (CalendarDay) -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(DarkSurface)
                .border(1.dp, DarkBorder, RoundedCornerShape(18.dp))
                .padding(12.dp),
    ) {
        // 7 days per row
        val rows = days.chunked(7)
        rows.forEach { rowDays ->
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                rowDays.forEach { day ->
                    val hasPost = day.post != null
                    Box(
                        modifier =
                            Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(if (hasPost) DarkSurfaceElevated else Color.Transparent)
                                .border(
                                    1.5.dp,
                                    if (hasPost) FoodieOrange else DarkBorder,
                                    CircleShape,
                                ).clickable(enabled = hasPost) { onDayClick(day) },
                        contentAlignment = Alignment.Center,
                    ) {
                        val post = day.post
                        if (post != null && post.foodImageUrl.isNotBlank()) {
                            AsyncImage(
                                model = post.foodImageUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier =
                                    Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape),
                            )
                        } else {
                            Text(
                                text = "${day.dayNumber}",
                                color = if (hasPost) Color.White else TextTertiary,
                                fontSize = 13.sp,
                                fontWeight = if (hasPost) FontWeight.Bold else FontWeight.Normal,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MemoryTimelineCard(
    post: FoodPost,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(DarkSurface)
                .border(1.dp, DarkBorder, RoundedCornerShape(16.dp))
                .clickable(onClick = onClick)
                .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Thumbnail
        AsyncImage(
            model = post.foodImageUrl,
            contentDescription = post.caption,
            modifier =
                Modifier
                    .size(68.dp)
                    .clip(RoundedCornerShape(12.dp)),
            contentScale = ContentScale.Crop,
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = post.dateString,
                color = FoodieOrange,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
            )

            Text(
                text =
                    if (post.foodType == FoodType.HOMEMADE) {
                        post.recipeInfo?.title?.ifBlank { "Homemade Meal" } ?: "Homemade Meal"
                    } else {
                        post.restaurantInfo?.name?.ifBlank { "Dining Out" } ?: "Dining Out"
                    },
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
            )

            if (post.caption.isNotBlank()) {
                Text(
                    text = post.caption,
                    color = TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                )
            }
        }

        Box(
            modifier =
                Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        if (post.foodType == FoodType.HOMEMADE) {
                            FoodieGreen.copy(alpha = 0.15f)
                        } else {
                            FoodieOrange.copy(alpha = 0.15f)
                        },
                    ).padding(horizontal = 6.dp, vertical = 3.dp),
        ) {
            Text(
                text = if (post.foodType == FoodType.HOMEMADE) "Recipe" else "Restaurant",
                color = if (post.foodType == FoodType.HOMEMADE) FoodieGreen else FoodieOrange,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
fun MemoryDetailContent(
    post: FoodPost,
    onClose: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "Memory from ${post.dateString}",
                    color = FoodieOrange,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                )
                Text(
                    text = FirebaseFoodRepository.getFormattedDate(post.timestamp),
                    color = TextSecondary,
                    fontSize = 12.sp,
                )
            }

            IconButton(onClick = onClose) {
                Icon(Icons.Default.Close, contentDescription = "Close", tint = TextPrimary)
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Dual photo card in memory
        DualPhotoCard(
            mainImageUrl = post.foodImageUrl,
            secondaryImageUrl = post.selfieImageUrl,
        )

        if (post.caption.isNotBlank()) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(text = post.caption, color = TextPrimary, fontSize = 14.sp)
        }

        if (post.restaurantInfo != null || post.recipeInfo != null) {
            Spacer(modifier = Modifier.height(12.dp))
            FoodAttachmentDetails(
                restaurantInfo = post.restaurantInfo,
                recipeInfo = post.recipeInfo,
            )
        }
    }
}
