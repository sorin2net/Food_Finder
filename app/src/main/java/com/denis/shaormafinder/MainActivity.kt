package com.denis.shaormafinder

import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Parcelable
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.denis.shaormafinder.domain.StoreModel
import com.denis.shaormafinder.screens.dashboard.DashboardScreen
import com.denis.shaormafinder.screens.map.MapScreen
import com.denis.shaormafinder.screens.random.RandomRecommenderScreen
import com.denis.shaormafinder.screens.results.AllStoresScreen
import com.denis.shaormafinder.screens.results.ResultList
import com.denis.shaormafinder.viewModel.DashboardViewModel
import com.denis.shaormafinder.utils.PlayEngagement
import com.denis.shaormafinder.utils.InterstitialAds
import androidx.activity.result.IntentSenderRequest
import kotlinx.parcelize.Parcelize

class MainActivity : ComponentActivity() {

    private val dashboardViewModel: DashboardViewModel by viewModels()
    // Rezultatul ferestrei de update din Play nu ne interesează (dacă refuză, întrebăm peste 3 zile).
    private val updateLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            PlayEngagement.checkForUpdate(this, updateLauncher)
        }
        // Reclamele din timpul folosirii: doar dacă utilizatorul le-a pornit din Profil.
        InterstitialAds.warmUp(this)
        // Aplicația are temă închisă: forțăm iconițe deschise pe barele de sistem,
        // indiferent de tema telefonului (altfel pe tema light iconițele devin invizibile).
        val barColor = android.graphics.Color.parseColor("#212121")
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(barColor)
        )

        val locationPermissionRequest = registerForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { permissions ->
            val fineLocation = permissions.getOrDefault(Manifest.permission.ACCESS_FINE_LOCATION, false)
            val coarseLocation = permissions.getOrDefault(Manifest.permission.ACCESS_COARSE_LOCATION, false)

            if (fineLocation || coarseLocation) {
                dashboardViewModel.fetchUserLocation()
                dashboardViewModel.checkLocationPermission()
                dashboardViewModel.startLocationUpdates()
            } else {
                dashboardViewModel.checkLocationPermission()
            }
        }

        val hasFineLocation = ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarseLocation = ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

        if (hasFineLocation || hasCoarseLocation) {
            dashboardViewModel.fetchUserLocation()
            dashboardViewModel.startLocationUpdates()
        } else {
            locationPermissionRequest.launch(arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ))
        }

        setContent {
            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_RESUME -> {
                            PlayEngagement.maybeAskForReview(this@MainActivity)
                            dashboardViewModel.refreshIfStale()
                            dashboardViewModel.startUsageTimer()
                            dashboardViewModel.checkLocationPermission()

                            val context = this@MainActivity
                            val hasFine = ActivityCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                            val hasCoarse = ActivityCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                            if (hasFine || hasCoarse) {
                                dashboardViewModel.startLocationUpdates()
                            }
                        }
                        Lifecycle.Event.ON_PAUSE -> {
                            dashboardViewModel.stopUsageTimer()
                            dashboardViewModel.stopLocationUpdates()
                        }
                        Lifecycle.Event.ON_STOP -> {
                            PlayEngagement.installDownloadedUpdateIfAny(applicationContext)
                        }
                        else -> {}
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                }
            }

            MainApp(
                dashboardViewModel = dashboardViewModel,
                onLeftStore = { InterstitialAds.onNaturalBreak(this@MainActivity) }
            )
        }
    }
}

@Parcelize
sealed class Screen : Parcelable {
    @Parcelize
    object Dashboard : Screen()

    @Parcelize
    data class Results(val id: String, val title: String) : Screen()

    @Parcelize
    data class Map(
        val storeFirebaseKey: String,
        val storeTitle: String,
        val latitude: Double,
        val longitude: Double
    ) : Screen()

    @Parcelize
    data class ViewAll(
        val id: String,
        val mode: String,
        val sort: String = "DISTANCE",
        val filter: com.denis.shaormafinder.domain.StoreFilter = com.denis.shaormafinder.domain.StoreFilter(id)
    ) : Screen()

