package com.example.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.components.AquaAppBackground
import com.example.components.AquaBackdropVariant
import com.example.components.AquaEmptyView
import com.example.components.AquaErrorView
import com.example.components.AquaLoadingView
import com.example.components.AquaLogoutConfirmDialog
import com.example.firebase.PendingNotificationNav
import com.example.localization.AppLanguageState
import com.example.localization.LocalAppStrings
import com.example.models.AccountRole
import com.example.models.CashCollectionType
import com.example.models.PlantTimingPolicy
import com.example.models.UiState
import com.example.models.UserRole
import com.example.ui.screens.auth.CustomerLoginScreen
import com.example.ui.screens.auth.CustomerRegistrationScreen
import com.example.ui.screens.auth.OwnerLoginScreen
import com.example.ui.screens.auth.RiderLoginScreen
import com.example.ui.screens.customer.AddressManagementScreen
import com.example.ui.screens.customer.CustomerPortalScreen
import com.example.ui.screens.customer.CustomerProfileCompletionScreen
import com.example.ui.screens.customer.EditProfileScreen
import com.example.ui.screens.customer.OrderPreferencesScreen
import com.example.ui.screens.customer.orders.OrderDetailsScreen
import com.example.ui.screens.customer.orders.OrderHistoryScreen
import com.example.ui.screens.customer.orders.UrgentWaterRequestScreen
import com.example.ui.screens.owner.OwnerPaymentsConsoleScreen
import com.example.ui.screens.rider.RiderDeliveryDetailsScreen
import com.example.ui.screens.rider.RiderPortalScreen
import com.example.ui.screens.roles.RoleSelectionScreen
import com.example.ui.screens.splash.SplashScreen
import com.example.viewmodels.AuthSessionState
import com.example.viewmodels.AuthUiState
import com.example.viewmodels.AuthViewModel
import com.example.viewmodels.OrdersViewModel
import com.example.viewmodels.OwnerOperationsViewModel
import com.example.viewmodels.OwnerPaymentsViewModel
import com.example.viewmodels.RiderViewModel
import com.example.viewmodels.UserViewModel

