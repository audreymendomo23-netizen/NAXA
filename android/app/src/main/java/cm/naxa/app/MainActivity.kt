package cm.naxa.app

import android.os.Bundle
import android.content.Intent
import android.os.Build
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.core.content.ContextCompat
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.material.icons.rounded.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale
import org.json.JSONArray

class MainActivity : ComponentActivity() {
    private var oauthReturn by mutableStateOf<android.net.Uri?>(null)
    private var pendingOpenPath by mutableStateOf<String?>(null)
    private var updateRequest by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) oauthReturn = intent?.data?.takeIf { it.scheme == packageName }
        pendingOpenPath = if (savedInstanceState != null) savedInstanceState.getString("pendingOpenPath")
        else intent?.let(::marketPath)
        if(intent?.getBooleanExtra("openOfficialUpdate",false)==true){updateRequest=if(NaxaAppUpdate.consumeDownloadNonce(this,intent))1 else 2}
        val tokenStore = SecureTokenStore(this)
        val repository = AuthRepository(tokenStore)
        val clientHistory = ClientHistoryRepository(tokenStore)
        val adminDashboard = AdminDashboardRepository(tokenStore)
        val courierRepository = CourierRepository(tokenStore)
        val notifications = NativeNotificationsRepository(tokenStore)
        val catalogue = CatalogueRepository()
        val pharmacies = PharmacyRepository(this)
        val fcmRegistration = FcmRegistrationRepository(this, tokenStore)
        setContent {
            NaxaTheme {
                NaxaRoot(
                    repository, clientHistory, adminDashboard, courierRepository, notifications, catalogue,
                    pharmacies, fcmRegistration,
                    oauthReturn = oauthReturn, consumeOAuth = { oauthReturn = null },
                    openPath = pendingOpenPath,
                    onOpenPathHandled = { pendingOpenPath = null }
                )
                NativeUpdateNotice(updateRequest)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        NaxaReleaseConsent.sync(this)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("pendingOpenPath", pendingOpenPath?.takeUnless { it.startsWith("/invitation/") })
        super.onSaveInstanceState(outState)
    }

    private fun marketPath(intent: Intent): String? {
        val uri = intent.data ?: return intent.getStringExtra("openPath")
        val origin = android.net.Uri.parse(BuildConfig.NAXA_BASE_URL)
        if(intent.action!=Intent.ACTION_VIEW || uri.scheme!="https" || uri.encodedAuthority!=origin.encodedAuthority ||
            uri.fragment!=null) return null
        val path=uri.encodedPath ?: return null
        return path+(uri.encodedQuery?.let { "?"+it } ?: "")
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        oauthReturn = intent.data?.takeIf { it.scheme == packageName }
        if(intent.getBooleanExtra("openOfficialUpdate",false)){
            val next=(updateRequest/2+1)*2
            updateRequest=if(NaxaAppUpdate.consumeDownloadNonce(this,intent))next+1 else next
            return
        }
        if(oauthReturn==null) pendingOpenPath = marketPath(intent)
    }
}

@Serializable internal data class ModuleRoute(val id: String, val section: String = "") : NavKey
@Serializable internal data object ClientCreditRoute : NavKey
@Serializable internal data object DisplayRoute : NavKey
@Serializable internal data object BackupRoute : NavKey
@Serializable internal data object HelpRoute : NavKey
@Serializable internal data object WorkspaceRoute : NavKey
@Serializable internal data class MarketRoute(val market: Market,val receipt:String="") : NavKey
@Serializable internal data class CareRequestRoute(val id:String) : NavKey
@Serializable internal data object PatientCartRoute : NavKey
@Serializable internal data class ProductRoute(val id: String, val pharmacy: String?) : NavKey
@Serializable internal data class PatientOrderRoute(val orderId: String) : NavKey
@Serializable internal data object NotificationsRoute : NavKey
@Serializable internal data object InviteRoute : NavKey
@Serializable internal data object AccessInviteRoute : NavKey
@Serializable internal data object StaffProfileRoute : NavKey
@Serializable internal data object SupportRoute : NavKey
@Serializable internal data class PatientFileRoute(val section: PatientSection) : NavKey
@Serializable internal data class PatientExamNoticeRoute(val appointment: String) : NavKey
@Serializable internal data class PatientPharmacyThreadNoticeRoute(val thread: String) : NavKey
@Serializable internal data object ConnectedHealthRoute : NavKey