    @Parcelize
    data class Detail(
        val storeFirebaseKey: String,
        val storeTitle: String,
        val latitude: Double,
        val longitude: Double
    ) : Screen()

    @Parcelize
    object RandomRecommender : Screen()

    /** Rapoartele utilizatorilor (doar admin). */
    @Parcelize
    object Reports : Screen()
}

val BackStackSaver = listSaver<SnapshotStateList<Screen>, Screen>(
    save = { stateList ->
        stateList.toList()
    },
    restore = { savedList ->
        SnapshotStateList<Screen>().apply {
            addAll(savedList)
        }
    }
)

@Composable
fun MainApp(dashboardViewModel: DashboardViewModel, onLeftStore: () -> Unit = {}) {
    val backStack = rememberSaveable(
        saver = BackStackSaver
    ) {
        SnapshotStateList<Screen>().apply {
            add(Screen.Dashboard)
        }
    }

    val currentScreen = backStack.lastOrNull() ?: Screen.Dashboard

    // Fiecare ecran din stivă își păstrează starea (filtre, căutare, sortare) cât timp e în stivă,
    // ca la întoarcerea din „Vezi toate” sau de pe hartă să găsești totul cum l-ai lăsat.
    val stateHolder = rememberSaveableStateHolder()
    fun keyFor(index: Int, screen: Screen) = "$index:$screen"

    fun popBackStack() {
        if (backStack.size > 1) {
            val index = backStack.lastIndex
            val left = backStack.removeAt(index)
            stateHolder.removeState(keyFor(index, left))
            // Ieșirea de pe un local e o pauză naturală: singurul loc unde poate apărea o reclamă.
            if (left is Screen.Detail) onLeftStore()
        }
    }

    BackHandler(enabled = backStack.size > 1) {
        popBackStack()
    }

    // Apăsarea pe un local deschide ecranul lui de detalii; harta mare se deschide de acolo.
    val navigateToStore: (StoreModel) -> Unit = { store ->
        dashboardViewModel.onStoreOpenedOnMap(store)
        backStack.add(
            Screen.Detail(
                storeFirebaseKey = store.firebaseKey,
                storeTitle = store.Title,
                latitude = store.Latitude,
                longitude = store.Longitude
            )
        )
    }

    val openMapFor: (StoreModel) -> Unit = { store ->
        backStack.add(
            Screen.Map(
                storeFirebaseKey = store.firebaseKey,
                storeTitle = store.Title,
                latitude = store.Latitude,
                longitude = store.Longitude
            )
        )
    }

    stateHolder.SaveableStateProvider(keyFor(backStack.lastIndex, currentScreen)) {
    when (val screen = currentScreen) {
        Screen.Dashboard -> {
            DashboardScreen(
                onCategoryClick = { id, title ->
                    backStack.add(Screen.Results(id, title))
                },
                onStoreClick = navigateToStore,
                onBannerClick = {
                    backStack.add(Screen.RandomRecommender)
                },
                viewModel = dashboardViewModel,
                onOpenReports = { backStack.add(Screen.Reports) }
            )
        }

        Screen.RandomRecommender -> {
            RandomRecommenderScreen(
                allStores = dashboardViewModel.cityStores,
                viewModel = dashboardViewModel,
                onBackClick = { popBackStack() },
                onStoreClick = navigateToStore
            )
        }

        is Screen.Results -> {

            ResultList(
                id = screen.id,
                title = screen.title,
                onBackClick = { popBackStack() },
                onStoreClick = navigateToStore,
                onSeeAllClick = { mode, sort, filter ->
                    backStack.add(Screen.ViewAll(screen.id, mode, sort, filter))
                },
                isStoreFavorite = { store -> dashboardViewModel.isFavorite(store) },
                onFavoriteToggle = { store -> dashboardViewModel.toggleFavorite(store) },
                allGlobalStores = dashboardViewModel.cityStores,
                userLocation = dashboardViewModel.currentUserLocation,
                lastUpdateTick = dashboardViewModel.lastCalculationTimestamp
            )
        }

        is Screen.ViewAll -> {
            val updateTick = dashboardViewModel.lastCalculationTimestamp
            val cityStores = dashboardViewModel.cityStores
            val sort = com.denis.shaormafinder.domain.StoreSort.fromName(screen.sort)
            // Aceleași filtre ca în ecranul categoriei (Deschise acum, subcategorie, căutare).
            val liveFilteredList by remember(screen.mode, screen.id, screen.sort, screen.filter, cityStores, updateTick) {
                derivedStateOf {
                    val filtered = screen.filter.apply(cityStores, sort)
                    when (screen.mode) {
                        "popular" -> filtered.filter { it.IsPopular }
                        "nearest", "nearest_all" -> filtered
                        else -> emptyList()
                    }
                }
            }

            AllStoresScreen(
                categoryId = screen.id,
                mode = screen.mode,
                onBackClick = { popBackStack() },
                onStoreClick = navigateToStore,
                isStoreFavorite = { store -> dashboardViewModel.isFavorite(store) },
                onFavoriteToggle = { store -> dashboardViewModel.toggleFavorite(store) },
                preLoadedList = liveFilteredList,
                openNowOnly = screen.filter.openNowOnly,
                userLocation = dashboardViewModel.currentUserLocation,
                isDataLoaded = dashboardViewModel.isDataLoaded.value,
                sort = sort
            )
        }

        is Screen.Detail -> {
            val liveStore = dashboardViewModel.liveAllStores
                .firstOrNull { it.firebaseKey == screen.storeFirebaseKey }
            if (liveStore != null) {
                com.denis.shaormafinder.screens.detail.StoreDetailScreen(
                    store = liveStore,
                    isFavorite = dashboardViewModel.isFavorite(liveStore),
                    onFavoriteClick = { dashboardViewModel.toggleFavorite(liveStore) },
                    onOpenMap = { openMapFor(liveStore) },
                    onBackClick = { popBackStack() },
                    myXp = dashboardViewModel.userPoints.value,
                    signIn = { dashboardViewModel.signInWithGoogle(it) },
                    isAdmin = dashboardViewModel.isAdmin,
                    blockedUsers = dashboardViewModel.blockedUsers,
                    onBlockUser = { dashboardViewModel.blockUser(it) },
                    onFirstReview = { dashboardViewModel.onFirstReview(it) }
                )
            } else {
                // Datele încă nu s-au încărcat (ex: după repornirea aplicației): arătăm măcar harta.
                MapScreen(
                    store = StoreModel(
                        firebaseKey = screen.storeFirebaseKey,
                        Title = screen.storeTitle,
                        Latitude = screen.latitude,
                        Longitude = screen.longitude
                    ),
                    currentUserLocation = dashboardViewModel.currentUserLocation,
                    onBackClick = { popBackStack() }
                )
            }
        }

        Screen.Reports -> {
            com.denis.shaormafinder.screens.moderation.ReportsScreen(
                findStore = { city, key ->
                    dashboardViewModel.liveAllStores.firstOrNull { it.CityKey == city && it.firebaseKey == key }
                },
                onOpenStore = navigateToStore,
                onBackClick = { popBackStack() }
            )
        }

        is Screen.Map -> {
            val liveStore = dashboardViewModel.liveAllStores
                .firstOrNull { it.firebaseKey == screen.storeFirebaseKey }
            val currentLocation = dashboardViewModel.currentUserLocation
            if (liveStore != null) {
                MapScreen(
                    store = liveStore,
                    currentUserLocation = currentLocation,
                    isFavorite = dashboardViewModel.isFavorite(liveStore),
                    onFavoriteClick = { dashboardViewModel.toggleFavorite(liveStore) },
                    onBackClick = { popBackStack() }
                )
            } else {
                val tempStore = StoreModel(
                    firebaseKey = screen.storeFirebaseKey,
                    Title = screen.storeTitle,
                    Latitude = screen.latitude,
                    Longitude = screen.longitude
                )
                MapScreen(
                    store = tempStore,
                    currentUserLocation = currentLocation,
                    isFavorite = false,
                    onFavoriteClick = {},
                    onBackClick = { popBackStack() }
                )
            }
        }
    }
    }
}