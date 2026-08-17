package com.jebi.glasses

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.jebi.glasses.ui.recognition.RecognitionScreen
import com.jebi.glasses.ui.registration.RegistrationScreen
import com.jebi.glasses.ui.theme.JebiGlassesTheme

private const val ROUTE_RECOGNITION = "recognition"
private const val ROUTE_MANAGEMENT = "management"
private const val ROUTE_REGISTRATION = "registration?memberId={memberId}"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            JebiGlassesTheme {
                JebiGlassesApp()
            }
        }
    }
}

@Composable
private fun JebiGlassesApp() {
    val navController = rememberNavController()
    val app = LocalContext.current.applicationContext as MainApplication

    Scaffold(
        bottomBar = {
            val backStackEntry by navController.currentBackStackEntryAsState()
            val currentDestination = backStackEntry?.destination
            NavigationBar {
                NavigationBarItem(
                    selected = currentDestination?.hierarchy?.any { it.route == ROUTE_RECOGNITION } == true,
                    onClick = {
                        navController.navigate(ROUTE_RECOGNITION) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    icon = { Icon(Icons.Filled.Face, contentDescription = null) },
                    label = { Text(stringResource(R.string.nav_recognition)) }
                )
                NavigationBarItem(
                    selected = currentDestination?.hierarchy?.any { it.route == ROUTE_MANAGEMENT } == true,
                    onClick = {
                        navController.navigate(ROUTE_MANAGEMENT) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    icon = { Icon(Icons.Filled.Person, contentDescription = null) },
                    label = { Text(stringResource(R.string.nav_management)) }
                )
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = ROUTE_RECOGNITION,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(ROUTE_RECOGNITION) {
                RecognitionScreen(memberRepository = app.memberRepository, embeddingModel = app.faceEmbeddingModel)
            }
            composable(ROUTE_MANAGEMENT) {
                com.jebi.glasses.ui.management.MemberListScreen(
                    memberRepository = app.memberRepository,
                    onAddMember = { navController.navigate("registration") },
                    onEditMember = { id -> navController.navigate("registration?memberId=$id") }
                )
            }
            composable(
                route = ROUTE_REGISTRATION,
                arguments = listOf(androidx.navigation.navArgument("memberId") { 
                    nullable = true
                    defaultValue = null
                })
            ) { backStackEntry ->
                val memberId = backStackEntry.arguments?.getString("memberId")
                RegistrationScreen(
                    memberRepository = app.memberRepository, 
                    embeddingModel = app.faceEmbeddingModel,
                    memberId = memberId,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