@Composable
private fun NaxaRoot(
    repository: AuthRepository,
    clientHistory: ClientHistoryRepository,
    adminDashboard: AdminDashboardRepository,
    courierRepository: CourierRepository,
    notificationsRepository: NativeNotificationsRepository,
    catalogue: CatalogueRepository,
    pharmacies: PharmacyRepository,
    fcmRegistration: FcmRegistrationRepository,
    oauthReturn: android.net.Uri?, consumeOAuth: () -> Unit,
    openPath: String?,
    onOpenPathHandled: () -> Unit
) {
    val appContext = LocalContext.current
    var profile by remember { mutableStateOf<NaxaProfile?>(null) }
    var loading by remember { mutableStateOf(true) }
    var signingIn by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var guestMode by rememberSaveable { mutableStateOf(false) }
    var guestUniverse by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingUniverse by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedClientTab by rememberSaveable { mutableIntStateOf(0) }
    var searchPrefill by rememberSaveable { mutableStateOf<String?>(null) }
    var deepLinkNavigationId by rememberSaveable { mutableIntStateOf(0) }
    var deepLinkNotice by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        try {
            profile = repository.restoreSession()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = "Impossible de vérifier la connexion à votre compte. Réessayez."
        } finally {
            loading = false
        }
    }
    val currentProfile = profile
    LaunchedEffect(currentProfile?.userId) {
        val user = currentProfile?.userId ?: return@LaunchedEffect
        if (user == fcmRegistration.owner() && fcmRegistration.permitted() && FirebaseApp.getApps(appContext).isNotEmpty()) {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                scope.launch { runCatching { fcmRegistration.register(token, user) } }
            }
        }
    }
    // Use the same saved-state key through session restoration, but render protected
    // entries only after the authenticated owner has been checked.
    val backStack = rememberNavBackStack(WorkspaceRoute)
    var navigationOwner by rememberSaveable { mutableStateOf<String?>(null) }
    var invitation by remember(currentProfile) { mutableStateOf("") }
    var accessInvitation by remember(currentProfile?.userId) { mutableStateOf<String?>(null) }
    val authenticatedOwner = currentProfile?.let { "${it.userId}:${it.activeWorkspace}:${it.effectiveRole}:${it.activePharmacyId}:${it.activeCenterId}:${it.activePartnerId}" }
    fun open(destination: NavKey) {
        if (backStack.lastOrNull() != destination) backStack.add(destination)
    }
    fun goHome() {
        while (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
    }
    fun goBack() {
        if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
    }
    fun logout() {
        loading = true
        goHome()
        navigationOwner = null
        guestUniverse = null
        pendingUniverse = null
        selectedClientTab = 0
        searchPrefill = null
        deepLinkNotice = null
        accessInvitation = null
        scope.launch {
            try {
                try { fcmRegistration.unregisterCurrentDevice() } catch (e: CancellationException) { throw e }
                catch (_: Exception) { }
                NaxaBleForegroundService.stopForLogout(appContext)
                repository.signOut()
                profile = null
                guestMode = false
                error = null
            } finally {
                loading = false
            }
        }
    }
    LaunchedEffect(loading, authenticatedOwner) {
        if (!loading && navigationOwner != authenticatedOwner) {
            goHome()
            navigationOwner = authenticatedOwner
        }
    }
    LaunchedEffect(loading, authenticatedOwner, navigationOwner, pendingUniverse) {
        val destination = pendingUniverse ?: return@LaunchedEffect
        if (loading || currentProfile == null || navigationOwner != authenticatedOwner) return@LaunchedEffect
        pendingUniverse = null
        guestUniverse = null
        if (openPath != null) return@LaunchedEffect
        if (currentProfile.ageVerified && NaxaNativeRole.supportsClientWorkspace(currentProfile.effectiveRole,currentProfile.activeWorkspace)) {
            if (destination == "dispositifs") open(ConnectedHealthRoute)
            else publicMarketUniverses.firstOrNull { it.name == destination }?.let { open(MarketRoute(it)) }
        }
    }
    LaunchedEffect(openPath, loading, currentProfile, guestMode, navigationOwner) {
        val path = openPath ?: return@LaunchedEffect
        if (loading || navigationOwner != authenticatedOwner) return@LaunchedEffect
        if (currentProfile == null && !guestMode) return@LaunchedEffect
        // Keep a valid invitation in memory while the recipient is a visitor.
        // It is resolved only after a verified Client session; never save its token to disk.
        if (currentProfile == null && path.startsWith("/invitation/") &&
            NaxaNativeDeepLinks.resolve(path, "client").let {
                it is NaxaNativeDeepLink.Invitation || it is NaxaNativeDeepLink.AccessInvitation
            }) {
            deepLinkNotice = "Connectez-vous avec l’adresse destinataire pour ouvrir votre invitation."
            return@LaunchedEffect
        }

        when (val destination = NaxaNativeDeepLinks.resolve(
            path, currentProfile?.activeWorkspace ?: "guest"
        )) {
            NaxaNativeDeepLink.Notifications -> {
                if (currentProfile != null) {
                    open(NotificationsRoute)
                    deepLinkNotice = null
                } else {
                    deepLinkNotice = "Connectez-vous pour consulter vos notifications."
                }
            }
            is NaxaNativeDeepLink.Module -> {
                goHome()
                val route = ModuleRoute(destination.id,destination.section)
                if (currentProfile != null && canOpenModule(currentProfile,route)) {
                    deepLinkNotice = null
                    open(route)
                } else deepLinkNotice = "Cette rubrique est réservée à un autre poste."
            }
            NaxaNativeDeepLink.AdminDashboard -> {
                if (currentProfile != null &&
                    NaxaNativeRole.supportsAdminWorkspace(
                        currentProfile.effectiveRole, currentProfile.activeWorkspace
                    )
                ) {
                    goHome()
                    deepLinkNotice = null
                } else {
                    deepLinkNotice = "Le poste Admin n’est pas actif sur ce compte."
                }
            }
            is NaxaNativeDeepLink.AccessInvitation -> {
                if(currentProfile?.ageVerified==true){
                    goHome()
                    deepLinkNotice=null
                    accessInvitation=destination.token
                    open(AccessInviteRoute)
                } else deepLinkNotice="Connectez-vous avec l’adresse destinataire pour ouvrir votre invitation."
            }
            is NaxaNativeDeepLink.Invitation, is NaxaNativeDeepLink.ClientPage -> {
                if(currentProfile!=null && currentProfile.ageVerified &&
                    NaxaNativeRole.supportsClientWorkspace(currentProfile.effectiveRole,currentProfile.activeWorkspace)) {
                    goHome()
                    deepLinkNotice=null
                    if(destination is NaxaNativeDeepLink.Invitation) {
                        invitation=destination.raw
                        open(InviteRoute)
                    } else open((destination as NaxaNativeDeepLink.ClientPage).route)
                } else deepLinkNotice="Un compte client vérifié est nécessaire."
            }
            is NaxaNativeDeepLink.Product -> {
                if (currentProfile != null && currentProfile.ageVerified &&
                    NaxaNativeRole.supportsClientWorkspace(currentProfile.effectiveRole, currentProfile.activeWorkspace)) {
                    goHome()
                    deepLinkNotice = null
                    open(ProductRoute(destination.id, destination.pharmacy))
                } else deepLinkNotice = "La fiche nécessite un compte client vérifié."
            }
            is NaxaNativeDeepLink.ClientTab -> {
                if (currentProfile != null &&
                    NaxaNativeRole.supportsClientWorkspace(
                        currentProfile.effectiveRole, currentProfile.activeWorkspace
                    )
                ) {
                    goHome()
                    selectedClientTab = destination.index
                    searchPrefill = destination.query
                    deepLinkNavigationId += 1
                    deepLinkNotice = null
                } else {
                    deepLinkNotice = "Cette destination n’appartient pas à votre espace actif."
                }
            }
            is NaxaNativeDeepLink.Unsupported -> {
                goHome()
                deepLinkNotice = destination.reason
            }
        }
        onOpenPathHandled()
    }
    Surface(Modifier.fillMaxSize(), color = NaxaBackground) {
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(if (!loading && profile == null && !guestMode) WindowInsetsSides.Horizontal else WindowInsetsSides.Top + WindowInsetsSides.Horizontal))) {
        when {
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = NaxaGreen)
            }
            profile == null && !guestMode -> LoginScreen(
                auth = repository,
                callback = oauthReturn, consume = consumeOAuth,
                authenticated = { profile = it; error = null },
                busy = signingIn,
                error = error,
                onLogin = { email, password ->
                    signingIn = true
                    error = null
                    scope.launch {
                        try {
                            profile = repository.signIn(email, password).profile
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            error = naxaPublicSignInError(e)
                        } finally {
                            signingIn = false
                        }
                    }
                },
                onGuest = { pendingUniverse = null; guestMode = true }
            )
            else -> {
                val workspace: @Composable (NativeCartState?) -> Unit = { patientCart ->
                    when {
                        currentProfile != null && NaxaNativeRole.supportsAdminWorkspace(currentProfile.effectiveRole, currentProfile.activeWorkspace) ->
                            NativeAdminWorkspaceScreen(
                                onProfile = { open(StaffProfileRoute) },
                                repository = adminDashboard,
                                operations = remember(repository, currentProfile) { NativeOperations(repository, currentProfile) },
                                deepLinkNotice = deepLinkNotice,
                                onOpenNotifications = { open(NotificationsRoute) },
                                onLogout = ::logout
                            )
                        currentProfile != null && NaxaNativeRole.supportsCourierWorkspace(currentProfile.effectiveRole, currentProfile.activeWorkspace) ->
                            NativeCourierWorkspaceScreen(
                                onProfile = { open(StaffProfileRoute) },
                                repository = courierRepository,
                                onOpenNotifications = { open(NotificationsRoute) },
                                onOpenSupport = { open(SupportRoute) },
                                onLogout = ::logout
                            )
                        currentProfile != null && NaxaNativeRole.supportsPharmacyWorkspace(currentProfile.effectiveRole, currentProfile.activeWorkspace) ->
                            NativeProfessionalWorkspaceScreen(
                                onProfile = { open(StaffProfileRoute) },
                                profile = currentProfile,
                                workspace = "pharmacy",
                                authRepository = repository,
                                onOpenNotifications = { open(NotificationsRoute) },
                                onOpenSupport = { open(SupportRoute) },
                                onLogout = ::logout
                            )
                        currentProfile != null && NaxaNativeRole.supportsMedicalExamsWorkspace(
                            currentProfile.effectiveRole, currentProfile.activeWorkspace, currentProfile.activeCenterId
                        ) ->
                            NativeProfessionalWorkspaceScreen(
                                onProfile = { open(StaffProfileRoute) },
                                profile = currentProfile,
                                workspace = "medical_exams",
                                authRepository = repository,
                                onOpenNotifications = { open(NotificationsRoute) },
                                onOpenSupport = { open(SupportRoute) },
                                onLogout = ::logout
                            )
                        currentProfile != null && NaxaNativeRole.supportsPartnerWorkspace(
                            currentProfile.effectiveRole, currentProfile.activeWorkspace, currentProfile.activePartnerId
                        ) ->
                            NativeProfessionalWorkspaceScreen(
                                onProfile = { open(StaffProfileRoute) },
                                profile = currentProfile,
                                workspace = "partner",
                                authRepository = repository,
                                onOpenNotifications = { open(NotificationsRoute) },
                                onOpenSupport = { open(SupportRoute) },
                                onLogout = ::logout
                            )
                        currentProfile != null && !NaxaNativeRole.supportsClientWorkspace(currentProfile.effectiveRole, currentProfile.activeWorkspace) ->
                            UnsupportedNativeRoleScreen(
                                role = currentProfile.effectiveRole,
                                deepLinkNotice = deepLinkNotice,
                                onOpenNotifications = { open(NotificationsRoute) },
                                onOpenBackup = if(naxaDriveProfileAccess(currentProfile)!=null) { { open(BackupRoute) } } else null,
                                onLogout = ::logout
                            )
                        else -> NativeHome(
                            ops = if (currentProfile != null && patientCart != null) remember(currentProfile,repository) { NativeOperations(repository,currentProfile) } else null,
                            onInvite = { invitation=""; if (patientCart != null) open(InviteRoute) },
                            onMarket = { market ->
                                if (patientCart != null) open(MarketRoute(market))
                                else if (currentProfile == null && market in publicMarketUniverses) guestUniverse = market.name
                            },
                            profile = profile,
                            onOpenFile = { open(PatientFileRoute(it)) },
                            onOpenBackup = { if(naxaDriveProfileAccess(currentProfile)!=null) open(BackupRoute) },
                            clientHistory = clientHistory,
                            creditRepository = remember(repository) { NativePatientCreditRepository(repository) },
                            catalogue = catalogue,
                            patientCart = patientCart,
                            onOpenCart = { if (patientCart != null) open(PatientCartRoute) },
                            onOpenOrder = { if (patientCart != null && isNaxaUuid(it)) open(PatientOrderRoute(it)) },
                            pharmacies = pharmacies,
                            fcmRegistration = fcmRegistration,
                            initialTab = selectedClientTab,
                            initialQuery = searchPrefill,
                            navigationRequestId = deepLinkNavigationId,
                            deepLinkNotice = deepLinkNotice,
                            onOpenSupport = {
                                if (profile != null) open(SupportRoute)
                                else deepLinkNotice = "Connectez-vous pour accéder à l’assistance."
                            },
                            onOpenHelp = { if (currentProfile != null) open(HelpRoute) else guestUniverse = "aide" },
                            onOpenNotifications = {
                                if (profile != null) open(NotificationsRoute)
                                else deepLinkNotice = "Connectez-vous pour consulter vos notifications."
                            },
                            isGuest = profile == null,
                            onSignIn = { guestMode = false },
                            onOpenSuiviBluetooth = {
                                if (profile != null) open(ConnectedHealthRoute)
                                else guestUniverse = "dispositifs"
                            },
                            onLogout = ::logout
                        )
                    }
                }
                if (currentProfile == null) {
                    val universe = guestUniverse
                    if (universe == "aide") NativeHelp { guestUniverse = null }
                    else if (universe != null) {
                        NativePublicUniversePage(publicMarketUniverses.firstOrNull { it.name == universe },
                            back = { guestUniverse = null }, signIn = {
                                pendingUniverse = universe
                                guestUniverse = null
                                guestMode = false
                            })
                    } else workspace(null)
                } else if (navigationOwner == authenticatedOwner) {
                    key(authenticatedOwner) {
                        val patientCart = if (currentProfile.ageVerified &&
                            NaxaNativeRole.supportsClientWorkspace(currentProfile.effectiveRole, currentProfile.activeWorkspace)
                        ) rememberSaveable(saver = NativeCartState.saver) { NativeCartState() } else null
                        NavDisplay(
                            backStack = backStack,
                            onBack = ::goBack,
                            predictivePopTransitionSpec = {
                                (fadeIn() + scaleIn(
                                    animationSpec = spring(dampingRatio = .8f, stiffness = Spring.StiffnessMediumLow),
                                    initialScale = .94f
                                )) togetherWith (fadeOut() + scaleOut(
                                    animationSpec = spring(dampingRatio = .8f, stiffness = Spring.StiffnessMediumLow),
                                    targetScale = .90f
                                ))
                            },
                            entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator()),
                            entryProvider = entryProvider {
                                entry<WorkspaceRoute> {
                                    val links = availableModules(currentProfile).map { (id, label) ->
                                        WorkspaceAction(label) { open(ModuleRoute(id)) }
                                    } + listOfNotNull(if(naxaDriveProfileAccess(currentProfile)!=null)
                                        WorkspaceAction("Sauvegarde Google Drive") { open(BackupRoute) } else null)
                                    androidx.compose.runtime.CompositionLocalProvider(LocalModules provides links) {
                                        workspace(patientCart)
                                    }
                                }
                                entry<ModuleRoute> { route ->
                                    val ops = remember(repository, currentProfile) { NativeOperations(repository, currentProfile) }
                                    if (canOpenModule(currentProfile,route)) ModulePage(route.id, ops, ::goBack,route.section)
                                    else LaunchedEffect(route) { goBack() }
                                }
                                entry<HelpRoute> { NativeHelp(::goBack) }
                                entry<BackupRoute> {
                                    if(naxaDriveProfileAccess(currentProfile)!=null){
                                        val ops=remember(repository,currentProfile){NativeOperations(repository,currentProfile)}
                                        NaxaBackupPanel(ops,::goBack)
                                    }else TextButton(::goBack){Text("Accès restreint · Retour")}
                                }
                                entry<DisplayRoute> {
                                    Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp)) {
                                        TextButton(::goBack) { Text("Retour") }
                                        WorkHeadline("Apparence","Mon profil")
                                        AppearanceButton(expanded=true)
                                    }
                                }
                                entry<ClientCreditRoute> {
                                    Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(18.dp)) {
                                        TextButton(::goBack) { Text("Retour") }
                                        WorkHeadline("Achats à crédit","Mes achats")
                                        NativePatientCreditHistory(remember(repository){NativePatientCreditRepository(repository)},currentProfile.userId,initiallyOpen=true)
                                    }
                                }
                                entry<ProductRoute> { route ->
                                    if (patientCart != null) {
                                        val ops = remember(repository, currentProfile) { NativeOperations(repository, currentProfile) }
                                        ProductPage(route, ops, patientCart, ::goBack, { open(PatientCartRoute) }) { name ->
                                            selectedClientTab = 1
                                            searchPrefill = name
                                            deepLinkNavigationId++
                                            goHome()
                                        }
                                    } else TextButton(onClick = ::goBack) { Text("Accès restreint · Retour") }
                                }
                                entry<PatientCartRoute> {
                                    if (patientCart != null) {
                                        val reservations = remember(repository) { NativePatientReservationRepository(repository) }
                                        val quotes = remember(repository) { NativePatientDeliveryQuoteRepository(repository) }
                                        val credits = remember(repository) { NativePatientCreditRepository(repository) }
                                        NativePatientCartScreen(
                                            patientCart, reservations, quotes, pharmacies, credits, currentProfile.userId,
                                            basketSearch = remember(repository,currentProfile) { NativeOperations(repository,currentProfile) }::completeBasketPharmacies,
                                            onOpenOrder = { open(PatientOrderRoute(it)) }, onBack = ::goBack
                                        )
                                    }
                                    else LaunchedEffect(Unit) { goBack() }
                                }
                                entry<PatientOrderRoute> { destination ->
                                    if (patientCart != null && isNaxaUuid(destination.orderId)) {
                                        NativeClientOrderDetailScreen(clientHistory, currentProfile.userId, destination.orderId, repository, ::goBack)
                                    } else LaunchedEffect(Unit) { goBack() }
                                }
                                entry<CareRequestRoute> { route ->
                                    if(patientCart!=null && isNaxaUuid(route.id)) {
                                        val ops=remember(repository,currentProfile) { NativeOperations(repository,currentProfile) }
                                        CareReceipt(ops,route.id,::goBack)
                                    } else LaunchedEffect(Unit) { goBack() }
                                }
                                entry<MarketRoute> { route ->
                                    if (patientCart != null) {
                                        val ops = remember(repository, currentProfile) { NativeOperations(repository, currentProfile) }
                                        MarketPage(ops, route.market, ::goBack,route.receipt) { open(PatientOrderRoute(it)) }
                                    } else LaunchedEffect(Unit) { goBack() }
                                }
                                entry<PatientFileRoute> { route ->
                                    if (patientCart != null) {
                                        val operations = remember(repository, currentProfile) { NativeOperations(repository, currentProfile) }
                                        PatientFilePage(operations, route.section, ::goBack)
                                    } else LaunchedEffect(Unit) { goBack() }
                                }
                                entry<PatientExamNoticeRoute> { route ->
                                    if(patientCart!=null && isNaxaUuid(route.appointment)) {
                                        val ops=remember(repository,currentProfile) { NativeOperations(repository,currentProfile) }
                                        Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding()) {
                                            TextButton(onClick=::goBack) { Text("Retour aux notifications") }
                                            Box(Modifier.weight(1f)) { NativePatientExamThreads(ops,route.appointment) }
                                        }
                                    } else LaunchedEffect(Unit) { goBack() }
                                }
                                entry<PatientPharmacyThreadNoticeRoute> { route ->
                                    if(patientCart!=null && isNaxaUuid(route.thread)) {
                                        val ops=remember(repository,currentProfile) { NativeOperations(repository,currentProfile) }
                                        Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding()) {
                                            TextButton(onClick=::goBack) { Text("Retour aux notifications") }
                                            Box(Modifier.weight(1f)) { PatientPharmacyInbox(ops,route.thread) }
                                        }
                                    } else LaunchedEffect(Unit) { goBack() }
                                }
                                entry<AccessInviteRoute> {
                                    val token=accessInvitation
                                    if(currentProfile.ageVerified && token!=null) {
                                        val ops=remember(repository,currentProfile){NativeOperations(repository,currentProfile)}
                                        NativeAccessInvitationScreen(ops,token,{accessInvitation=null;goBack()}){updated ->
                                            accessInvitation=null
                                            goHome()
                                            if(updated!=null) profile=updated
                                            deepLinkNotice=if(updated!=null) "Invitation acceptée." else "Invitation acceptée. Reconnectez-vous pour actualiser vos accès."
                                        }
                                    } else LaunchedEffect(Unit){goBack()}
                                }
                                entry<InviteRoute> {
                                    if (patientCart != null) {
                                        val ops = remember(repository,currentProfile) { NativeOperations(repository,currentProfile) }
                                        InvitationScreen(ops,{ invitation="";goBack() },invitation) { updated ->
                                            invitation=""
                                            goHome()
                                            profile=updated
                                            deepLinkNotice="Invitation acceptée."
                                        }
                                    } else LaunchedEffect(Unit) { goBack() }
                                }
                                entry<StaffProfileRoute> {
                                    val ops = remember(repository,currentProfile) { NativeOperations(repository,currentProfile) }
                                    Column(Modifier.fillMaxSize()) {
                                        if(naxaDriveProfileAccess(currentProfile)!=null){
                                            TextButton({open(BackupRoute)},modifier=Modifier.fillMaxWidth()){Text("Sauvegarde Google Drive")}
                                        }
                                        NativeReleaseSettingsButton()
                                        Box(Modifier.weight(1f)){ProfessionalProfile(ops,::goBack)}
                                    }
                                }
                                entry<SupportRoute> {
                                    Box(Modifier.navigationBarsPadding()) {
                                        NativeSupportScreen(currentProfile, repository, onBack = ::goBack)
                                    }
                                }
                                entry<NotificationsRoute> {
                                    val examNotifications=if(patientCart!=null) remember(repository,currentProfile) {
                                        PatientExamThreadRepository(NativeOperations(repository,currentProfile))
                                    } else null
                                    NativeNotificationsScreen(notificationsRepository, currentProfile.userId, push = fcmRegistration,
                                        examNotifications=examNotifications, onPatientTarget=if(patientCart==null) null else { target ->
                                            when(target) {
                                                is PatientNotificationTarget.Order -> open(PatientOrderRoute(target.id))
                                                is PatientNotificationTarget.PharmacyThread -> open(PatientPharmacyThreadNoticeRoute(target.id))
                                                is PatientNotificationTarget.Exam -> open(PatientExamNoticeRoute(target.id))
                                            }
                                        }, onBack = {
                                        goBack()
                                        deepLinkNotice = null
                                    })
                                }
                                entry<ConnectedHealthRoute> {
                                    Box(Modifier.navigationBarsPadding()) {
                                        NativeSuiviBluetoothScreen(currentProfile.userId, onBack = ::goBack)
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

}

@Composable
private fun LoginScreen(
    callback: android.net.Uri?, consume: () -> Unit, authenticated: (NaxaProfile) -> Unit,
    auth: AuthRepository,
    busy: Boolean,
    error: String?,
    onLogin: (String, String) -> Unit,
    onGuest: () -> Unit
) {
    var lab by rememberSaveable { mutableStateOf(false) }
    var suspended by rememberSaveable { mutableStateOf(false) }
    var google by rememberSaveable { mutableStateOf(false) }
    if (BuildConfig.DEBUG && lab) {
        androidx.activity.compose.BackHandler { lab = false }
        Box(Modifier.statusBarsPadding()) { AlphaLab { lab = false }
        }
        return
    }
    if (suspended) {
        Box(Modifier.statusBarsPadding()) { SuspendedPharmacy { suspended = false }
        }
        return
    }
    if (google || (callback != null && !busy)) {
        Box(Modifier.statusBarsPadding()) { GoogleProfilePage(auth,callback,{ google = true; consume() },authenticated) {
            consume()
            google = false
        }
        }
        return
    }
    var accountMode by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var staff by rememberSaveable { mutableStateOf(false) }
    var professionalActivation by remember { mutableStateOf(false) }
    var professionalAvailable by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { professionalAvailable=ProfessionalActivationTransport().available() }
    if(professionalActivation) {
        Box(Modifier.statusBarsPadding()) {
            NativeProfessionalActivationPage(back={professionalActivation=false},completed={professionalActivation=false;staff=true})
        }
        return
    }
    if (staff) {
        androidx.activity.compose.BackHandler { staff = false }
        Box(Modifier.statusBarsPadding()) { StaffAgentLogin { staff = false }
        }
        return
    }
    var email by rememberSaveable { mutableStateOf("") }
    val signup = accountMode
    if (signup != null) {
        Box(Modifier.statusBarsPadding()) { NativeAccountFlow(signup, auth) { accountMode = null }
        }
        return
    }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var more by rememberSaveable { mutableStateOf(false) }
    val termsContext = LocalContext.current
    var showTerms by rememberSaveable { mutableStateOf(false) }
    if (showTerms) NativeTermsSheet(onDismiss = { showTerms = false })
    val loginFocus = androidx.compose.ui.platform.LocalFocusManager.current
    EntryScene(age=false) {
        Text("Me connecter",Modifier.semantics { heading() },style=MaterialTheme.typography.headlineLarge,color=NaxaInk)
        Spacer(Modifier.height(8.dp))
        Text("Retrouvez votre espace NAXA+",color=NaxaMuted)
        Spacer(Modifier.height(14.dp))
        OutlinedTextField(email, { email = it }, Modifier.fillMaxWidth(), shape=RoundedCornerShape(18.dp), leadingIcon={Icon(Icons.Rounded.Email,null)},label = {
                val compact = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 400 ||
                    androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.15f
                Text(if (compact) "E-mail ou identifiant pro" else "Adresse e-mail ou identifiant professionnel")
            }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text,imeAction=ImeAction.Next),
            keyboardActions=KeyboardActions(onNext={loginFocus.moveFocus(androidx.compose.ui.focus.FocusDirection.Next)}))
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(password, { password = it }, Modifier.fillMaxWidth(), shape=RoundedCornerShape(18.dp), leadingIcon={Icon(Icons.Rounded.Lock,null)},label = { Text("Mot de passe") },
            singleLine = true, visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton({ showPassword = !showPassword }) {
                    Icon(if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        if (showPassword) "Masquer le mot de passe" else "Afficher le mot de passe")
                }
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password,imeAction=ImeAction.Done),
            keyboardActions=KeyboardActions(onDone={loginFocus.clearFocus()}))
        if (error != null) {
            Spacer(Modifier.height(12.dp))
            Text(error, Modifier.semantics { liveRegion=LiveRegionMode.Polite }, color = MaterialTheme.colorScheme.error)
        }
        TextButton({ accountMode=false },enabled=!busy,modifier=Modifier.align(Alignment.End)) { Text("Mot de passe oublié") }
        NativeTermsNotice(onOpen = { showTerms = true })
        Button(onClick={ recordNativeTermsContinuation(termsContext); onLogin(email.trim(),password) },
            enabled=!busy && email.trim().length >= 3 && password.isNotBlank(),
            modifier=Modifier.fillMaxWidth().heightIn(min=54.dp)) {
            androidx.compose.animation.AnimatedContent(busy,label="Connexion") { pending ->
                if(pending) CircularProgressIndicator(Modifier.size(22.dp).semantics { stateDescription="Connexion en cours" },strokeWidth=2.dp)
                else Text("Se connecter")
            }
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton({recordNativeTermsContinuation(termsContext); google=true},enabled=!busy,modifier=Modifier.fillMaxWidth().heightIn(min=50.dp)) {
            Text("Continuer avec Google")
        }
        val stacked=androidx.compose.ui.platform.LocalDensity.current.fontScale>1.2f
        val signupClick = { accountMode=true }
        val guestClick = { recordNativeTermsContinuation(termsContext); onGuest() }
        if(stacked) {
            TextButton(signupClick,enabled=!busy,modifier=Modifier.fillMaxWidth()) { Text("Créer mon compte") }
            TextButton(guestClick,enabled=!busy,modifier=Modifier.fillMaxWidth()) { Text("Continuer en visiteur") }
        } else Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            TextButton(signupClick,enabled=!busy,modifier=Modifier.weight(1f)) { Text("Créer mon compte") }
            TextButton(guestClick,enabled=!busy,modifier=Modifier.weight(1f)) { Text("Continuer en visiteur") }
        }
        NativeReleaseSettingsButton()
        HorizontalDivider(color=MaterialTheme.colorScheme.outlineVariant)
        TextButton({more=!more},modifier=Modifier.fillMaxWidth(),enabled=!busy) {
            Text("Accès professionnels et aide")
            Icon(if(more) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,null)
        }
        androidx.compose.animation.AnimatedVisibility(visible=more) {
            Column {
                if(professionalAvailable) TextButton({professionalActivation=true},enabled=!busy,modifier=Modifier.fillMaxWidth()) {
                    Text("Activer mes accès professionnels")
                }
                TextButton({staff=true},enabled=!busy,modifier=Modifier.fillMaxWidth()) { Text("Équipe d’assistance") }
                TextButton({suspended=true},enabled=!busy,modifier=Modifier.fillMaxWidth()) { Text("Accès à mon officine suspendu") }
                if(BuildConfig.DEBUG) TextButton({lab=true},enabled=!busy,modifier=Modifier.fillMaxWidth()) { Text("Démonstrations") }
            }
        }
    }
}

