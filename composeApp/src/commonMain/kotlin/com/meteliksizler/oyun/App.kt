package com.meteliksizler.oyun

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import coil3.ImageLoader
import coil3.compose.setSingletonImageLoaderFactory
import coil3.network.ktor3.KtorNetworkFetcherFactory
import com.meteliksizler.oyun.platform.AppToast
import com.meteliksizler.oyun.platform.showToast
import com.meteliksizler.oyun.platform.urlEncode
import com.meteliksizler.oyun.ui.auth.ForgotPasswordScreen
import com.meteliksizler.oyun.ui.auth.LoginScreen
import com.meteliksizler.oyun.ui.auth.RegisterScreen
import com.meteliksizler.oyun.ui.auth.SplashScreen
import com.meteliksizler.oyun.ui.auth.VerifyEmailScreen
import com.meteliksizler.oyun.ui.games.TableRouter
import com.meteliksizler.oyun.ui.home.HomeNav
import com.meteliksizler.oyun.ui.home.HomeScreen
import com.meteliksizler.oyun.ui.lobby.LobbyScreen
import com.meteliksizler.oyun.ui.social.ChatScreen
import com.meteliksizler.oyun.ui.social.MarketScreen
import com.meteliksizler.oyun.ui.social.MyTablesScreen
import com.meteliksizler.oyun.ui.social.NotificationsScreen
import com.meteliksizler.oyun.ui.social.UserProfileScreen
import com.meteliksizler.oyun.ui.theme.MetelikTheme

/** Gezinme grafiğinin kökü: buna kadar geri çıkmak bütün yığını temizler. */
private const val ROOT_ROUTE = "root"

/** Android ve iOS'un ortak kök ekranı. */
@Composable
fun App(app: MetelikApp) {
    setSingletonImageLoaderFactory { context ->
        ImageLoader.Builder(context)
            .components { add(KtorNetworkFetcherFactory()) }
            .build()
    }
    CompositionLocalProvider(LocalApp provides app) {
        MetelikTheme {
            Box {
                val nav = rememberNavController()
                AppNavHost(nav)
                AppToast.Host()
            }
        }
    }
}

