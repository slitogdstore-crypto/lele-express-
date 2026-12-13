package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.NotificationHelper
import com.example.core.ThemeMode
import com.example.core.ThemePreferences
import com.example.core.configureAppCheck
import com.example.data.model.OrderStatus
import com.example.data.model.UiState
import com.example.data.repository.AiTransferVerifier
import com.example.data.repository.StoreRepository
import com.example.data.repository.authStateFlow
import com.example.data.repository.signOutUser
import com.example.ui.screens.AdminWorkspaceScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BuyerCatalogScreen
import com.example.ui.screens.BuyerNotificationsScreen
import com.example.ui.screens.BuyerOrdersScreen
import com.example.ui.screens.BuyerProfileScreen
import com.example.ui.screens.CheckoutScreen
import com.example.ui.screens.ErrorStateView
import com.example.ui.screens.LoadingStateView
import com.example.ui.screens.OrderTrackingScreen
import com.example.ui.screens.ProfileSetupScreen
import com.example.ui.theme.LeleKuExpressTheme
import com.example.ui.theme.resolveDarkTheme
import com.example.ui.viewmodel.AdminViewModel
import com.example.ui.viewmodel.BuyerViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

private enum class BuyerTab(val label: String, val icon: ImageVector) {
    CATALOG("Belanja", Icons.Rounded.Storefront),
    ORDERS("Pesanan", Icons.Rounded.ReceiptLong),
    NOTIFICATIONS("Notifikasi", Icons.Rounded.Notifications),
    PROFILE("Profil", Icons.Rounded.Person)
}

private sealed interface BuyerSubScreen {
    data object None : BuyerSubScreen
    data object Checkout : BuyerSubScreen
    data class Tracking(val orderId: String) : BuyerSubScreen
    data object EditProfile : BuyerSubScreen
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Wajib dipanggil sebelum Firebase / setContent agar App Check debug/reCAPTCHA aktif.
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        NotificationHelper.ensureChannel(this)

        val themePreferences = ThemePreferences(applicationContext)

        setContent {
            val scope = rememberCoroutineScope()
            val themeMode by themePreferences.themeModeFlow.collectAsStateWithLifecycle(initialValue = ThemeMode.LIGHT)
            val isDarkTheme = resolveDarkTheme(themeMode)

            LaunchedEffect(isDarkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDarkTheme) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    },
                    navigationBarStyle = if (isDarkTheme) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    }
                )
            }

            LeleKuExpressTheme(darkTheme = isDarkTheme) {
                LeleKuExpressRoot(
                    themeMode = themeMode,
                    isDarkTheme = isDarkTheme,
                    onSelectThemeMode = { mode ->
                        scope.launch { themePreferences.setThemeMode(mode) }
                    },
                    onToggleTheme = {
                        val next = if (isDarkTheme) ThemeMode.LIGHT else ThemeMode.DARK
                        scope.launch { themePreferences.setThemeMode(next) }
                    }
                )
            }
        }
    }
}

@Composable
private fun LeleKuExpressRoot(
    themeMode: ThemeMode,
    isDarkTheme: Boolean,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onToggleTheme: () -> Unit
) {
    val context = LocalContext.current
    val currentUser by Firebase.auth.authStateFlow().collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    val user = currentUser
    if (user == null) {
        AuthScreen(
            isDarkTheme = isDarkTheme,
            onToggleTheme = onToggleTheme,
            onAuthSuccess = {}
        )
        return
    }

    key(user.uid) {
        val repository = remember(user.uid) { StoreRepository(context.applicationContext) }
        val aiVerifier = remember { AiTransferVerifier() }

        val buyerViewModel: BuyerViewModel = viewModel(
            key = "buyer_${user.uid}",
            factory = viewModelFactory {
                initializer {
                    BuyerViewModel(
                        repository = repository,
                        aiVerifier = aiVerifier,
                        currentUserId = user.uid,
                        initialEmail = user.email ?: "",
                        initialDisplayName = user.displayName ?: "Pembeli LeleKu"
                    )
                }
            }
        )

        var isAdminMode by remember(user.uid) { mutableStateOf(false) }
        val isAdminAuthorized by buyerViewModel.isAdminAuthorized.collectAsStateWithLifecycle()

        if (isAdminMode && isAdminAuthorized) {
            val adminViewModel: AdminViewModel = viewModel(
                key = "admin_${user.uid}",
                factory = viewModelFactory {
                    initializer {
                        AdminViewModel(
                            repository = repository,
                            adminUserId = user.uid
                        )
                    }
                }
            )
            AdminWorkspaceScreen(
                adminViewModel = adminViewModel,
                isDarkTheme = isDarkTheme,
                onToggleTheme = onToggleTheme,
                onExitAdmin = { isAdminMode = false }
            )
        } else {
            BuyerAppShell(
                buyerViewModel = buyerViewModel,
                isAdminAuthorized = isAdminAuthorized,
                themeMode = themeMode,
                isDarkTheme = isDarkTheme,
                onSelectThemeMode = onSelectThemeMode,
                onToggleTheme = onToggleTheme,
                onEnterAdminMode = {
                    if (isAdminAuthorized) {
                        isAdminMode = true
                    }
                }
            )
        }
    }
}