@Composable
private fun NativeHome(
    onInvite: () -> Unit,
    ops: NativeOperations?,
    onMarket: (Market) -> Unit,
    onOpenFile: (PatientSection) -> Unit,
    onOpenBackup: () -> Unit,
    profile: NaxaProfile?,
    clientHistory: ClientHistoryRepository,
    creditRepository: NativePatientCreditRepository,
    catalogue: CatalogueRepository,
    patientCart: NativeCartState?,
    onOpenCart: () -> Unit,
    onOpenOrder: (String) -> Unit,
    pharmacies: PharmacyRepository,
    fcmRegistration: FcmRegistrationRepository,
    initialTab: Int,
    initialQuery: String?,
    navigationRequestId: Int,
    deepLinkNotice: String?,
    onOpenNotifications: () -> Unit,
    onOpenSupport: () -> Unit,
    onOpenHelp: () -> Unit,
    isGuest: Boolean,
    onSignIn: () -> Unit,
    onOpenSuiviBluetooth: () -> Unit,
    onLogout: () -> Unit
) {
    var selected by rememberSaveable { mutableIntStateOf(initialTab.coerceIn(0, 4)) }
    var cataloguePrefill by rememberSaveable { mutableStateOf(initialQuery.orEmpty()) }
    var handledLink by rememberSaveable { mutableIntStateOf(-1) }
    LaunchedEffect(navigationRequestId) {
        if (handledLink != navigationRequestId) {
            selected = initialTab.coerceIn(0, 4)
            cataloguePrefill = initialQuery.orEmpty()
            handledLink = navigationRequestId
        }
    }
    val tabState = rememberSaveableStateHolder()
    var showBar by remember { mutableStateOf(true) }
    val scrollBehavior = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && kotlin.math.abs(available.y) >= 3f) {
                    showBar = available.y > 0
                }
                return Offset.Zero
            }
        }
    }
    androidx.activity.compose.BackHandler(enabled = selected != 0) { selected = 0; showBar = true }
    val destinations = listOf(
        WorkspaceDestination("Accueil", Icons.Outlined.Home, Icons.Rounded.Home),
        WorkspaceDestination("Recherche", Icons.Outlined.Search, Icons.Rounded.Search),
        WorkspaceDestination("Scanner", Icons.Outlined.CameraAlt, Icons.Rounded.CameraAlt),
        WorkspaceDestination("Achats", Icons.Outlined.ShoppingBag, Icons.Rounded.ShoppingBag),
        WorkspaceDestination("Profil", Icons.Outlined.Person, Icons.Rounded.Person)
    )
    NaxaWorkspaceScaffold(
        title = "NAXA+",
        destinations = destinations,
        selected = selected,
        onSelect = { selected = it; showBar = true },
        menuActions = listOf(
            WorkspaceAction("Notifications", onOpenNotifications),
            WorkspaceAction("Assistance", onOpenSupport)
        ),
        drawerActions = listOf(WorkspaceAction("Dispositifs connectés", onOpenSuiviBluetooth), WorkspaceAction("Centre d’aide", onOpenHelp)) +
            (if (patientCart != null) listOf(WorkspaceAction("Mon panier", onOpenCart), WorkspaceAction("Invitation professionnelle",onInvite), WorkspaceAction(Market.HISTORY.label) { onMarket(Market.HISTORY) }, WorkspaceAction(Market.DUTY.label) { onMarket(Market.DUTY) }) else emptyList()) +
            publicMarketUniverses.map { m -> WorkspaceAction(m.label) { onMarket(m) } },
        showBottomBar = showBar
    ) { insets ->
        NaxaReadingPane(Modifier.fillMaxSize().padding(insets)) {
            tabState.SaveableStateProvider(selected) {
                val pageScroll=rememberScrollState()
                Entrance(Modifier.fillMaxSize()) {
                Column(
                    Modifier.fillMaxSize().nestedScroll(scrollBehavior).verticalScroll(pageScroll)
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
            deepLinkNotice?.let {
                Card(colors = CardDefaults.cardColors(containerColor = NaxaAmber)) {
                    Text(
                        it,
                        modifier = Modifier.padding(12.dp),
                        color = NaxaOnAmber,
                        fontSize = 12.sp
                    )
                }
            }
            when (selected) {
                0 -> {
                    SearchScene({pageScroll.value}) { selected=1; showBar=true }
                    if (!isGuest) {
                        NaxaActionTile("Assistance NAXA", "", Icons.Rounded.SupportAgent,
                            Modifier.fillMaxWidth(), highlighted = true, onClick = onOpenSupport)
                    }
                    Text("Accès rapide",style=MaterialTheme.typography.titleLarge)
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                        DeskShortcut("Scanner",Icons.Rounded.CameraAlt,Modifier.weight(1f),true) { selected=2;showBar=true }
                        DeskShortcut("Mes achats",Icons.Rounded.ShoppingBag,Modifier.weight(1f)) { selected=3;showBar=true }
                    }
                    if(patientCart!=null) {
                        FilledTonalButton(onOpenCart,Modifier.fillMaxWidth().heightIn(min=52.dp)) {
                            Icon(Icons.Rounded.ShoppingCart,null)
                            Spacer(Modifier.width(8.dp))
                            Text("Mon panier · "+patientCart.lines.sumOf { it.quantity })
                        }
                    }
                    Text("Nos univers",style=MaterialTheme.typography.titleLarge)
                    UniverseBoard(onPharmacy = { selected=1; showBar=true }, onMarket = { onMarket(it) })
                    PharmaciesScreen(pharmacies)
                    NaxaActionTile("Dispositifs connectés", "Associer un dispositif Bluetooth.", Icons.Rounded.MonitorHeart,
                        Modifier.fillMaxWidth(), onClick = onOpenSuiviBluetooth)
                    NaxaActionTile("Centre d’aide", "", Icons.Rounded.HelpOutline, Modifier.fillMaxWidth(), onClick = onOpenHelp)
                    if (isGuest) TextButton(onClick = onSignIn) { Text("Se connecter") }
                }
                1 -> CatalogueScreen(
                    catalogue, ops,
                    patientCart = patientCart,
                    onOpenCart = onOpenCart,
                    onSignIn = onSignIn,
                    canSignIn = isGuest,
                    initialQuery = cataloguePrefill,
                    onInitialQueryConsumed = { cataloguePrefill = "" }
                )
                2 -> NativeScannerScreen(onSearchCatalog = { query ->
                    cataloguePrefill = query
                    selected = 1
                    showBar = true
                })
                3 -> {
                    if (patientCart != null) {
                        OutlinedButton(onClick = onOpenCart, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            Text("Mon panier (${patientCart.lines.sumOf { it.quantity }})")
                        }
                    }
                    if (profile == null) {
                        CareHero(R.drawable.naxa_orders, "Achats et commandes", "Mon espace")
                        Text("Connectez-vous pour retrouver vos commandes et suivre leur livraison.",
                            style = MaterialTheme.typography.bodyLarge)
                        Button(onClick = onSignIn, modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp)) {
                            Icon(Icons.Rounded.Lock, null)
                            Spacer(Modifier.width(10.dp))
                            Text("Se connecter")
                        }
                        OutlinedButton(onClick = { selected = 1; showBar = true },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Text("Explorer le catalogue") }
                    } else {
                        NativeClientHistoryScreen(clientHistory, profile.userId, onOpenOrder)
                        if (patientCart != null) NativePatientCreditHistory(creditRepository, profile.userId)
                    }
                }
                else -> {
                    if (profile == null) {
                        CareHero(R.drawable.naxa_profile, "Mon profil", "Visiteur")
                        AppearanceButton(expanded = true)
                        NativeReleaseSettingsButton()
                        Button(onClick = onSignIn, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("Se connecter") }
                    } else {
                        Text("Votre compte", style = MaterialTheme.typography.titleLarge)
                        PatientShortcuts(onOpenFile)
                        if(naxaDriveProfileAccess(profile)!=null){
                            OutlinedButton(onClick=onOpenBackup,modifier=Modifier.fillMaxWidth()){Text("Sauvegarde Google Drive")}
                        }
                        AppearanceButton(expanded = true)
                        NativeNotificationSettings(fcmRegistration, profile.userId)
                        NativeReleaseSettingsButton()
                        TextButton(onClick = onLogout) { Text("Se déconnecter") }
                    }
                }
            }
                }
            }
        }
    }
}

}

