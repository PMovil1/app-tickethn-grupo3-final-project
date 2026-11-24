package dev.josegaldamez.app_tickethn_grupo3_final_project.ui.home

import android.graphics.Bitmap
import android.net.Uri
import android.os.SystemClock
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.josegaldamez.app_tickethn_grupo3_final_project.R
import dev.josegaldamez.app_tickethn_grupo3_final_project.data.ORGANIZER_ROLE
import dev.josegaldamez.app_tickethn_grupo3_final_project.data.VALIDATOR_ROLE
import dev.josegaldamez.app_tickethn_grupo3_final_project.data.AuthApiException
import dev.josegaldamez.app_tickethn_grupo3_final_project.data.BuyerTicket
import dev.josegaldamez.app_tickethn_grupo3_final_project.data.ScannedTicket
import dev.josegaldamez.app_tickethn_grupo3_final_project.data.OrderItem
import dev.josegaldamez.app_tickethn_grupo3_final_project.data.OrganizerEvents
import dev.josegaldamez.app_tickethn_grupo3_final_project.data.ProfileDetails
import dev.josegaldamez.app_tickethn_grupo3_final_project.data.PublicEvent
import dev.josegaldamez.app_tickethn_grupo3_final_project.data.PublicEventsApi
import dev.josegaldamez.app_tickethn_grupo3_final_project.data.TicketOrder
import dev.josegaldamez.app_tickethn_grupo3_final_project.data.prepareProfilePhoto
import dev.josegaldamez.app_tickethn_grupo3_final_project.ui.dismissKeyboardTarget
import dev.josegaldamez.app_tickethn_grupo3_final_project.ui.access.TicketHNWordmark
import dev.josegaldamez.app_tickethn_grupo3_final_project.ui.access.ScreenHeaderDivider
import java.text.Normalizer
import java.io.IOException
import kotlinx.coroutines.launch

private enum class HomeTab(val label: Int, val icon: Int) {
    Home(R.string.home_tab, R.drawable.ic_home_home),
    Explore(R.string.home_explore, R.drawable.ic_home_search),
    Tickets(R.string.home_tickets, R.drawable.ic_home_ticket),
    Profile(R.string.home_profile, R.drawable.ic_access_person)
}

private const val ROLE_REFRESH_INTERVAL_MS = 5 * 60 * 1000L

