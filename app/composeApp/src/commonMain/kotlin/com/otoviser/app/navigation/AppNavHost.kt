package com.otoviser.app.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.otoviser.app.AppContainer
import com.otoviser.app.core.push.PushRoutes
import com.otoviser.app.feature.account.AccountScreen
import com.otoviser.app.feature.account.ChangePasswordScreen
import com.otoviser.app.feature.account.DeleteAccountScreen
import com.otoviser.app.feature.account.DeleteAccountViewModel
import com.otoviser.app.feature.account.ChangePasswordViewModel
import com.otoviser.app.feature.auth.UserDto
import com.otoviser.app.feature.bookings.BookingDetailScreen
import com.otoviser.app.feature.bookings.BookingDetailViewModel
import com.otoviser.app.feature.bookings.MyBookingsScreen
import com.otoviser.app.feature.bookings.MyBookingsViewModel
import com.otoviser.app.feature.explore.BookingFormScreen
import com.otoviser.app.feature.explore.BookingFormViewModel
import com.otoviser.app.feature.explore.BookingPrefill
import com.otoviser.app.feature.market.ServiceCategory
import com.otoviser.app.feature.quotes.ProviderQuoteScreen
import com.otoviser.app.feature.quotes.ProviderQuoteViewModel
import com.otoviser.app.feature.quotes.QuoteDetailScreen
import com.otoviser.app.feature.quotes.QuoteDetailViewModel
import com.otoviser.app.feature.quotes.QuoteFormScreen
import com.otoviser.app.feature.quotes.QuoteFormViewModel
import com.otoviser.app.feature.quotes.QuotesScreen
import com.otoviser.app.feature.quotes.QuotesViewModel
import com.otoviser.app.feature.campaigns.CampaignFormScreen
import com.otoviser.app.feature.campaigns.CampaignFormViewModel
import com.otoviser.app.feature.campaigns.ProviderCampaignsScreen
import com.otoviser.app.feature.campaigns.ProviderCampaignsViewModel
import com.otoviser.app.feature.vehicles.VehicleHistoryScreen
import com.otoviser.app.feature.vehicles.VehicleHistoryViewModel
import com.otoviser.app.feature.explore.BusinessDetailScreen
import com.otoviser.app.feature.explore.BusinessDetailViewModel
import com.otoviser.app.feature.explore.FavoritesScreen
import com.otoviser.app.feature.explore.FavoritesViewModel
import com.otoviser.app.feature.inbox.ConversationsScreen
import com.otoviser.app.feature.inbox.ConversationsViewModel
import com.otoviser.app.feature.inbox.MessagesScreen
import com.otoviser.app.feature.inbox.MessagesViewModel
import com.otoviser.app.feature.inbox.NotificationBell
import com.otoviser.app.feature.inbox.NotificationsScreen
import com.otoviser.app.feature.inbox.NotificationsViewModel
import com.otoviser.app.feature.vehicles.VehicleFormScreen
import com.otoviser.app.feature.vehicles.VehicleFormViewModel
import com.otoviser.app.feature.vehicles.VehiclesScreen
import com.otoviser.app.feature.vehicles.VehiclesViewModel
import com.otoviser.app.feature.market.BookingStatus
import com.otoviser.app.feature.provider.BusinessProfileScreen
import com.otoviser.app.feature.provider.BusinessProfileViewModel
import com.otoviser.app.feature.provider.RequestsScreen
import com.otoviser.app.feature.provider.RequestsViewModel
import com.otoviser.app.feature.provider.CalendarScreen
import com.otoviser.app.feature.provider.CalendarViewModel
import com.otoviser.app.feature.provider.ReportsScreen
import com.otoviser.app.feature.customers.CustomerDetailScreen
import com.otoviser.app.feature.customers.CustomerDetailViewModel
import com.otoviser.app.feature.customers.CustomerFormScreen
import com.otoviser.app.feature.customers.CustomerFormViewModel
import com.otoviser.app.feature.customers.CustomersScreen
import com.otoviser.app.feature.customers.CustomersViewModel
import com.otoviser.app.feature.provider.ReportsViewModel
import com.otoviser.app.feature.provider.ProviderReviewsScreen
import com.otoviser.app.feature.provider.ProviderReviewsViewModel
import com.otoviser.app.feature.provider.StaffScreen
import com.otoviser.app.feature.provider.StaffViewModel