private data class NativeBleDevice(val id: String, val name: String, val rssi: Int)

@Composable
private fun NativeSuiviBluetoothScreen(ownerUserId: String, onBack: () -> Unit) {
    val context = LocalContext.current
    var selectedDeviceKey by remember { mutableStateOf("capteur_cardiaque_bluetooth") }
    var devices by remember { mutableStateOf<List<NativeBleDevice>>(emptyList()) }
    var connectedDevices by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var consentFamilies by remember { mutableStateOf<Set<String>>(emptySet()) }
    var consentLoaded by remember { mutableStateOf(false) }
    var consentBusy by remember { mutableStateOf(false) }
    val trackingRepository = remember { SuiviBluetoothRepository(SecureTokenStore(context)) }
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf("Vérification du consentement de suivi…") }
    var scanning by remember { mutableStateOf(false) }
    var pendingMeasurements by remember { mutableIntStateOf(0) }
    var queueSaturated by remember { mutableStateOf(false) }
    var lastOverflowEventId by remember { mutableStateOf<String?>(null) }
    var showDeviceTypes by remember { mutableStateOf(false) }
    val deviceTypes = listOf(
        "capteur_cardiaque_bluetooth" to "Fréquence cardiaque",
        "tensiometre" to "Tensiomètre",
        "thermometre" to "Thermomètre",
        "oxymetre" to "Oxymètre",
        "glucometre" to "Glucomètre",
        "balance" to "Balance connectée",
        "balance_impedance" to "Balance impédancemètre",
        "montre_connectee" to "Montre connectée",
        "bracelet_activite" to "Bracelet d’activité",
        "podometre" to "Podomètre"
    )
    val selectedFamily = when (selectedDeviceKey) {
        "tensiometre", "thermometre", "oxymetre", "capteur_cardiaque_bluetooth" -> "constantes"
        "glucometre", "balance", "balance_impedance" -> "metabolisme"
        "podometre", "montre_connectee", "bracelet_activite" -> "activite"
        else -> "constantes"
    }
    LaunchedEffect(ownerUserId) {
        // Flush durable BLE events left by a previous screen/process lifetime.
        NaxaBleMeasurementSyncWorker.enqueue(context)
        try {
            consentFamilies = trackingRepository.loadGrantedFamilies(ownerUserId)
            consentLoaded = true
            status = "Consentements vérifiés. Choisissez une famille de mesures."
        } catch (error: Exception) {
            consentLoaded = false
            status = error.message ?: "Impossible de vérifier les consentements. Le Bluetooth reste bloqué."
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants.values.all { it } && consentLoaded && selectedFamily in consentFamilies) {
            devices = emptyList()
            scanning = true
            status = "Recherche Bluetooth en cours…"
            NaxaBleForegroundService.requestScan(context, ownerUserId)
        } else {
            scanning = false
            status = "Autorisation Bluetooth refusée. Autorisez la recherche et la connexion Bluetooth dans Android."
        }
    }


    LaunchedEffect(ownerUserId) {
        while (true) {
            try {
                val events = JSONArray(NaxaBleForegroundService.pendingEvents(context))
                queueSaturated = NaxaBleForegroundService.isQueueSaturated(context)
                pendingMeasurements = (0 until events.length()).count { index ->
                    val pending = events.optJSONObject(index)
                    pending?.optString("type") == "measurement" && pending?.optString("ownerUserId") == ownerUserId
                }
                for (index in 0 until events.length()) {
                    val event = events.optJSONObject(index) ?: continue
                    val eventId = event.optString("eventId")
                    val eventType = event.optString("type")
                    val eventOwner = event.optString("ownerUserId")
                    if (eventOwner.isNotBlank() && eventOwner != ownerUserId) continue
                    if (eventOwner.isBlank() && eventType != "queueOverflow") continue
                    when (eventType) {
                        "scanning" -> {
                            scanning = true
                            status = "Recherche Bluetooth en cours…"
                        }
                        "deviceFound" -> {
                            if (eventOwner == ownerUserId) {
                                val id = event.optString("deviceId")
                                if (id.isNotBlank() && devices.none { it.id == id }) {
                                    devices = devices + NativeBleDevice(
                                        id, event.optString("deviceName", "Appareil Bluetooth"),
                                        event.optInt("rssi", 0)
                                    )
                                }
                            }
                        }
                        "scanFinished" -> {
                            scanning = false
                            status = if (devices.isEmpty()) "Aucun appareil détecté. Vérifiez qu’il est allumé et à proximité."
                                else "${devices.size} appareil(s) détecté(s). Sélectionnez celui à associer."
                        }
                        "connecting" -> status = "Connexion à ${event.optString("deviceName", "l’appareil")}…"
                        "connected" -> {
                            if (eventOwner == ownerUserId) {
                                connectedDevices = connectedDevices + (event.optString("deviceId") to event.optString("deviceKey"))
                                status = "Appareil connecté. Vérification de la compatibilité…"
                            }
                        }
                        "profiles" -> {
                            if (eventOwner == ownerUserId) {
                                val address = event.optString("deviceId")
                                val deviceKey = event.optString("deviceKey")
                                if (event.optInt("profileCount") > 0 && SuiviMeasurementFamilies.device(deviceKey) in consentFamilies) {
                                    val deviceName = devices.firstOrNull { it.id == address }?.name ?: "Appareil Bluetooth"
                                    trackingRepository.ensureNativeDevice(
                                        ownerUserId, deviceKey, deviceName, address, "Bluetooth SIG", deviceKey
                                    )
                                    status = "Appareil associé. Les mesures sont en cours de synchronisation."
                                } else {
                                    status = if (event.optInt("profileCount") > 0) {
                                        "Consentement retiré : la liaison Bluetooth est arrêtée."
                                    } else {
                                        "Cet appareil ne peut pas transmettre ce type de mesure. Il va être déconnecté."
                                    }
                                    NaxaBleForegroundService.requestDisconnect(context, address)
                                    connectedDevices = connectedDevices - address
                                }
                            }
                        }
                        "measurement" -> {
                            if (eventOwner == ownerUserId) {
                                status = "Mesure reçue. Vous pouvez quitter cet écran pendant l’envoi."
                            }
                        }
                        "reconnecting" -> status = "Reconnexion Bluetooth automatique en cours…"
                        "disconnected" -> {
                            connectedDevices = connectedDevices - event.optString("deviceId")
                            status = "Appareil déconnecté."
                        }
                        "error" -> {
                            scanning = false
                            status = event.optString("message", "Erreur Bluetooth.")
                        }
                        "queueOverflow" -> {
                            if (eventId != lastOverflowEventId) {
                                val dropped = event.optInt("droppedCount", 1)
                                val droppedMeasurements = event.optInt("droppedMeasurementCount", -1)
                                status = if (droppedMeasurements >= 0) {
                                    "Certaines données n’ont pas été enregistrées, dont $droppedMeasurements mesure(s). Synchronisez puis reconnectez vos appareils."
                                } else {
                                    "Certaines données de l’appareil n’ont pas été conservées. Synchronisez puis reconnectez vos appareils."
                                }
                                lastOverflowEventId = eventId
                            }
                        }
                    }
                    if (eventId.isNotBlank() && eventType != "measurement" &&
                        (eventType != "queueOverflow" || !queueSaturated)) {
                        NaxaBleForegroundService.acknowledgeEvents(context, setOf(eventId))
                    }
                }
            } catch (_: Exception) {
                status = "Les mesures en attente sont conservées sur cet appareil. Vérifiez votre connexion puis réessayez."
            }
            kotlinx.coroutines.delay(1500)
        }
    }



    Column(
        Modifier.fillMaxSize().background(NaxaBackground).verticalScroll(rememberScrollState()).padding(20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("Retour") }
            Spacer(Modifier.weight(1f))
            Text("SUIVI CONNECTÉ", color = NaxaGreen, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
        Spacer(Modifier.height(12.dp))
        Text("Appareils Bluetooth", fontSize = 25.sp, fontWeight = FontWeight.Bold, color = NaxaInk)
        Text("Associez votre appareil pour recevoir ses mesures dans NAXA+.", color = NaxaMuted, fontSize = 13.sp)
        Spacer(Modifier.height(18.dp))
        Card(colors = CardDefaults.cardColors(containerColor = NaxaCard), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.padding(16.dp)) {
                Text("Consentement : ${selectedFamily}", fontWeight = FontWeight.SemiBold, color = NaxaInk)
                Text(
                    if (selectedFamily in consentFamilies) "Consentement actif pour cette famille de mesures."
                    else "Le consentement explicite est obligatoire avant toute recherche ou connexion Bluetooth.",
                    color = NaxaMuted, fontSize = 12.sp
                )
                Spacer(Modifier.height(8.dp))
                if (selectedFamily !in consentFamilies) {
                    Button(
                        onClick = {
                            consentBusy = true
                            scope.launch {
                                try {
                                    trackingRepository.setFamilyConsent(ownerUserId, selectedFamily, true)
                                    consentFamilies = consentFamilies + selectedFamily
                                    status = "Consentement enregistré. Vous pouvez rechercher les appareils."
                                } catch (error: Exception) {
                                    status = error.message ?: "Le consentement n’a pas pu être enregistré."
                                } finally { consentBusy = false }
                            }
                        },
                        enabled = consentLoaded && !consentBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (consentBusy) "Enregistrement…" else "Donner mon consentement") }
                } else {
                    TextButton(
                        onClick = {
                            consentBusy = true
                            scope.launch {
                                try {
                                    trackingRepository.setFamilyConsent(ownerUserId, selectedFamily, false)
                                    connectedDevices.filterValues { key ->
                                        when (key) {
                                            "tensiometre", "thermometre", "oxymetre", "capteur_cardiaque_bluetooth" -> "constantes"
                                            "glucometre", "balance", "balance_impedance" -> "metabolisme"
                                            else -> "activite"
                                        } == selectedFamily
                                    }.keys.forEach { NaxaBleForegroundService.requestDisconnect(context, it) }
                                    connectedDevices = connectedDevices.filterValues { key ->
                                        when (key) {
                                            "tensiometre", "thermometre", "oxymetre", "capteur_cardiaque_bluetooth" -> "constantes"
                                            "glucometre", "balance", "balance_impedance" -> "metabolisme"
                                            else -> "activite"
                                        } != selectedFamily
                                    }
                                    consentFamilies = consentFamilies - selectedFamily
                                    status = "Consentement retiré. Les connexions de cette famille sont arrêtées."
                                } catch (error: Exception) {
                                    status = error.message ?: "Le retrait du consentement n’a pas abouti."
                                } finally { consentBusy = false }
                            }
                        },
                        enabled = !consentBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Retirer mon consentement") }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Card(colors = CardDefaults.cardColors(containerColor = NaxaCard), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.padding(16.dp)) {
                Text("Famille de mesures", fontWeight = FontWeight.SemiBold, color = NaxaInk)
                Box {
                    OutlinedButton(onClick = { showDeviceTypes = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(deviceTypes.firstOrNull { it.first == selectedDeviceKey }?.second ?: "Choisir un appareil")
                    }
                    DropdownMenu(expanded = showDeviceTypes, onDismissRequest = { showDeviceTypes = false }) {
                        deviceTypes.forEach { (key, label) ->
                            DropdownMenuItem(text = { Text(label) }, onClick = {
                                selectedDeviceKey = key
                                showDeviceTypes = false
                            })
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        val permissions = if (Build.VERSION.SDK_INT >= 31) {
                            arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
                        } else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
                        val missing = permissions.filter {
                            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
                        }
                        if (missing.isEmpty()) {
                            devices = emptyList()
                            scanning = true
                            status = "Recherche Bluetooth en cours…"
                            NaxaBleForegroundService.requestScan(context, ownerUserId)
                        } else permissionLauncher.launch(missing.toTypedArray())
                    },
                    enabled = !scanning && !queueSaturated && consentLoaded && selectedFamily in consentFamilies,
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (scanning) "Recherche en cours…" else "Rechercher les appareils") }
                Spacer(Modifier.height(10.dp))
                Text(status, color = NaxaMuted, fontSize = 13.sp)
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("Appareils détectés", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = NaxaInk)
        if (devices.isEmpty()) {
            Text("Les appareils compatibles apparaîtront ici après la recherche.", color = NaxaMuted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 12.dp))
        } else {
            devices.forEach { device ->
                Card(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                    colors = CardDefaults.cardColors(containerColor = NaxaCard),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(device.name, fontWeight = FontWeight.SemiBold, color = NaxaInk)
                            Text("Signal : ${if (device.rssi >= -70) "bon" else "faible"}", color = NaxaMuted, fontSize = 12.sp)
                        }
                        Button(
                            onClick = {
                                NaxaBleForegroundService.requestConnect(context, device.id, selectedDeviceKey, ownerUserId)
                                status = "Demande de connexion envoyée à Android…"
                            },
                            enabled = device.id !in connectedDevices && !queueSaturated && consentLoaded && selectedFamily in consentFamilies
                        ) { Text(if (device.id in connectedDevices) "Connecté" else "Associer") }
                    }
                }
            }
        }
        if (queueSaturated) {
            Spacer(Modifier.height(12.dp))
            Text(
                "Synchronisez vos mesures avant d’associer un autre appareil.",
                color = NaxaOnAmber, fontSize = 12.sp
            )
        }
        if (pendingMeasurements > 0) {
            Spacer(Modifier.height(12.dp))
            Text(
                "$pendingMeasurements mesure(s) en attente d’envoi.",
                color = NaxaOnAmber, fontSize = 12.sp
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            "Avec votre accord, NAXA+ reçoit les mesures de vos appareils compatibles. Sans connexion, les mesures en attente restent protégées sur cet appareil.",
            color = NaxaMuted, fontSize = 12.sp
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CatalogueScreen(
    repository: CatalogueRepository,
    ops: NativeOperations?,
    patientCart: NativeCartState?,
    onOpenCart: () -> Unit,
    onSignIn: () -> Unit,
    canSignIn: Boolean,
    initialQuery: String = "",
    onInitialQueryConsumed: () -> Unit = {}
) {
    var query by rememberSaveable { mutableStateOf("") }
    var submittedQuery by rememberSaveable { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var medicines by remember { mutableStateOf<List<NativeMedicine>>(emptyList()) }
    var notice by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    val focus = androidx.compose.ui.platform.LocalFocusManager.current

    LaunchedEffect(initialQuery) {
        if (initialQuery.isNotBlank()) {
            query = initialQuery
            selectedId = null
            onInitialQueryConsumed()
        }
    }
    LaunchedEffect(submittedQuery, attempt) {
        val search = submittedQuery ?: return@LaunchedEffect
        loading = true
        error = null
        notice = null
        try {
            val response = repository.search(search)
            medicines = response.medicines
            notice = response.notice
            if (response.barcodeLookup) error = "Pour un code-barres, ouvrez le scanner."
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            medicines = emptyList()
            error = "Recherche indisponible. Réessayez."
        } finally {
            loading = false
        }
    }

    var editing by remember { mutableStateOf(false) }
    val ready = !loading && query.trim().length >= 2
    fun search() {
        if (!ready || loading) return
        loading = true
        focus.clearFocus()
        selectedId = null
        medicines = emptyList()
        submittedQuery = query.trim()
        attempt++
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SearchHeader(editing || submittedQuery != null, submittedQuery != null)
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().testTag("catalogue_query").onFocusChanged { editing = it.isFocused },
            label = { Text("Nom ou substance") },
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            trailingIcon = {
                if (query.isNotEmpty()) IconButton(onClick = {
                    query = ""
                    selectedId = null
                    submittedQuery = null
                    medicines = emptyList()
                    error = null
                    notice = null
                }) { Icon(Icons.Rounded.Close, "Effacer la recherche") }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { search() }),
            singleLine = true
        )
        CatalogueSearchAction(loading,ready,::search)
        if (submittedQuery != null && query.trim() != submittedQuery) {
            Text("Dernière recherche · $submittedQuery", style = MaterialTheme.typography.labelLarge)
        }
        if (loading) NaxaLoadingRows(Modifier.fillMaxWidth(), label = "Recherche de médicaments")
        if(query.trim()==submittedQuery) error?.let { message ->
            if(ready && message!="Pour un code-barres, ouvrez le scanner.")
                RecoveryNotice(message,::search)
            else RecoveryNotice(message)
        }
        if (submittedQuery != null && query.trim()==submittedQuery && !loading && error == null && medicines.isEmpty()) {
            Text("Aucun résultat pour cette recherche.", Modifier.semantics { liveRegion=LiveRegionMode.Polite }, color = NaxaMuted)
        }
        if (medicines.isNotEmpty()) {
            val selected = medicines.firstOrNull { it.id == selectedId }
            val feedback=androidx.compose.ui.platform.LocalHapticFeedback.current
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val expanded = maxWidth >= 650.dp
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        medicines.forEach { medicine ->
                            Card(
                                onClick = {
                                    if(selectedId!=medicine.id) feedback.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                    selectedId = medicine.id
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = if (selectedId == medicine.id) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else NaxaCard)
                            ) {
                                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(medicine.name, style = MaterialTheme.typography.titleMedium)
                                    medicine.activeIngredient?.let { Text(it, color = NaxaMuted) }
                                }
                            }
                        }
                    }
                    if (expanded) {
                        androidx.activity.compose.BackHandler(selected!=null) { selectedId=null }
                        Column(Modifier.weight(.9f)) {
                            if (selected != null) {
                                MedicineCard(selected)
                                if (ops != null) selected.localProductId?.let { ProductInformation(ops,it) }
                                NativeProductOfferActions(selected, patientCart, onOpenCart, onSignIn, canSignIn, ops)
                            } else Text("Sélectionnez un médicament pour consulter sa fiche.", color = NaxaMuted)
                        }
                    }
                }
                if (!expanded && selected != null) {
                    ModalBottomSheet(onDismissRequest = { selectedId = null }) {
                        Column(
                            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                        ) {
                            MedicineCard(selected)
                            if (ops != null) selected.localProductId?.let { ProductInformation(ops,it) }
                                NativeProductOfferActions(selected, patientCart, onOpenCart, onSignIn, canSignIn, ops)
                            TextButton(onClick = { selectedId = null }) { Text("Fermer la fiche") }
                        }
                    }
                }
            }
            notice?.let { Text(it, color = NaxaMuted, style = MaterialTheme.typography.bodySmall) }
        }
    }
}

