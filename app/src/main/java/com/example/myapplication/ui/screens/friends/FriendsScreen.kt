package com.example.myapplication.ui.screens.friends

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myapplication.data.model.BlockedUser
import com.example.myapplication.data.model.FriendRequest
import com.example.myapplication.data.model.User
import com.example.myapplication.ui.components.UserAvatar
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

@Composable
fun FriendsScreen(
    currentUser: User?,
    friends: List<User>,
    pendingRequests: List<FriendRequest>,
    blockedUsers: List<BlockedUser>,
    currentUsername: String,
    isLoading: Boolean = false,
    onBack: () -> Unit,
    onSendFriendRequest: (String) -> Unit,
    onAcceptRequest: (String) -> Unit,
    onDeclineRequest: (String) -> Unit,
    onUnblockUser: (String) -> Unit,
    onUpdateProfile: (displayName: String, bio: String, photoUri: String) -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
) {
    val context = LocalContext.current
    var searchUsername by remember { mutableStateOf("") }
    var showDeleteConfirmation by remember { mutableStateOf(false) }
    var showEditProfileDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = DarkBackground,
        topBar = {
            TopAppBar(
                title = { Text("Foodie Friends 👥", fontWeight = FontWeight.Bold, color = TextPrimary) },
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
            // Your Profile & Share Handle Card
            item {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(DarkSurface)
                            .border(1.dp, DarkBorder, RoundedCornerShape(16.dp))
                            .padding(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        UserAvatar(
                            photoUrl = currentUser?.photoUrl,
                            contentDescription = "Your profile photo",
                            size = 48.dp,
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentUser?.displayName?.ifBlank { null } ?: "@$currentUsername",
                                color = TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "@$currentUsername",
                                color = FoodieOrange,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (!currentUser?.bio.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = currentUser.bio,
                                    color = TextSecondary,
                                    fontSize = 12.sp,
                                    maxLines = 2,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(DarkSurfaceElevated)
                                    .border(1.dp, DarkBorder, RoundedCornerShape(10.dp))
                                    .clickable { showEditProfileDialog = true }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Edit Profile",
                                    tint = TextPrimary,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Edit Profile", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        Box(
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(FoodieOrange.copy(alpha = 0.15f))
                                    .clickable {
                                        val shareIntent =
                                            Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(
                                                    Intent.EXTRA_TEXT,
                                                    "Add me on BiteReal! My handle is @$currentUsername 🍽️",
                                                )
                                            }
                                        context.startActivity(Intent.createChooser(shareIntent, "Share BiteReal Profile"))
                                    }.padding(horizontal = 10.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("Share Profile 🔗", color = FoodieOrange, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            // Search & Add Friend Input
            item {
                Text("Add New Friend", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = searchUsername,
                        onValueChange = { searchUsername = it },
                        placeholder = { Text("Enter username (e.g. chef_marco)", color = TextSecondary, fontSize = 13.sp) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary) },
                        modifier = Modifier.weight(1f),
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
                        singleLine = true,
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    Button(
                        onClick = {
                            if (searchUsername.isNotBlank()) {
                                onSendFriendRequest(searchUsername.trim().removePrefix("@"))
                                searchUsername = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = FoodieOrange),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                    ) {
                        Icon(Icons.Default.PersonAdd, contentDescription = "Add", modifier = Modifier.size(18.dp))
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
            }

            // Pending Friend Requests
            if (pendingRequests.isNotEmpty()) {
                item {
                    Text(
                        text = "Friend Requests (${pendingRequests.size})",
                        color = FoodieOrange,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }

                items(pendingRequests, key = { it.id }) { req ->
                    PendingRequestCard(
                        request = req,
                        onAccept = { onAcceptRequest(req.id) },
                        onDecline = { onDeclineRequest(req.id) },
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }

                item {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }

            // Friends List
            item {
                Text(
                    text = "My Friends (${friends.size})",
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (friends.isEmpty()) {
                item {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "No friends added yet. Add friends to share your Daily Bites!",
                            color = TextSecondary,
                            fontSize = 13.sp,
                        )
                    }
                }
            } else {
                items(friends, key = { it.uid }) { friend ->
                    FriendItemCard(friend = friend)
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }

            if (blockedUsers.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(20.dp))
                    Text(
                        text = "Blocked Users (${blockedUsers.size})",
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }

                items(blockedUsers, key = { it.blockedUserId }) { blocked ->
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(DarkSurface)
                                .border(1.dp, DarkBorder, RoundedCornerShape(14.dp))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "@${blocked.username.ifBlank { blocked.blockedUserId }}",
                            color = TextSecondary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        TextButton(onClick = { onUnblockUser(blocked.blockedUserId) }) {
                            Text("Unblock", color = FoodieOrange, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }

            item {
                Spacer(modifier = Modifier.height(24.dp))
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = null,
                        tint = TextPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Sign Out", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                }
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(onClick = { showDeleteConfirmation = true }) {
                    Text("Delete account", color = Color.Red)
                }
            }
        }
    }

    if (showEditProfileDialog && currentUser != null) {
        var editedName by remember(currentUser.displayName) { mutableStateOf(currentUser.displayName) }
        var editedBio by remember(currentUser.bio) { mutableStateOf(currentUser.bio) }
        var editedPhotoUri by remember(currentUser.photoUrl) { mutableStateOf(currentUser.photoUrl) }
        var localProfileError by remember { mutableStateOf<String?>(null) }

        val avatarPicker =
            rememberLauncherForActivityResult(
                contract = ActivityResultContracts.GetContent(),
            ) { uri: Uri? ->
                uri?.let { editedPhotoUri = it.toString() }
            }

        AlertDialog(
            onDismissRequest = { showEditProfileDialog = false },
            title = { Text("Edit Profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        UserAvatar(
                            photoUrl = editedPhotoUri,
                            contentDescription = "Avatar preview",
                            size = 52.dp,
                            borderColor = null,
                        )
                        TextButton(onClick = { avatarPicker.launch("image/*") }) {
                            Text("Change Photo")
                        }
                    }

                    OutlinedTextField(
                        value = editedName,
                        onValueChange = {
                            editedName = it
                            localProfileError = null
                        },
                        label = { Text("Display Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    OutlinedTextField(
                        value = editedBio,
                        onValueChange = {
                            editedBio = it
                            localProfileError = null
                        },
                        label = { Text("Bio") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    localProfileError?.let { err ->
                        Text(text = err, color = Color.Red, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isLoading,
                    onClick = {
                        if (editedName.trim().isBlank()) {
                            localProfileError = "Display name cannot be empty."
                        } else {
                            showEditProfileDialog = false
                            onUpdateProfile(editedName.trim(), editedBio.trim(), editedPhotoUri)
                        }
                    },
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditProfileDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    if (showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            title = { Text("Delete your account?") },
            text = {
                Text(
                    "This permanently deletes your BiteReal account, posts, and profile data. " +
                        "You may need to sign in again if Firebase requests recent authentication.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirmation = false
                        onDeleteAccount()
                    },
                ) {
                    Text("Delete", color = Color.Red)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmation = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
fun PendingRequestCard(
    request: FriendRequest,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(DarkSurfaceElevated)
                .border(1.dp, FoodieOrange.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        UserAvatar(
            photoUrl = request.fromPhotoUrl,
            contentDescription = request.fromUsername,
            size = 42.dp,
            borderColor = null,
        )

        Spacer(modifier = Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(text = request.fromDisplayName, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(text = "@${request.fromUsername}", color = TextSecondary, fontSize = 12.sp)
        }

        // Accept & Decline buttons
        IconButton(
            onClick = onAccept,
            modifier =
                Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(FoodieGreen.copy(alpha = 0.2f)),
        ) {
            Icon(Icons.Default.Check, contentDescription = "Accept", tint = FoodieGreen, modifier = Modifier.size(18.dp))
        }

        Spacer(modifier = Modifier.width(8.dp))

        IconButton(
            onClick = onDecline,
            modifier =
                Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color.Red.copy(alpha = 0.2f)),
        ) {
            Icon(Icons.Default.Close, contentDescription = "Decline", tint = Color.Red, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
fun FriendItemCard(friend: User) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(DarkSurface)
                .border(1.dp, DarkBorder, RoundedCornerShape(14.dp))
                .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        UserAvatar(
            photoUrl = friend.photoUrl,
            contentDescription = friend.username,
            size = 44.dp,
            borderColor = null,
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = friend.displayName, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = "@${friend.username}", color = TextSecondary, fontSize = 12.sp)
            }

            if (friend.bio.isNotBlank()) {
                Text(text = friend.bio, color = TextTertiary, fontSize = 11.sp, maxLines = 1)
            }
        }

        // Streak badge
        if (friend.streakCount > 0) {
            Row(
                modifier =
                    Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(StreakFire.copy(alpha = 0.15f))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Default.LocalFireDepartment,
                    contentDescription = null,
                    tint = StreakFire,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(modifier = Modifier.width(2.dp))
                Text(text = friend.streakCount.toString(), color = StreakFire, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }
    }
}