@Composable
fun AppNavHost(navController: NavHostController, container: AppContainer, user: UserDto) {
    val market = container.marketRepository
    val provider = container.providerRepository
    val inbox = container.inboxRepository
    // Customers have no Hesabım tab: their initials next to the bell open it.
    val bell: @Composable () -> Unit = {
        NotificationBell(inbox, onClick = { navController.navigate(NotificationsRoute) })
        if (!user.isProvider) {
            com.otoviser.app.feature.account.ProfileButton(user, onClick = {
                navController.navigate(AccountRoute) { launchSingleTop = true }
            })
        }
    }

    // A tapped push notification opens its booking, whichever tab is showing.
    val bookingToOpen by PushRoutes.bookingToOpen.collectAsState()
    LaunchedEffect(bookingToOpen) {
        bookingToOpen?.let {
            navController.navigate(BookingDetailRoute(it))
            PushRoutes.consumed()
        }
    }
    val campaignToOpen by PushRoutes.campaignToOpen.collectAsState()
    LaunchedEffect(campaignToOpen) {
        campaignToOpen?.let {
            if (!user.isProvider) navController.navigate(CampaignDetailRoute(it))
            PushRoutes.consumed()
        }
    }

    val tagToOpen by PushRoutes.tagToOpen.collectAsState()
    LaunchedEffect(tagToOpen) {
        tagToOpen?.let {
            if (!user.isProvider) navController.navigate(TagConversationRoute(it))
            PushRoutes.consumed()
        }
    }

    NavHost(navController = navController, startDestination = if (user.isProvider) RequestsRoute else ExploreRoute) {
        // Customer
        composable<ExploreRoute> {
            com.otoviser.app.feature.home.HomeScreen(
                viewModel = viewModel { com.otoviser.app.feature.home.HomeViewModel(market) },
                userName = user.fullName,
                onOpenServices = { category, map -> navController.navigate(ServicesRoute(category?.name, map)) },
                onOpenBooking = { navController.navigate(BookingDetailRoute(it)) },
                onOpenVehicles = { navController.navigate(VehiclesRoute) },
                onAddVehicle = { navController.navigate(VehicleFormRoute()) },
                onRebook = { booking ->
                    navController.navigate(BookingFormRoute(booking.business.id, booking.category.name, booking.plate, booking.vehicle))
                },
                onOpenCampaign = { navController.navigate(CampaignDetailRoute(it)) },
                onRequestQuote = { navController.navigate(QuoteFormRoute()) },
                actions = bell,
                onOpenQr = { navController.navigate(TagQrRoute(it)) },
                onOpenStory = { storyId, vehicleId -> navController.navigate(StoryRoute(storyId, vehicleId)) },
                onOpenRoadside = { navController.navigate(RoadsideRoute) },
            )
        }
        composable<RoadsideRoute> {
            com.otoviser.app.feature.explore.RoadsideScreen(
                viewModel = viewModel { com.otoviser.app.feature.explore.RoadsideViewModel(market) },
                onBack = navController::popBackStack,
                onOpenBusiness = { navController.navigate(BusinessDetailRoute(it)) },
            )
        }
        composable<StoryRoute> { entry ->
            val route = entry.toRoute<StoryRoute>()
            val story = com.otoviser.app.feature.home.AppStories.firstOrNull { it.id == route.storyId }
            if (story == null) {
                LaunchedEffect(Unit) { navController.popBackStack() }
                return@composable
            }
            val (label, target) = when (story.action) {
                com.otoviser.app.feature.home.StoryAction.VEHICLE_QR ->
                    if (route.vehicleId != null) "Aracımın QR'ını aç" to TagQrRoute(route.vehicleId) else "Araç ekle" to VehicleFormRoute()
                com.otoviser.app.feature.home.StoryAction.REQUEST_QUOTE -> "Teklif iste" to QuoteFormRoute()
                com.otoviser.app.feature.home.StoryAction.ADD_VEHICLE -> "Araç ekle" to VehicleFormRoute()
            }
            com.otoviser.app.feature.home.StoryScreen(
                story = story,
                actionLabel = label,
                onAction = {
                    navController.popBackStack()
                    navController.navigate(target)
                },
                onClose = navController::popBackStack,
            )
        }
        composable<ServicesRoute> { entry ->
            val route = entry.toRoute<ServicesRoute>()
            com.otoviser.app.feature.explore.ServicesScreen(
                viewModel = viewModel {
                    com.otoviser.app.feature.explore.ServicesViewModel(
                        market, route.category?.let { runCatching { com.otoviser.app.feature.market.ServiceCategory.valueOf(it) }.getOrNull() },
                    )
                },
                photos = container.businessPhotos,
                onOpenBusiness = { navController.navigate(BusinessDetailRoute(it)) },
                onBack = { navController.popBackStack() },
                startOnMap = route.map,
            )
        }
        composable<DealsRoute> {
            com.otoviser.app.feature.campaigns.DealsScreen(
                viewModel { com.otoviser.app.feature.campaigns.DealsViewModel(market) },
                photos = container.businessPhotos,
                onOpenCampaign = { navController.navigate(CampaignDetailRoute(it)) },
                onBook = { business, campaign -> navController.navigate(BookingFormRoute(business, campaignId = campaign)) },
                actions = bell,
            )
        }
        composable<BusinessDetailRoute> { entry ->
            val route = entry.toRoute<BusinessDetailRoute>()
            val id = route.businessId
            BusinessDetailScreen(
                preview = route.preview,
                viewModel = viewModel { BusinessDetailViewModel(market, id) },
                photos = container.businessPhotos,
                inbox = inbox,
                onBack = navController::popBackStack,
                onBook = { navController.navigate(BookingFormRoute(it)) },
                onBookCampaign = { campaign -> navController.navigate(BookingFormRoute(id, campaignId = campaign)) },
                onAsk = if (user.isProvider) null else { opened ->
                    navController.navigate(MessagesRoute(0, opened.businessName, inquiryId = opened.inquiryId))
                },
            )
        }
        composable<BookingFormRoute> { entry ->
            val route = entry.toRoute<BookingFormRoute>()
            val prefill = route.plate?.let {
                BookingPrefill(route.category?.let(ServiceCategory::valueOf), route.plate, route.vehicle, route.note)
            }
            BookingFormScreen(
                viewModel = viewModel { BookingFormViewModel(market, route.businessId, prefill, route.campaignId) },
                onBack = navController::popBackStack,
                onCreated = { bookingId ->
                    // Land on the new booking with "Randevularım" underneath, not the form.
                    navController.navigateToTab(TopLevelDestination.MY_BOOKINGS)
                    navController.navigate(BookingDetailRoute(bookingId))
                },
            )
        }
        composable<MyBookingsRoute> {
            MyBookingsScreen(
                viewModel = viewModel { MyBookingsViewModel(market) },
                onOpenBooking = { navController.navigate(BookingDetailRoute(it)) },
                bell = bell,
            )
        }

        // Business
        composable<RequestsRoute> {
            RequestsScreen(
                viewModel = viewModel { RequestsViewModel(provider) },
                onOpenBooking = { navController.navigate(BookingDetailRoute(it)) },
                onOpenQuotes = { navController.navigate(QuotesRoute) },
                onOpenCalendar = { navController.navigate(CalendarRoute) },
                bell = bell,
            )
        }
        composable<ReportsRoute> {
            ReportsScreen(
                viewModel = viewModel { ReportsViewModel(provider) },
                onOpenReviews = { navController.navigate(ProviderReviewsRoute) },
                onOpenCalendar = { navController.navigate(CalendarRoute) },
                onOpenStaff = { navController.navigate(StaffRoute) },
                onOpenCampaigns = { navController.navigate(CampaignsRoute) },
                bell = bell,
            )
        }
        composable<ProviderReviewsRoute> {
            ProviderReviewsScreen(viewModel { ProviderReviewsViewModel(provider) }, onBack = navController::popBackStack)
        }
        composable<StaffRoute> {
            StaffScreen(viewModel { StaffViewModel(provider) }, onBack = navController::popBackStack)
        }
        composable<CustomersRoute> {
            CustomersScreen(
                viewModel = viewModel { CustomersViewModel(provider) },
                onBack = navController::popBackStack,
                onOpen = { navController.navigate(CustomerDetailRoute(it)) },
                onAdd = { navController.navigate(CustomerFormRoute()) },
            )
        }
        composable<CustomerDetailRoute> { entry ->
            val id = entry.toRoute<CustomerDetailRoute>().customerId
            CustomerDetailScreen(
                viewModel = viewModel { CustomerDetailViewModel(provider, id) },
                onBack = navController::popBackStack,
                onEdit = { navController.navigate(CustomerFormRoute(id)) },
                onOpenBooking = { navController.navigate(BookingDetailRoute(it)) },
            )
        }
        composable<CustomerFormRoute> { entry ->
            val id = entry.toRoute<CustomerFormRoute>().customerId
            CustomerFormScreen(
                viewModel = viewModel { CustomerFormViewModel(provider, id) },
                isNew = id == null,
                onBack = navController::popBackStack,
                onSaved = { saved ->
                    navController.popBackStack()
                    if (id == null) navController.navigate(CustomerDetailRoute(saved))
                },
            )
        }
        composable<CalendarRoute> {
            CalendarScreen(
                viewModel = viewModel { CalendarViewModel(provider) },
                onBack = navController::popBackStack,
                onOpenBooking = { navController.navigate(BookingDetailRoute(it)) },
                onOpenStaff = { navController.navigate(StaffRoute) },
            )
        }
        composable<BusinessProfileRoute> {
            BusinessProfileScreen(
                viewModel { BusinessProfileViewModel(provider) },
                photos = container.businessPhotos,
                onOpenSection = { navController.navigate(BusinessSectionRoute(it.name)) },
                onPreview = { navController.navigate(BusinessDetailRoute(it, preview = true)) },
                manage = com.otoviser.app.feature.provider.ManageActions(
                    onCustomers = { navController.navigate(CustomersRoute) },
                    onQuotes = { navController.navigate(QuotesRoute) },
                    onCampaigns = { navController.navigate(CampaignsRoute) },
                    onReviews = { navController.navigate(ProviderReviewsRoute) },
                ),
            )
        }
        composable<BusinessSectionRoute> { entry ->
            val section = com.otoviser.app.feature.provider.ProfileSection.valueOf(entry.toRoute<BusinessSectionRoute>().section)
            com.otoviser.app.feature.provider.BusinessSectionScreen(
                viewModel { BusinessProfileViewModel(provider) },
                photos = container.businessPhotos,
                section = section,
                onDone = navController::popBackStack,
                onOpenStaff = { navController.navigate(StaffRoute) },
            )
        }

        // Shared
        composable<BookingDetailRoute> { entry ->
            val id = entry.toRoute<BookingDetailRoute>().bookingId
            val viewModel = viewModel {
                if (user.isProvider) {
                    BookingDetailViewModel(
                        load = { provider.bookings(BookingStatus.entries.toSet()).firstOrNull { it.id == id } },
                        act = { status, note -> provider.changeStatus(id, status, note) },
                        loadStaff = { provider.staff() },
                        assign = { staffId -> provider.assignStaff(id, staffId) },
                        saveCustomer = { provider.saveCustomerFromBooking(id).id },
                    )
                } else {
                    BookingDetailViewModel(
                        load = { market.myBookings().firstOrNull { it.id == id } },
                        act = { _, note -> market.cancel(id, note) },
                        rate = { rating, comment -> market.review(id, rating, comment) },
                        upload = { bytes -> market.addBookingPhoto(id, bytes) },
                        uploadReviewPhoto = { bytes -> market.addReviewPhoto(id, bytes) },
                    )
                }
            }
            BookingDetailScreen(viewModel, forProvider = user.isProvider, onBack = navController::popBackStack,
                onOpenMessages = { title -> navController.navigate(MessagesRoute(id, title)) },
                loadPhoto = inbox::bookingPhoto,
                onOpenCustomer = { navController.navigate(CustomerDetailRoute(it)) })
        }
        composable<AccountRoute> {
            AccountScreen(
                user, container.authRepository,
                onBack = if (user.isProvider) null else { { navController.popBackStack() } },
                onChangePassword = { navController.navigate(ChangePasswordRoute) },
                onOpenVehicles = { navController.navigate(VehiclesRoute) },
                onOpenFavorites = { navController.navigate(FavoritesRoute) },
                onOpenQuotes = { navController.navigate(QuotesRoute) },
                onOpenCampaigns = { navController.navigate(CampaignsRoute) },
                onDeleteAccount = { navController.navigate(DeleteAccountRoute) },
                onOpenHelp = { navController.navigate(HelpCenterRoute) },
                onOpenSecurity = { navController.navigate(AccountSecurityRoute) },
                onReportProblem = { navController.navigate(ReportProblemRoute) },
                onOpenStaff = { navController.navigate(StaffRoute) },
                onOpenReviews = { navController.navigate(ProviderReviewsRoute) },
                onOpenCustomers = { navController.navigate(CustomersRoute) },
                marketRepository = market,
            )
        }
        composable<ConversationsRoute> {
            var showTagInbox by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
            ConversationsScreen(
                viewModel = viewModel { ConversationsViewModel(inbox) },
                photos = container.businessPhotos,
                forProvider = user.isProvider,
                // From a message hit, the chat opens with that search running.
                onOpen = { conversation, query ->
                    navController.navigate(MessagesRoute(conversation.bookingId ?: 0, conversation.counterpart,
                        query.takeIf { conversation.match != null }, conversation.inquiryId))
                },
                bell = bell,
                topBar = {
                    if (!user.isProvider) {
                        val tagUnread by container.tagRealtime.unread.collectAsState()
                        com.otoviser.app.feature.tag.MessagesSwitch(showTagInbox, tagUnread, onSelect = { showTagInbox = it })
                    }
                },
                replacement = if (!user.isProvider && showTagInbox) {
                    {
                        com.otoviser.app.feature.tag.TagInboxContent(
                            viewModel { com.otoviser.app.feature.tag.TagInboxViewModel(container.tagRepository, container.tagRealtime) },
                            onOpen = { navController.navigate(TagConversationRoute(it)) },
                        )
                    }
                } else null,
            )
        }
        composable<NotificationsRoute> {
            NotificationsScreen(
                viewModel = viewModel { NotificationsViewModel(inbox) },
                onBack = navController::popBackStack,
                onOpenBooking = { navController.navigate(BookingDetailRoute(it)) },
                onOpenQuotes = { navController.navigate(QuotesRoute) },
                onOpenVehicles = { if (!user.isProvider) navController.navigate(VehiclesRoute) },
                onOpenCampaign = { if (!user.isProvider) navController.navigate(CampaignDetailRoute(it)) },
                onOpenMessages = { navController.navigateToTab(TopLevelDestination.MESSAGES) },
            )
        }
        composable<CampaignDetailRoute> { entry ->
            val id = entry.toRoute<CampaignDetailRoute>().campaignId
            com.otoviser.app.feature.campaigns.CampaignDetailScreen(
                viewModel = viewModel { com.otoviser.app.feature.campaigns.CampaignDetailViewModel(market, id) },
                photos = container.businessPhotos,
                onBack = navController::popBackStack,
                onOpenBusiness = { navController.navigate(BusinessDetailRoute(it)) },
                onBook = { business, campaign -> navController.navigate(BookingFormRoute(business, campaignId = campaign)) },
            )
        }
        composable<MessagesRoute> { entry ->
            val route = entry.toRoute<MessagesRoute>()
            val inquiryId = route.inquiryId
            MessagesScreen(
                viewModel {
                    if (inquiryId != null) MessagesViewModel({ inbox.inquiryMessages(inquiryId) }, { inbox.sendInquiry(inquiryId, it) })
                    else MessagesViewModel(inbox, route.bookingId)
                },
                title = route.title,
                emptyText = if (inquiryId != null) {
                    "Randevu almadan önce fiyat, parça ya da süreyi sorun. İşletme cevap verdiğinde bildirim alırsınız."
                } else {
                    "Henüz mesaj yok. Randevuyla ilgili sorunuzu buradan yazabilirsiniz."
                },
                onBack = navController::popBackStack, initialSearch = route.search)
        }
        composable<VehiclesRoute> {
            VehiclesScreen(
                viewModel = viewModel { VehiclesViewModel(market) },
                onBack = navController::popBackStack,
                onAdd = { navController.navigate(VehicleFormRoute()) },
                onEdit = { navController.navigate(VehicleFormRoute(it)) },
                onHistory = { navController.navigate(VehicleHistoryRoute(it.id, it.plate)) },
                onQr = { navController.navigate(TagQrRoute(it.id)) },
            )
        }
        // Araç QR'ı
        composable<TagQrRoute> { entry ->
            val id = entry.toRoute<TagQrRoute>().vehicleId
            com.otoviser.app.feature.tag.TagQrScreen(
                viewModel = viewModel { com.otoviser.app.feature.tag.TagQrViewModel(id, container.tagRepository) },
                onBack = { navController.popBackStack() },
                onOpenScans = { navController.navigate(TagScansRoute(id)) },
                onOpenMessages = { plate -> navController.navigate(TagVehicleInboxRoute(id, plate)) },
            )
        }
        composable<TagScansRoute> { entry ->
            val id = entry.toRoute<TagScansRoute>().vehicleId
            com.otoviser.app.feature.tag.ScanHistoryScreen(
                viewModel { com.otoviser.app.feature.tag.ScanHistoryViewModel(id, container.tagRepository) },
                onBack = { navController.popBackStack() },
            )
        }
        composable<TagVehicleInboxRoute> { entry ->
            val route = entry.toRoute<TagVehicleInboxRoute>()
            com.otoviser.app.feature.tag.TagVehicleInboxScreen(
                viewModel { com.otoviser.app.feature.tag.TagInboxViewModel(container.tagRepository, container.tagRealtime, route.vehicleId) },
                plate = route.plate,
                onBack = { navController.popBackStack() },
                onOpen = { navController.navigate(TagConversationRoute(it)) },
            )
        }
        composable<TagConversationRoute> { entry ->
            val id = entry.toRoute<TagConversationRoute>().messageId
            com.otoviser.app.feature.tag.TagConversationScreen(
                viewModel { com.otoviser.app.feature.tag.TagConversationViewModel(id, container.tagRepository, container.tagRealtime) },
                onBack = { navController.popBackStack() },
            )
        }
        composable<VehicleHistoryRoute> { entry ->
            val route = entry.toRoute<VehicleHistoryRoute>()
            VehicleHistoryScreen(viewModel { VehicleHistoryViewModel(market, route.vehicleId) }, plate = route.plate,
                onBack = navController::popBackStack, onOpenBooking = { navController.navigate(BookingDetailRoute(it)) })
        }

        // Quotes: the customer's own requests, or a business's open requests in its city
        composable<QuotesRoute> {
            QuotesScreen(
                viewModel = viewModel { QuotesViewModel(if (user.isProvider) provider::quotes else market::quotes) },
                forProvider = user.isProvider,
                onBack = navController::popBackStack,
                onOpen = { navController.navigate(QuoteDetailRoute(it)) },
                onNew = if (user.isProvider) null else { { navController.navigate(QuoteFormRoute()) } },
            )
        }
        composable<QuoteFormRoute> { entry ->
            val route = entry.toRoute<QuoteFormRoute>()
            val category = route.category?.let(ServiceCategory::valueOf)
            QuoteFormScreen(
                start = route.start,
                viewModel = viewModel { QuoteFormViewModel(market, category) },
                onBack = navController::popBackStack,
                onCreated = { id ->
                    navController.popBackStack()
                    navController.navigate(QuoteDetailRoute(id))
                },
            )
        }
        composable<QuoteDetailRoute> { entry ->
            val id = entry.toRoute<QuoteDetailRoute>().quoteId
            if (user.isProvider) {
                ProviderQuoteScreen(viewModel { ProviderQuoteViewModel(provider, id) }, loadPhoto = inbox::quotePhoto,
                    onBack = navController::popBackStack)
            } else {
                QuoteDetailScreen(
                    viewModel = viewModel { QuoteDetailViewModel(market, id) },
                    photos = container.businessPhotos,
                    loadPhoto = inbox::quotePhoto,
                    onBack = navController::popBackStack,
                    onBook = { quote, offer ->
                        val note = listOfNotNull("Teklif: ${offer.priceLabel}", quote.description).joinToString(" · ").take(500)
                        navController.navigate(BookingFormRoute(offer.businessId, quote.category.name, quote.plate, quote.vehicle, note))
                    },
                )
            }
        }

        // Business campaigns
        composable<CampaignsRoute> {
            ProviderCampaignsScreen(
                viewModel = viewModel { ProviderCampaignsViewModel(provider) },
                onBack = navController::popBackStack,
                onAdd = { navController.navigate(CampaignFormRoute()) },
                onEdit = { navController.navigate(CampaignFormRoute(it)) },
                photos = container.businessPhotos,
            )
        }
        composable<CampaignFormRoute> { entry ->
            val id = entry.toRoute<CampaignFormRoute>().campaignId
            CampaignFormScreen(viewModel { CampaignFormViewModel(provider, id) }, onDone = navController::popBackStack,
                photos = container.businessPhotos)
        }
        composable<VehicleFormRoute> { entry ->
            val id = entry.toRoute<VehicleFormRoute>().vehicleId
            VehicleFormScreen(viewModel { VehicleFormViewModel(market, id) }, onDone = navController::popBackStack)
        }
        composable<FavoritesRoute> {
            FavoritesScreen(
                viewModel = viewModel { FavoritesViewModel(market) },
                photos = container.businessPhotos,
                onBack = navController::popBackStack,
                onOpenBusiness = { navController.navigate(BusinessDetailRoute(it)) },
            )
        }
        composable<AccountSecurityRoute> {
            com.otoviser.app.feature.account.AccountSecurityScreen(
                user = user,
                onBack = navController::popBackStack,
                onChangePassword = { navController.navigate(ChangePasswordRoute) },
                onDeleteAccount = { navController.navigate(DeleteAccountRoute) },
                onOpenDevices = { navController.navigate(DevicesRoute) },
            )
        }
        composable<DevicesRoute> {
            com.otoviser.app.feature.account.DevicesScreen(
                viewModel = viewModel { com.otoviser.app.feature.account.DevicesViewModel(container.authRepository) },
                onBack = navController::popBackStack,
            )
        }
        composable<HelpCenterRoute> {
            com.otoviser.app.feature.help.HelpCenterScreen(
                isProvider = user.isProvider,
                onBack = navController::popBackStack,
                onReportProblem = { navController.navigate(ReportProblemRoute) },
            )
        }
        composable<ReportProblemRoute> {
            com.otoviser.app.feature.help.ReportProblemScreen(
                viewModel { com.otoviser.app.feature.help.ReportProblemViewModel(inbox) },
                isProvider = user.isProvider,
                onBack = navController::popBackStack,
            )
        }
        composable<DeleteAccountRoute> {
            DeleteAccountScreen(
                viewModel = viewModel { DeleteAccountViewModel(container.authRepository) },
                isProvider = user.isProvider,
                onBack = navController::popBackStack,
            )
        }
        composable<ChangePasswordRoute> {
            ChangePasswordScreen(
                viewModel = viewModel { ChangePasswordViewModel(container.authRepository) },
                onDone = navController::popBackStack,
            )
        }
    }
}