@Composable
internal fun CatalogueSearchAction(loading:Boolean,ready:Boolean,submit:()->Unit) {
    val motion=android.animation.ValueAnimator.areAnimatorsEnabled()
    val width by androidx.compose.animation.core.animateFloatAsState(
        if(loading) .42f else 1f,
        animationSpec=androidx.compose.animation.core.tween(if(motion) 210 else 0),
        label="Largeur de la recherche")
    Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center) {
        Button(onClick=submit,enabled=ready && !loading,
            modifier=Modifier.fillMaxWidth(width).heightIn(min=52.dp)) {
            androidx.compose.animation.AnimatedContent(loading,label="Recherche du médicament") { waiting ->
                if(waiting) CircularProgressIndicator(
                    Modifier.size(22.dp).semantics { stateDescription="Recherche en cours" },
                    color=NaxaGreen,strokeWidth=2.dp)
                else Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Search,null)
                    Text("Rechercher")
                }
            }
        }
    }
}

@Composable
private fun MedicineCard(medicine: NativeMedicine) {
    val availabilityLabel = when (medicine.availability) {
        "disponible" -> "Stock partenaire confirmé"
        "indisponible" -> "Aucun stock partenaire confirmé"
        else -> "Disponibilité non vérifiée"
    }
    val priceLabel = medicine.lowestPartnerPrice?.let {
        "À partir de " + NumberFormat.getIntegerInstance(Locale.forLanguageTag("fr-CM")).format(it) + " FCFA"
    }
    Card(
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
        colors = CardDefaults.cardColors(containerColor = NaxaCard),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(medicine.name, style = MaterialTheme.typography.titleLarge, color = NaxaInk)
            medicine.activeIngredient?.let {
                Spacer(Modifier.height(3.dp))
                Text("Substance : $it", color = NaxaMuted, fontSize = 12.sp)
            }
            medicine.form?.let {
                Spacer(Modifier.height(2.dp))
                Text("Forme : $it", color = NaxaMuted, fontSize = 12.sp)
            }
            medicine.definition?.let {
                Spacer(Modifier.height(7.dp))
                Text(it, color = NaxaMuted, fontSize = 13.sp)
            }
            Spacer(Modifier.height(10.dp))
            Text(availabilityLabel, color = if (medicine.availability == "disponible") NaxaGreen else NaxaOnAmber,
                fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            if (medicine.partnerPharmacyCount != null) {
                Text("${medicine.partnerPharmacyCount} pharmacie(s) partenaire(s)", color = NaxaMuted, fontSize = 12.sp)
            }
            if (priceLabel != null && medicine.availability == "disponible") {
                Spacer(Modifier.height(4.dp))
                Text(priceLabel, color = NaxaGreen, style = MaterialTheme.typography.headlineSmall)
            }
        }
    }
}