@Composable
internal fun HomeScreen(
    email: String,
    accountName: String?,
    roles: Set<String>?,
    onSignOut: () -> Unit,
    signingOut: Boolean,
    signOutFailed: Boolean,
    onReadProfile: suspend () -> ProfileDetails,
    onSaveProfile: suspend (ProfileDetails) -> Unit,
    onReadAvatar: suspend () -> Bitmap?,
    onReplaceAvatar: suspend (ByteArray) -> Unit,
    onRefreshRoles: suspend () -> Unit,
    organizerEvents: OrganizerEvents,
    onBuyTickets: suspend (String, List<OrderItem>) -> TicketOrder,
    onReadTickets: suspend () -> List<BuyerTicket>,
    onReadTicket: suspend (String) -> BuyerTicket,
    onLookupTicket: suspend (String) -> ScannedTicket,
    onCheckIn: suspend (String) -> Unit
) {
    var tab by rememberSaveable { mutableStateOf(HomeTab.Home) }
    var query by rememberSaveable { mutableStateOf("") }
    var address by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedDate by rememberSaveable { mutableStateOf<Long?>(null) }
    var maxPrice by rememberSaveable { mutableStateOf<Int?>(null) }
    var showingFilters by rememberSaveable { mutableStateOf(false) }
    var selectedEventId by rememberSaveable { mutableStateOf<String?>(null) }
    var catalog by remember { mutableStateOf<List<PublicEvent>>(emptyList()) }
    var catalogLoading by remember { mutableStateOf(true) }
    var catalogFailed by remember { mutableStateOf(false) }
    var catalogRequest by remember { mutableStateOf(0) }
    LaunchedEffect(catalogRequest) {
        catalogLoading = true
        catalogFailed = false
        try {
            catalog = PublicEventsApi.list()
        } catch (_: IOException) {
            catalogFailed = true
        } finally {
            catalogLoading = false
        }
    }
    var selectedTicket by rememberSaveable(email) { mutableStateOf<BuyerTicket?>(null) }
    val ticketCache = remember(email) { LruCache<String, LoadedTicket>(8) }
    var tickets by remember(email) { mutableStateOf<List<BuyerTicket>?>(null) }
    var ticketsFailed by remember(email) { mutableStateOf(false) }
    var ticketRequest by remember(email) { mutableStateOf(0) }
    var ticketStatus by rememberSaveable(email) { mutableStateOf(TicketStatus.All) }
    LaunchedEffect(email, tab, ticketRequest) {
        if (tab == HomeTab.Tickets) {
            ticketsFailed = false
            try {
                tickets = onReadTickets()
            } catch (_: IOException) {
                ticketsFailed = true
            } catch (_: AuthApiException) {
                ticketsFailed = true
            }
        }
    }
    val focus = LocalFocusManager.current
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val resolver = LocalContext.current.contentResolver
    var profileStatus by remember(email) { mutableStateOf<Result<ProfileDetails>?>(null) }
    var profileReload by remember(email) { mutableStateOf(0) }
    var savingProfile by remember(email) { mutableStateOf(false) }
    var profileSaveFailed by remember(email) { mutableStateOf(false) }
    var avatar by remember(email) { mutableStateOf<Bitmap?>(null) }
    var uploadingAvatar by remember(email) { mutableStateOf(false) }
    var avatarUploadFailed by remember(email) { mutableStateOf(false) }
    var editingProfile by rememberSaveable(email) { mutableStateOf(false) }
    var profileDestination by rememberSaveable(email) { mutableStateOf<ProfileDestination?>(null) }
    var draftCreated by rememberSaveable(email) { mutableStateOf(false) }
    var eventEditorId by rememberSaveable(email) { mutableStateOf<String?>(null) }
    var eventPublished by rememberSaveable(email) { mutableStateOf(false) }
    var creatingFromList by rememberSaveable(email) { mutableStateOf(false) }
    val isOrganizer = roles?.contains(ORGANIZER_ROLE) == true
    val isValidator = roles?.contains(VALIDATOR_ROLE) == true
    val openProfileDestination = profileDestination?.takeIf {
        (!it.requiresOrganizer || isOrganizer) && (!it.requiresValidator || isValidator)
    }
    val showingProfilePage = editingProfile || openProfileDestination != null
    val homeStateHolder = rememberSaveableStateHolder()

    val refreshRoles by rememberUpdatedState(onRefreshRoles)
    LaunchedEffect(roles) {
        if (roles != null && openProfileDestination == null) {
            profileDestination = null
        }
    }

    LaunchedEffect(email) {
        var lastCheckedAt: Long? = null
        snapshotFlow { tab == HomeTab.Profile }.collect { inProfile ->
            val previous = lastCheckedAt
            if (previous == null ||
                (inProfile && SystemClock.elapsedRealtime() - previous >= ROLE_REFRESH_INTERVAL_MS)
            ) {
                lastCheckedAt = SystemClock.elapsedRealtime()
                try {
                    refreshRoles()
                } catch (_: IOException) {
                    // Keep the last known role when the server is unreachable.
                } catch (_: AuthApiException) {
                    // Only a successful role response can replace the cached value.
                }
            }
        }
    }

    LaunchedEffect(email, profileReload) {
        profileStatus = null
        profileStatus = try {
            Result.success(onReadProfile())
        } catch (error: IOException) {
            Result.failure(error)
        }
    }

    LaunchedEffect(email) {
        val savedPhoto = try {
            onReadAvatar()
        } catch (_: IOException) {
            null
        } catch (_: AuthApiException) {
            null
        }
        if (avatar == null) avatar = savedPhoto
    }

    fun updateAvatar(uri: Uri) {
        if (uploadingAvatar || signingOut) return
        uploadingAvatar = true
        avatarUploadFailed = false
        scope.launch {
            try {
                val photo = prepareProfilePhoto(resolver, uri)
                onReplaceAvatar(photo.jpeg)
                avatar = photo.bitmap
            } catch (_: IOException) {
                avatarUploadFailed = true
            } catch (_: AuthApiException) {
                avatarUploadFailed = true
            } catch (_: SecurityException) {
                avatarUploadFailed = true
            } finally {
                uploadingAvatar = false
            }
        }
    }

    fun updateProfile(details: ProfileDetails, closeEditor: Boolean) {
        if (savingProfile || signingOut || profileStatus?.isSuccess != true) return
        savingProfile = true
        profileSaveFailed = false
        scope.launch {
            try {
                onSaveProfile(details)
                profileStatus = Result.success(details)
                if (closeEditor) editingProfile = false
            } catch (_: IOException) {
                profileSaveFailed = true
            } finally {
                savingProfile = false
            }
        }
    }

    fun applyFilters(filters: ExploreFilters) {
        address = filters.address
        selectedDate = filters.date
        maxPrice = filters.maxPrice
    }

    fun selectTab(next: HomeTab) {
        focus.clearFocus()
        query = ""
        applyFilters(ExploreFilters())
        showingFilters = false
        tab = next
    }

    val filters = ExploreFilters(address, selectedDate, maxPrice)
    val upcomingRows = remember(catalog) { catalog.chunked(2) }
    val searchedEvents = remember(catalog, query) {
        if (query.isBlank()) catalog else {
            val normalizedQuery = searchable(query.trim())
            catalog.filter { event ->
                searchable("${event.title} ${event.address.orEmpty()} ${event.description.orEmpty()}").contains(normalizedQuery)
            }
        }
    }

    val eventId = selectedEventId
    if (eventId != null) {
        EventDetailScreen(
            eventId = eventId,
            email = email,
            onBack = { selectedEventId = null },
            onBuyTickets = onBuyTickets,
            onCatalogChanged = { catalogRequest++ }
        )
        return
    }

    BackHandler(enabled = !showingProfilePage && selectedTicket == null && tab != HomeTab.Home) { selectTab(HomeTab.Home) }
    BackHandler(enabled = editingProfile) {
        if (!savingProfile) editingProfile = false
    }
    BackHandler(enabled = openProfileDestination != null && !openProfileDestination.requiresOrganizer && selectedTicket == null) {
        profileDestination = null
    }

    TicketPresentation(
        selectedTicket,
        onClose = { selectedTicket = null },
        stateHolder = homeStateHolder,
        onReadTicket = onReadTicket,
        ticketCache = ticketCache
    ) {
        Scaffold(
            containerColor = colors.background,
            bottomBar = {
                if (!showingProfilePage) Surface(color = colors.surface, shadowElevation = 1.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth().navigationBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 6.dp).selectableGroup(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        HomeTab.entries.forEach { item ->
                            val selected = item == tab
                            val tint = if (selected) colors.primary else colors.onSurfaceVariant
                            Column(
                                modifier = Modifier.weight(1f).heightIn(min = 50.dp).clip(CircleShape)
                                    .background(if (selected) colors.primaryContainer else Color.Transparent)
                                    .selectable(selected, role = Role.Tab, onClick = { if (!selected) selectTab(item) })
                                    .padding(vertical = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
                            ) {
                                Icon(painterResource(item.icon), contentDescription = null, tint = tint)
                                Text(stringResource(item.label), style = MaterialTheme.typography.labelMedium, color = tint)
                            }
                        }
                    }
                }
            }
        ) { insets ->
            if (editingProfile) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(insets).consumeWindowInsets(insets).imePadding(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    EditProfileScreen(
                        details = profileStatus?.getOrNull(),
                        accountName = accountName,
                        email = email,
                        avatar = avatar,
                        uploadingAvatar = uploadingAvatar,
                        avatarUploadFailed = avatarUploadFailed,
                        onPickAvatar = ::updateAvatar,
                        readFailed = profileStatus?.isFailure == true,
                        saveFailed = profileSaveFailed,
                        saving = savingProfile,
                        onBack = { editingProfile = false },
                        onRetry = { profileReload++ },
                        onSave = { updateProfile(it, closeEditor = true) },
                        onRequestOrganizer = {
                            profileStatus?.getOrNull()?.let { current ->
                                updateProfile(current.copy(organizerRequested = true), closeEditor = false)
                            }
                        },
                        modifier = Modifier.widthIn(max = 660.dp).fillMaxSize()
                    )
                }
                return@Scaffold
            }
            if (openProfileDestination?.requiresOrganizer == true) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(insets).consumeWindowInsets(insets).imePadding(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    OrganizerDestinationScreen(
                        destination = openProfileDestination,
                        draftCreated = draftCreated,
                        eventPublished = eventPublished,
                        eventId = eventEditorId,
                        onBack = {
                            profileDestination = if (eventEditorId != null ||
                                (openProfileDestination == ProfileDestination.CreateEvent && creatingFromList)
                            ) {
                                ProfileDestination.OrganizerEvents
                            } else {
                                null
                            }
                            draftCreated = false
                            eventPublished = false
                            eventEditorId = null
                            creatingFromList = false
                        },
                        onNew = {
                            draftCreated = false
                            eventPublished = false
                            creatingFromList = true
                            profileDestination = ProfileDestination.CreateEvent
                        },
                        onManage = { id ->
                            eventEditorId = id
                            draftCreated = false
                            eventPublished = false
                            profileDestination = ProfileDestination.OrganizerEvents
                        },
                        onCreated = { id, next ->
                            eventEditorId = id.takeIf { next }
                            draftCreated = !next
                            creatingFromList = false
                            profileDestination = ProfileDestination.OrganizerEvents
                        },
                        onPublished = {
                            eventEditorId = null
                            eventPublished = true
                            catalogRequest++
                        },
                        organizerEvents = organizerEvents,
                        modifier = Modifier.widthIn(max = 660.dp).fillMaxSize()
                    )
                }
                return@Scaffold
            }
            if (openProfileDestination != null) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(insets),
                    contentAlignment = Alignment.TopCenter
                ) {
                    ProfileDestinationScreen(
                        destination = openProfileDestination,
                        email = email,
                        onBack = { profileDestination = null },
                        onLookupTicket = onLookupTicket,
                        onCheckIn = onCheckIn,
                        modifier = Modifier.widthIn(max = 660.dp).fillMaxSize()
                    )
                }
                return@Scaffold
            }
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize().padding(insets),
                contentAlignment = Alignment.TopCenter
            ) {
                if (tab == HomeTab.Profile) {
                    ProfileScreen(
                        email = email,
                        accountName = accountName,
                        avatar = avatar,
                        details = profileStatus?.getOrNull(),
                        readFailed = profileStatus?.isFailure == true,
                        saving = savingProfile || signingOut,
                        isOrganizer = isOrganizer,
                        isValidator = isValidator,
                        onRetry = { profileReload++ },
                        onEdit = {
                            profileSaveFailed = false
                            editingProfile = true
                        },
                        onOpen = {
                            draftCreated = false
                            eventPublished = false
                            eventEditorId = null
                            creatingFromList = false
                            profileDestination = it
                        },
                        onSignOut = onSignOut,
                        signOutFailed = signOutFailed,
                        modifier = Modifier.widthIn(max = 660.dp).fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .heightIn(min = maxHeight)
                            .padding(horizontal = 14.dp, vertical = 16.dp)
                    )
                    return@BoxWithConstraints
                }
                val currentTab = tab
                val results = if (currentTab == HomeTab.Explore) {
                    searchedEvents.filter { event ->
                        filters.matches(event) && (filters.date == null || filters.date == event.calendarDay)
                    }
                } else {
                    emptyList()
                }
                key(currentTab == HomeTab.Tickets) {
                    LazyColumn(
                        modifier = Modifier.widthIn(max = 660.dp).fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        if (currentTab == HomeTab.Tickets) {
                            ticketItems(
                                tickets = tickets,
                                catalog = catalog,
                                failed = ticketsFailed,
                                status = ticketStatus,
                                onStatus = { ticketStatus = it },
                                onRetry = { ticketRequest++ },
                                onTicket = { selectedTicket = it }
                            )
                        } else {
                            item(key = "header") {
                                if (currentTab == HomeTab.Home) {
                                    HomeHeader(
                                        name = profileStatus?.getOrNull()?.displayName ?: accountName,
                                        email = email,
                                        avatar = avatar,
                                        onProfile = { selectTab(HomeTab.Profile) }
                                    )
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            TicketHNWordmark()
                                            Box(
                                                modifier = Modifier.weight(1f).padding(start = 8.dp),
                                                contentAlignment = Alignment.CenterEnd
                                            ) {
                                                ExploreFiltersButton(filters.count) {
                                                    focus.clearFocus()
                                                    showingFilters = true
                                                }
                                            }
                                        }
                                        ScreenHeaderDivider()
                                        PageHeading(stringResource(R.string.home_explore))
                                    }
                                }
                            }
                            item(key = "search") {
                                HomeSearch(query, onQueryChange = {
                                    query = it
                                    if (currentTab == HomeTab.Home && it.isNotBlank()) tab = HomeTab.Explore
                                })
                            }
                            if (catalogLoading || catalogFailed || catalog.isEmpty()) {
                                item(key = "catalog_status") {
                                    when {
                                        catalogFailed -> {
                                            ProfileFeedback(R.string.home_catalog_error)
                                            TextButton(onClick = { catalogRequest++ }) {
                                                Text(stringResource(R.string.onboarding_retry))
                                            }
                                        }
                                        catalogLoading && catalog.isEmpty() -> EventLoading(
                                            if (currentTab == HomeTab.Home) EventLoadingLayout.Home
                                            else EventLoadingLayout.Explore
                                        )
                                        catalogLoading -> {
                                            LinearProgressIndicator(Modifier.fillMaxWidth())
                                        }
                                        else -> {
                                            Text(stringResource(R.string.home_catalog_empty))
                                            TextButton(onClick = { catalogRequest++ }) {
                                                Text(stringResource(R.string.home_catalog_refresh))
                                            }
                                        }
                                    }
                                }
                            }
                            if (catalog.isNotEmpty() && currentTab == HomeTab.Home) {
                                item(key = "featured_heading") {
                                    HomeSection(stringResource(R.string.home_featured), onMore = { selectTab(HomeTab.Explore) })
                                }
                                item(key = "featured") {
                                    FeaturedEvents(catalog.take(3), autoAdvance = true) {
                                        selectedEventId = it.id
                                    }
                                }
                                item(key = "upcoming_heading") {
                                    HomeSection(stringResource(R.string.home_upcoming), onMore = { selectTab(HomeTab.Explore) })
                                }
                                items(upcomingRows, key = { it.first().id }) { row ->
                                    HomeEventRow(row) { selectedEventId = it.id }
                                }
                            } else if (catalog.isNotEmpty() && currentTab == HomeTab.Explore) {

                                item(key = "event_count") {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            pluralStringResource(R.plurals.home_event_count, results.size, results.size),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colors.onSurfaceVariant,
                                            modifier = Modifier.weight(1f)
                                        )
                                        TextButton(onClick = { catalogRequest++ }, enabled = !catalogLoading && !catalogFailed) {
                                            Text(stringResource(R.string.home_catalog_refresh))
                                        }
                                    }
                                }
                                if (results.isEmpty()) {
                                    item(key = "no_events") {
                                        Text(stringResource(R.string.home_no_events), color = colors.onSurfaceVariant)
                                        if (filters.count > 0) {
                                            TextButton(onClick = { applyFilters(ExploreFilters()) }) {
                                                Text(stringResource(R.string.home_clear_filter))
                                            }
                                        }
                                    }
                                } else {
                                    items(results, key = { it.id }) { event ->
                                        ExploreEventCard(event) { selectedEventId = event.id }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (tab == HomeTab.Explore && showingFilters) {
        ExploreFiltersSheet(
            applied = filters,
            searchedEvents = searchedEvents,
            onDismiss = { showingFilters = false },
            onApply = {
                applyFilters(it)
                showingFilters = false
            }
        )
    }
}

@Composable
private fun TicketPresentation(
    ticket: BuyerTicket?,
    onClose: () -> Unit,
    stateHolder: SaveableStateHolder,
    onReadTicket: suspend (String) -> BuyerTicket,
    ticketCache: LruCache<String, LoadedTicket>,
    content: @Composable () -> Unit
) {
    TicketTransition(ticket, onClose, onReadTicket, ticketCache) {
        stateHolder.SaveableStateProvider("ticket_origin", content)
    }
}

@Composable
private fun TicketTransition(
    ticket: BuyerTicket?,
    onClose: () -> Unit,
    onReadTicket: suspend (String) -> BuyerTicket,
    ticketCache: LruCache<String, LoadedTicket>,
    content: @Composable () -> Unit
) {
    AnimatedContent(
        targetState = ticket,
        modifier = Modifier.fillMaxSize(),
        transitionSpec = {
            if (targetState != null) {
                (slideInVertically(animationSpec = tween(340)) { height -> height } togetherWith
                    ExitTransition.KeepUntilTransitionsFinished).apply { targetContentZIndex = 1f }
            } else {
                EnterTransition.None togetherWith slideOutVertically(animationSpec = tween(260)) { height -> height }
            }
        },
        label = "Ticket presentation"
    ) { visibleTicket ->
        if (visibleTicket == null) {
            content()
        } else {
            TicketDetailScreen(
                ticket = visibleTicket,
                onClose = onClose,
                onReadTicket = onReadTicket,
                ticketCache = ticketCache,
                isOpen = ticket?.id == visibleTicket.id
            )
        }
    }
}

@Composable
private fun HomeHeader(name: String?, email: String, avatar: Bitmap?, onProfile: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val profileLabel = stringResource(R.string.home_profile)
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TicketHNWordmark()
            IconButton(
                onClick = onProfile,
                modifier = Modifier.size(48.dp).semantics { contentDescription = profileLabel }
            ) {
                ProfileAvatar(name, email, avatar, Modifier.size(46.dp))
            }
        }
        ScreenHeaderDivider(Modifier.padding(top = 8.dp, bottom = 16.dp))
        val fallbackGreeting = stringResource(R.string.home_greeting_fallback)
        val greeting = if (name == null) {
            buildAnnotatedString { append(fallbackGreeting) }
        } else {
            val fullGreeting = stringResource(R.string.home_greeting, name)
            buildAnnotatedString {
                append(fullGreeting)
                val start = fullGreeting.lastIndexOf(name)
                if (start >= 0) addStyle(SpanStyle(color = colors.primary), start, start + name.length)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                greeting,
                style = MaterialTheme.typography.headlineLarge.copy(fontSize = 30.sp, lineHeight = 34.sp),
                modifier = Modifier.semantics { heading() }
            )
            Text(
                stringResource(R.string.home_tagline),
                style = MaterialTheme.typography.bodyLarge,
                color = colors.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun ProfileAvatar(name: String?, email: String, photo: Bitmap?, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = modifier.clip(CircleShape).background(colors.primaryContainer).clearAndSetSemantics {},
        contentAlignment = Alignment.Center
    ) {
        if (photo != null) {
            Image(photo.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            val label = name?.trim().orEmpty().ifEmpty { email.trim() }.ifEmpty { "?" }
            val initial = String(Character.toChars(Character.toUpperCase(label.codePointAt(0))))
            Text(initial, color = colors.onPrimaryContainer, style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable
private fun HomeSearch(query: String, onQueryChange: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    TextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text(stringResource(R.string.home_search), style = MaterialTheme.typography.bodyMedium) },
        leadingIcon = { Icon(painterResource(R.drawable.ic_home_search), contentDescription = null) },
        trailingIcon = if (query.isNotEmpty()) {
            {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        painterResource(R.drawable.ic_home_clear),
                        contentDescription = stringResource(R.string.home_clear_search)
                    )
                }
            }
        } else {
            null
        },
        textStyle = MaterialTheme.typography.bodyMedium,
        singleLine = true,
        shape = CircleShape,
        modifier = Modifier.fillMaxWidth().dismissKeyboardTarget(),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = colors.surfaceVariant,
            unfocusedContainerColor = colors.surfaceVariant,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent
        )
    )
}

@Composable
private fun PageHeading(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.headlineLarge.copy(fontSize = 26.sp, lineHeight = 30.sp),
        modifier = Modifier.semantics { heading() }
    )
}

@Composable
private fun HomeSection(title: String, onMore: (() -> Unit)? = null) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            style = MaterialTheme.typography.headlineLarge.copy(fontSize = 22.sp, lineHeight = 26.sp),
            modifier = Modifier.weight(1f).semantics { heading() }
        )
        if (onMore != null) {
            TextButton(onClick = onMore, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.home_see_more))
                Icon(painterResource(R.drawable.ic_home_next), contentDescription = null, modifier = Modifier.size(16.dp))
            }
        }
    }
}

private fun searchable(text: String): String =
    Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD).filterNot {
        Character.getType(it) == Character.NON_SPACING_MARK.toInt()
    }
