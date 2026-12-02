package com.example.transactionledgerbe.intgration;


import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import com.example.transactionledgerbe.TransactionLedgerBeApplication;
import com.example.transactionledgerbe.TestcontainersConfiguration;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.startsWith;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;


@SpringBootTest(classes = TransactionLedgerBeApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class TransactionApiIntegrationTest {

    private static final String ABD_EMAIL = "abd@example.com";
    private static final String ABD_PASSWORD = "Abd#2026pass";
    private static final String BOB_EMAIL = "bob@example.com";
    private static final String BOB_PASSWORD = "Bob#2026pass";
    private static final String IBAN = "GB82WEST12345698765432";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private String abdToken;
    private String bobToken;

    @BeforeEach
    void logIn() throws Exception {
        abdToken = login(ABD_EMAIL, ABD_PASSWORD);
        bobToken = login(BOB_EMAIL, BOB_PASSWORD);
    }



    @Test
    void loginWithValidCredentialsReturnsAToken() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson(ABD_EMAIL, ABD_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresInSeconds").value(1800));
    }

    @Test
    void loginTreatsTheEmailCaseInsensitively() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson("ABD@Example.COM", ABD_PASSWORD)))
                .andExpect(status().isOk());
    }

    @Test
    void wrongPasswordAndUnknownEmailGiveTheSameAnswer() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson(ABD_EMAIL, "Wrong@password1")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").value("Invalid email or password"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson("nobody@example.com", "Whatever@123")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password"));
    }

    @Test
    void loginWithInvalidFieldsIsA422WithFieldErrors() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson("not-an-email", "x")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errors[*].field", hasItem("email")));
    }

    @Test
    void protectedEndpointsRejectRequestsWithoutAToken() throws Exception {
        mockMvc.perform(get("/api/transactions"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(post("/api/transactions")
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(transactionJson("10.00", "EUR", "x", IBAN)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void protectedEndpointsRejectAGarbageToken() throws Exception {
        mockMvc.perform(get("/api/transactions").header(HttpHeaders.AUTHORIZATION, "Bearer not.a.jwt"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/transactions").header(HttpHeaders.AUTHORIZATION, "Basic abc"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void healthEndpointAndOpenApiSpecArePublic() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openapi", startsWith("3.0")))
                .andExpect(jsonPath("$.paths['/api/auth/login'].post.summary").value("Sign in"))
                .andExpect(jsonPath("$.paths['/api/transactions'].get.summary")
                        .value("List the authenticated user's transactions"))
                .andExpect(jsonPath("$.paths['/api/transactions'].get.description")
                        .value(containsString("inclusive UTC days")))
                .andExpect(jsonPath("$.paths['/api/transactions'].post.responses['201'].description")
                        .value(containsString("Transaction created")))
                .andExpect(jsonPath("$.paths['/api/transactions'].post.responses['200'].description")
                        .value(containsString("Idempotent-Replayed")));
    }


    @Test
    void corsPreflightIsAllowedForTheFrontendOrigin() throws Exception {
        mockMvc.perform(options("/api/transactions")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "authorization,content-type,idempotency-key"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
    }

    @Test
    void corsPreflightIsRefusedForAnyOtherOrigin() throws Exception {
        mockMvc.perform(options("/api/transactions")
                        .header("Origin", "http://evil.example")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden());
    }

    
    @Test
    void createReturns201WithoutLocationAndWithNormalizedValues() throws Exception {
        postTransaction(abdToken, UUID.randomUUID(),
                transactionJson("250.00", "EUR", marker(), "gb82 west 1234 5698 7654 32"))
                .andExpect(status().isCreated())
                .andExpect(header().doesNotExist("Location"))
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.amount").value(250.00))
                .andExpect(jsonPath("$.counterpartyIban").value(IBAN));
    }

    @Test
    void repeatingTheSameRequestReplaysTheOriginalInsteadOfCreatingASecondOne() throws Exception {
        UUID key = UUID.randomUUID();
        String body = transactionJson("250.00", "EUR", marker(), IBAN);

        String first = postTransaction(abdToken, key, body)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(first, "$.id");

        postTransaction(abdToken, key, body)
                .andExpect(status().isOk())
                .andExpect(header().string("Idempotent-Replayed", "true"))
                .andExpect(jsonPath("$.id").value(id));

        Integer rows = jdbcTemplate.queryForObject(
                "select count(*) from transactions where idempotency_key = ?", Integer.class, key);
        assertThat(rows).isEqualTo(1);
    }

    @Test
    void reusingAKeyWithADifferentBodyIsRefusedWith409() throws Exception {
        UUID key = UUID.randomUUID();
        postTransaction(abdToken, key, transactionJson("250.00", "EUR", marker(), IBAN))
                .andExpect(status().isCreated());

        postTransaction(abdToken, key, transactionJson("999.00", "EUR", marker(), IBAN))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void theSameKeyUsedByTwoDifferentUsersDoesNotCollide() throws Exception {
        UUID key = UUID.randomUUID();
        postTransaction(abdToken, key, transactionJson("10.00", "EUR", marker(), IBAN))
                .andExpect(status().isCreated());

        postTransaction(bobToken, key, transactionJson("20.00", "USD", marker(), IBAN))
                .andExpect(status().isCreated());
    }

    @Test
    void createWithoutAnIdempotencyKeyIsA400() throws Exception {
        mockMvc.perform(post("/api/transactions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + abdToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(transactionJson("10.00", "EUR", marker(), IBAN)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createWithAMalformedIdempotencyKeyIsA400() throws Exception {
        mockMvc.perform(post("/api/transactions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + abdToken)
                        .header("Idempotency-Key", "not-a-uuid")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(transactionJson("10.00", "EUR", marker(), IBAN)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createWithInvalidFieldsIsA422ListingEveryField() throws Exception {
        postTransaction(abdToken, UUID.randomUUID(), transactionJson("-5", "XYZ", "", "GB00BAD"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.errors[*].field",
                        hasItems("amount", "currency", "description", "counterpartyIban")));
    }

    @Test
    void createWithMalformedJsonIsA400InTheStandardErrorShape() throws Exception {
        postTransaction(abdToken, UUID.randomUUID(), "{bad json")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void theOwnerCannotBeChosenThroughTheRequestBody() throws Exception {
        String marker = marker();
        String body = """
                {"amount": 10.00, "currency": "EUR", "description": "%s", "counterpartyIban": "%s",
                 "userId": "00000000-0000-0000-0000-000000000001"}
                """.formatted(marker, IBAN);

        postTransaction(abdToken, UUID.randomUUID(), body)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.description").value(marker));

        getAs(abdToken, "/api/transactions?size=100")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].description", hasItem(marker)));
        getAs(bobToken, "/api/transactions?size=100")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].description", not(hasItem(marker))));
    }


    @Test
    void anotherUserCannotSeeMyTransactionInTheList() throws Exception {
        String marker = marker();
        createTransaction(abdToken, "42.00", "EUR", marker);


        getAs(abdToken, "/api/transactions?size=100")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].description", hasItem(marker)));

        getAs(bobToken, "/api/transactions?size=100")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].description", not(hasItem(marker))));
    }

   
    @Test
    void filtersByCurrencyIgnoringCase() throws Exception {
        String usd = marker();
        String eur = marker();
        createTransaction(abdToken, "12.34", "USD", usd);
        createTransaction(abdToken, "12.34", "EUR", eur);

        getAs(abdToken, "/api/transactions?size=100&currency=USD")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].description", hasItem(usd)))
                .andExpect(jsonPath("$.content[*].description", not(hasItem(eur))));

        getAs(abdToken, "/api/transactions?size=100&currency=usd")
                .andExpect(jsonPath("$.content[*].description", hasItem(usd)));
    }

    @Test
    void filtersByAmountRangeWithEitherBoundAlone() throws Exception {
        String big = marker();
        String small = marker();
        createTransaction(abdToken, "777.77", "EUR", big);
        createTransaction(abdToken, "5.55", "EUR", small);

        getAs(abdToken, "/api/transactions?size=100&minAmount=700")          
                .andExpect(jsonPath("$.content[*].description", hasItem(big)))
                .andExpect(jsonPath("$.content[*].description", not(hasItem(small))));

        getAs(abdToken, "/api/transactions?size=100&maxAmount=10")           
                .andExpect(jsonPath("$.content[*].description", hasItem(small)))
                .andExpect(jsonPath("$.content[*].description", not(hasItem(big))));

        getAs(abdToken, "/api/transactions?size=100&minAmount=700&maxAmount=800")   
                .andExpect(jsonPath("$.content[*].description", hasItem(big)))
                .andExpect(jsonPath("$.content[*].description", not(hasItem(small))));
    }

    @Test
    void filtersByDateRangeWithEitherBoundAloneAndAnInclusiveEndDate() throws Exception {
        String marker = marker();
        createTransaction(abdToken, "10.00", "EUR", marker);
        LocalDate today = LocalDate.now(ZoneOffset.UTC);

        getAs(abdToken, "/api/transactions?size=100&from=" + today.minusDays(1) + "&to=" + today)
                .andExpect(jsonPath("$.content[*].description", hasItem(marker)));     
        getAs(abdToken, "/api/transactions?size=100&to=" + today)
                .andExpect(jsonPath("$.content[*].description", hasItem(marker)));     
        getAs(abdToken, "/api/transactions?size=100&from=" + today.minusDays(1))
                .andExpect(jsonPath("$.content[*].description", hasItem(marker)));      

        getAs(abdToken, "/api/transactions?size=100&from=" + today.plusDays(1))
                .andExpect(jsonPath("$.content[*].description", not(hasItem(marker)))); 
        getAs(abdToken, "/api/transactions?size=100&to=" + today.minusDays(1))
                .andExpect(jsonPath("$.content[*].description", not(hasItem(marker)))); 
    }

    @Test
    void invalidFilterValuesAre422() throws Exception {
        getAs(abdToken, "/api/transactions?from=2026-12-01&to=2026-11-01")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errors").isNotEmpty());
        getAs(abdToken, "/api/transactions?minAmount=500&maxAmount=100")
                .andExpect(status().isUnprocessableEntity());
        getAs(abdToken, "/api/transactions?from=abc")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errors[*].field", hasItem("from")));
    }

    @Test
    void sortsByWhitelistedFieldsOnly() throws Exception {
        getAs(abdToken, "/api/transactions?sort=amount,asc").andExpect(status().isOk());
        getAs(abdToken, "/api/transactions?sort=createdAt,desc").andExpect(status().isOk());

        getAs(abdToken, "/api/transactions?sort=banana")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("Cannot sort by")));
        getAs(abdToken, "/api/transactions?sort=user.password,asc")        
        .andExpect(status().isBadRequest());
    }

    @Test
    void pageSizeDefaultsTo20AndIsCappedAt100() throws Exception {
        getAs(abdToken, "/api/transactions")
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20));
        getAs(abdToken, "/api/transactions?size=1000")
                .andExpect(jsonPath("$.size").value(100));
    }

    @Test
    void unknownUrlsUseTheSameErrorShapeInsteadOfA500() throws Exception {
        getAs(abdToken, "/api/does-not-exist")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.timestamp").exists());
    }


    private static String marker() {
        return "it-" + UUID.randomUUID();         
    }

    private String login(String email, String password) throws Exception {
        String response = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson(email, password)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.accessToken");
    }

    private ResultActions getAs(String token, String url) throws Exception {
        return mockMvc.perform(get(url).header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    private ResultActions postTransaction(String token, UUID idempotencyKey, String body) throws Exception {
        return mockMvc.perform(post("/api/transactions")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .header("Idempotency-Key", idempotencyKey.toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private String createTransaction(String token, String amount, String currency, String description) throws Exception {
        String response = postTransaction(token, UUID.randomUUID(), transactionJson(amount, currency, description, IBAN))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.id");
    }

    private static String loginJson(String email, String password) {
        return """
                {"email": "%s", "password": "%s"}
                """.formatted(email, password);
    }

    private static String transactionJson(String amount, String currency, String description, String iban) {
        return """
                {"amount": %s, "currency": "%s", "description": "%s", "counterpartyIban": "%s"}
                """.formatted(amount, currency, description, iban);
    }
}