@Composable
private fun PharmaciesScreen(repository: PharmacyRepository) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pharmacies by remember { mutableStateOf<List<NearbyPharmacy>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var routeMessage by remember { mutableStateOf<String?>(null) }

    fun searchNearby() {
        loading = true
        searched = true
        error = null
        routeMessage = null
        scope.launch {
            try {
                val coordinates = repository.currentLocation()
                pharmacies = repository.nearby(coordinates)
                if (pharmacies.isEmpty()) {
                    routeMessage = "Aucune pharmacie partenaire géolocalisée n'est disponible dans ce secteur."
                }
            } catch (e: Exception) {
                pharmacies = emptyList()
                error = "Impossible de rechercher les pharmacies. Réessayez."
            } finally {
                loading = false
            }
        }
    }

    val locationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) searchNearby()
        else error = "La localisation est nécessaire pour rechercher les pharmacies proches."
    }

    Column(Modifier.fillMaxWidth()) {
        Text("Pharmacies proches", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = NaxaInk)
        Spacer(Modifier.height(6.dp))
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                if (fine || coarse) searchNearby()
                else locationPermission.launch(arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                ))
            },
            enabled = !loading,
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            if (loading) CircularProgressIndicator(Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
            else Text("Rechercher autour de moi")
        }
        if (error != null) {
            Spacer(Modifier.height(10.dp))
            Text(error!!, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
        }
        if (routeMessage != null) {
            Spacer(Modifier.height(10.dp))
            Text(routeMessage!!, color = NaxaMuted, fontSize = 12.sp)
        }
        if (searched && !loading && error == null && pharmacies.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text("${pharmacies.size} pharmacie(s) trouvée(s)", color = NaxaGreen, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        }
        pharmacies.forEach { pharmacy -> NearbyPharmacyCard(pharmacy) }
    }
}

