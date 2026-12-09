package com.derrex.universalcompiler

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.derrex.universalcompiler.data.firebase.DrxFirestoreRepository
import com.derrex.universalcompiler.ui.screens.AuthScreen
import com.derrex.universalcompiler.ui.screens.DrxWorkstationRoot
import com.derrex.universalcompiler.ui.viewmodel.DrxWorkspaceViewModel
import com.derrex.universalcompiler.util.configureAppCheck
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before any UI or ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            DrxAppEntry()
        }
    }
}

@Composable
private fun DrxAppEntry() {
    val auth = Firebase.auth
    var currentUser by remember { mutableStateOf(auth.currentUser) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose {
            auth.removeAuthStateListener(listener)
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen()
    } else {
        key(user.uid) {
            val app = LocalContext.current.applicationContext as Application
            val firestoreRepo = remember(user.uid) { DrxFirestoreRepository(app) }
            val workspaceViewModel: DrxWorkspaceViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        DrxWorkspaceViewModel(
                            application = app,
                            firestoreRepo = firestoreRepo,
                            currentUserId = user.uid
                        )
                    }
                }
            )
            DrxWorkstationRoot(viewModel = workspaceViewModel)
        }
    }
}
