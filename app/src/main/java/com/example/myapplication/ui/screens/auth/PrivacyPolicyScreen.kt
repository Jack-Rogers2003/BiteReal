package com.example.myapplication.ui.screens.auth

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.myapplication.ui.theme.DarkBackground
import com.example.myapplication.ui.theme.TextPrimary
import com.example.myapplication.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyPolicyScreen(onBack: () -> Unit) {
    Scaffold(
        containerColor = DarkBackground,
        topBar = {
            TopAppBar(
                title = { Text("Privacy Policy", color = TextPrimary) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = TextPrimary,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkBackground),
            )
        },
    ) { padding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 20.dp)
                    .verticalScroll(rememberScrollState()),
        ) {
            Text(
                text =
                    """
                    BiteReal Privacy Policy

                    BiteReal uses Firebase Authentication, Cloud Firestore, and Firebase Storage to provide account sign-in, profiles, food posts, reactions, friend relationships, and image storage.

                    Information we process
                    We process your email address, display name, username, profile photo, food photos, captions, reactions, friend relationships, and optional restaurant or location details that you choose to submit. Google sign-in may provide your name, email address, and profile photo.

                    How we use information
                    We use this information to authenticate you, display your profile and posts, provide social features, protect the service, and respond to support requests. We do not sell your personal information.

                    Retention and deletion
                    You can request account deletion from the Foodie Friends screen. Account deletion removes your Firebase Authentication account, profile, and posts. Some records may be retained only where required by law or to prevent fraud, as described in the final hosted policy.

                    Contact
                    Replace this section with your legal developer name, privacy contact email, data retention details, and the public web URL for account deletion before publishing.
                    """.trimIndent(),
                color = TextSecondary,
                modifier = Modifier.padding(vertical = 20.dp),
            )
        }
    }
}