@Composable
private fun NearbyPharmacyCard(pharmacy: NearbyPharmacy) {
    val distance = pharmacy.distanceRoadKm?.let { "${"%.1f".format(Locale.FRENCH, it)} km par la route" }
        ?: pharmacy.distanceStraightKm?.let { "${"%.1f".format(Locale.FRENCH, it)} km à vol d'oiseau" }
        ?: "Distance indisponible"
    Card(
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
        colors = CardDefaults.cardColors(containerColor = NaxaCard),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(pharmacy.name, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = NaxaInk)
            val place = listOfNotNull(pharmacy.district, pharmacy.city).joinToString(" · ")
            if (place.isNotBlank()) Text(place, color = NaxaMuted, fontSize = 12.sp)
            pharmacy.address?.let { Text(it, color = NaxaMuted, fontSize = 12.sp) }
            Spacer(Modifier.height(8.dp))
            Text(distance, color = NaxaGreen, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            pharmacy.travelMinutes?.let { Text("Environ $it min de trajet", color = NaxaMuted, fontSize = 12.sp) }
            pharmacy.openingHours?.let { Text("Horaires : $it", color = NaxaMuted, fontSize = 12.sp) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (pharmacy.onDuty) Text("De garde", color = NaxaOnAmber, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                if (pharmacy.deliveryAvailable) Text("Livraison proposée", color = NaxaGreen, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
internal fun NativeNotificationSettings(repository: FcmRegistrationRepository, user: String) {
    var active by remember(user) { mutableStateOf(repository.owner() == user) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) registerFcmToken(user, repository, scope, { busy = it }, { message = it; active = repository.owner() == user })
        else message = "Autorisation refusée. Activez les notifications NAXA dans les réglages Android."
    }

    Card(
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
        colors = CardDefaults.cardColors(containerColor = NaxaCard),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("Notifications Android", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = NaxaInk)
            Spacer(Modifier.height(5.dp))
            Text(
                "Recevez les alertes de votre compte NAXA sur cet appareil.",
                color = NaxaMuted, fontSize = 12.sp
            )
            Spacer(Modifier.height(10.dp))
            Button(
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    message = null
                    if (active) {
                        busy = true
                        scope.launch {
                            try { repository.unregisterCurrentDevice(); message = "Alertes désactivées." }
                            catch (_: Exception) { message = "Alertes coupées ici. Synchronisation indisponible." }
                            finally { active = repository.owner() == user; busy = false }
                        }
                    } else if (FirebaseApp.getApps(context).isEmpty()) {
                        message = "Le service de notifications n’est pas configuré pour cette version."
                    } else if (
                        Build.VERSION.SDK_INT >= 33 &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                            != PackageManager.PERMISSION_GRANTED
                    ) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        registerFcmToken(user, repository, scope, { busy = it }, { message = it; active = repository.owner() == user })
                    }
                }
            ) {
                if (busy) CircularProgressIndicator(Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                else Text(if (active) "Désactiver les notifications" else "Activer les notifications")
            }
            if (!repository.permitted()) {
                TextButton(onClick = {
                    context.startActivity(Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName))
                }) { Text("Réglages Android") }
            }
            if (message != null) {
                Spacer(Modifier.height(8.dp))
                Text(message!!, color = if (message!!.startsWith("Notifications activées")) NaxaGreen else MaterialTheme.colorScheme.error,
                    fontSize = 12.sp)
            }
        }
    }
}

private fun registerFcmToken(
    user: String,
    repository: FcmRegistrationRepository,
    scope: kotlinx.coroutines.CoroutineScope,
    setBusy: (Boolean) -> Unit,
    setMessage: (String) -> Unit
) {
    setBusy(true)
    FirebaseMessaging.getInstance().token
        .addOnSuccessListener { token ->
            scope.launch {
                try {
                    repository.register(token, user, explicit = true)
                    setMessage("Notifications activées sur cet appareil.")
                } catch (e: Exception) {
                    setMessage("Impossible d’activer les notifications. Réessayez.")
                } finally {
                    setBusy(false)
                }
            }
        }
        .addOnFailureListener { error ->
            setMessage("Impossible d’activer les notifications sur cet appareil.")
            setBusy(false)
        }
}

@Composable
private fun FeatureCard(title: String, description: String) {
    Card(Modifier.fillMaxWidth().padding(top = 10.dp), colors = CardDefaults.cardColors(containerColor = NaxaCard),
        shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = NaxaInk)
            Spacer(Modifier.height(5.dp))
            Text(description, color = NaxaMuted, fontSize = 13.sp)
        }
    }
}