@Composable
private fun AppNavHost(nav: NavHostController) {
    fun goLogin() = nav.navigate("login") { popUpTo(ROOT_ROUTE) { inclusive = true } }
    fun goHome() = nav.navigate("home") { popUpTo(ROOT_ROUTE) { inclusive = true } }
    val app = LocalApp.current

    // Oturum sunucuda sonlandıysa (şifre değişti, ban vb.) giriş ekranına dön.
    LaunchedEffect(app.sessionExpired) {
        if (app.sessionExpired) {
            app.sessionExpired = false
            showToast("Oturumunuz sona erdi. Lütfen tekrar giriş yapın.", long = true)
            goLogin()
        }
    }

    val homeNav = HomeNav(
        openLobby = { game, salonId -> nav.navigate("lobby/${urlEncode(game)}?salon=$salonId") },
        openChat = { userId -> nav.navigate("chat/$userId") { launchSingleTop = true } },
        openUser = { userId -> nav.navigate("user/$userId") },
        openMarket = { nav.navigate("market") { launchSingleTop = true } },
        openNotifications = { nav.navigate("notifications") { launchSingleTop = true } },
        openMyTables = { nav.navigate("tables") { launchSingleTop = true } },
        openRadio = { nav.navigate("radio") { launchSingleTop = true } },
        logout = { goLogin() },
    )

    NavHost(navController = nav, startDestination = "splash", route = ROOT_ROUTE) {
        composable("splash") {
            SplashScreen(onReady = { loggedIn -> if (loggedIn) goHome() else goLogin() })
        }
        composable("login") {
            LoginScreen(
                onLoggedIn = { goHome() },
                onRegister = { nav.navigate("register") },
                onForgotPassword = { nav.navigate("forgot_password") },
                onVerifyEmail = { email -> nav.navigate("verify_email?email=${urlEncode(email)}") },
            )
        }
        composable(
            "verify_email?email={email}",
            arguments = listOf(navArgument("email") { type = NavType.StringType; nullable = true; defaultValue = null }),
        ) { entry ->
            VerifyEmailScreen(
                initialEmail = entry.arguments?.getString("email").orEmpty(),
                onVerified = { goHome() },
                onBack = { nav.popBackStack() },
            )
        }
        composable("forgot_password") {
            ForgotPasswordScreen(onDone = { nav.popBackStack() }, onBack = { nav.popBackStack() })
        }
        composable("register") {
            RegisterScreen(
                onRegistered = { goHome() },
                onBack = { nav.popBackStack() },
                onVerifyEmail = { email ->
                    nav.navigate("verify_email?email=${urlEncode(email)}") { popUpTo("login") }
                },
            )
        }
        composable("home?tab={tab}", arguments = listOf(navArgument("tab") { type = NavType.StringType; nullable = true; defaultValue = null })) { entry ->
            HomeScreen(homeNav, initialTab = entry.arguments?.getString("tab"))
        }
        composable(
            "lobby/{game}?salon={salon}",
            arguments = listOf(
                navArgument("game") { type = NavType.StringType },
                navArgument("salon") { type = NavType.IntType; defaultValue = 0 },
            ),
        ) { entry ->
            val game = entry.arguments?.getString("game") ?: "okey101"
            LobbyScreen(
                game = game,
                onBack = { nav.popBackStack() },
                onEnterTable = { tableId, type -> nav.navigate("game/$tableId?type=$type") { launchSingleTop = true } },
                onLogout = { goLogin() },
                initialSalonId = entry.arguments?.getInt("salon") ?: 0,
            )
        }
        composable("chat/{userId}", arguments = listOf(navArgument("userId") { type = NavType.IntType })) { entry ->
            ChatScreen(
                userId = entry.arguments?.getInt("userId") ?: 0,
                onBack = { nav.popBackStack() },
                onOpenUser = homeNav.openUser,
            )
        }
        composable("user/{userId}", arguments = listOf(navArgument("userId") { type = NavType.IntType })) { entry ->
            UserProfileScreen(
                userId = entry.arguments?.getInt("userId") ?: 0,
                onBack = { nav.popBackStack() },
                onOpenChat = homeNav.openChat,
            )
        }
        composable("market") { MarketScreen(onBack = { nav.popBackStack() }) }
        composable("radio") { com.meteliksizler.oyun.ui.social.RadioScreen(onBack = { nav.popBackStack() }) }
        composable("tables") {
            MyTablesScreen(
                onBack = { nav.popBackStack() },
                onOpenTable = { tableId, type -> nav.navigate("game/$tableId?type=$type") { launchSingleTop = true } },
            )
        }
        composable("notifications") {
            NotificationsScreen(onBack = { nav.popBackStack() }, onOpenTarget = { target ->
                when (target.screen) {
                    "chat" -> if (target.id > 0) homeNav.openChat(target.id)
                    "user" -> if (target.id > 0) homeNav.openUser(target.id)
                    "market" -> homeNav.openMarket()
                    "friends" -> nav.navigate("home?tab=Friends") { popUpTo(ROOT_ROUTE) { inclusive = true } }
                    "profile" -> nav.navigate("home?tab=Profile") { popUpTo(ROOT_ROUTE) { inclusive = true } }
                }
            })
        }
        composable(
            "game/{tableId}?type={type}",
            arguments = listOf(
                navArgument("tableId") { type = NavType.IntType },
                navArgument("type") { type = NavType.StringType; defaultValue = "okey101" },
            ),
        ) { entry ->
            val tableId = entry.arguments?.getInt("tableId") ?: 0
            val gameType = entry.arguments?.getString("type") ?: "okey101"
            TableRouter(
                tableId = tableId,
                gameType = gameType,
                onExit = { message ->
                    if (!message.isNullOrBlank()) showToast(message, long = true)
                    if (!nav.popBackStack()) goHome()
                },
                onLogout = { message -> showToast(message, long = true); goLogin() },
            )
        }
    }
}
