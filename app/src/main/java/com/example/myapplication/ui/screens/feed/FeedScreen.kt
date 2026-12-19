package com.example.myapplication.ui.screens.feed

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
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myapplication.data.model.FoodPost
import com.example.myapplication.data.model.FoodType
import com.example.myapplication.data.repository.FirebaseFoodRepository
import com.example.myapplication.ui.BiteRealUiState
import com.example.myapplication.ui.FeedTab
import com.example.myapplication.ui.components.BlockUserDialog
import com.example.myapplication.ui.components.DeletePostDialog
import com.example.myapplication.ui.components.DualPhotoCard
import com.example.myapplication.ui.components.FoodAttachmentDetails
import com.example.myapplication.ui.components.ReactionBar
import com.example.myapplication.ui.components.ReportPostDialog
import com.example.myapplication.ui.components.UserAvatar
import com.example.myapplication.ui.theme.DarkBackground
import com.example.myapplication.ui.theme.DarkBorder
import com.example.myapplication.ui.theme.DarkSurface
import com.example.myapplication.ui.theme.DarkSurfaceElevated
import com.example.myapplication.ui.theme.FoodieAmber
import com.example.myapplication.ui.theme.FoodieGreen
import com.example.myapplication.ui.theme.FoodieOrange
import com.example.myapplication.ui.theme.LateWarningRed
import com.example.myapplication.ui.theme.StreakFire
import com.example.myapplication.ui.theme.TextPrimary
import com.example.myapplication.ui.theme.TextSecondary
import com.example.myapplication.ui.theme.TextTertiary

@Composable
fun FeedScreen(
    state: BiteRealUiState,
    onTabSelected: (FeedTab) -> Unit,
    onNavigateToCreate: () -> Unit,
    onNavigateToMemories: () -> Unit,
    onNavigateToFriends: () -> Unit,
    onReact: (String, String) -> Unit,
    onDeletePost: (String) -> Unit,
    onReportPost: (FoodPost, String, String) -> Unit,
    onBlockUser: (String, String) -> Unit,
) {
    var postToDelete by remember { mutableStateOf<FoodPost?>(null) }
    var postToReport by remember { mutableStateOf<FoodPost?>(null) }
    var userToBlock by remember { mutableStateOf<FoodPost?>(null) }

    Scaffold(
        containerColor = DarkBackground,
        topBar = {
            FeedTopBar(
                state = state,
                onNavigateToMemories = onNavigateToMemories,
                onNavigateToFriends = onNavigateToFriends,
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onNavigateToCreate,
                containerColor = FoodieOrange,
                contentColor = Color.White,
                shape = CircleShape,
                modifier = Modifier.size(60.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.CameraAlt,
                    contentDescription = "Post Daily Bite",
                    modifier = Modifier.size(28.dp),
                )
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            contentPadding = PaddingValues(bottom = 88.dp),
        ) {
            // Daily Prompt Header Banner
            item {
                DailyPromptBanner(
                    hasPosted = state.hasPostedToday,
                    streak = state.currentUser?.streakCount ?: 0,
                    onPostClick = onNavigateToCreate,
                )
            }

            // Feed Tabs (Friends vs Discovery)
            item {
                FeedTabsRow(
                    selectedTab = state.feedTab,
                    onTabSelected = onTabSelected,
                )
            }

            // Feed Items
            val posts = state.currentTabPosts
            if (posts.isEmpty()) {
                item {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text =
                                if (state.feedTab == FeedTab.FRIENDS) {
                                    "No friends have posted today yet! 🥑\nCheck out the Discovery tab for food inspiration."
                                } else {
                                    "No discovery bites found right now!"
                                },
                            color = TextSecondary,
                            fontSize = 15.sp,
                        )
                    }
                }
            } else {
                items(posts, key = { it.id }) { post ->
                    val isMyPost = post.userId == state.currentUser?.uid
                    val shouldLock = !state.hasPostedToday && !isMyPost && (state.feedTab == FeedTab.FRIENDS)

                    FoodPostItem(
                        post = post,
                        isLocked = shouldLock,
                        isOwnPost = isMyPost,
                        currentUserId = state.currentUser?.uid,
                        onUnlockClick = onNavigateToCreate,
                        onReact = { emoji -> onReact(post.id, emoji) },
                        onDeleteClick = { postToDelete = post },
                        onReportClick = { postToReport = post },
                        onBlockClick = { userToBlock = post },
                    )
                }
            }
        }
    }

    postToDelete?.let { post ->
        DeletePostDialog(
            onDismiss = { postToDelete = null },
            onConfirm = {
                onDeletePost(post.id)
                postToDelete = null
            },
        )
    }

    postToReport?.let { post ->
        ReportPostDialog(
            username = post.username,
            onDismiss = { postToReport = null },
            onSubmit = { reason, details ->
                onReportPost(post, reason, details)
                postToReport = null
            },
        )
    }

    userToBlock?.let { post ->
        BlockUserDialog(
            username = post.username,
            onDismiss = { userToBlock = null },
            onConfirm = {
                onBlockUser(post.userId, post.username)
                userToBlock = null
            },
        )
    }
}