@Composable
private fun UnsupportedNativeRoleScreen(
    role: String,
    deepLinkNotice: String?,
    onOpenNotifications: () -> Unit,
    onOpenBackup: (() -> Unit)?,
    onLogout: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text("Espace professionnel NAXA", fontSize = 25.sp, fontWeight = FontWeight.Bold, color = NaxaInk)
        Spacer(Modifier.height(12.dp))
        Text("Cet espace professionnel n’est pas disponible dans l’application.", color = NaxaMuted)
        deepLinkNotice?.let {
            Spacer(Modifier.height(10.dp))
            Text(it, color = NaxaOnAmber, fontSize = 13.sp)
        }
        Spacer(Modifier.height(10.dp))
        Text("Par sécurité, aucun écran Client ni aucune donnée d’un autre espace ne sont affichés. Vos autorisations restent contrôlées par le serveur NAXA.", color = NaxaMuted, fontSize = 13.sp)
        Spacer(Modifier.height(24.dp))
        OutlinedButton(onClick = onOpenNotifications, modifier = Modifier.fillMaxWidth()) {
            Text("Ouvrir les notifications")
        }
        if(onOpenBackup!=null){
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick=onOpenBackup,modifier=Modifier.fillMaxWidth()){
                Text("Sauvegarde Google Drive · Mon profil")
            }
        }
        Spacer(Modifier.height(8.dp))
        Button(onClick = onLogout, modifier = Modifier.fillMaxWidth().height(50.dp)) {
            Text("Se déconnecter")
        }
    }
}
