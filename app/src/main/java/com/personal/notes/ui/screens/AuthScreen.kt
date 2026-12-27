package com.personal.notes.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.personal.notes.ui.state.NotesAppViewModel
import com.personal.notes.ui.theme.LocalNoteColors
import com.personal.notes.ui.theme.NoteSpacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthScreen(
    appViewModel: NotesAppViewModel,
    onNavigateBack: () -> Unit,
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val isSyncing by appViewModel.isSyncing.collectAsState()

    val cs = MaterialTheme.colorScheme
    val ext = LocalNoteColors.current

    Scaffold(
        containerColor = cs.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = cs.background),
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text("Sync Account") },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(NoteSpacing.xl),
            verticalArrangement = Arrangement.spacedBy(NoteSpacing.md),
        ) {
            Text("Keep your notes synced", style = MaterialTheme.typography.titleLarge)
            Text(
                text = "Sign in to sync your local offline notes with your Supabase cloud database.",
                style = MaterialTheme.typography.bodyMedium,
                color = ext.textMuted,
            )

            Spacer(Modifier.height(NoteSpacing.sm))

            OutlinedTextField(
                value = email,
                onValueChange = {
                    email = it
                    errorMsg = null
                },
                label = { Text("Email") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = password,
                onValueChange = {
                    password = it
                    errorMsg = null
                },
                label = { Text("Password") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
            )

            errorMsg?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = cs.error)
            }

            Button(
                onClick = {
                    when {
                        !email.contains("@") -> errorMsg = "Enter a valid email address"
                        password.length < 6 -> errorMsg = "Password must be at least 6 characters"
                        else -> appViewModel.signIn(email, password) { err ->
                            if (err != null) errorMsg = err else onNavigateBack()
                        }
                    }
                },
                enabled = !isSyncing,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                if (isSyncing) {
                    CircularProgressIndicator(strokeWidth = 2.dp, color = cs.onPrimary)
                } else {
                    Text("Sign in & Sync")
                }
            }

            TextButton(
                onClick = onNavigateBack,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Continue offline")
            }
        }
    }
}