@Composable
private fun BuyerAppShell(
    buyerViewModel: BuyerViewModel,
    isAdminAuthorized: Boolean,
    themeMode: ThemeMode,
    isDarkTheme: Boolean,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onToggleTheme: () -> Unit,
    onEnterAdminMode: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val userProfileState by buyerViewModel.userProfile.collectAsStateWithLifecycle()
    val storeConfig by buyerViewModel.storeConfig.collectAsStateWithLifecycle()
    val filteredProducts by buyerViewModel.filteredProducts.collectAsStateWithLifecycle()
    val selectedCategory by buyerViewModel.selectedCategory.collectAsStateWithLifecycle()
    val searchQuery by buyerViewModel.searchQuery.collectAsStateWithLifecycle()
    val cart by buyerViewModel.cart.collectAsStateWithLifecycle()
    val ordersState by buyerViewModel.ordersState.collectAsStateWithLifecycle()
    val notificationsState by buyerViewModel.notificationsState.collectAsStateWithLifecycle()
    val aiVerifyState by buyerViewModel.aiVerifyState.collectAsStateWithLifecycle()
    val checkoutBusy by buyerViewModel.checkoutBusy.collectAsStateWithLifecycle()
    val gpsBusy by buyerViewModel.gpsBusy.collectAsStateWithLifecycle()
    val buyerLocation by buyerViewModel.buyerLocation.collectAsStateWithLifecycle()
    val gpsAccuracyLabel by buyerViewModel.gpsAccuracyLabel.collectAsStateWithLifecycle()

    var activeTab by remember { mutableStateOf(BuyerTab.CATALOG) }
    var subScreen by remember { mutableStateOf<BuyerSubScreen>(BuyerSubScreen.None) }

    LaunchedEffect(buyerViewModel) {
        buyerViewModel.toastMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(buyerViewModel) {
        buyerViewModel.localAlerts.collect { alert ->
            NotificationHelper.showOrderNotification(
                context = context,
                notificationId = alert.id,
                title = alert.title,
                body = alert.body
            )
        }
    }

    LaunchedEffect(ordersState) {
        val orders = (ordersState as? UiState.Success)?.data ?: return@LaunchedEffect
        val hasActive = orders.any {
            val s = it.statusEnum()
            s == OrderStatus.TERKONFIRMASI || s == OrderStatus.DIPROSES || s == OrderStatus.DIKIRIM
        }
        if (hasActive) {
            NotificationHelper.schedulePeriodicTracking(context, buyerViewModel.currentUserId)
        } else {
            NotificationHelper.cancelPeriodicTracking(context, buyerViewModel.currentUserId)
        }
    }

    when (val profState = userProfileState) {
        is UiState.Loading -> LoadingStateView("Menyiapkan akun pembeli Anda…")
        is UiState.Error -> ErrorStateView(profState.message)
        is UiState.Success -> {
            val profile = profState.data
            if (profile == null || !profile.profileCompleted) {
                ProfileSetupScreen(
                    existingProfile = profile,
                    defaultName = buyerViewModel.defaultDisplayName(),
                    defaultEmail = buyerViewModel.defaultEmail(),
                    gpsBusy = gpsBusy,
                    buyerLocation = buyerLocation,
                    gpsAccuracyLabel = gpsAccuracyLabel,
                    onFetchGps = { buyerViewModel.fetchAccurateGpsLocation(context) },
                    onSaveProfile = { name, phone, address ->
                        buyerViewModel.saveBuyerProfile(profile, name, phone, address)
                    }
                )
                return
            }

            when (val sub = subScreen) {
                is BuyerSubScreen.Checkout -> {
                    CheckoutScreen(
                        profile = profile,
                        cart = cart,
                        storeConfig = storeConfig,
                        buyerLocation = buyerLocation,
                        gpsAccuracyLabel = gpsAccuracyLabel,
                        gpsBusy = gpsBusy,
                        aiVerifyState = aiVerifyState,
                        checkoutBusy = checkoutBusy,
                        onBack = { subScreen = BuyerSubScreen.None },
                        onFetchGps = { buyerViewModel.fetchAccurateGpsLocation(context) },
                        onSetCoordinates = { lat, lng -> buyerViewModel.setBuyerCoordinates(lat, lng) },
                        onVerifyImage = { uri, expectedAmount, method ->
                            buyerViewModel.verifyTransferImage(context, uri, expectedAmount, method)
                        },
                        onResetAi = { buyerViewModel.resetAiVerification() },
                        onPlaceOrder = { method, address, notes ->
                            buyerViewModel.placeOrder(
                                profile = profile,
                                paymentMethod = method,
                                deliveryAddress = address,
                                notes = notes
                            ) { orderId, _ ->
                                activeTab = BuyerTab.ORDERS
                                subScreen = BuyerSubScreen.Tracking(orderId)
                            }
                        },
                        onCopyFeedback = { msg ->
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        }
                    )
                }

                is BuyerSubScreen.Tracking -> {
                    val orders = (ordersState as? UiState.Success)?.data ?: emptyList()
                    val order = orders.firstOrNull { it.id == sub.orderId }
                    if (order == null) {
                        BackHandler { subScreen = BuyerSubScreen.None }
                        LoadingStateView("Memuat detail pelacakan pesanan…")
                    } else {
                        OrderTrackingScreen(
                            order = order,
                            storeConfig = storeConfig,
                            aiVerifyState = aiVerifyState,
                            onBack = { subScreen = BuyerSubScreen.None },
                            onUploadPendingProof = { targetOrder, uri ->
                                buyerViewModel.verifyAndUpdatePendingOrderProof(context, targetOrder, uri)
                            },
                            onConfirmReceived = { orderId ->
                                buyerViewModel.confirmReceived(orderId)
                            }
                        )
                    }
                }

                is BuyerSubScreen.EditProfile -> {
                    BackHandler { subScreen = BuyerSubScreen.None }
                    ProfileSetupScreen(
                        existingProfile = profile,
                        defaultName = profile.name,
                        defaultEmail = profile.email,
                        gpsBusy = gpsBusy,
                        buyerLocation = buyerLocation,
                        gpsAccuracyLabel = gpsAccuracyLabel,
                        onFetchGps = { buyerViewModel.fetchAccurateGpsLocation(context) },
                        onSaveProfile = { name, phone, address ->
                            buyerViewModel.saveBuyerProfile(profile, name, phone, address) {
                                subScreen = BuyerSubScreen.None
                            }
                        }
                    )
                }

                is BuyerSubScreen.None -> {
                    val unreadCount = (notificationsState as? UiState.Success)
                        ?.data
                        ?.count { !it.read } ?: 0

                    BuyerMainScaffold(
                        activeTab = activeTab,
                        unreadNotifCount = unreadCount,
                        snackbarHostState = snackbarHostState,
                        onSelectTab = { activeTab = it },
                        content = {
                            when (activeTab) {
                                BuyerTab.CATALOG -> BuyerCatalogScreen(
                                    profile = profile,
                                    productsState = filteredProducts,
                                    selectedCategory = selectedCategory,
                                    searchQuery = searchQuery,
                                    cart = cart,
                                    isDarkTheme = isDarkTheme,
                                    onToggleTheme = onToggleTheme,
                                    onSelectCategory = buyerViewModel::selectCategory,
                                    onSearchQueryChange = buyerViewModel::updateSearchQuery,
                                    onAddToCart = buyerViewModel::addToCart,
                                    onUpdateCartQty = buyerViewModel::updateCartQuantity,
                                    onClearCart = buyerViewModel::clearCart,
                                    onProceedCheckout = { subScreen = BuyerSubScreen.Checkout }
                                )

                                BuyerTab.ORDERS -> BuyerOrdersScreen(
                                    ordersState = ordersState,
                                    onOpenTracking = { order ->
                                        subScreen = BuyerSubScreen.Tracking(order.id)
                                    }
                                )

                                BuyerTab.NOTIFICATIONS -> BuyerNotificationsScreen(
                                    notificationsState = notificationsState,
                                    onMarkRead = buyerViewModel::markNotificationRead
                                )

                                BuyerTab.PROFILE -> BuyerProfileScreen(
                                    profile = profile,
                                    isAdminAuthorized = isAdminAuthorized,
                                    themeMode = themeMode,
                                    isDarkTheme = isDarkTheme,
                                    onSelectThemeMode = onSelectThemeMode,
                                    onEditProfile = { subScreen = BuyerSubScreen.EditProfile },
                                    onSignOut = {
                                        signOutUser(
                                            credentialManager = credentialManager,
                                            scope = scope
                                        )
                                    },
                                    onEnterAdminMode = onEnterAdminMode
                                )
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun BuyerMainScaffold(
    activeTab: BuyerTab,
    unreadNotifCount: Int,
    snackbarHostState: SnackbarHostState,
    onSelectTab: (BuyerTab) -> Unit,
    content: @Composable () -> Unit
) {
    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar {
                BuyerTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = activeTab == tab,
                        onClick = { onSelectTab(tab) },
                        icon = {
                            if (tab == BuyerTab.NOTIFICATIONS && unreadNotifCount > 0) {
                                BadgedBox(badge = { Badge { Text("$unreadNotifCount") } }) {
                                    Icon(tab.icon, contentDescription = tab.label)
                                }
                            } else {
                                Icon(tab.icon, contentDescription = tab.label)
                            }
                        },
                        label = { Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.testTag("buyer_tab_${tab.name.lowercase()}")
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = 840.dp)
                    .fillMaxSize()
            ) {
                content()
            }
        }
    }
}
