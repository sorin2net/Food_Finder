package com.denis.shaormafinder.viewModel

import kotlinx.coroutines.isActive
import android.Manifest
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.net.Uri
import android.os.Looper
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.Observer
import androidx.lifecycle.application
import androidx.lifecycle.viewModelScope
import coil.Coil
import coil.request.ImageRequest
import com.denis.shaormafinder.data.AppDatabase
import com.denis.shaormafinder.domain.BannerModel
import com.denis.shaormafinder.domain.CategoryModel
import com.denis.shaormafinder.domain.StoreModel
import com.denis.shaormafinder.domain.Cities
import androidx.compose.runtime.derivedStateOf
import com.denis.shaormafinder.repository.DashboardRepository
import com.denis.shaormafinder.repository.FavoritesManager
import com.denis.shaormafinder.utils.NetworkUtils
import com.denis.shaormafinder.repository.StoreRepository
import com.denis.shaormafinder.repository.UserManager
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.firebase.analytics.FirebaseAnalytics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class DashboardViewModel(application: Application) : AndroidViewModel(application) {
    private val recalculationMutex = Mutex()
    private val favoritesManager = FavoritesManager(application.applicationContext)
    private val userManager = UserManager(application.applicationContext)

    private val analytics = FirebaseAnalytics.getInstance(application.applicationContext)
    private var usageTimerJob: kotlinx.coroutines.Job? = null
    private val database = AppDatabase.getDatabase(application)
    private var isCheckingPermission = false
    val liveAllStores = mutableStateListOf<StoreModel>()
    private val storeRepository = StoreRepository(
        database.storeDao(),
        database.cacheMetadataDao(),
        application.getSharedPreferences("store_cache", Context.MODE_PRIVATE)
    )

    private val dashboardRepository = DashboardRepository(
        database.categoryDao(),
        database.bannerDao(),
        database.subCategoryDao()
    )

    private lateinit var localStoreObserver: Observer<List<StoreModel>>

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(locationResult: LocationResult) {

            for (location in locationResult.locations) {
                updateUserLocation(location)
            }
        }
    }

    fun startLocationUpdates() {
        val context = getApplication<Application>().applicationContext

        if (ActivityCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
            ActivityCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            return
        }

        val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)

        // Înainte: GPS la fiecare 2 secunde, fără prag de distanță (consum mare de baterie).
        // Acum: actualizare la ~15s și doar dacă utilizatorul s-a mutat cu cel puțin 15m.
        val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 15_000L).apply {
            setMinUpdateIntervalMillis(5_000L)
            setMinUpdateDistanceMeters(15f)
        }.build()

        try {
            fusedLocationClient.requestLocationUpdates(
                locationRequest,
                locationCallback,
                Looper.getMainLooper()
            )
        } catch (e: SecurityException) {
        }
    }

    fun stopLocationUpdates() {
        val context = getApplication<Application>().applicationContext
        val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)
        fusedLocationClient.removeLocationUpdates(locationCallback)
    }


    var selectedTab = mutableStateOf("Acasă")

    fun updateTab(newTab: String) {
        selectedTab.value = newTab
    }

    val favoriteStoreIds = mutableStateListOf<String>()
    val favoriteStores = mutableStateListOf<StoreModel>()
    val nearestStoresTop5 = mutableStateListOf<StoreModel>()
    val popularStores = mutableStateListOf<StoreModel>()
    val nearestStoresAllSorted = mutableStateListOf<StoreModel>()

    private val allStoresRaw = mutableListOf<StoreModel>()

    val isDataLoaded = mutableStateOf(false)

    // ---------- Filtru de oraș ----------
    private val cityPrefs = application.getSharedPreferences("city_prefs", Context.MODE_PRIVATE)

    /** Ce a ales utilizatorul: "Lângă mine" (implicit), "Toate orașele" sau un oraș anume. */
    var citySelection by mutableStateOf(Cities.decode(cityPrefs.getString("selection", null)))
        private set

    /** Lista de orașe din Firebase ("Cities"). Goală = aplicația folosește încă nodul vechi "Stores". */
    var cityIndex by mutableStateOf(storeRepository.cachedCityIndex())
        private set

    /** Orașul după care filtrăm efectiv (null = toate). */
    val activeCity: String? by derivedStateOf {
        val index = cityIndex
        val loc = currentUserLocation
        if (citySelection == Cities.Selection.NearMe && index.isNotEmpty()) {
            loc?.let { Cities.nearestCityInfo(index, it.latitude, it.longitude)?.name }
        } else {
            Cities.activeCity(citySelection, liveAllStores)
        }
    }

    /** Orașele disponibile + numărul de localuri (din lista de orașe, chiar dacă nu sunt încă descărcate). */
    val availableCities: List<Pair<String, Int>> by derivedStateOf {
        val index = cityIndex
        if (index.isNotEmpty()) index.map { it.name to it.count } else Cities.available(liveAllStores)
    }

    /** Localurile din orașul activ — folosite de categorii, liste și roată. */
    val cityStores: List<StoreModel> by derivedStateOf { Cities.filter(liveAllStores, activeCity) }

    fun selectCity(selection: Cities.Selection) {
        citySelection = selection
        cityPrefs.edit().putString("selection", Cities.encode(selection)).apply()
        // Orașul ales poate să nu fie încă pe telefon: îl descărcăm acum.
        refreshIfStale()
    }

    /** Orașul "Lângă mine" pentru care am cerut ultima dată datele (ca să descărcăm altul doar când se schimbă). */
    private var lastNearMeSlug: String? = null

    var isLocationPermissionGranted = mutableStateOf(false)

    var userName = mutableStateOf("Utilizatorule")
    var userImagePath = mutableStateOf<String?>(null)
    var currentUserLocation by mutableStateOf<Location?>(null)
        private set

    var userPoints = mutableStateOf(0)

    init {
        loadUserData()
        loadFavorites()

        viewModelScope.launch {
            checkLocalCache()
            delay(500)
            observeLocalDatabase()

            delay(500)
            startUsageTimer()

            refreshIfStale()
        }
    }

    fun addPoints(amount: Int) {
        userPoints.value += amount
        userManager.savePoints(userPoints.value)
    }

    fun removePoints(amount: Int) {
        userPoints.value = (userPoints.value - amount).coerceAtLeast(0)
        userManager.savePoints(userPoints.value)
    }

    fun startUsageTimer() {
        if (usageTimerJob?.isActive == true) return

        usageTimerJob = viewModelScope.launch(Dispatchers.IO) {
            while (isActive) {
                delay(60000)

                withContext(Dispatchers.Main) {
                    addPoints(1)
                    userManager.saveLastTimerTimestamp(System.currentTimeMillis())
                }
            }
        }
    }

    fun stopUsageTimer() {
        usageTimerJob?.cancel()
        usageTimerJob = null
        userManager.saveLastTimerTimestamp(System.currentTimeMillis())
    }

    fun onStoreOpenedOnMap() {
        addPoints(10)
    }

    fun checkLocationPermission() {
        if (isCheckingPermission) return
        isCheckingPermission = true

        val context = getApplication<Application>().applicationContext
        val fineLocation = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarseLocation = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val isGranted = fineLocation || coarseLocation

        if (isLocationPermissionGranted.value != isGranted) {
            viewModelScope.launch(Dispatchers.Main) {
                isLocationPermissionGranted.value = isGranted

                if (isGranted) {
                    fetchUserLocation()
                }
                isCheckingPermission = false
            }
        } else {
            isCheckingPermission = false
        }
    }

    private fun checkLocalCache() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val cachedStores = database.storeDao().getAllStoresSync()
                val cachedCategories = database.categoryDao().getAllCategoriesSync()
                val cachedBanners = database.bannerDao().getAllBannersSync()

                withContext(Dispatchers.Main) {
                    if (cachedStores.isNotEmpty()) {
                        allStoresRaw.clear()
                        allStoresRaw.addAll(cachedStores)

                        if (currentUserLocation != null) {
                            recalculateDistances()
                        } else {
                            processData()
                        }
                    }
                    isDataLoaded.value = true
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    isDataLoaded.value = true
                }
            }
        }
    }

    private fun observeLocalDatabase() {
        localStoreObserver = Observer { stores ->
            if (stores != null) {
                viewModelScope.launch(Dispatchers.Default) {
                    synchronized(allStoresRaw) {
                        allStoresRaw.clear()
                        allStoresRaw.addAll(stores)
                    }

                    if (currentUserLocation != null) {
                        recalculateDistances()
                    } else {
                        processData()
                    }

                    isDataLoaded.value = true
                }
            }
        }
        storeRepository.allStores.observeForever(localStoreObserver)
    }

    private val refreshInProgress = java.util.concurrent.atomic.AtomicBoolean(false)
    @Volatile private var refreshPending = false

    private fun hasLocationPermission(): Boolean {
        val context = getApplication<Application>().applicationContext
        return ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Actualizare automată: apelată la pornire și la fiecare revenire în aplicație.
     * Descarcă din Firebase doar dacă datele de pe telefon au peste 6 ore sau lipsesc,
     * așa că nu există apeluri inutile și nici nevoie de un buton manual.
     * Din v1.2 se descarcă doar orașul activ ("Toate orașele" le descarcă pe toate).
     */
    fun refreshIfStale() {
        if (!NetworkUtils.isOnline(getApplication())) {
            isDataLoaded.value = true
            return
        }
        if (!refreshInProgress.compareAndSet(false, true)) {
            refreshPending = true
            return
        }
        refreshPending = false

        val selection = citySelection
        val location = currentUserLocation
        val permission = hasLocationPermission()

        viewModelScope.launch {
            try {
                val index = withContext(Dispatchers.IO) { storeRepository.loadCityIndex() }
                cityIndex = index
                withContext(Dispatchers.IO) {
                    val storesUpdated = if (index.isEmpty()) {
                        storeRepository.refreshStores()
                    } else {
                        val slugs = Cities.slugsToLoad(selection, index, location?.latitude, location?.longitude, permission)
                        if (selection == Cities.Selection.NearMe && location != null) {
                            lastNearMeSlug = nearMeKey(index, location)
                        }
                        if (slugs == null) false else storeRepository.refreshCities(slugs, index)
                    }
                    dashboardRepository.refreshMetadata(force = storesUpdated)
                }
            } catch (e: Exception) {
                com.google.firebase.crashlytics.FirebaseCrashlytics.getInstance().recordException(e)
            } finally {
                refreshInProgress.set(false)
                isDataLoaded.value = true
                if (refreshPending) refreshIfStale()
            }
        }
    }

    /** La "Lângă mine": dacă utilizatorul a ajuns în alt oraș (sau abia am aflat unde e), îl descărcăm. */
    private fun onLocationForCity(location: Location) {
        if (citySelection != Cities.Selection.NearMe) return
        val index = cityIndex
        if (index.isEmpty()) return
        if (nearMeKey(index, location) != lastNearMeSlug) refreshIfStale()
    }

    /** Slug-ul orașului apropiat sau "*" când utilizatorul e departe de toate (se descarcă toate). */
    private fun nearMeKey(index: List<Cities.CityInfo>, location: Location): String =
        Cities.nearestCityInfo(index, location.latitude, location.longitude)?.slug ?: "*"

    fun fetchUserLocation() {
        val context = getApplication<Application>().applicationContext
        val hasFine = ActivityCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ActivityCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

        if (hasFine || hasCoarse) {
            try {
                val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)
                fusedLocationClient.lastLocation
                    .addOnSuccessListener { location ->
                        if (location != null) {
                            updateUserLocation(location)
                        } else {
                            // lastLocation e null după repornirea telefonului: cerem o poziție proaspătă.
                            fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                                .addOnSuccessListener { fresh -> fresh?.let { updateUserLocation(it) } }
                        }
                    }
            } catch (e: SecurityException) { }
        }
    }

    private var lastCalculationLocation: Location? = null
    var lastCalculationTimestamp by mutableStateOf(0L)
        //private set

    fun updateUserLocation(location: Location) {
        val distanceMoved = lastCalculationLocation?.distanceTo(location) ?: Float.MAX_VALUE
        val timeSinceLastCalc = System.currentTimeMillis() - lastCalculationTimestamp

        val shouldRecalculate = distanceMoved >= 15f || timeSinceLastCalc > 30_000L

        if (!shouldRecalculate) return

        currentUserLocation = location
        lastCalculationLocation = location
        onLocationForCity(location)

        viewModelScope.launch(Dispatchers.Default) {
            recalculateDistances()
        }
    }

    private suspend fun recalculateDistances() {
        recalculationMutex.withLock {
            withContext(Dispatchers.Default) {
                val storesCopy = synchronized(allStoresRaw) { allStoresRaw.toList() }

                if (storesCopy.isEmpty()) return@withContext

                val userLoc = currentUserLocation
                val finalSortedList: List<StoreModel>

                if (userLoc != null) {
                    val results = FloatArray(1)
                    val updatedStores = storesCopy.map { originalStore ->
                        android.location.Location.distanceBetween(
                            userLoc.latitude, userLoc.longitude,
                            originalStore.Latitude, originalStore.Longitude,
                            results
                        )
                        originalStore.copy().apply {
                            distanceToUser = results[0]
                        }
                    }
                    finalSortedList = updatedStores.sortedBy {
                        if (it.distanceToUser < 0) Float.MAX_VALUE else it.distanceToUser
                    }

                    synchronized(allStoresRaw) {
                        allStoresRaw.clear()
                        allStoresRaw.addAll(updatedStores)
                    }
                } else {
                    finalSortedList = storesCopy
                }

                withContext(Dispatchers.Main) {
                    liveAllStores.clear()
                    liveAllStores.addAll(finalSortedList)

                    nearestStoresTop5.clear()
                    nearestStoresTop5.addAll(finalSortedList.take(5))

                    nearestStoresAllSorted.clear()
                    nearestStoresAllSorted.addAll(finalSortedList)

                    popularStores.clear()
                    popularStores.addAll(finalSortedList.filter { it.IsPopular })

                    favoriteStores.clear()
                    favoriteStores.addAll(finalSortedList.filter { isFavorite(it) })

                    lastCalculationTimestamp = System.currentTimeMillis()
                }
            }
        }
    }

    private fun processData() {
        viewModelScope.launch(Dispatchers.Default) {
            recalculateDistances()
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopUsageTimer()
        stopLocationUpdates()
        if (::localStoreObserver.isInitialized) {
            storeRepository.allStores.removeObserver(localStoreObserver)
        }
    }

    fun logViewStore(store: StoreModel) {
        val bundle = android.os.Bundle()
        bundle.putString(FirebaseAnalytics.Param.ITEM_ID, store.getUniqueId())
        bundle.putString(FirebaseAnalytics.Param.ITEM_NAME, store.Title)
        bundle.putString(FirebaseAnalytics.Param.CONTENT_TYPE, "store")
        val categoriesText = store.CategoryIds.joinToString(separator = ", ")
        bundle.putString("store_category", categoriesText)
        analytics.logEvent(FirebaseAnalytics.Event.SELECT_CONTENT, bundle)
    }

    fun getGlobalStoreList(): List<StoreModel> {
        return synchronized(allStoresRaw) {
            allStoresRaw.toList()
        }
    }

    private fun loadUserData() {
        userName.value = userManager.getName()
        userImagePath.value = userManager.getImagePath()
        userPoints.value = userManager.getPoints()
    }

    fun updateUserName(newName: String) {
        val clean = newName.trim().take(20)
        if (clean.isBlank() || clean == userName.value) return
        userName.value = clean
        userManager.saveName(clean)
        Toast.makeText(getApplication(), "Nume actualizat!", Toast.LENGTH_SHORT).show()
    }

    fun updateUserImage(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val internalPath = userManager.copyImageToInternalStorage(uri)
            withContext(Dispatchers.Main) {
                if (internalPath != null) {
                    userImagePath.value = internalPath
                    userManager.saveImagePath(internalPath)
                    Toast.makeText(getApplication(), "Poză actualizată!", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(getApplication(), "Nu am putut încărca poza. Încearcă alta.", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun loadFavorites() {
        favoriteStoreIds.clear()
        favoriteStoreIds.addAll(favoritesManager.getFavorites())
    }

    fun isFavorite(store: StoreModel): Boolean = favoriteStoreIds.contains(store.getUniqueId())

    fun toggleFavorite(store: StoreModel) {
        val uniqueKey = store.getUniqueId()
        if (favoriteStoreIds.contains(uniqueKey)) {
            favoritesManager.removeFavorite(uniqueKey)
            favoriteStoreIds.remove(uniqueKey)
            removePoints(10)
        } else {
            favoritesManager.addFavorite(uniqueKey)
            favoriteStoreIds.add(uniqueKey)
            addPoints(10)
        }
        processData()
    }

    fun loadCategory(): LiveData<List<CategoryModel>> = dashboardRepository.allCategories
    fun loadBanner(): LiveData<List<BannerModel>> = dashboardRepository.allBanners

    fun getUserRank(): String {
        val points = userPoints.value
        return when {
            points < 100 -> "La Dietă"
            points in 100..199 -> "Ciugulitor"
            points in 200..349 -> "Pofticios"
            points in 350..499 -> "Mâncăcios"
            points in 500..749 -> "Gurmand"
            points in 750..999 -> "Devorator"
            else -> "Sultan"
        }
    }

    fun getRankProgress(): Float {
        val points = userPoints.value
        val (start, end) = when {
            points < 100 -> 0 to 100
            points in 100..199 -> 100 to 200
            points in 200..349 -> 200 to 350
            points in 350..499 -> 350 to 500
            points in 500..749 -> 500 to 750
            points in 750..999 -> 750 to 1000
            else -> return 1.0f
        }
        return ((points - start).toFloat() / (end - start)).coerceIn(0f, 1f)
    }
}