@Composable
fun AquaFlowNavHost(
  modifier: Modifier = Modifier,
  navController: NavHostController = rememberNavController(),
  enableFirebaseAuth: Boolean = true,
  pendingNotificationNav: PendingNotificationNav? = null,
  onConsumeNotificationNav: () -> Unit = {},
) {
  val context = LocalContext.current
  val strings = LocalAppStrings.current
  LaunchedEffect(Unit) {
    AppLanguageState.initialize(context.applicationContext)
  }
  val authViewModel: AuthViewModel? = if (enableFirebaseAuth) {
    viewModel(factory = AuthViewModel.Factory(context.applicationContext))
  } else {
    null
  }
  val authState = authViewModel?.uiState?.collectAsStateWithLifecycle()?.value ?: AuthUiState()
  val signedIn = authState.sessionState as? AuthSessionState.SignedIn

  // Automatically route authenticated users by trusted Firestore role & profile completion state.
  LaunchedEffect(
    signedIn?.user?.uid,
    signedIn?.profile?.role,
    signedIn?.needsCustomerProfileCompletion,
  ) {
    if (signedIn != null) {
      val currentRoute = navController.currentDestination?.route
      val targetRoute = when (AccountRole.fromWire(signedIn.profile.role)) {
        AccountRole.OWNER, AccountRole.ADMIN -> NavRoutes.ROUTE_OWNER_DASHBOARD
        AccountRole.RIDER -> NavRoutes.ROUTE_RIDER_DASHBOARD
        AccountRole.CUSTOMER -> {
          if (signedIn.needsCustomerProfileCompletion) {
            NavRoutes.ROUTE_CUSTOMER_PROFILE_COMPLETION
          } else {
            NavRoutes.ROUTE_CUSTOMER_PORTAL
          }
        }
      }
      val customerSubRoutes = setOf(
        NavRoutes.ROUTE_CUSTOMER_PORTAL,
        NavRoutes.ROUTE_CUSTOMER_EDIT_PROFILE,
        NavRoutes.ROUTE_CUSTOMER_ADDRESSES,
        NavRoutes.ROUTE_CUSTOMER_ORDER_PREFERENCES,
        NavRoutes.ROUTE_ORDER_HISTORY,
        NavRoutes.ROUTE_ORDER_DETAILS,
        NavRoutes.ROUTE_URGENT_REQUEST,
        NavRoutes.ROUTE_CUSTOMER_NOTIFICATIONS,
      )
      val riderSubRoutes = setOf(
        NavRoutes.ROUTE_RIDER_DASHBOARD,
        NavRoutes.ROUTE_RIDER_DELIVERY_DETAILS,
      )
      val alreadyInCustomerWorkspace =
        targetRoute == NavRoutes.ROUTE_CUSTOMER_PORTAL && currentRoute in customerSubRoutes
      val alreadyInRiderWorkspace =
        targetRoute == NavRoutes.ROUTE_RIDER_DASHBOARD && currentRoute in riderSubRoutes

      if (currentRoute != targetRoute && !alreadyInCustomerWorkspace && !alreadyInRiderWorkspace) {
        navController.navigate(targetRoute) {
          popUpTo(navController.graph.id) { inclusive = true }
          launchSingleTop = true
        }
      }
    }
  }

  val authErrorText = authState.errorMessage ?: authState.infoMessage
  var showLogoutConfirm by remember { mutableStateOf(false) }

  val performSignOut: () -> Unit = {
    com.example.firebase.RiderLocationForegroundService.stop(context.applicationContext)
    authViewModel?.signOut(context) {
      navController.navigate(NavRoutes.ROUTE_ROLE_SELECTION) {
        popUpTo(navController.graph.id) { inclusive = true }
        launchSingleTop = true
      }
    }
  }
  val requestSignOut: () -> Unit = { showLogoutConfirm = true }
  val isHydratingOnLogin = signedIn != null && authErrorText.isNullOrBlank()

  NavHost(
    navController = navController,
    startDestination = NavRoutes.ROUTE_SPLASH,
    modifier = modifier,
    enterTransition = {
      fadeIn(tween(240)) + slideInHorizontally(tween(240)) { it / 14 }
    },
    exitTransition = {
      fadeOut(tween(180))
    },
    popEnterTransition = {
      fadeIn(tween(220)) + slideInHorizontally(tween(220)) { -it / 16 }
    },
    popExitTransition = {
      fadeOut(tween(180)) + slideOutHorizontally(tween(180)) { it / 14 }
    },
  ) {
    composable(
      route = NavRoutes.ROUTE_SPLASH,
      enterTransition = { fadeIn(tween(200)) },
      exitTransition = { fadeOut(tween(280)) },
    ) {
      var splashAnimationDone by remember { mutableStateOf(false) }
      LaunchedEffect(splashAnimationDone, authState.sessionState) {
        if (splashAnimationDone && authState.sessionState is AuthSessionState.SignedOut) {
          navController.navigate(NavRoutes.ROUTE_ROLE_SELECTION) {
            popUpTo(NavRoutes.ROUTE_SPLASH) { inclusive = true }
            launchSingleTop = true
          }
        }
      }
      SplashScreen(
        onNavigateToWelcome = {
          splashAnimationDone = true
          if (authState.sessionState is AuthSessionState.SignedOut) {
            navController.navigate(NavRoutes.ROUTE_ROLE_SELECTION) {
              popUpTo(NavRoutes.ROUTE_SPLASH) { inclusive = true }
              launchSingleTop = true
            }
          }
        },
      )
    }

    composable(route = NavRoutes.ROUTE_ROLE_SELECTION) {
      RoleSelectionScreen(
        onBack = null,
        onRoleSelected = { role ->
          val destination = when (role) {
            UserRole.CUSTOMER -> NavRoutes.ROUTE_CUSTOMER_LOGIN
            UserRole.RIDER -> NavRoutes.ROUTE_RIDER_LOGIN
            UserRole.OWNER -> NavRoutes.ROUTE_OWNER_LOGIN
          }
          navController.navigate(destination) {
            launchSingleTop = true
          }
        },
      )
    }

    composable(route = NavRoutes.ROUTE_CUSTOMER_LOGIN) {
      CustomerLoginScreen(
        onBack = { navController.popBackStack() },
        onSwitchRole = {
          authViewModel?.clearMessages()
          navController.popBackStack(NavRoutes.ROUTE_ROLE_SELECTION, inclusive = false)
        },
        onGoogleSignIn = authViewModel?.let { vm ->
          { vm.signInWithGoogle(context, expectedRole = UserRole.CUSTOMER) }
        },
        onBeforeEmailSignIn = {
          authViewModel?.setPendingLoginPortal(UserRole.CUSTOMER)
        },
        isGoogleSignInLoading = authState.isAuthenticating,
        isHydratingSession = isHydratingOnLogin,
        authErrorMessage = authErrorText,
        onLogoSecretTap = {
          authViewModel?.clearMessages()
          navController.navigate(NavRoutes.ROUTE_OWNER_LOGIN) { launchSingleTop = true }
        },
        onNavigateToRegister = {
          authViewModel?.clearMessages()
          navController.navigate(NavRoutes.ROUTE_CUSTOMER_REGISTRATION) {
            launchSingleTop = true
          }
        },
      )
    }

    composable(route = NavRoutes.ROUTE_CUSTOMER_REGISTRATION) {
      CustomerRegistrationScreen(
        initialDraft = authState.registrationDraft,
        isAuthenticating = authState.isAuthenticating,
        authErrorMessage = authErrorText,
        onBack = { navController.popBackStack() },
        onNavigateToLogin = { navController.popBackStack() },
        onValidatedGoogleSignIn = { draft ->
          authViewModel?.saveRegistrationDraft(draft)
          authViewModel?.signInWithGoogle(
            context = context,
            preferredName = draft.fullName,
            expectedRole = UserRole.CUSTOMER,
            isRegistration = true,
          )
        },
        onValidatedEmailPassword = { draft, password ->
          authViewModel?.saveRegistrationDraft(draft)
          authViewModel?.registerCustomerWithEmailPassword(draft, password)
        },
      )
    }

    composable(route = NavRoutes.ROUTE_RIDER_LOGIN) {
      RiderLoginScreen(
        onBack = { navController.popBackStack() },
        onSwitchRole = {
          authViewModel?.clearMessages()
          navController.popBackStack(NavRoutes.ROUTE_ROLE_SELECTION, inclusive = false)
        },
        onGoogleSignIn = null, // Riders use Admin-issued credentials only
        onLogoSecretTap = {
          authViewModel?.clearMessages()
          navController.navigate(NavRoutes.ROUTE_OWNER_LOGIN) { launchSingleTop = true }
        },
        onBeforeEmailSignIn = {
          authViewModel?.setPendingLoginPortal(UserRole.RIDER)
        },
        isGoogleSignInLoading = false,
        isHydratingSession = isHydratingOnLogin,
        authErrorMessage = authErrorText,
      )
    }

    composable(route = NavRoutes.ROUTE_OWNER_LOGIN) {
      OwnerLoginScreen(
        onBack = { navController.popBackStack() },
        onSwitchRole = {
          authViewModel?.clearMessages()
          navController.popBackStack(NavRoutes.ROUTE_ROLE_SELECTION, inclusive = false)
        },
        onGoogleSignIn = authViewModel?.let { vm ->
          { vm.signInWithGoogle(context, expectedRole = UserRole.OWNER) }
        },
        onBeforeEmailSignIn = {
          authViewModel?.setPendingLoginPortal(UserRole.OWNER)
        },
        isGoogleSignInLoading = authState.isAuthenticating,
        isHydratingSession = isHydratingOnLogin,
        authErrorMessage = authErrorText,
      )
    }

    composable(route = NavRoutes.ROUTE_CUSTOMER_PROFILE_COMPLETION) {
      val profile = signedIn?.profile
      if (profile != null && AccountRole.fromWire(profile.role) == AccountRole.CUSTOMER) {
        key(profile.uid) {
          val userViewModel: UserViewModel = viewModel(
            key = "user_${profile.uid}",
            factory = UserViewModel.Factory(context.applicationContext, profile.uid),
          )
          val actionState by userViewModel.actionState.collectAsStateWithLifecycle()

          CustomerProfileCompletionScreen(
            authenticatedUser = profile,
            draft = authState.registrationDraft,
            isSaving = actionState.isSaving,
            actionMessage = actionState.message,
            isActionError = actionState.isError,
            onDismissMessage = userViewModel::clearActionMessage,
            onSaveProfile = { fullName, phone, street, line, area, landmark, plan, qty, slot ->
              userViewModel.createCustomerProfile(
                fullName = fullName,
                email = profile.email,
                phone = phone,
                streetHouseNumber = street,
                addressLine = line,
                area = area,
                landmark = landmark,
                paymentPlan = plan,
                dailyBottleQuantity = qty,
                preferredTimeSlot = slot,
                onSuccess = { savedName ->
                  authViewModel?.markCustomerProfileCompleted(savedName)
                },
              )
            },
            onSignOut = requestSignOut,
          )
        }
      } else if (profile != null) {
        AquaErrorView(
          title = strings.authAccessDenied,
          subtitle = strings.authCustomerRegisterAdminDenied,
          onRetry = performSignOut,
          showLanguageSelector = true,
        )
      }
    }

    composable(route = NavRoutes.ROUTE_CUSTOMER_PORTAL) {
      val signedInProfile = signedIn?.profile
      when {
        signedInProfile == null -> {
          AquaErrorView(
            title = strings.authAccessDenied,
            subtitle = strings.ordersSigninRequiredBody,
            onRetry = {
              navController.navigate(NavRoutes.ROUTE_ROLE_SELECTION) {
                popUpTo(navController.graph.id) { inclusive = true }
                launchSingleTop = true
              }
            },
            showLanguageSelector = true,
          )
        }
        AccountRole.fromWire(signedInProfile.role) != AccountRole.CUSTOMER -> {
          AquaErrorView(
            title = strings.authAccessDenied,
            subtitle = strings.authCustomerPortalAdminDenied,
            onRetry = performSignOut,
            showLanguageSelector = true,
          )
        }
        else -> {
          key(signedInProfile.uid) {
            CustomerPortalScreen(
              authenticatedUser = signedInProfile,
              onSignOut = requestSignOut,
              onSwitchRole = requestSignOut,
              onEditProfile = {
                navController.navigate(NavRoutes.ROUTE_CUSTOMER_EDIT_PROFILE) {
                  launchSingleTop = true
                }
              },
              onManageAddresses = {
                navController.navigate(NavRoutes.ROUTE_CUSTOMER_ADDRESSES) {
                  launchSingleTop = true
                }
              },
              onOrderPreferences = {
                navController.navigate(NavRoutes.ROUTE_CUSTOMER_ORDER_PREFERENCES) {
                  launchSingleTop = true
                }
              },
              onCompleteProfile = {
                navController.navigate(NavRoutes.ROUTE_CUSTOMER_PROFILE_COMPLETION) {
                  launchSingleTop = true
                }
              },
              onOpenOrderHistory = {
                navController.navigate(NavRoutes.ROUTE_ORDER_HISTORY) {
                  launchSingleTop = true
                }
              },
              onOpenOrderDetails = { item ->
                val ownerVmStore = navController.getBackStackEntry(NavRoutes.ROUTE_CUSTOMER_PORTAL)
                ownerVmStore.savedStateHandle["selected_order_id"] = item.orderId
                navController.navigate(NavRoutes.ROUTE_ORDER_DETAILS) {
                  launchSingleTop = true
                }
              },
              onOpenUrgentRequest = {
                navController.navigate(NavRoutes.ROUTE_URGENT_REQUEST) {
                  launchSingleTop = true
                }
              },
              onOpenNotifications = {
                navController.navigate(NavRoutes.ROUTE_CUSTOMER_NOTIFICATIONS) {
                  launchSingleTop = true
                }
              },
              pendingNotificationNav = pendingNotificationNav,
              onConsumeNotificationNav = onConsumeNotificationNav,
            )
          }
        }
      }
    }

    composable(route = NavRoutes.ROUTE_CUSTOMER_EDIT_PROFILE) {
      val profile = signedIn?.profile
      if (profile != null) {
        key(profile.uid) {
          val userViewModel: UserViewModel = viewModel(
            key = "user_${profile.uid}",
            factory = UserViewModel.Factory(context.applicationContext, profile.uid),
          )
          val customerState by userViewModel.customerState.collectAsStateWithLifecycle()
          val actionState by userViewModel.actionState.collectAsStateWithLifecycle()

          when (val state = customerState) {
            is UiState.Idle, is UiState.Loading -> AquaLoadingView(showLanguageSelector = true)
            is UiState.Empty -> AquaEmptyView(
              actionLabel = strings.profileCompleteNow,
              onAction = {
                navController.navigate(NavRoutes.ROUTE_CUSTOMER_PROFILE_COMPLETION) {
                  launchSingleTop = true
                }
              },
              showLanguageSelector = true,
            )
            is UiState.Error -> AquaErrorView(
              subtitle = state.message ?: strings.vmCustomerProfileLoadFailed,
              onRetry = { navController.popBackStack() },
              showLanguageSelector = true,
            )
            is UiState.Success -> EditProfileScreen(
              customerDoc = state.data,
              isSaving = actionState.isSaving,
              actionMessage = actionState.message,
              isActionError = actionState.isError,
              onDismissMessage = userViewModel::clearActionMessage,
              onBack = {
                userViewModel.clearActionMessage()
                navController.popBackStack()
              },
              onSaveProfile = { fullName, phone, street, line, area, landmark ->
                userViewModel.updateCustomerBasicProfile(
                  fullName = fullName,
                  phone = phone,
                  streetHouseNumber = street,
                  addressLine = line,
                  area = area,
                  landmark = landmark,
                )
              },
            )
          }
        }
      }
    }

    composable(route = NavRoutes.ROUTE_CUSTOMER_ADDRESSES) {
      val profile = signedIn?.profile
      if (profile != null) {
        key(profile.uid) {
          val userViewModel: UserViewModel = viewModel(
            key = "user_${profile.uid}",
            factory = UserViewModel.Factory(context.applicationContext, profile.uid),
          )
          val addresses by userViewModel.savedAddresses.collectAsStateWithLifecycle()
          val actionState by userViewModel.actionState.collectAsStateWithLifecycle()

          AddressManagementScreen(
            addresses = addresses,
            isSaving = actionState.isSaving,
            actionMessage = actionState.message,
            isActionError = actionState.isError,
            onDismissMessage = userViewModel::clearActionMessage,
            onBack = {
              userViewModel.clearActionMessage()
              navController.popBackStack()
            },
            onSaveAddress = { address, setAsDefault ->
              userViewModel.saveDeliveryAddress(address, setAsDefault)
            },
          )
        }
      }
    }

    composable(route = NavRoutes.ROUTE_CUSTOMER_ORDER_PREFERENCES) {
      val profile = signedIn?.profile
      if (profile != null) {
        key(profile.uid) {
          val userViewModel: UserViewModel = viewModel(
            key = "user_${profile.uid}",
            factory = UserViewModel.Factory(context.applicationContext, profile.uid),
          )
          val customerState by userViewModel.customerState.collectAsStateWithLifecycle()
          val actionState by userViewModel.actionState.collectAsStateWithLifecycle()

          when (val state = customerState) {
            is UiState.Idle, is UiState.Loading -> AquaLoadingView(showLanguageSelector = true)
            is UiState.Empty -> AquaEmptyView(
              actionLabel = strings.profileCompleteNow,
              onAction = {
                navController.navigate(NavRoutes.ROUTE_CUSTOMER_PROFILE_COMPLETION) {
                  launchSingleTop = true
                }
              },
              showLanguageSelector = true,
            )
            is UiState.Error -> AquaErrorView(
              subtitle = state.message ?: strings.vmProfileLoadFailed,
              onRetry = { navController.popBackStack() },
              showLanguageSelector = true,
            )
            is UiState.Success -> OrderPreferencesScreen(
              customerDoc = state.data,
              isSaving = actionState.isSaving,
              actionMessage = actionState.message,
              isActionError = actionState.isError,
              onDismissMessage = userViewModel::clearActionMessage,
              onBack = {
                userViewModel.clearActionMessage()
                navController.popBackStack()
              },
              onSavePreferences = { plan, qty, slot ->
                userViewModel.updateOrderPreferences(plan, qty, slot)
              },
              onSavePreferencesWithInstructions = { plan, qty, slot, instructions ->
                userViewModel.updateOrderPreferences(plan, qty, slot, instructions)
              },
              onSaveFullPreferences = { plan, qty, slot, instructions, recurringEnabled ->
                userViewModel.updateOrderPreferences(plan, qty, slot, instructions, recurringEnabled)
              },
              onManageAddresses = {
                navController.navigate(NavRoutes.ROUTE_CUSTOMER_ADDRESSES) {
                  launchSingleTop = true
                }
              },
            )
          }
        }
      }
    }

    composable(route = NavRoutes.ROUTE_CUSTOMER_NOTIFICATIONS) {
      val profile = signedIn?.profile
      if (profile != null) {
        key(profile.uid) {
          val portalEntry = remember(navController) {
            runCatching { navController.getBackStackEntry(NavRoutes.ROUTE_CUSTOMER_PORTAL) }.getOrNull()
          }
          val dashboardViewModel: com.example.viewmodels.CustomerDashboardViewModel = if (portalEntry != null) {
            viewModel(
              viewModelStoreOwner = portalEntry,
              key = "dashboard_${profile.uid}",
              factory = com.example.viewmodels.CustomerDashboardViewModel.Factory(context.applicationContext, profile.uid),
            )
          } else {
            viewModel(
              key = "dashboard_${profile.uid}",
              factory = com.example.viewmodels.CustomerDashboardViewModel.Factory(context.applicationContext, profile.uid),
            )
          }
          val notificationsState by dashboardViewModel.notificationsState.collectAsStateWithLifecycle()
          val dateFormatter = remember { java.text.SimpleDateFormat("MMM d, hh:mm a", java.util.Locale.getDefault()) }
          val items = ((notificationsState as? UiState.Success)?.data).orEmpty().map { doc ->
            com.example.models.CustomerNotification(
              id = doc.id,
              title = doc.title,
              body = doc.body,
              timeAgo = doc.createdAt?.toDate()?.let { dateFormatter.format(it) }.orEmpty(),
              isUnread = !doc.readFlag,
              category = doc.category.orEmpty(),
              relatedId = doc.relatedId.orEmpty(),
              targetTab = doc.targetTab.orEmpty(),
              eventType = doc.eventType.orEmpty(),
            )
          }

          com.example.ui.screens.customer.CustomerNotificationsScreen(
            notifications = items,
            isLoading = notificationsState is UiState.Loading,
            errorMessage = (notificationsState as? UiState.Error)?.message,
            onBack = { navController.popBackStack() },
            onMarkRead = dashboardViewModel::markNotificationRead,
            onMarkAllRead = dashboardViewModel::markAllNotificationsRead,
            onRetry = { navController.popBackStack() },
            onNotificationClick = { item ->
              if (item.isUnread) {
                dashboardViewModel.markNotificationRead(item.id)
              }
              val tabNorm = item.targetTab.lowercase().trim()
              val catNorm = item.category.lowercase().trim()
              if (tabNorm == "urgent" || tabNorm == "urgent_requests" || catNorm == "urgent_requests") {
                navController.popBackStack()
                navController.navigate(NavRoutes.ROUTE_URGENT_REQUEST) { launchSingleTop = true }
              } else {
                val resolvedTab = com.example.firebase.NotificationRouter.resolveCustomerTab(item.targetTab, item.category)
                dashboardViewModel.selectTab(resolvedTab)
                if (resolvedTab == com.example.models.CustomerTab.HISTORY && (catNorm == "complaints" || tabNorm == "complaints")) {
                  dashboardViewModel.highlightComplaint(item.relatedId)
                } else {
                  dashboardViewModel.highlightComplaint(null)
                }
                navController.popBackStack()
              }
            },
          )
        }
      }
    }

    composable(route = NavRoutes.ROUTE_ORDER_HISTORY) {
      val profile = signedIn?.profile
      if (profile != null) {
        key(profile.uid) {
          val ordersViewModel: OrdersViewModel = viewModel(
            key = "orders_${profile.uid}",
            factory = OrdersViewModel.Factory(context.applicationContext, profile.uid),
          )
          val ordersState by ordersViewModel.ordersState.collectAsStateWithLifecycle()
          val filter by ordersViewModel.historyFilter.collectAsStateWithLifecycle()

          OrderHistoryScreen(
            ordersState = ordersState,
            selectedFilter = filter,
            onSelectFilter = ordersViewModel::selectHistoryFilter,
            onSelectOrder = { item ->
              ordersViewModel.selectOrder(item.orderId)
              runCatching {
                navController.getBackStackEntry(NavRoutes.ROUTE_CUSTOMER_PORTAL)
                  .savedStateHandle["selected_order_id"] = item.orderId
              }
              navController.navigate(NavRoutes.ROUTE_ORDER_DETAILS) {
                launchSingleTop = true
              }
            },
            onBack = { navController.popBackStack() },
            onPlaceOrderClick = { navController.popBackStack() },
          )
        }
      }
    }

    composable(route = NavRoutes.ROUTE_ORDER_DETAILS) {
      val profile = signedIn?.profile
      if (profile != null) {
        key(profile.uid) {
          val ordersViewModel: OrdersViewModel = viewModel(
            key = "orders_${profile.uid}",
            factory = OrdersViewModel.Factory(context.applicationContext, profile.uid),
          )
          val ordersState by ordersViewModel.ordersState.collectAsStateWithLifecycle()
          val actionState by ordersViewModel.actionState.collectAsStateWithLifecycle()
          val savedId = runCatching {
            navController.getBackStackEntry(NavRoutes.ROUTE_CUSTOMER_PORTAL)
              .savedStateHandle.get<String>("selected_order_id")
          }.getOrNull() ?: ordersViewModel.selectedOrderId.collectAsStateWithLifecycle().value

          val order = (ordersState as? UiState.Success)?.data?.firstOrNull { it.orderId == savedId }
          if (order == null && ordersState is UiState.Loading) {
            AquaLoadingView(showLanguageSelector = true)
          } else if (order == null) {
            AquaErrorView(
              subtitle = strings.orderNotFoundError,
              onRetry = { navController.popBackStack() },
              showLanguageSelector = true,
            )
          } else {
            OrderDetailsScreen(
              order = order,
              isCancelling = actionState.isCancellingOrder,
              bannerMessage = actionState.bannerMessage,
              isBannerError = actionState.isError,
              onDismissBanner = ordersViewModel::clearBanner,
              onConfirmCancel = ordersViewModel::cancelOrder,
              onBack = {
                ordersViewModel.clearBanner()
                navController.popBackStack()
              },
            )
          }
        }
      }
    }

    composable(route = NavRoutes.ROUTE_URGENT_REQUEST) {
      val profile = signedIn?.profile
      if (profile != null) {
        key(profile.uid) {
          val ordersViewModel: OrdersViewModel = viewModel(
            key = "orders_${profile.uid}",
            factory = OrdersViewModel.Factory(context.applicationContext, profile.uid),
          )
          val userViewModel: UserViewModel = viewModel(
            key = "user_${profile.uid}",
            factory = UserViewModel.Factory(context.applicationContext, profile.uid),
          )
          val requestsState by ordersViewModel.urgentRequestsState.collectAsStateWithLifecycle()
          val actionState by ordersViewModel.actionState.collectAsStateWithLifecycle()
          val savedAddresses by userViewModel.savedAddresses.collectAsStateWithLifecycle()
          val customerDoc = (userViewModel.customerState.collectAsStateWithLifecycle().value as? UiState.Success)?.data

          UrgentWaterRequestScreen(
            savedAddresses = savedAddresses,
            fallbackAddress = customerDoc?.address.orEmpty(),
            requestsState = requestsState,
            isSubmitting = actionState.isSubmittingUrgent,
            bannerMessage = actionState.bannerMessage,
            isBannerError = actionState.isError,
            onDismissBanner = ordersViewModel::clearBanner,
            onSubmitUrgent = { qty, preferredTime, address, reason ->
              ordersViewModel.submitUrgentRequest(
                bottleQuantity = qty,
                preferredTime = preferredTime,
                deliveryAddress = address,
                reasonNote = reason,
              )
            },
            onBack = {
              ordersViewModel.clearBanner()
              navController.popBackStack()
            },
          )
        }
      }
    }

    composable(route = NavRoutes.ROUTE_RIDER_DASHBOARD) {
      val profile = signedIn?.profile
      if (profile != null &&
        AccountRole.fromWire(profile.role) == AccountRole.RIDER &&
        profile.accountStatus.equals("active", ignoreCase = true)
      ) {
        key(profile.uid) {
          val riderViewModel: RiderViewModel = viewModel(
            key = "rider_${profile.uid}",
            factory = RiderViewModel.Factory(context.applicationContext, profile.uid),
          )
          RiderPortalScreen(
            userDoc = profile,
            viewModel = riderViewModel,
            onOpenDeliveryDetails = { item ->
              runCatching {
                navController.getBackStackEntry(NavRoutes.ROUTE_RIDER_DASHBOARD)
                  .savedStateHandle["selected_delivery_id"] = item.deliveryId
              }
              navController.navigate(NavRoutes.ROUTE_RIDER_DELIVERY_DETAILS) {
                launchSingleTop = true
              }
            },
            onSignOut = requestSignOut,
            pendingNotificationNav = pendingNotificationNav,
            onConsumeNotificationNav = onConsumeNotificationNav,
          )
        }
      } else if (profile != null) {
        AquaErrorView(
          title = strings.riderPortalAccessDeniedTitle,
          subtitle = strings.riderPortalAccessDeniedSubtitle,
          onRetry = performSignOut,
          showLanguageSelector = true,
        )
      }
    }

    composable(route = NavRoutes.ROUTE_RIDER_DELIVERY_DETAILS) {
      val profile = signedIn?.profile
      if (profile != null && AccountRole.fromWire(profile.role) == AccountRole.RIDER) {
        key(profile.uid) {
          val riderViewModel: RiderViewModel = viewModel(
            key = "rider_${profile.uid}",
            factory = RiderViewModel.Factory(context.applicationContext, profile.uid),
          )
          val deliveriesState by riderViewModel.deliveriesState.collectAsStateWithLifecycle()
          val customerBottleBalances by riderViewModel.customerBottleBalances.collectAsStateWithLifecycle()
          val actionState by riderViewModel.actionState.collectAsStateWithLifecycle()
          val selectedId = runCatching {
            navController.getBackStackEntry(NavRoutes.ROUTE_RIDER_DASHBOARD)
              .savedStateHandle.get<String>("selected_delivery_id")
          }.getOrNull() ?: riderViewModel.selectedDeliveryId.collectAsStateWithLifecycle().value

          val delivery = (deliveriesState as? UiState.Success)?.data?.firstOrNull { it.deliveryId == selectedId }
          if (delivery == null && (deliveriesState is UiState.Idle || deliveriesState is UiState.Loading)) {
            AquaLoadingView(
              message = strings.riderLoadingDetails,
              showLanguageSelector = true,
            )
          } else if (delivery == null) {
            AquaErrorView(
              title = strings.riderDeliveryNotFoundTitle,
              subtitle = strings.riderDeliveryNotFoundSub,
              onRetry = { navController.popBackStack() },
              showLanguageSelector = true,
            )
          } else {
            RiderDeliveryDetailsScreen(
              item = delivery,
              customerBottleBalance = customerBottleBalances[delivery.customerId],
              isUpdating = actionState.isUpdatingDelivery,
              isRecordingExchange = actionState.isRecordingExchange,
              isRecordingCash = actionState.isRecordingCash,
              bannerMessage = actionState.bannerMessage,
              isBannerError = actionState.isError,
              onDismissBanner = riderViewModel::clearBanner,
              onMarkOutForDelivery = { riderViewModel.markOutForDelivery(delivery) },
              onCompleteDelivery = { actual, empties, note, photoUri, isPartial, cashReceived, cashAmount ->
                riderViewModel.completeDelivery(
                  item = delivery,
                  actualFullDelivered = actual,
                  emptiesCollected = empties,
                  deliveryNote = note,
                  isPartialMode = isPartial,
                  photoReference = photoUri,
                )
                if (!delivery.paymentMethod.equals("monthly_bill", ignoreCase = true) &&
                  delivery.appliedBottleRate > 0.0 &&
                  !delivery.paymentStatus.equals("paid", ignoreCase = true)
                ) {
                  riderViewModel.submitCashCollection(
                    item = delivery,
                    collectionType = CashCollectionType.DAILY_SALE,
                    cashReceived = cashReceived,
                    amountReceived = if (cashReceived) cashAmount else 0.0,
                    paymentDate = PlantTimingPolicy.formatIsoDateKarachi(System.currentTimeMillis()),
                    note = "Recorded with delivery completion",
                    referenceId = "cash_del_${delivery.deliveryId.filter { it.isLetterOrDigit() || it == '_' || it == '-' }.takeLast(100)}",
                    paymentMethod = "cash",
                  )
                }
              },
              onMarkFailed = { reason, otherNote ->
                riderViewModel.markDeliveryFailed(delivery, reason, otherNote)
              },
              onRecordExtraFullBottles = { qty, note, refId ->
                riderViewModel.recordExtraFullBottles(
                  item = delivery,
                  quantity = qty,
                  note = note,
                  referenceId = refId,
                )
              },
              onRecordEmptyReturn = { qty, note, refId ->
                riderViewModel.recordLaterEmptyBottleReturn(
                  item = delivery,
                  emptiesReturned = qty,
                  note = note,
                  referenceId = refId,
                )
              },
              onRecordCashCollection = { type, received, amount, date, note, refId ->
                riderViewModel.submitCashCollection(
                  item = delivery,
                  collectionType = type,
                  cashReceived = received,
                  amountReceived = amount,
                  paymentDate = date,
                  note = note,
                  referenceId = refId,
                )
              },
              onRecordPaymentWithMethod = { type, method, txRef, received, amount, date, note, refId ->
                riderViewModel.submitCashCollection(
                  item = delivery,
                  collectionType = type,
                  cashReceived = received,
                  amountReceived = amount,
                  paymentDate = date,
                  note = note,
                  referenceId = refId,
                  paymentMethod = method,
                  transactionRef = txRef,
                )
              },
              completedDeliverySummary = actionState.completedDeliverySummary,
              onDismissCompletionModal = riderViewModel::consumeCompletedDeliverySummary,
              onBack = {
                riderViewModel.clearBanner()
                riderViewModel.consumeCompletedDeliverySummary()
                navController.popBackStack()
              },
            )
          }
        }
      } else if (profile != null) {
        AquaErrorView(
          title = strings.riderPortalAccessDeniedTitle,
          subtitle = strings.riderDetailsAccessDeniedSubtitle,
          onRetry = performSignOut,
          showLanguageSelector = true,
        )
      }
    }

    composable(route = NavRoutes.ROUTE_OWNER_DASHBOARD) {
      val profile = signedIn?.profile
      if (profile != null) {
        val accountRole = AccountRole.fromWire(profile.role)
        val isAuthorized = (accountRole == AccountRole.OWNER || accountRole == AccountRole.ADMIN) &&
          profile.accountStatus.equals("active", ignoreCase = true)
        if (isAuthorized) {
          key(profile.uid) {
            val ownerPaymentsViewModel: OwnerPaymentsViewModel = viewModel(
              key = "owner_payments_${profile.uid}",
              factory = OwnerPaymentsViewModel.Factory(
                appContext = context.applicationContext,
                currentUid = profile.uid,
                isPrimaryOwner = accountRole == AccountRole.OWNER,
              ),
            )
            val ownerOperationsViewModel: OwnerOperationsViewModel = viewModel(
              key = "owner_ops_${profile.uid}",
              factory = OwnerOperationsViewModel.Factory(context.applicationContext),
            )
            OwnerPaymentsConsoleScreen(
              viewModel = ownerPaymentsViewModel,
              operationsViewModel = ownerOperationsViewModel,
              userDoc = profile,
              onSignOut = requestSignOut,
              pendingNotificationNav = pendingNotificationNav,
              onConsumeNotificationNav = onConsumeNotificationNav,
            )
          }
        } else {
          AquaErrorView(
            title = strings.authAccessDenied,
            subtitle = strings.ownerOnlyAdminCreationError,
            onRetry = performSignOut,
            showLanguageSelector = true,
          )
        }
      } else {
        AquaAppBackground(variant = AquaBackdropVariant.LIGHT) {
          Box(
            modifier = Modifier
              .fillMaxSize()
              .windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = Alignment.Center,
          ) {
            if (authState.sessionState is AuthSessionState.SignedOut) {
              AquaErrorView(
                title = strings.authAccessDenied,
                subtitle = strings.stateErrorSubtitle,
                onRetry = performSignOut,
                showLanguageSelector = true,
              )
            } else {
              AquaLoadingView(
                message = strings.stateLoadingDefault,
                showLanguageSelector = true,
              )
            }
          }
        }
      }
    }
  }

  if (showLogoutConfirm) {
    AquaLogoutConfirmDialog(
      onConfirm = {
        showLogoutConfirm = false
        performSignOut()
      },
      onDismiss = { showLogoutConfirm = false },
    )
  }
}
