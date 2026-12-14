package com.denis.shaormafinder.viewModel

import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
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

/** Categoriile, bannerele și subcategoriile se descarcă cel mult o dată la 12 ore. */
private const val METADATA_EVERY_MS = 12 * 3_600_000L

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

    // Utilizatorii blocați de tine: recenziile și răspunsurile lor nu mai apar pe telefonul acesta.
    private val blockedPrefs = application.getSharedPreferences("blocked_users", Context.MODE_PRIVATE)
    var blockedUsers by mutableStateOf(blockedPrefs.getStringSet("uids", null)?.toSet() ?: emptySet())
        private set

    fun blockUser(uid: String) {
        blockedUsers = blockedUsers + uid
        blockedPrefs.edit().putStringSet("uids", blockedUsers).apply()
    }

    fun unblockAllUsers() {
        blockedUsers = emptySet()
        blockedPrefs.edit().remove("uids").apply()
    }

    /** Contul conectat e admin (admins/{uid} = true, pus doar din consolă)? */
    var isAdmin by mutableStateOf(false)
        private set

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

    /**
     * "Lângă mine" fără acces la locație: nu descărcăm nimic, utilizatorul trebuie să aleagă orașul.
     * Butonul de oraș de pe ecranul principal se evidențiază.
     */
    val needsCityChoice: Boolean by derivedStateOf {
        citySelection == Cities.Selection.NearMe && cityIndex.isNotEmpty() &&
            currentUserLocation == null && !isLocationPermissionGranted.value
    }

    /**
     * Roata folosește distanța doar dacă utilizatorul e chiar în orașul afișat.
     * Dacă e în Iași și alege Cluj, roata alege din tot Clujul, nu doar din marginea apropiată de Iași.
     */
    val wheelUsesDistance: Boolean by derivedStateOf {
        val loc = currentUserLocation ?: return@derivedStateOf false
        val city = activeCity ?: return@derivedStateOf true
        val index = cityIndex
        if (index.isEmpty()) return@derivedStateOf true
        Cities.cityOfUser(index, loc.latitude, loc.longitude)?.name.equals(city, ignoreCase = true)
    }

    /**
     * Orașul din profil și din clasament: unde e utilizatorul, nu orașul răsfoit (vezi Cities.profileCity).
     */
    val profileCity: String? by derivedStateOf {
        val loc = currentUserLocation
        Cities.profileCity(citySelection, cityIndex, loc?.latitude, loc?.longitude)
    }

    fun selectCity(selection: Cities.Selection) {
        citySelection = selection
        cityPrefs.edit().putString("selection", Cities.encode(selection)).apply()
        // Orașul ales poate să nu fie încă pe telefon: îl descărcăm acum.
        refreshIfStale()
    }

    /** Orașul "Lângă mine" pentru care am cerut ultima dată datele (ca să descărcăm altul doar când se schimbă). */
    private var lastNearMeSlug: String? = null

    var isLocationPermissionGranted = mutableStateOf(hasLocationPermission())

    var userName = mutableStateOf("Utilizatorule")
    var userImagePath = mutableStateOf<String?>(null)
    var currentUserLocation by mutableStateOf<Location?>(null)
        private set

    var userPoints = mutableStateOf(0)

    // O singură sincronizare odată: la schimbarea contului, două în paralel ar număra greșit XP-ul.
    // Declarat înainte de init, care pornește deja o sincronizare.
    private val syncLock = kotlinx.coroutines.sync.Mutex()

    init {
        loadUserData()
        loadFavorites()
        award(com.denis.shaormafinder.domain.Xp.Source.DAILY_VISIT)
        // Cu cont: la pornire aducem XP-ul din cont (dacă e mai mare) și trimitem profilul.
        syncCloudProfile(force = true)
        // XP-ul câștigat fără internet pleacă online imediat ce revine rețeaua.
        viewModelScope.launch {
            com.denis.shaormafinder.utils.NetworkReconnects.count(getApplication()).collect { n ->
                if (n > 0) syncCloudProfile(force = true)
            }
        }
        // Dacă verificarea de admin a picat fără internet, o refacem când revine rețeaua.
        viewModelScope.launch {
            com.denis.shaormafinder.utils.NetworkReconnects.count(getApplication()).collect { n ->
                if (n > 0 && !isAdmin) {
                    kotlinx.coroutines.delay(5_000)
                    val uid = com.denis.shaormafinder.auth.AccountManager.user.value?.uid ?: return@collect
                    val admin = com.denis.shaormafinder.auth.ReviewsRepository.isAdmin(uid)
                    if (com.denis.shaormafinder.auth.AccountManager.user.value?.uid == uid) isAdmin = admin
                }
            }
        }
        // Adminul vede butoanele de moderare și rapoartele; se verifică la fiecare schimbare de cont.
        viewModelScope.launch {
            com.denis.shaormafinder.auth.AccountManager.user.collect { u ->
                isAdmin = u?.let { com.denis.shaormafinder.auth.ReviewsRepository.isAdmin(it.uid) } ?: false
            }
        }
        // Orașul profilului (unde ești, nu ce răsfoiești): îl trimitem în profil când se schimbă.
        viewModelScope.launch {
            androidx.compose.runtime.snapshotFlow { profileCity }
                .filterNotNull()
                .distinctUntilChanged()
                .collect { syncCloudProfile(force = true) }
        }

        viewModelScope.launch {
            checkLocalCache()
            delay(500)
            observeLocalDatabase()

            delay(500)
            startUsageTimer()

            refreshIfStale()
        }
        watchNetwork()
    }

    /** Când revine internetul, descărcăm orașul ales (dacă lipsește sau e vechi). */
    private val networkCallback = object : android.net.ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: android.net.Network) {
            viewModelScope.launch(Dispatchers.Main) { refreshIfStale() }
        }
    }

    private fun watchNetwork() {
        runCatching {
            val cm = getApplication<Application>().getSystemService(android.net.ConnectivityManager::class.java)
            cm?.registerDefaultNetworkCallback(networkCallback)
        }
    }

    private fun addPoints(amount: Int) {
        if (amount <= 0) return
        userPoints.value += amount
        userManager.savePoints(userPoints.value)
        syncCloudProfile()
    }

    /**
     * Cu cont: XP-ul, numele și orașul merg și online (cel mult o scriere pe minut).
     * Dacă în cont e mai mult XP decât pe telefon (ex: după reinstalare), îl recuperăm.
     */
    fun syncCloudProfile(force: Boolean = false) {
        viewModelScope.launch { syncCloudProfileNow(force) }
    }

    private suspend fun syncCloudProfileNow(force: Boolean) = syncLock.withLock {
        val start = userPoints.value
        val (owner, ownerXp) = userManager.getXpOwner()
        val synced = com.denis.shaormafinder.auth.CloudProfile.sync(start, userName.value, profileCity, force, owner, ownerXp)
            ?: return@withLock
        // XP câștigat cât a durat sincronizarea se adaugă peste; la schimbarea contului XP-ul poate și scădea.
        val now = synced.xp + (userPoints.value - start)
        if (now != userPoints.value) {
            userPoints.value = now
            userManager.savePoints(now)
        }
        userManager.saveXpOwner(synced.uid, now)
    }

    /** Contul a fost șters: XP-ul de pe telefon rămâne și trece la următorul cont cu care te conectezi. */
    fun onAccountDeleted() = userManager.clearXpOwner()

    /**
     * Ai scris prima ta recenzie la acest local (nu și o modificare): XP, o singură dată pe local.
     * Întoarce câte puncte s-au dat (0 dacă localul a mai dat sau s-a atins limita zilei).
     */
    fun onFirstReview(storePath: String): Int {
        // Ținut pe cont: alt cont de pe același telefon primește XP pentru prima lui recenzie la același local.
        val uid = com.denis.shaormafinder.auth.AccountManager.user.value?.uid ?: return 0
        return award(com.denis.shaormafinder.domain.Xp.Source.REVIEW_WRITTEN, "$uid:$storePath")
    }

    /**
     * Conectarea cu Google, din Profil sau din recenzii. Numele implicit e înlocuit cu numele contului Google
     * (un nume ales rămâne), apoi profilul online e scris imediat: recenziile copiază numele și XP-ul din el.
     */
    suspend fun signInWithGoogle(activity: android.app.Activity): com.denis.shaormafinder.auth.AccountManager.Result {
        val result = com.denis.shaormafinder.auth.AccountManager.signIn(activity)
        if (result is com.denis.shaormafinder.auth.AccountManager.Result.Success) {
            val googleName = result.user.displayName.orEmpty().trim()
            if (userName.value == "Utilizatorule" && googleName.isNotEmpty()) updateUserName(googleName)
            syncCloudProfileNow(force = true)
        }
        return result
    }

    private fun today(): String =
        java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())

    /** Acordă XP după regulile din Xp (limite pe zi). Întoarce câte puncte s-au dat. */
    private fun award(source: com.denis.shaormafinder.domain.Xp.Source, id: String? = null): Int {
        val favorites = favoriteStoreIds.toSet()
        val grant = com.denis.shaormafinder.domain.Xp.grant(
            userManager.getXpDay(), source, today(), id,
            everFavorited = if (source == com.denis.shaormafinder.domain.Xp.Source.FAVORITE_ADDED) userManager.getFavoritedForXp(favorites - (id ?: "")) else emptySet(),
            everReviewed = if (source == com.denis.shaormafinder.domain.Xp.Source.REVIEW_WRITTEN) userManager.getReviewedForXp() else emptySet()
        )
        userManager.saveXpDay(grant.day)
        if (grant.points > 0 && source == com.denis.shaormafinder.domain.Xp.Source.REVIEW_WRITTEN && id != null) {
            userManager.addReviewedForXp(id)
        }
        if (grant.points > 0 && source == com.denis.shaormafinder.domain.Xp.Source.FAVORITE_ADDED && id != null) {
            userManager.addFavoritedForXp(id, favorites)
        }
        addPoints(grant.points)
        return grant.points
    }

    /** Câte reclame mai dau XP azi. */
    fun adsLeftToday(): Int = com.denis.shaormafinder.domain.Xp.adsLeftToday(userManager.getXpDay(), today())

    /** Reclama a fost văzută până la capăt: XP (în limita zilei). */
    fun onAdRewarded(): Int = award(com.denis.shaormafinder.domain.Xp.Source.REWARDED_AD)

    fun onWheelSpun() {
        award(com.denis.shaormafinder.domain.Xp.Source.WHEEL_SPIN)
    }

    fun startUsageTimer() {
        if (usageTimerJob?.isActive == true) return

        usageTimerJob = viewModelScope.launch(Dispatchers.IO) {
            while (isActive) {
                delay(60000)

                withContext(Dispatchers.Main) {
                    award(com.denis.shaormafinder.domain.Xp.Source.TIME_IN_APP)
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

    fun onStoreOpenedOnMap(store: StoreModel) {
        award(com.denis.shaormafinder.domain.Xp.Source.STORE_OPENED, store.getUniqueId())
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
     * Descarcă din Firebase doar dacă datele de pe telefon au peste 12 ore sau lipsesc,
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

        var selection = citySelection
        val location = currentUserLocation
        val permission = hasLocationPermission()

        viewModelScope.launch {
            try {
                val index = withContext(Dispatchers.IO) { storeRepository.loadCityIndex() }
                cityIndex = index
                // Orașul salvat nu mai există în listă (scos sau redenumit): revenim la "Lângă mine".
                val chosen = selection
                if (chosen is Cities.Selection.Specific && index.isNotEmpty() && Cities.findByName(index, chosen.name) == null) {
                    selection = Cities.Selection.NearMe
                    citySelection = selection
                    cityPrefs.edit().putString("selection", Cities.encode(selection)).apply()
                }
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
                    // Categoriile și bannerele se schimbă rar: cel mult o dată la 12 ore, nu la fiecare oraș nou.
                    val now = System.currentTimeMillis()
                    val metaDue = now - cityPrefs.getLong("metadata_at", 0L) > METADATA_EVERY_MS
                    dashboardRepository.refreshMetadata(force = storesUpdated && metaDue)
                    if (storesUpdated && metaDue) cityPrefs.edit().putLong("metadata_at", now).apply()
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

                    migrateMovedFavorites(finalSortedList)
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

    /** Favoritele unui local mutat în alt oraș (ex: bucuresti_x devenit ilfov_x) trec pe cheia nouă. */
    private fun migrateMovedFavorites(stores: List<StoreModel>) {
        val moved = com.denis.shaormafinder.domain.FavoriteKeys.movedKeys(
            favoriteStoreIds.toSet(), stores.map { it.getUniqueId() }
        )
        for ((old, new) in moved) {
            favoritesManager.removeFavorite(old)
            favoritesManager.addFavorite(new)
            favoriteStoreIds.remove(old)
            if (!favoriteStoreIds.contains(new)) favoriteStoreIds.add(new)
        }
    }

    override fun onCleared() {
        super.onCleared()
        runCatching {
            getApplication<Application>().getSystemService(android.net.ConnectivityManager::class.java)
                ?.unregisterNetworkCallback(networkCallback)
        }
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
        val clean = com.denis.shaormafinder.domain.CloudXp.shortName(newName)
        if (clean.isBlank() || clean == userName.value) return
        userName.value = clean
        userManager.saveName(clean)
        Toast.makeText(getApplication(), "Nume actualizat!", Toast.LENGTH_SHORT).show()
        syncCloudProfile(force = true)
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
        } else {
            award(com.denis.shaormafinder.domain.Xp.Source.FAVORITE_ADDED, uniqueKey)
            favoritesManager.addFavorite(uniqueKey)
            favoriteStoreIds.add(uniqueKey)
        }
        processData()
    }

    fun loadCategory(): LiveData<List<CategoryModel>> = dashboardRepository.allCategories
    fun loadBanner(): LiveData<List<BannerModel>> = dashboardRepository.allBanners

    fun getUserRank(): String = com.denis.shaormafinder.domain.Xp.rankFor(userPoints.value).name

    fun getRankProgress(): Float = com.denis.shaormafinder.domain.Xp.progress(userPoints.value)

    /** "Încă 120 XP până la Pofticios" sau null la rangul maxim. */
    fun nextRankText(): String? {
        val points = userPoints.value
        val next = com.denis.shaormafinder.domain.Xp.nextRank(points) ?: return null
        // Numele rangului următor rămâne o surpriză.
        return "Încă ${next.minPoints - points} XP până la rangul următor"
    }
}
