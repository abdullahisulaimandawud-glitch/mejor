package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.authStateFlow
import com.example.core.configureAppCheck
import com.example.ui.AuthScreen
import com.example.ui.StudioAppShell
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.HausaAiStudioTheme
import com.example.ui.theme.ObsidianBlack
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val launchIntent = intent
        setContent {
            HausaAiStudioTheme {
                HausaAiRootNavigation(launchIntent = launchIntent)
            }
        }
    }
}

@Composable
private fun HausaAiRootNavigation(launchIntent: Intent?) {
    val appContext = LocalContext.current.applicationContext
    var isFirebaseReady by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            // Configure Firebase App Check with launch intent BEFORE Firebase operations, off the main thread
            configureAppCheck(appContext, launchIntent)
            // Warm up FirebaseAuth & Firestore off the main thread so UI composition never stalls
            Firebase.auth
            val dbId = appContext.getString(R.string.firestore_database_id)
            FirebaseFirestore.getInstance(dbId)
        }
        isFirebaseReady = true
    }

    if (!isFirebaseReady) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBlack),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = ElectricPurple)
        }
        return
    }

    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            StudioAppShell(firebaseUser = user)
        }
    }
}
