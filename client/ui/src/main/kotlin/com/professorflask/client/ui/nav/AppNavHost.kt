package com.professorflask.client.ui.nav

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.professorflask.client.ui.campaign.LevelSelectScreen
import com.professorflask.client.ui.freeplay.FreePlayScreen
import com.professorflask.client.ui.game.GameScreen
import com.professorflask.client.ui.menu.MenuScreen
import com.professorflask.client.ui.settings.SettingsScreen
import com.professorflask.engine.LevelTable

/** App navigation graph: menu -> campaign / free play / settings -> game. */
@Composable
fun AppNavHost(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
) {
    NavHost(navController, startDestination = Routes.MENU, modifier = modifier) {
        composable(Routes.MENU) {
            MenuScreen(
                onCampaign = { navController.navigate(Routes.CAMPAIGN) },
                onFreePlay = { navController.navigate(Routes.FREE_PLAY) },
                onSettings = { navController.navigate(Routes.SETTINGS) },
            )
        }
        composable(Routes.CAMPAIGN) {
            LevelSelectScreen(
                onLevel = { navController.navigate(Routes.campaignGame(it)) },
                onBack = { navController.popBackStack() },
            )
        }
        composable(Routes.FREE_PLAY) {
            FreePlayScreen(
                onStart = { level, speed -> navController.navigate(Routes.freeGame(level, speed)) },
                onBack = { navController.popBackStack() },
            )
        }
        composable(Routes.SETTINGS) { SettingsScreen(onBack = { navController.popBackStack() }) }
        composable(
            Routes.GAME_CAMPAIGN,
            arguments = listOf(navArgument(Routes.ARG_LEVEL) { type = NavType.IntType }),
        ) { entry ->
            val level = Routes.parseLevel(entry.arguments?.getInt(Routes.ARG_LEVEL))
            GameScreen(
                level = level,
                speed = LevelTable.speed(level),
                campaign = true,
                onExit = { navController.popBackStack() },
                onNextLevel = { next ->
                    navController.navigate(Routes.campaignGame(next)) {
                        popUpTo(Routes.GAME_CAMPAIGN) { inclusive = true }
                    }
                },
            )
        }
        composable(
            Routes.GAME_FREE,
            arguments = listOf(
                navArgument(Routes.ARG_LEVEL) { type = NavType.IntType },
                navArgument(Routes.ARG_SPEED) { type = NavType.StringType },
            ),
        ) { entry ->
            GameScreen(
                level = Routes.parseLevel(entry.arguments?.getInt(Routes.ARG_LEVEL)),
                speed = Routes.parseSpeed(entry.arguments?.getString(Routes.ARG_SPEED)),
                campaign = false,
                onExit = { navController.popBackStack() },
                onNextLevel = {},
            )
        }
    }
}
