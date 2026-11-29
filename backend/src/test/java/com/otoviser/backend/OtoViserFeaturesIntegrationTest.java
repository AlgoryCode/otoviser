package com.otoviser.backend;

import com.otoviser.backend.market.service.BookingService;
import com.otoviser.backend.market.service.CustomerVehicleService;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.UUID;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Hours and prices, reviews, favourites, vehicles, messages and notifications. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OtoViserFeaturesIntegrationTest {

    private static final String PASSWORD = "guclu-sifre-1";
    private static final ZoneId ZONE = ZoneId.of("Europe/Istanbul");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private BookingService bookingService;

    @Autowired
    private CustomerVehicleService vehicleService;

    @Test
    void hoursPricesMessagesAndReviewFollowABooking() throws Exception {
        Provider provider = registerProvider();
        String customer = registerCustomer();

        // The owner works 10:00–16:00, closed at weekends, and shows a price for repair only.
        mockMvc.perform(auth(provider.token(), json(put("/api/v1/provider/business"), businessJson(
                        "\"openingTime\": \"10:00\", \"closingTime\": \"16:00\", \"closedDays\": [\"SATURDAY\", \"SUNDAY\"],"
                                + " \"prices\": [{\"category\": \"REPAIR\", \"min\": 1500, \"max\": 3000},"
                                + " {\"category\": \"ROADSIDE\", \"min\": 100}],"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.prices", hasSize(1)))
                .andExpect(jsonPath("$.prices[0].max").value(3000))
                .andExpect(jsonPath("$.closedDays", hasSize(2)));
        mockMvc.perform(auth(provider.token(), json(put("/api/v1/provider/business"),
                        businessJson("\"openingTime\": \"18:00\", \"closingTime\": \"09:00\","))))
                .andExpect(jsonPath("$.code").value("BUSINESS_HOURS_INVALID"));

        LocalDate monday = LocalDate.now(ZONE).with(TemporalAdjusters.next(DayOfWeek.MONDAY));
        LocalDate saturday = monday.plusDays(5);
        mockMvc.perform(auth(customer, get("/api/v1/market/businesses/" + provider.businessId() + "/slots").param("date", monday.toString())))
                .andExpect(jsonPath("$.slots[0].time").value("10:00:00"))
                .andExpect(jsonPath("$.slots", hasSize(12)));
        mockMvc.perform(auth(customer, get("/api/v1/market/businesses/" + provider.businessId() + "/slots").param("date", saturday.toString())))
                .andExpect(jsonPath("$.closed").value(true));
        mockMvc.perform(auth(customer, json(post("/api/v1/market/bookings"), bookingJson(provider.businessId(), monday, "09:30"))))
                .andExpect(jsonPath("$.code").value("APPOINTMENT_INVALID_TIME"));

        int bookingId = JsonPath.read(mockMvc.perform(auth(customer, json(post("/api/v1/market/bookings"),
                        bookingJson(provider.businessId(), monday, "10:30"))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(), "$.id");

        // The owner hears about it, confirms, and they exchange messages.
        mockMvc.perform(auth(provider.token(), get("/api/v1/inbox/notifications")))
                .andExpect(jsonPath("$[0].type").value("BOOKING_REQUESTED"))
                .andExpect(jsonPath("$[0].bookingId").value(bookingId));
        changeStatus(provider.token(), bookingId, "CONFIRMED");
        mockMvc.perform(auth(customer, get("/api/v1/inbox/notifications/unread-count")))
                .andExpect(jsonPath("$.count").value(1));
        mockMvc.perform(auth(customer, json(post("/api/v1/inbox/bookings/" + bookingId + "/messages"), "{\"body\": \"Parça geldi mi?\"}")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.mine").value(true));
        mockMvc.perform(auth(provider.token(), json(post("/api/v1/inbox/bookings/" + bookingId + "/messages"), "{\"body\": \"Geldi, bekliyoruz.\"}")))
                .andExpect(status().isCreated());
        mockMvc.perform(auth(customer, get("/api/v1/inbox/bookings/" + bookingId + "/messages")))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[1].mine").value(false));
        mockMvc.perform(auth(registerCustomer(), get("/api/v1/inbox/bookings/" + bookingId + "/messages")))
                .andExpect(status().isNotFound());

        // The Messages tab: one conversation each side, unread until opened.
        mockMvc.perform(auth(provider.token(), json(post("/api/v1/inbox/bookings/" + bookingId + "/messages"), "{\"body\": \"Fren balatası da değişecek.\"}")))
                .andExpect(status().isCreated());
        mockMvc.perform(auth(customer, get("/api/v1/inbox/conversations/unread-count"))).andExpect(jsonPath("$.count").value(1));
        mockMvc.perform(auth(customer, get("/api/v1/inbox/conversations")))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].counterpart").value("Usta Oto Servis"))
                .andExpect(jsonPath("$[0].lastMessage").value("Fren balatası da değişecek."))
                .andExpect(jsonPath("$[0].lastMine").value(false))
                .andExpect(jsonPath("$[0].unread").value(1));
        mockMvc.perform(auth(provider.token(), get("/api/v1/inbox/conversations")))
                .andExpect(jsonPath("$[0].counterpart").value("Zeynep Kaya"))
                .andExpect(jsonPath("$[0].lastMine").value(true))
                .andExpect(jsonPath("$[0].unread").value(0));
        mockMvc.perform(auth(customer, get("/api/v1/inbox/bookings/" + bookingId + "/messages"))).andExpect(jsonPath("$", hasSize(3)));
        mockMvc.perform(auth(customer, get("/api/v1/inbox/conversations/unread-count"))).andExpect(jsonPath("$.count").value(0));
        mockMvc.perform(auth(customer, get("/api/v1/inbox/notifications")))
                .andExpect(jsonPath("$[0].type").value("NEW_MESSAGE"));
        mockMvc.perform(auth(customer, put("/api/v1/inbox/notifications/read-all"))).andExpect(status().isNoContent());
        mockMvc.perform(auth(customer, get("/api/v1/inbox/notifications/unread-count"))).andExpect(jsonPath("$.count").value(0));

        // Only a completed booking can be rated, and only once.
        mockMvc.perform(auth(customer, json(post("/api/v1/market/bookings/" + bookingId + "/review"), "{\"rating\": 5}")))
                .andExpect(jsonPath("$.code").value("REVIEW_NOT_ALLOWED"));
        changeStatus(provider.token(), bookingId, "COMPLETED");
        mockMvc.perform(auth(customer, json(post("/api/v1/market/bookings/" + bookingId + "/review"),
                        "{\"rating\": 4, \"comment\": \"Hızlı ve temiz iş\"}")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rating").value(4));
        mockMvc.perform(auth(customer, json(post("/api/v1/market/bookings/" + bookingId + "/review"), "{\"rating\": 5}")))
                .andExpect(jsonPath("$.code").value("REVIEW_ALREADY_EXISTS"));
        mockMvc.perform(auth(customer, get("/api/v1/market/businesses/" + provider.businessId())))
                .andExpect(jsonPath("$.ratingAverage").value(4.0))
                .andExpect(jsonPath("$.ratingCount").value(1));
        mockMvc.perform(auth(customer, get("/api/v1/market/businesses/" + provider.businessId() + "/reviews")))
                .andExpect(jsonPath("$[0].customerName").value("Zeynep K."))
                .andExpect(jsonPath("$[0].comment").value("Hızlı ve temiz iş"));

        // A photo on the review: only the reviewer adds it, both sides see it.
        byte[] reviewPng = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0x0D, 'I', 'H', 'D', 'R'};
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .multipart("/api/v1/market/bookings/" + bookingId + "/review/photos")
                        .file(new org.springframework.mock.web.MockMultipartFile("file", "is.png", "image/png", reviewPng))
                        .header(HttpHeaders.AUTHORIZATION, customer))
                .andExpect(status().isOk());
        String reviews = mockMvc.perform(auth(provider.token(), get("/api/v1/market/businesses/" + provider.businessId() + "/reviews")))
                .andExpect(jsonPath("$[0].photoIds", hasSize(1)))
                .andReturn().getResponse().getContentAsString();
        int reviewId = JsonPath.read(reviews, "$[0].id");
        int photoId = JsonPath.read(reviews, "$[0].photoIds[0]");
        mockMvc.perform(auth(registerCustomer(), get("/api/v1/market/businesses/" + provider.businessId()
                        + "/reviews/" + reviewId + "/photos/" + photoId)))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().contentType("image/png"));
        mockMvc.perform(auth(customer, get("/api/v1/market/businesses/" + provider.businessId() + "/reviews").param("sort", "LOWEST")))
                .andExpect(jsonPath("$[0].rating").value(4));
        mockMvc.perform(auth(customer, get("/api/v1/market/bookings")))
                .andExpect(jsonPath("$[0].rating").value(4));
    }

    @Test
    void askBeforeBookingAndFirstFreeSlot() throws Exception {
        Provider provider = registerProvider();
        String customer = registerCustomer();

        // The listing and the business page show the first slot that can still be booked.
        mockMvc.perform(auth(customer, get("/api/v1/market/businesses/" + provider.businessId())))
                .andExpect(jsonPath("$.nextFreeSlot").isNotEmpty());
        mockMvc.perform(auth(customer, get("/api/v1/market/businesses")))
                .andExpect(jsonPath("$[?(@.id == %d)].nextFreeSlot".formatted(provider.businessId())).isNotEmpty());

        // Only customers start a "Soru sor" thread; opening it twice gives the same one.
        mockMvc.perform(auth(provider.token(), post("/api/v1/inbox/businesses/" + provider.businessId() + "/inquiry")))
                .andExpect(status().isForbidden());
        int inquiryId = JsonPath.read(mockMvc.perform(auth(customer, post("/api/v1/inbox/businesses/" + provider.businessId() + "/inquiry")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(), "$.inquiryId");
        mockMvc.perform(auth(customer, post("/api/v1/inbox/businesses/" + provider.businessId() + "/inquiry")))
                .andExpect(jsonPath("$.inquiryId").value(inquiryId));
        // An empty thread is not listed yet.
        mockMvc.perform(auth(provider.token(), get("/api/v1/inbox/conversations"))).andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(auth(customer, json(post("/api/v1/inbox/inquiries/" + inquiryId + "/messages"),
                        "{\"body\": \"Balata değişimi ne kadar sürer?\"}")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.mine").value(true));
        mockMvc.perform(auth(provider.token(), get("/api/v1/inbox/conversations/unread-count"))).andExpect(jsonPath("$.count").value(1));
        mockMvc.perform(auth(provider.token(), get("/api/v1/inbox/conversations")))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].inquiryId").value(inquiryId))
                .andExpect(jsonPath("$[0].counterpart").value("Zeynep Kaya"))
                .andExpect(jsonPath("$[0].unread").value(1));
        mockMvc.perform(auth(provider.token(), get("/api/v1/inbox/inquiries/" + inquiryId + "/messages")))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].mine").value(false));
        mockMvc.perform(auth(provider.token(), get("/api/v1/inbox/conversations/unread-count"))).andExpect(jsonPath("$.count").value(0));
        mockMvc.perform(auth(provider.token(), json(post("/api/v1/inbox/inquiries/" + inquiryId + "/messages"),
                        "{\"body\": \"Yaklaşık bir saat.\"}")))
                .andExpect(status().isCreated());
        mockMvc.perform(auth(customer, get("/api/v1/inbox/conversations")))
                .andExpect(jsonPath("$[0].counterpart").value("Usta Oto Servis"))
                .andExpect(jsonPath("$[0].lastMessage").value("Yaklaşık bir saat."))
                .andExpect(jsonPath("$[0].unread").value(1));
        mockMvc.perform(auth(customer, get("/api/v1/inbox/notifications")))
                .andExpect(jsonPath("$[0].type").value("NEW_MESSAGE"));
        // Nobody else sees it.
        mockMvc.perform(auth(registerCustomer(), get("/api/v1/inbox/inquiries/" + inquiryId + "/messages")))
                .andExpect(status().isNotFound());
    }

    @Test
    void favouritesVehiclesAndReminders() throws Exception {
        Provider provider = registerProvider();
        String customer = registerCustomer();
        mockMvc.perform(auth(provider.token(), json(put("/api/v1/provider/business"), businessJson("\"closedDays\": [],"))))
                .andExpect(status().isOk());

        mockMvc.perform(auth(customer, put("/api/v1/market/favorites/" + provider.businessId()))).andExpect(status().isNoContent());
        mockMvc.perform(auth(customer, get("/api/v1/market/businesses").param("favorites", "true")))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].favorite").value(true));
        mockMvc.perform(auth(customer, delete("/api/v1/market/favorites/" + provider.businessId()))).andExpect(status().isNoContent());
        mockMvc.perform(auth(customer, get("/api/v1/market/businesses").param("favorites", "true")))
                .andExpect(jsonPath("$", hasSize(0)));

        LocalDate soon = LocalDate.now(ZONE).plusDays(10);
        mockMvc.perform(auth(customer, json(post("/api/v1/market/vehicles"), """
                        {"plate": "34 abc 123", "description": "Renault Clio 2019", "mileage": 84200, "inspectionDue": "%s"}
                        """.formatted(soon))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.plate").value("34ABC123"));
        mockMvc.perform(auth(customer, json(post("/api/v1/market/vehicles"), "{\"plate\": \"34ABC123\"}")))
                .andExpect(jsonPath("$.code").value("PLATE_ALREADY_REGISTERED"));
        mockMvc.perform(auth(customer, get("/api/v1/market/vehicles"))).andExpect(jsonPath("$", hasSize(1)));

        // Tomorrow's confirmed booking and the inspection in 10 days each get one reminder.
        LocalDate tomorrow = LocalDate.now(ZONE).plusDays(1);
        int bookingId = JsonPath.read(mockMvc.perform(auth(customer, json(post("/api/v1/market/bookings"),
                        bookingJson(provider.businessId(), tomorrow, "10:00"))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
        changeStatus(provider.token(), bookingId, "CONFIRMED");
        bookingService.sendReminders();
        vehicleService.sendInspectionReminders();
        bookingService.sendReminders();
        vehicleService.sendInspectionReminders();
        mockMvc.perform(auth(customer, get("/api/v1/inbox/notifications")))
                .andExpect(jsonPath("$[?(@.type == 'BOOKING_REMINDER')]", hasSize(1)))
                .andExpect(jsonPath("$[?(@.type == 'INSPECTION_DUE')]", hasSize(1)));

        // Notifications are for OtoViser accounts only.
        mockMvc.perform(get("/api/v1/inbox/notifications")).andExpect(status().isUnauthorized());
        mockMvc.perform(auth(customer, get("/api/v1/market/vehicles")))
                .andExpect(jsonPath("$[*].plate", not(hasItem("06XYZ1"))));
    }

    @Test
    void phonesRegisterForPushAndMoveToTheLastAccount() throws Exception {
        String first = registerCustomer();
        String second = registerCustomer();
        String device = "{\"token\": \"fcm-token-%s\", \"platform\": \"ANDROID\"}".formatted(UUID.randomUUID());

        mockMvc.perform(auth(first, json(put("/api/v1/inbox/devices"), device))).andExpect(status().isNoContent());
        mockMvc.perform(auth(second, json(put("/api/v1/inbox/devices"), device))).andExpect(status().isNoContent());
        mockMvc.perform(auth(first, json(post("/api/v1/inbox/devices/remove"), device))).andExpect(status().isNoContent());
        mockMvc.perform(auth(second, json(post("/api/v1/inbox/devices/remove"), device))).andExpect(status().isNoContent());
        mockMvc.perform(auth(first, json(put("/api/v1/inbox/devices"), "{\"token\": \"x\", \"platform\": \"WEB\"}")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void quotesOffersPhotosCampaignsAndMaintenance() throws Exception {
        String city = "Eskişehir-" + UUID.randomUUID().toString().substring(0, 5);
        Provider cheap = registerProviderIn(city);
        Provider dear = registerProviderIn(city);
        Provider elsewhere = registerProviderIn("Van");
        String customer = registerCustomer();
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0x0D, 'I', 'H', 'D', 'R'};

        // The customer asks for prices with a photo; only businesses in that city see it.
        int quoteId = JsonPath.read(mockMvc.perform(auth(customer, json(post("/api/v1/market/quotes"), """
                        {"category": "REPAIR", "city": "%s", "plate": "26 ab 100", "description": "Frenlerden ses geliyor, pedal yumuşadı."}
                        """.formatted(city))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andReturn().getResponse().getContentAsString(), "$.id");
        mockMvc.perform(multipart("/api/v1/market/quotes/" + quoteId + "/photos")
                        .file(new MockMultipartFile("file", "ariza.png", "image/png", png)).header(HttpHeaders.AUTHORIZATION, customer))
                .andExpect(jsonPath("$.photoIds", hasSize(1)));
        mockMvc.perform(auth(cheap.token(), get("/api/v1/provider/quotes")))
                .andExpect(jsonPath("$[?(@.id == %d)].customerName".formatted(quoteId)).value(hasItem("Zeynep K.")));
        mockMvc.perform(auth(elsewhere.token(), get("/api/v1/provider/quotes")))
                .andExpect(jsonPath("$[?(@.id == %d)]".formatted(quoteId), hasSize(0)));
        mockMvc.perform(auth(cheap.token(), get("/api/v1/inbox/notifications")))
                .andExpect(jsonPath("$[0].type").value("NEW_QUOTE_REQUEST"));

        mockMvc.perform(auth(dear.token(), json(put("/api/v1/provider/quotes/" + quoteId + "/offer"), "{\"min\": 4000, \"max\": 5000}")))
                .andExpect(jsonPath("$.myOffer.min").value(4000));
        mockMvc.perform(auth(cheap.token(), json(put("/api/v1/provider/quotes/" + quoteId + "/offer"),
                        "{\"min\": 2500, \"max\": 3000, \"note\": \"Balata ve disk değişimi\"}")))
                .andExpect(jsonPath("$.offerCount").value(2));
        String quote = mockMvc.perform(auth(customer, get("/api/v1/market/quotes/" + quoteId)))
                .andExpect(jsonPath("$.offers", hasSize(2)))
                .andExpect(jsonPath("$.offers[0].min").value(2500))
                .andReturn().getResponse().getContentAsString();
        int cheapOffer = JsonPath.read(quote, "$.offers[0].id");
        int photoId = JsonPath.read(quote, "$.photoIds[0]");
        mockMvc.perform(auth(cheap.token(), get("/api/v1/inbox/quotes/" + quoteId + "/photos/" + photoId)))
                .andExpect(status().isOk());

        mockMvc.perform(auth(customer, put("/api/v1/market/quotes/" + quoteId + "/offers/" + cheapOffer + "/accept")))
                .andExpect(jsonPath("$.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.acceptedOfferId").value(cheapOffer))
                .andExpect(jsonPath("$.offers[?(@.status == 'DECLINED')]", hasSize(1)));
        mockMvc.perform(auth(dear.token(), json(put("/api/v1/provider/quotes/" + quoteId + "/offer"), "{\"min\": 100}")))
                .andExpect(jsonPath("$.code").value("QUOTE_CLOSED"));
        mockMvc.perform(auth(cheap.token(), get("/api/v1/inbox/notifications")))
                .andExpect(jsonPath("$[0].type").value("OFFER_ACCEPTED"));

        // Booking photos are seen by both sides.
        mockMvc.perform(auth(customer, json(post("/api/v1/market/vehicles"), """
                        {"plate": "26AB100", "mileage": 60000, "lastMaintenanceDate": "%s", "lastMaintenanceKm": 46000,
                         "maintenanceIntervalKm": 15000, "maintenanceIntervalMonths": 12}
                        """.formatted(LocalDate.now(ZONE).minusMonths(5)))))
                .andExpect(jsonPath("$.nextMaintenanceKm").value(61000));
        LocalDate tomorrow = LocalDate.now(ZONE).plusDays(1);
        mockMvc.perform(auth(cheap.token(), json(put("/api/v1/provider/business"), businessJson("\"closedDays\": [],")
                        .replace("\"categories\": [\"REPAIR\", \"INSPECTION\"]", "\"categories\": [\"REPAIR\", \"MAINTENANCE\"]")
                        .replace("İzmir", city))))
                .andExpect(status().isOk());
        String booking = mockMvc.perform(auth(customer, json(post("/api/v1/market/bookings"), """
                        {"businessId": %d, "category": "MAINTENANCE", "date": "%s", "startTime": "10:00", "plate": "26AB100"}
                        """.formatted(cheap.businessId(), tomorrow))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        int bookingId = JsonPath.read(booking, "$.id");
        int bookingPhoto = JsonPath.read(mockMvc.perform(multipart("/api/v1/market/bookings/" + bookingId + "/photos")
                        .file(new MockMultipartFile("file", "hasar.png", "image/png", png)).header(HttpHeaders.AUTHORIZATION, customer))
                .andExpect(jsonPath("$.photoIds", hasSize(1))).andReturn().getResponse().getContentAsString(), "$.photoIds[0]");
        mockMvc.perform(auth(cheap.token(), get("/api/v1/inbox/bookings/" + bookingId + "/photos/" + bookingPhoto))).andExpect(status().isOk());
        mockMvc.perform(auth(dear.token(), get("/api/v1/inbox/bookings/" + bookingId + "/photos/" + bookingPhoto))).andExpect(status().isNotFound());

        // 60.000 km is within 1.000 km of the next maintenance at 61.000: one reminder.
        vehicleService.sendMaintenanceReminders();
        vehicleService.sendMaintenanceReminders();
        mockMvc.perform(auth(customer, get("/api/v1/inbox/notifications")))
                .andExpect(jsonPath("$[?(@.type == 'MAINTENANCE_DUE')]", hasSize(1)));

        // Completing the maintenance booking resets the cycle and shows up in the car's history.
        changeStatus(cheap.token(), bookingId, "CONFIRMED");
        changeStatus(cheap.token(), bookingId, "COMPLETED");
        String vehicles = mockMvc.perform(auth(customer, get("/api/v1/market/vehicles"))).andReturn().getResponse().getContentAsString();
        int vehicleId = JsonPath.read(vehicles, "$[0].id");
        mockMvc.perform(auth(customer, get("/api/v1/market/vehicles")))
                .andExpect(jsonPath("$[0].lastMaintenanceDate").value(tomorrow.toString()))
                .andExpect(jsonPath("$[0].nextMaintenanceKm").value(75000));
        mockMvc.perform(auth(customer, get("/api/v1/market/vehicles/" + vehicleId + "/history")))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].category").value("MAINTENANCE"));

        // Campaigns: running ones are listed by city, past or too long ones are refused.
        LocalDate today = LocalDate.now(ZONE);
        mockMvc.perform(auth(cheap.token(), json(post("/api/v1/provider/campaigns"), """
                        {"title": "Bakımda %%15 indirim", "category": "MAINTENANCE", "discountPercent": 15, "startsOn": "%s", "endsOn": "%s"}
                        """.formatted(today, today.plusDays(7)))))
                .andExpect(status().isCreated());
        mockMvc.perform(auth(cheap.token(), json(post("/api/v1/provider/campaigns"), """
                        {"title": "Uzun", "startsOn": "%s", "endsOn": "%s"}
                        """.formatted(today, today.plusDays(200)))))
                .andExpect(jsonPath("$.code").value("CAMPAIGN_DATES_INVALID"));
        mockMvc.perform(auth(customer, get("/api/v1/market/campaigns").param("city", city)))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].discountPercent").value(15));
        mockMvc.perform(auth(customer, get("/api/v1/market/campaigns").param("city", "Van")))
                .andExpect(jsonPath("$[?(@.businessId == %d)]".formatted(cheap.businessId()), hasSize(0)));
    }

    private Provider registerProviderIn(String city) throws Exception {
        String response = mockMvc.perform(json(post("/api/v1/auth/register/provider"), """
                        {"fullName": "Usta %s", "email": "%s", "password": "%s",
                         "business": {"name": "Servis %s", "phone": "02223334455", "city": "%s", "district": "Odunpazarı",
                                      "address": "Sanayi", "categories": ["REPAIR"]}}
                        """.formatted(city, UUID.randomUUID() + "@otoviser.test", PASSWORD, UUID.randomUUID().toString().substring(0, 4), city)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String token = "Bearer " + JsonPath.read(response, "$.accessToken");
        String business = mockMvc.perform(auth(token, get("/api/v1/provider/business"))).andReturn().getResponse().getContentAsString();
        return new Provider(token, JsonPath.read(business, "$.id"));
    }

    private record Provider(String token, int businessId) {
    }

    private void changeStatus(String token, int bookingId, String target) throws Exception {
        mockMvc.perform(auth(token, json(put("/api/v1/provider/bookings/" + bookingId + "/status"), "{\"status\": \"%s\"}".formatted(target))))
                .andExpect(status().isOk());
    }

    private static String businessJson(String extra) {
        return """
                {"name": "Usta Oto Servis", "phone": "02163334455", "city": "İzmir", "district": "Bornova",
                 "address": "Sanayi Sitesi 12. Sk. No: 4", "categories": ["REPAIR", "INSPECTION"], %s "slotCapacity": 2}
                """.formatted(extra);
    }

    private static String bookingJson(int businessId, LocalDate date, String time) {
        return """
                {"businessId": %d, "category": "REPAIR", "date": "%s", "startTime": "%s", "plate": "34 ABC 123"}
                """.formatted(businessId, date, time);
    }

    private Provider registerProvider() throws Exception {
        String response = mockMvc.perform(json(post("/api/v1/auth/register/provider"), """
                        {"fullName": "Mehmet Usta", "email": "%s", "password": "%s",
                         "business": {"name": "Usta Oto Servis", "phone": "02163334455", "city": "İzmir", "district": "Bornova",
                                      "address": "Sanayi Sitesi", "categories": ["REPAIR", "INSPECTION"]}}
                        """.formatted(UUID.randomUUID() + "@otoviser.test", PASSWORD)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String token = "Bearer " + JsonPath.read(response, "$.accessToken");
        String business = mockMvc.perform(auth(token, get("/api/v1/provider/business"))).andReturn().getResponse().getContentAsString();
        return new Provider(token, JsonPath.read(business, "$.id"));
    }

    private String registerCustomer() throws Exception {
        String response = mockMvc.perform(json(post("/api/v1/auth/register/customer"), """
                        {"fullName": "Zeynep Kaya", "email": "%s", "phone": "05320000000", "password": "%s"}
                        """.formatted(UUID.randomUUID() + "@otoviser.test", PASSWORD)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.read(response, "$.accessToken");
    }

    private static MockHttpServletRequestBuilder auth(String token, MockHttpServletRequestBuilder request) {
        return request.header(HttpHeaders.AUTHORIZATION, token);
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }
}