@Composable
fun FeedTopBar(
    state: BiteRealUiState,
    onNavigateToMemories: () -> Unit,
    onNavigateToFriends: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(DarkBackground)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Friends button with pending request badge
        IconButton(onClick = onNavigateToFriends) {
            BadgedBox(
                badge = {
                    if (state.pendingRequests.isNotEmpty()) {
                        Badge(containerColor = FoodieOrange) {
                            Text(text = state.pendingRequests.size.toString(), color = Color.White)
                        }
                    }
                },
            ) {
                Icon(
                    imageVector = Icons.Default.Group,
                    contentDescription = "Friends",
                    tint = TextPrimary,
                    modifier = Modifier.size(26.dp),
                )
            }
        }

        // BiteReal Title
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "BiteReal.",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.5).sp,
            )
        }

        // Memories & Streak button
        Row(verticalAlignment = Alignment.CenterVertically) {
            val streak = state.currentUser?.streakCount ?: 0
            if (streak > 0) {
                Box(
                    modifier =
                        Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(StreakFire.copy(alpha = 0.15f))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.LocalFireDepartment,
                            contentDescription = "Streak",
                            tint = StreakFire,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = "$streak",
                            color = StreakFire,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                        )
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
            }

            IconButton(onClick = onNavigateToMemories) {
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = "Memories",
                    tint = TextPrimary,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}

@Composable
fun DailyPromptBanner(
    hasPosted: Boolean,
    streak: Int,
    onPostClick: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(
                    if (hasPosted) {
                        Brush.horizontalGradient(listOf(DarkSurfaceElevated, DarkSurface))
                    } else {
                        Brush.horizontalGradient(listOf(FoodieOrange.copy(alpha = 0.25f), DarkSurface))
                    },
                ).border(
                    1.dp,
                    if (hasPosted) FoodieGreen.copy(alpha = 0.5f) else FoodieOrange.copy(alpha = 0.6f),
                    RoundedCornerShape(20.dp),
                ).padding(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                if (hasPosted) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(text = "✅ Today's Bite Posted!", color = FoodieGreen, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "You're all caught up! Keep your $streak-day streak burning 🔥",
                        color = TextSecondary,
                        fontSize = 12.sp,
                    )
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(text = "⚠️ TIME FOR YOUR DAILY BITE ⚠️", color = FoodieOrange, fontWeight = FontWeight.Black, fontSize = 13.sp)
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "Snap your food + your reaction! Friends are waiting.",
                        color = TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            if (!hasPosted) {
                Spacer(modifier = Modifier.width(12.dp))
                Button(
                    onClick = onPostClick,
                    colors = ButtonDefaults.buttonColors(containerColor = FoodieOrange),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text(text = "Post", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
fun FeedTabsRow(
    selectedTab: FeedTab,
    onTabSelected: (FeedTab) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.Center,
    ) {
        val tabs =
            listOf(
                FeedTab.FRIENDS to "Friends",
                FeedTab.DISCOVERY to "Discovery",
            )

        Row(
            modifier =
                Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(DarkSurface)
                    .border(1.dp, DarkBorder, RoundedCornerShape(24.dp))
                    .padding(4.dp),
        ) {
            tabs.forEach { (tab, title) ->
                val isSelected = selectedTab == tab
                Box(
                    modifier =
                        Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (isSelected) FoodieOrange else Color.Transparent)
                            .clickable { onTabSelected(tab) }
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = title,
                        color = if (isSelected) Color.White else TextSecondary,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 13.sp,
                    )
                }
            }
        }
    }
}

@Composable
fun FoodPostItem(
    post: FoodPost,
    isLocked: Boolean,
    isOwnPost: Boolean,
    currentUserId: String?,
    onUnlockClick: () -> Unit,
    onReact: (String) -> Unit,
    onDeleteClick: () -> Unit,
    onReportClick: () -> Unit,
    onBlockClick: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        // User Info Header
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // User Avatar
            UserAvatar(
                photoUrl = post.userPhotoUrl,
                contentDescription = post.username,
                size = 38.dp,
            )

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = post.username,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    if (post.isLate) {
                        Text(
                            text = "${post.lateMinutes}m late",
                            color = LateWarningRed,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    } else {
                        Text(
                            text = "on time",
                            color = FoodieGreen,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                Text(
                    text = FirebaseFoodRepository.getFormattedDate(post.timestamp),
                    color = TextTertiary,
                    fontSize = 11.sp,
                )
            }

            // Food Type Badge (Homemade vs Restaurant vs Quick Bite)
            val (badgeText, badgeColor) =
                when (post.foodType) {
                    FoodType.HOMEMADE -> "🍳 Homemade" to FoodieGreen
                    FoodType.RESTAURANT -> "🍽️ Dining Out" to FoodieOrange
                    FoodType.QUICK_BITE -> "⚡ Quick Bite" to FoodieAmber
                }
            Box(
                modifier =
                    Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(badgeColor.copy(alpha = 0.15f))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text(
                    text = badgeText,
                    color = badgeColor,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                )
            }

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Post options",
                        tint = TextSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = DarkSurfaceElevated,
                ) {
                    if (isOwnPost) {
                        DropdownMenuItem(
                            text = { Text("Delete post", color = Color.Red) },
                            onClick = {
                                menuExpanded = false
                                onDeleteClick()
                            },
                        )
                    } else {
                        DropdownMenuItem(
                            text = { Text("Report post", color = TextPrimary) },
                            onClick = {
                                menuExpanded = false
                                onReportClick()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Block @${post.username}", color = LateWarningRed) },
                            onClick = {
                                menuExpanded = false
                                onBlockClick()
                            },
                        )
                    }
                }
            }
        }

        // Dual Camera Photo View
        DualPhotoCard(
            mainImageUrl = post.foodImageUrl,
            secondaryImageUrl = post.selfieImageUrl,
            isLocked = isLocked,
            onUnlockClick = onUnlockClick,
        )

        // Caption & Tags
        if (post.caption.isNotBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = post.caption,
                color = TextPrimary,
                fontSize = 14.sp,
                lineHeight = 20.sp,
            )
        }

        // Restaurant or Recipe Attachment Card
        if (!isLocked && (post.restaurantInfo != null || post.recipeInfo != null)) {
            Spacer(modifier = Modifier.height(10.dp))
            FoodAttachmentDetails(
                restaurantInfo = post.restaurantInfo,
                recipeInfo = post.recipeInfo,
            )
        }

        // Reaction Bar
        if (!isLocked) {
            Spacer(modifier = Modifier.height(8.dp))
            ReactionBar(
                reactions = post.reactions,
                currentUserId = currentUserId,
                onReact = onReact,
            )
        }
    }
}
