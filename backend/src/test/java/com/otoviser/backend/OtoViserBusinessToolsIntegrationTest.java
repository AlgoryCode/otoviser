package com.otoviser.backend;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Technicians and their calendar, the owner's panel numbers and replies to reviews. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OtoViserBusinessToolsIntegrationTest {

    private static final String PASSWORD = "guclu-sifre-1";
    private static final ZoneId ZONE = ZoneId.of("Europe/Istanbul");

    @Autowired
    private com.otoviser.backend.market.service.CampaignNotificationService campaignNotifications;

    @Autowired
    private com.otoviser.backend.market.service.BookingService bookingService;

    @Autowired
    private com.otoviser.backend.market.repository.BookingRepository bookingRepository;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void techniciansSetCapacityAndTakeAssignments() throws Exception {
        String[] provider = registerProvider();
        String owner = provider[0];
        int businessId = Integer.parseInt(provider[1]);
        String customer = registerCustomer();
        LocalDate monday = LocalDate.now(ZONE).with(TemporalAdjusters.next(DayOfWeek.MONDAY));

        int ali = JsonPath.read(body(auth(owner, json(post("/api/v1/provider/staff"), "{\"name\": \"Ali Usta\", \"title\": \"Motor\"}"))), "$.id");
        int veli = JsonPath.read(body(auth(owner, json(post("/api/v1/provider/staff"), "{\"name\": \"Veli Usta\"}"))), "$.id");

        // Two technicians: two vehicles per slot, whatever slotCapacity says (1 by default).
        mockMvc.perform(auth(customer, get("/api/v1/market/businesses/" + businessId + "/slots").param("date", monday.toString())))
                .andExpect(jsonPath("$.capacity").value(2));
        mockMvc.perform(auth(customer, get("/api/v1/market/businesses/" + businessId + "/staff")))
                .andExpect(jsonPath("$", hasSize(2)));

        // The customer asks for Ali; Ali is then busy at 10:00 but the slot still has room for Veli.
        int first = JsonPath.read(body(auth(customer, json(post("/api/v1/market/bookings"), booking(businessId, monday, "10:00", "34 AAA 1", ali)))), "$.id");
        mockMvc.perform(auth(customer, get("/api/v1/market/businesses/" + businessId + "/slots")
                        .param("date", monday.toString()).param("staffId", String.valueOf(ali))))
                .andExpect(jsonPath("$.slots[?(@.time == '10:00:00')].available").value(false));
        mockMvc.perform(auth(customer, json(post("/api/v1/market/bookings"), booking(businessId, monday, "10:00", "34 BBB 2", ali))))
                .andExpect(jsonPath("$.code").value("STAFF_BUSY"));
        int second = JsonPath.read(body(auth(customer, json(post("/api/v1/market/bookings"), booking(businessId, monday, "10:00", "34 CCC 3", null)))), "$.id");
        mockMvc.perform(auth(customer, json(post("/api/v1/market/bookings"), booking(businessId, monday, "10:00", "34 DDD 4", null))))
                .andExpect(jsonPath("$.code").value("APPOINTMENT_SLOT_FULL"));

        // The owner cannot give the second job to Ali at the same time, but can give it to Veli.
        mockMvc.perform(auth(owner, json(put("/api/v1/provider/bookings/" + second + "/staff"), "{\"staffId\": %d}".formatted(ali))))
                .andExpect(jsonPath("$.code").value("STAFF_BUSY"));
        mockMvc.perform(auth(owner, json(put("/api/v1/provider/bookings/" + second + "/staff"), "{\"staffId\": %d}".formatted(veli))))
                .andExpect(jsonPath("$.staff.name").value("Veli Usta"));
        mockMvc.perform(auth(owner, get("/api/v1/provider/calendar").param("date", monday.toString())))
                .andExpect(jsonPath("$.staff", hasSize(2)))
                .andExpect(jsonPath("$.bookings", hasSize(2)))
                .andExpect(jsonPath("$.bookings[?(@.id == %d)].staff.name".formatted(first)).value("Ali Usta"));

        // Removing Ali frees his upcoming booking and brings the capacity down to one.
        mockMvc.perform(auth(owner, delete("/api/v1/provider/staff/" + ali))).andExpect(jsonPath("$.active").value(false));
        mockMvc.perform(auth(owner, get("/api/v1/provider/calendar").param("date", monday.toString())))
                .andExpect(jsonPath("$.capacity").value(1))
                .andExpect(jsonPath("$.bookings[?(@.id == %d)].staff".formatted(first)).value(org.hamcrest.Matchers.contains((Object) null)));
    }

    @Test
    void panelNumbersAndReviewReply() throws Exception {
        String[] provider = registerProvider();
        String owner = provider[0];
        int businessId = Integer.parseInt(provider[1]);
        String customer = registerCustomer();
        // Repair is priced 1000–2000 (estimate 1500).
        mockMvc.perform(auth(owner, json(put("/api/v1/provider/business"), """
                        {"name": "Panel Oto", "phone": "02163334455", "city": "İzmir", "district": "Bornova", "address": "Sanayi",
                         "categories": ["REPAIR", "INSPECTION"], "prices": [{"category": "REPAIR", "min": 1000, "max": 2000}]}
                        """))).andExpect(status().isOk());
        LocalDate monday = LocalDate.now(ZONE).with(TemporalAdjusters.next(DayOfWeek.MONDAY));
        int id = JsonPath.read(body(auth(customer, json(post("/api/v1/market/bookings"), booking(businessId, monday, "11:00", "35 PNL 1", null)))), "$.id");
        changeStatus(owner, id, "CONFIRMED");
        changeStatus(owner, id, "COMPLETED");
        mockMvc.perform(auth(customer, json(post("/api/v1/market/bookings/" + id + "/review"), "{\"rating\": 4, \"comment\": \"İyi iş\"}")))
                .andExpect(status().isOk());

        // Next Monday may fall in next month; the month report is checked only when it is this month.
        if (monday.getMonth() == LocalDate.now(ZONE).getMonth()) {
            mockMvc.perform(auth(owner, get("/api/v1/provider/reports").param("period", "MONTH")))
                    .andExpect(jsonPath("$.summary.revenue").value(1500))
                    .andExpect(jsonPath("$.summary.completed").value(1))
                    .andExpect(jsonPath("$.services[0].category").value("REPAIR"))
                    .andExpect(jsonPath("$.services[0].revenue").value(1500))
                    .andExpect(jsonPath("$.customers.total").value(1))
                    .andExpect(jsonPath("$.customers.newcomers").value(1));
        }
        mockMvc.perform(auth(owner, get("/api/v1/provider/reports").param("period", "YEAR")))
                .andExpect(jsonPath("$.series", hasSize(12)))
                .andExpect(jsonPath("$.ratings.average").value(4.0))
                .andExpect(jsonPath("$.ratings.stars[3]").value(1))
                .andExpect(jsonPath("$.ratings.unanswered").value(1));
        mockMvc.perform(auth(owner, get("/api/v1/provider/reports").param("period", "WEEK").param("offset", "1")))
                .andExpect(jsonPath("$.series", hasSize(7)))
                .andExpect(jsonPath("$.series[0].label").value("Pzt"));
        mockMvc.perform(auth(owner, get("/api/v1/provider/reports").param("period", "QUARTER")))
                .andExpect(jsonPath("$.series", hasSize(3)));

        int reviewId = JsonPath.read(body(auth(owner, get("/api/v1/provider/reviews"))), "$[0].id");
        mockMvc.perform(auth(owner, json(put("/api/v1/provider/reviews/" + reviewId + "/reply"), "{\"reply\": \"Teşekkür ederiz!\"}")))
                .andExpect(jsonPath("$.reply").value("Teşekkür ederiz!"));
        mockMvc.perform(auth(customer, get("/api/v1/market/businesses/" + businessId + "/reviews")))
                .andExpect(jsonPath("$[0].reply").value("Teşekkür ederiz!"));
        mockMvc.perform(auth(customer, get("/api/v1/inbox/notifications")))
                .andExpect(jsonPath("$[0].type").value("REVIEW_REPLY"));
        mockMvc.perform(auth(owner, get("/api/v1/provider/reports"))).andExpect(jsonPath("$.ratings.unanswered").value(0));
    }

    @Test
    void requestSearchAndCustomerList() throws Exception {
        String[] provider = registerProvider();
        String owner = provider[0];
        int businessId = Integer.parseInt(provider[1]);
        String customer = registerCustomer(); // "Zeynep Kaya"
        LocalDate monday = LocalDate.now(ZONE).with(TemporalAdjusters.next(DayOfWeek.MONDAY));
        int first = JsonPath.read(body(auth(customer, json(post("/api/v1/market/bookings"), booking(businessId, monday, "10:00", "34 ARA 34", null)))), "$.id");
        body(auth(customer, json(post("/api/v1/market/bookings"), booking(businessId, monday.plusDays(1), "10:00", "06 XYZ 06", null))));

        // Name with Turkish case, plate with spaces, and a day range.
        mockMvc.perform(auth(owner, get("/api/v1/provider/bookings").param("status", "REQUESTED").param("q", "zeynep KAYA")))
                .andExpect(jsonPath("$", hasSize(2)));
        mockMvc.perform(auth(owner, get("/api/v1/provider/bookings").param("status", "REQUESTED").param("q", "34 ara")))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].plate").value("34ARA34"));
        mockMvc.perform(auth(owner, get("/api/v1/provider/bookings").param("status", "REQUESTED")
                        .param("from", monday.plusDays(1).toString()).param("to", monday.plusDays(1).toString())))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].plate").value("06XYZ06"));

        // Saving from a booking twice keeps one record; the history follows the account.
        int saved = JsonPath.read(body(auth(owner, post("/api/v1/provider/bookings/" + first + "/save-customer"))), "$.id");
        mockMvc.perform(auth(owner, post("/api/v1/provider/bookings/" + first + "/save-customer")))
                .andExpect(jsonPath("$.id").value(saved))
                .andExpect(jsonPath("$.linked").value(true))
                .andExpect(jsonPath("$.bookings").value(2));
        mockMvc.perform(auth(owner, get("/api/v1/provider/customers/" + saved)))
                .andExpect(jsonPath("$.customer.plates[0]").value("34ARA34"))
                .andExpect(jsonPath("$.history", hasSize(2)));

        // A walk-in customer typed in by the business; found by phone or plate.
        mockMvc.perform(auth(owner, json(post("/api/v1/provider/customers"), """
                        {"fullName": "Kemal Şahin", "phone": "0532 111 22 33", "plates": ["35 kml 35"], "note": "Filo müşterisi"}
                        """)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.linked").value(false))
                .andExpect(jsonPath("$.plates[0]").value("35KML35"));
        mockMvc.perform(auth(owner, get("/api/v1/provider/customers").param("q", "35kml"))).andExpect(jsonPath("$", hasSize(1)));
        mockMvc.perform(auth(owner, get("/api/v1/provider/customers").param("q", "şahin"))).andExpect(jsonPath("$[0].fullName").value("Kemal Şahin"));
        mockMvc.perform(auth(owner, get("/api/v1/provider/customers"))).andExpect(jsonPath("$", hasSize(2)));
        // Another business sees none of it.
        String other = registerProvider()[0];
        mockMvc.perform(auth(other, get("/api/v1/provider/customers/" + saved))).andExpect(status().isNotFound());
    }

    @Test
    void bookingWithCampaignIsTrackedInReports() throws Exception {
        String[] provider = registerProvider();
        String owner = provider[0];
        int businessId = Integer.parseInt(provider[1]);
        String customer = registerCustomer();
        mockMvc.perform(auth(owner, json(put("/api/v1/provider/business"), """
                        {"name": "Kampanya Oto", "phone": "02163334455", "city": "İzmir", "district": "Bornova", "address": "Sanayi",
                         "categories": ["REPAIR", "INSPECTION"], "prices": [{"category": "REPAIR", "min": 1000}]}
                        """))).andExpect(status().isOk());
        LocalDate today = LocalDate.now(ZONE);
        LocalDate monday = today.with(TemporalAdjusters.next(DayOfWeek.MONDAY));
        int repair = JsonPath.read(body(auth(owner, json(post("/api/v1/provider/campaigns"), """
                        {"title": "Tamirde %%20", "category": "REPAIR", "discountPercent": 20, "startsOn": "%s", "endsOn": "%s"}
                        """.formatted(today, monday)))), "$.id");
        String created0 = body(auth(owner, json(post("/api/v1/provider/campaigns"), """
                        {"title": "Muayene", "category": "INSPECTION", "startsOn": "%s", "endsOn": "%s", "action": "CALL"}
                        """.formatted(today, monday))));
        int inspection = JsonPath.read(created0, "$.id");
        // The business picks the card's button; it defaults to "Randevu al".
        assertThat((String) JsonPath.read(created0, "$.action")).isEqualTo("CALL");
        assertThat((String) JsonPath.read(created0, "$.businessPhone")).isEqualTo("02163334455");
        mockMvc.perform(auth(customer, get("/api/v1/market/businesses/" + businessId + "/campaigns")))
                .andExpect(jsonPath("$[?(@.id == " + repair + ")].action").value("BOOK"));

        // Wrong service, a day after the campaign ends, another business's campaign.
        mockMvc.perform(auth(customer, json(post("/api/v1/market/bookings"), booking(businessId, monday, "10:00", "34 KMP 1", null, inspection))))
                .andExpect(jsonPath("$.code").value("CAMPAIGN_NOT_APPLICABLE"));
        mockMvc.perform(auth(customer, json(post("/api/v1/market/bookings"), booking(businessId, monday.plusDays(1), "10:00", "34 KMP 1", null, repair))))
                .andExpect(jsonPath("$.code").value("CAMPAIGN_NOT_APPLICABLE"));
        int otherBusiness = Integer.parseInt(registerProvider()[1]);
        mockMvc.perform(auth(customer, json(post("/api/v1/market/bookings"), booking(otherBusiness, monday, "10:00", "34 KMP 1", null, repair))))
                .andExpect(status().isNotFound());

        String created = body(auth(customer, json(post("/api/v1/market/bookings"), booking(businessId, monday, "10:00", "34 KMP 1", null, repair))));
        int id = JsonPath.read(created, "$.id");
        assertThat((String) JsonPath.read(created, "$.campaign.title")).isEqualTo("Tamirde %20");
        mockMvc.perform(auth(owner, get("/api/v1/inbox/notifications")))
                .andExpect(jsonPath("$[0].body").value(org.hamcrest.Matchers.containsString("Kampanya: Tamirde %20")));
        changeStatus(owner, id, "CONFIRMED");
        changeStatus(owner, id, "COMPLETED");

        if (monday.getYear() == today.getYear()) {
            mockMvc.perform(auth(owner, get("/api/v1/provider/reports").param("period", "YEAR")))
                    .andExpect(jsonPath("$.campaigns", hasSize(1)))
                    .andExpect(jsonPath("$.campaigns[0].id").value(repair))
                    .andExpect(jsonPath("$.campaigns[0].bookings").value(1))
                    .andExpect(jsonPath("$.campaigns[0].completed").value(1))
                    .andExpect(jsonPath("$.campaigns[0].newCustomers").value(1))
                    .andExpect(jsonPath("$.campaigns[0].revenue").value(800));
        }

        // An optional image: the owner adds and replaces it, both roles can load it, removing clears it.
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0x0D, 'I', 'H', 'D', 'R'};
        String withPhoto = mockMvc.perform(multipart(HttpMethod.PUT, "/api/v1/provider/campaigns/" + repair + "/photo")
                        .file(new MockMultipartFile("file", "kampanya.png", "image/png", png)).header(HttpHeaders.AUTHORIZATION, owner))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String version = JsonPath.read(withPhoto, "$.photoVersion");
        mockMvc.perform(auth(customer, get("/api/v1/market/businesses/" + businessId + "/campaigns")))
                .andExpect(jsonPath("$[?(@.id == " + repair + ")].photoVersion").value(version));
        mockMvc.perform(auth(customer, get("/api/v1/market/businesses/" + businessId + "/campaigns/" + repair + "/photo")))
                .andExpect(status().isOk()).andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().bytes(png));
        mockMvc.perform(auth(owner, get("/api/v1/market/businesses/" + businessId + "/campaigns/" + repair + "/photo"))).andExpect(status().isOk());
        mockMvc.perform(multipart(HttpMethod.PUT, "/api/v1/provider/campaigns/" + repair + "/photo")
                        .file(new MockMultipartFile("file", "x.txt", "text/plain", "metin".getBytes())).header(HttpHeaders.AUTHORIZATION, owner))
                .andExpect(jsonPath("$.code").value("PHOTO_INVALID"));
        mockMvc.perform(auth(owner, delete("/api/v1/provider/campaigns/" + repair + "/photo"))).andExpect(jsonPath("$.photoVersion").doesNotExist());
        mockMvc.perform(auth(customer, get("/api/v1/market/businesses/" + businessId + "/campaigns/" + repair + "/photo")))
                .andExpect(status().isNotFound());

        // Deleting the campaign keeps its name on the booking.
        mockMvc.perform(auth(owner, delete("/api/v1/provider/campaigns/" + repair))).andExpect(status().is2xxSuccessful());
        mockMvc.perform(auth(customer, get("/api/v1/market/bookings")))
                .andExpect(jsonPath("$[0].id").value(id))
                .andExpect(jsonPath("$[0].campaign.title").value("Tamirde %20"))
                .andExpect(jsonPath("$[0].campaign.discountPercent").value(20))
                .andExpect(jsonPath("$[0].campaign.id").doesNotExist());
    }

    @Test
    void campaignNotificationsReachKnownCustomersWhoAgreed() throws Exception {
        String[] provider = registerProvider();
        String owner = provider[0];
        int businessId = Integer.parseInt(provider[1]);
        String fan = registerCustomer();       // favourite, says yes
        String regular = registerCustomer();   // had a job done, never asked
        String muted = registerCustomer();     // favourite, says yes, then mutes this business
        String declined = registerCustomer();  // favourite, says no
        String stranger = registerCustomer();  // says yes, never met the business
        for (String c : List.of(fan, muted, declined)) {
            mockMvc.perform(auth(c, put("/api/v1/market/favorites/" + businessId))).andExpect(status().is2xxSuccessful());
        }
        LocalDate monday = LocalDate.now(ZONE).with(TemporalAdjusters.next(DayOfWeek.MONDAY));
        int job = JsonPath.read(body(auth(regular, json(post("/api/v1/market/bookings"), booking(businessId, monday, "10:00", "34 BLD 1", null)))), "$.id");
        changeStatus(owner, job, "CONFIRMED");
        changeStatus(owner, job, "COMPLETED");
        mockMvc.perform(auth(regular, get("/api/v1/market/campaign-consent"))).andExpect(jsonPath("$.enabled").doesNotExist());
        for (String c : List.of(fan, muted, stranger)) {
            mockMvc.perform(auth(c, json(put("/api/v1/market/campaign-consent"), "{\"enabled\": true}"))).andExpect(jsonPath("$.enabled").value(true));
        }
        mockMvc.perform(auth(declined, json(put("/api/v1/market/campaign-consent"), "{\"enabled\": false}"))).andExpect(status().isOk());
        mockMvc.perform(auth(muted, json(put("/api/v1/market/businesses/" + businessId + "/campaign-notifications"), "{\"enabled\": false}")))
                .andExpect(status().isNoContent());

        LocalDate today = LocalDate.now(ZONE);
        int first = JsonPath.read(body(auth(owner, json(post("/api/v1/provider/campaigns"), """
                        {"title": "Kışa özel bakım", "discountPercent": 20, "startsOn": "%s", "endsOn": "%s"}
                        """.formatted(today, today.plusDays(10))))), "$.id");
        campaignNotifications.sendDue();

        mockMvc.perform(auth(fan, get("/api/v1/inbox/notifications")))
                .andExpect(jsonPath("$[0].type").value("CAMPAIGN"))
                .andExpect(jsonPath("$[0].campaignId").value(first))
                .andExpect(jsonPath("$[0].title").value("Usta Oto"))
                .andExpect(jsonPath("$[0].body").value(org.hamcrest.Matchers.startsWith("%20 · Kışa özel bakım · Son gün")));
        for (String c : List.of(regular, muted, declined, stranger)) {
            mockMvc.perform(auth(c, get("/api/v1/inbox/notifications")))
                    .andExpect(jsonPath("$[?(@.type == 'CAMPAIGN')]", hasSize(0)));
        }
        mockMvc.perform(auth(owner, get("/api/v1/provider/campaigns")))
                .andExpect(jsonPath("$[0].notifiedCount").value(1));

        // A second campaign the same week is not sent again; it still counts as announced.
        int second = JsonPath.read(body(auth(owner, json(post("/api/v1/provider/campaigns"), """
                        {"title": "Lastik değişimi", "startsOn": "%s", "endsOn": "%s"}
                        """.formatted(today, today.plusDays(10))))), "$.id");
        campaignNotifications.sendDue();
        mockMvc.perform(auth(fan, get("/api/v1/inbox/notifications")))
                .andExpect(jsonPath("$[?(@.type == 'CAMPAIGN')]", hasSize(1)));
        mockMvc.perform(auth(owner, get("/api/v1/provider/campaigns")))
                .andExpect(jsonPath("$[?(@.id == " + second + ")].notifiedCount").value(0));

        // From the notification: the campaign, and the switch for this business.
        mockMvc.perform(auth(fan, get("/api/v1/market/campaigns/" + first)))
                .andExpect(jsonPath("$.campaign.title").value("Kışa özel bakım"))
                .andExpect(jsonPath("$.running").value(true))
                .andExpect(jsonPath("$.notifications").value(true))
                .andExpect(jsonPath("$.consent").value(true));
        mockMvc.perform(auth(fan, json(put("/api/v1/market/businesses/" + businessId + "/campaign-notifications"), "{\"enabled\": false}")))
                .andExpect(status().isNoContent());
        mockMvc.perform(auth(fan, get("/api/v1/market/campaigns/" + first))).andExpect(jsonPath("$.notifications").value(false));
        mockMvc.perform(auth(fan, json(put("/api/v1/market/businesses/" + businessId + "/campaign-notifications"), "{\"enabled\": true}")))
                .andExpect(status().isNoContent());
        mockMvc.perform(auth(fan, get("/api/v1/market/campaigns/" + first))).andExpect(jsonPath("$.notifications").value(true));
    }

    @Test
    void searchSortsFiltersAndMeasuresDistance() throws Exception {
        String city = "Bursa-" + UUID.randomUUID().toString().substring(0, 6);
        String near = registerProviderIn(city, "Yakın Oto", 1500, 2500);   // ~1 km from the customer, cheaper
        String far = registerProviderIn(city, "Uzak Oto", 3000, 4000);     // ~10 km away, better rated later
        registerProviderIn(city, "Konumsuz Oto", null, null);             // no position, no prices
        mockMvc.perform(auth(near, json(put("/api/v1/provider/business/location"), "{\"latitude\": 40.1900, \"longitude\": 29.0600}")))
                .andExpect(jsonPath("$.latitude").value(40.19));
        mockMvc.perform(auth(far, json(put("/api/v1/provider/business/location"), "{\"latitude\": 40.2700, \"longitude\": 29.1200}")))
                .andExpect(status().isOk());
        mockMvc.perform(auth(far, json(put("/api/v1/provider/business/location"), "{\"latitude\": 95, \"longitude\": 29}")))
                .andExpect(status().isBadRequest());
        String customer = registerCustomer();

        mockMvc.perform(auth(customer, get("/api/v1/market/businesses").param("city", city).param("sort", "DISTANCE")
                        .param("lat", "40.1820").param("lng", "29.0660")))
                .andExpect(jsonPath("$[0].name").value("Yakın Oto"))
                .andExpect(jsonPath("$[0].distanceKm").value(1.0))
                .andExpect(jsonPath("$[1].name").value("Uzak Oto"))
                .andExpect(jsonPath("$[2].name").value("Konumsuz Oto"))
                .andExpect(jsonPath("$[2].distanceKm").doesNotExist());
        // Farthest first; the one with no position still last.
        mockMvc.perform(auth(customer, get("/api/v1/market/businesses").param("city", city).param("sort", "DISTANCE")
                        .param("desc", "true").param("lat", "40.1820").param("lng", "29.0660")))
                .andExpect(jsonPath("$[0].name").value("Uzak Oto"))
                .andExpect(jsonPath("$[2].name").value("Konumsuz Oto"));
        mockMvc.perform(auth(customer, get("/api/v1/market/businesses").param("city", city).param("sort", "PRICE")))
                .andExpect(jsonPath("$[0].name").value("Yakın Oto"))
                .andExpect(jsonPath("$[2].name").value("Konumsuz Oto"));
        mockMvc.perform(auth(customer, get("/api/v1/market/businesses").param("city", city).param("sort", "PRICE").param("desc", "true")))
                .andExpect(jsonPath("$[0].name").value("Uzak Oto"))
                .andExpect(jsonPath("$[2].name").value("Konumsuz Oto"));
        // Z→A.
        mockMvc.perform(auth(customer, get("/api/v1/market/businesses").param("city", city).param("desc", "true")))
                .andExpect(jsonPath("$[0].name").value("Yakın Oto"))
                .andExpect(jsonPath("$[2].name").value("Konumsuz Oto"));
        // Price range overlapping 2800–3200: only the far one; any price filter drops the unpriced one.
        mockMvc.perform(auth(customer, get("/api/v1/market/businesses").param("city", city).param("minPrice", "2800").param("maxPrice", "3200")))
                .andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].name").value("Uzak Oto"));
        mockMvc.perform(auth(customer, get("/api/v1/market/businesses").param("city", city).param("maxPrice", "2000")))
                .andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].name").value("Yakın Oto"));
        // Nobody here is verified.
        mockMvc.perform(auth(customer, get("/api/v1/market/businesses").param("city", city).param("verified", "true")))
                .andExpect(jsonPath("$", hasSize(0)));

        // A review lifts the far one to the top of "Puana göre".
        int farId = JsonPath.read(body(auth(far, get("/api/v1/provider/business"))), "$.id");
        LocalDate monday = LocalDate.now(ZONE).with(TemporalAdjusters.next(DayOfWeek.MONDAY));
        int id = JsonPath.read(body(auth(customer, json(post("/api/v1/market/bookings"), booking(farId, monday, "10:00", "16 SRT 16", null)))), "$.id");
        changeStatus(far, id, "CONFIRMED");
        changeStatus(far, id, "COMPLETED");
        mockMvc.perform(auth(customer, json(post("/api/v1/market/bookings/" + id + "/review"), "{\"rating\": 5}"))).andExpect(status().isOk());
        mockMvc.perform(auth(customer, get("/api/v1/market/businesses").param("city", city).param("sort", "RATING").param("desc", "true")))
                .andExpect(jsonPath("$[0].name").value("Uzak Oto"));
        // Lowest first: the rated one is the only one with a score, so still first; unrated ones follow.
        mockMvc.perform(auth(customer, get("/api/v1/market/businesses").param("city", city).param("sort", "RATING")))
                .andExpect(jsonPath("$[0].name").value("Uzak Oto"));
    }

    @Test
    void reviewReminderComesHoursAfterCompletionOnce() throws Exception {
        String[] provider = registerProvider();
        String owner = provider[0];
        int businessId = Integer.parseInt(provider[1]);
        String customer = registerCustomer();
        LocalDate monday = LocalDate.now(ZONE).with(TemporalAdjusters.next(DayOfWeek.MONDAY));
        int unreviewed = JsonPath.read(body(auth(customer, json(post("/api/v1/market/bookings"), booking(businessId, monday, "10:00", "34 REV 1", null)))), "$.id");
        int reviewed = JsonPath.read(body(auth(customer, json(post("/api/v1/market/bookings"), booking(businessId, monday, "11:00", "34 REV 2", null)))), "$.id");
        for (int id : List.of(unreviewed, reviewed)) {
            changeStatus(owner, id, "CONFIRMED");
            changeStatus(owner, id, "COMPLETED");
        }
        mockMvc.perform(auth(customer, json(post("/api/v1/market/bookings/" + reviewed + "/review"), "{\"rating\": 4}"))).andExpect(status().isOk());

        // Just completed: too early.
        bookingService.sendReviewReminders();
        mockMvc.perform(auth(customer, get("/api/v1/inbox/notifications")))
                .andExpect(jsonPath("$[?(@.type == 'REVIEW_REMINDER')]", hasSize(0)));

        // Four hours later: one reminder, for the one not reviewed; never twice.
        for (int id : List.of(unreviewed, reviewed)) {
            com.otoviser.backend.market.model.Booking b = bookingRepository.findById((long) id).orElseThrow();
            b.setCompletedAt(java.time.Instant.now().minus(java.time.Duration.ofHours(4)));
            bookingRepository.save(b);
        }
        bookingService.sendReviewReminders();
        bookingService.sendReviewReminders();
        mockMvc.perform(auth(customer, get("/api/v1/inbox/notifications")))
                .andExpect(jsonPath("$[?(@.type == 'REVIEW_REMINDER')]", hasSize(1)))
                .andExpect(jsonPath("$[?(@.type == 'REVIEW_REMINDER')].bookingId").value(unreviewed))
                .andExpect(jsonPath("$[?(@.type == 'REVIEW_REMINDER')].title").value("Nasıldı?"));
    }

    /** @return the owner's token; {@code min == null} = no prices */
    private String registerProviderIn(String city, String name, Integer min, Integer max) throws Exception {
        String token = registerProvider()[0];
        String prices = min == null ? "[]" : "[{\"category\": \"REPAIR\", \"min\": %d, \"max\": %d}]".formatted(min, max);
        mockMvc.perform(auth(token, json(put("/api/v1/provider/business"), """
                        {"name": "%s", "phone": "02243334455", "city": "%s", "district": "Nilüfer", "address": "Sanayi",
                         "categories": ["REPAIR"], "prices": %s}
                        """.formatted(name, city, prices)))).andExpect(status().isOk());
        return token;
    }

    @Test
    void verifiedBadgeCanBeRequestedWithTaxNumber() throws Exception {
        String[] provider = registerProvider();
        String owner = provider[0];
        int businessId = Integer.parseInt(provider[1]);
        mockMvc.perform(auth(owner, json(put("/api/v1/provider/business/tax-number"), "{\"taxNumber\": \"1234567891\", \"taxOffice\": \"Kadıköy\"}")))
                .andExpect(jsonPath("$.code").value("TAX_NUMBER_INVALID"));
        mockMvc.perform(auth(owner, json(put("/api/v1/provider/business/tax-number"), "{\"taxNumber\": \"123\", \"taxOffice\": \"Kadıköy\"}")))
                .andExpect(jsonPath("$.code").value("TAX_NUMBER_INVALID"));
        // Spaces are fine; the application goes to review.
        mockMvc.perform(auth(owner, json(put("/api/v1/provider/business/tax-number"), "{\"taxNumber\": \"123 456 7890\", \"taxOffice\": \" Kadıköy \"}")))
                .andExpect(jsonPath("$.verification").value("PENDING"))
                .andExpect(jsonPath("$.taxNumber").value("1234567890"))
                .andExpect(jsonPath("$.taxOffice").value("Kadıköy"));
        // A sole trader uses the TCKN.
        mockMvc.perform(auth(owner, json(put("/api/v1/provider/business/tax-number"), "{\"taxNumber\": \"10000000146\", \"taxOffice\": \"Kadıköy\"}")))
                .andExpect(jsonPath("$.taxNumber").value("10000000146"));
        // Customers never see it.
        String customer = registerCustomer();
        mockMvc.perform(auth(customer, get("/api/v1/market/businesses/" + businessId)))
                .andExpect(jsonPath("$.taxNumber").doesNotExist())
                .andExpect(jsonPath("$.verification").doesNotExist());
    }

    @Test
    void conversationsCanBeSearchedByNamePlateAndMessages() throws Exception {
        String[] provider = registerProvider();
        String owner = provider[0];
        int businessId = Integer.parseInt(provider[1]);
        String customer = registerCustomer(); // "Zeynep Kaya"
        LocalDate monday = LocalDate.now(ZONE).with(TemporalAdjusters.next(DayOfWeek.MONDAY));
        int brakes = JsonPath.read(body(auth(customer, json(post("/api/v1/market/bookings"), booking(businessId, monday, "10:00", "34 SRC 1", null)))), "$.id");
        int other = JsonPath.read(body(auth(customer, json(post("/api/v1/market/bookings"), booking(businessId, monday, "11:00", "06 SRC 2", null)))), "$.id");
        mockMvc.perform(auth(customer, json(post("/api/v1/inbox/bookings/" + brakes + "/messages"), "{\"body\": \"Merhaba, ön BALATALAR ses yapıyor; fren pedalı da yumuşak geliyor. Pazartesi bakabilir misiniz?\"}")))
                .andExpect(status().is2xxSuccessful());
        mockMvc.perform(auth(owner, json(post("/api/v1/inbox/bookings/" + brakes + "/messages"), "{\"body\": \"Tabii, getirin.\"}")))
                .andExpect(status().is2xxSuccessful());
        mockMvc.perform(auth(customer, json(post("/api/v1/inbox/bookings/" + other + "/messages"), "{\"body\": \"Yağ değişimi ne kadar sürer?\"}")))
                .andExpect(status().is2xxSuccessful());

        // An older message, Turkish case: only that conversation, with the words in the snippet.
        mockMvc.perform(auth(owner, get("/api/v1/inbox/conversations").param("q", "balatalar")))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].bookingId").value(brakes))
                .andExpect(jsonPath("$[0].match").value(org.hamcrest.Matchers.containsString("BALATALAR")));
        // Name matches both, without a snippet; plate with a space matches one.
        mockMvc.perform(auth(owner, get("/api/v1/inbox/conversations").param("q", "ZEYNEP")))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].match").doesNotExist());
        mockMvc.perform(auth(customer, get("/api/v1/inbox/conversations").param("q", "06 src")))
                .andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].bookingId").value(other));
        mockMvc.perform(auth(customer, get("/api/v1/inbox/conversations").param("q", "egzoz")))
                .andExpect(jsonPath("$", hasSize(0)));
        mockMvc.perform(auth(customer, get("/api/v1/inbox/conversations"))).andExpect(jsonPath("$", hasSize(2)));
    }

    private static String booking(int businessId, LocalDate date, String time, String plate, Integer staffId) {
        return """
                {"businessId": %d, "category": "REPAIR", "date": "%s", "startTime": "%s", "plate": "%s", "staffId": %s}
                """.formatted(businessId, date, time, plate, staffId);
    }

    private static String booking(int businessId, LocalDate date, String time, String plate, Integer staffId, int campaignId) {
        return """
                {"businessId": %d, "category": "REPAIR", "date": "%s", "startTime": "%s", "plate": "%s", "staffId": %s, "campaignId": %d}
                """.formatted(businessId, date, time, plate, staffId, campaignId);
    }

    private void changeStatus(String token, int bookingId, String target) throws Exception {
        mockMvc.perform(auth(token, json(put("/api/v1/provider/bookings/" + bookingId + "/status"), "{\"status\": \"%s\"}".formatted(target))))
                .andExpect(status().isOk());
    }

    /** @return token, business id */
    private String[] registerProvider() throws Exception {
        String response = body(json(post("/api/v1/auth/register/provider"), """
                {"fullName": "Mehmet Usta", "email": "%s", "password": "%s",
                 "business": {"name": "Usta Oto", "phone": "02163334455", "city": "İzmir", "district": "Bornova",
                              "address": "Sanayi", "categories": ["REPAIR", "INSPECTION"]}}
                """.formatted(UUID.randomUUID() + "@otoviser.test", PASSWORD)));
        String token = "Bearer " + JsonPath.read(response, "$.accessToken");
        int id = JsonPath.read(body(auth(token, get("/api/v1/provider/business"))), "$.id");
        return new String[]{token, String.valueOf(id)};
    }

    private String registerCustomer() throws Exception {
        String response = body(json(post("/api/v1/auth/register/customer"), """
                {"fullName": "Zeynep Kaya", "email": "%s", "phone": "05320000000", "password": "%s"}
                """.formatted(UUID.randomUUID() + "@otoviser.test", PASSWORD)));
        return "Bearer " + JsonPath.read(response, "$.accessToken");
    }

    private String body(MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request).andReturn().getResponse().getContentAsString();
    }

    private static MockHttpServletRequestBuilder auth(String token, MockHttpServletRequestBuilder request) {
        return request.header(HttpHeaders.AUTHORIZATION, token);
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }
}
