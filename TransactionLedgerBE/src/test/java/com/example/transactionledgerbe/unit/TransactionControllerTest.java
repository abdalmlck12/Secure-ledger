package com.example.transactionledgerbe.unit;


import com.example.transactionledgerbe.config.SecurityConfig;
import com.example.transactionledgerbe.controller.TransactionController;
import com.example.transactionledgerbe.dto.req.CreateTransactionReq;
import com.example.transactionledgerbe.dto.req.TransactionFilter;
import com.example.transactionledgerbe.dto.res.PageResponse;
import com.example.transactionledgerbe.dto.res.TransactionResponse;
import com.example.transactionledgerbe.exceptionHandling.IdempotencyConflictException;
import com.example.transactionledgerbe.model.User;
import com.example.transactionledgerbe.security.ApiSecurityErrorHandler;
import com.example.transactionledgerbe.security.JwtService;
import com.example.transactionledgerbe.service.TransactionCreationResult;
import com.example.transactionledgerbe.service.TransactionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TransactionController.class)
@Import({SecurityConfig.class, ApiSecurityErrorHandler.class, JwtService.class})
@ActiveProfiles("test")
class TransactionControllerTest {

    private static final UUID USER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID KEY = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID TRANSACTION_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");
    private static final String IBAN = "GB82WEST12345698765432";
    private static final String VALID_BODY = """
            {"amount": 250.00, "currency": "EUR", "description": "Invoice 114", "counterpartyIban": "GB82WEST12345698765432"}
            """;

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtService jwtService;
    @MockitoBean
    private TransactionService transactionService;

    private String bearer;

    @BeforeEach
    void createToken() {
        User user = BeanUtils.instantiateClass(User.class);        
        ReflectionTestUtils.setField(user, "id", USER_ID);
        ReflectionTestUtils.setField(user, "email", "abd@example.com");
        bearer = "Bearer " + jwtService.generate(user);
    }


    @Test
    void everyEndpointRejectsRequestsWithoutAToken() throws Exception {
        mockMvc.perform(get("/api/transactions")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/transactions")
                        .header("Idempotency-Key", KEY.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(transactionService);
    }


    @Test
    void listTakesTheUserFromTheTokenAndIgnoresAUserIdParameter() throws Exception {
        when(transactionService.getTransactions(any(), any(), any())).thenReturn(page());

        mockMvc.perform(get("/api/transactions?userId=99999999-9999-9999-9999-999999999999")
                        .header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(TRANSACTION_ID.toString()))
                .andExpect(jsonPath("$.totalElements").value(1));

        verify(transactionService).getTransactions(eq(USER_ID), any(TransactionFilter.class), any(Pageable.class));
    }

    @Test
    void listBindsAllFiltersFromTheQueryString() throws Exception {
        when(transactionService.getTransactions(any(), any(), any())).thenReturn(page());

        mockMvc.perform(get("/api/transactions?from=2026-11-01&to=2026-11-30&currency=EUR&minAmount=10&maxAmount=20")
                        .header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk());

        ArgumentCaptor<TransactionFilter> captor = ArgumentCaptor.forClass(TransactionFilter.class);
        verify(transactionService).getTransactions(eq(USER_ID), captor.capture(), any());
        TransactionFilter filter = captor.getValue();
        assertThat(filter.from()).isEqualTo(LocalDate.of(2026, 11, 1));
        assertThat(filter.to()).isEqualTo(LocalDate.of(2026, 11, 30));
        assertThat(filter.currency()).isEqualTo("EUR");
        assertThat(filter.minAmount()).isEqualByComparingTo("10");
        assertThat(filter.maxAmount()).isEqualByComparingTo("20");
    }

    @Test
    void listWorksWithNoFiltersAtAll() throws Exception {
        when(transactionService.getTransactions(any(), any(), any())).thenReturn(page());

        mockMvc.perform(get("/api/transactions").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk());

        ArgumentCaptor<TransactionFilter> captor = ArgumentCaptor.forClass(TransactionFilter.class);
        verify(transactionService).getTransactions(eq(USER_ID), captor.capture(), any());
        assertThat(captor.getValue().from()).isNull();
        assertThat(captor.getValue().to()).isNull();
        assertThat(captor.getValue().currency()).isNull();
        assertThat(captor.getValue().minAmount()).isNull();
        assertThat(captor.getValue().maxAmount()).isNull();
    }

    @Test
    void listBindsPagingAndSortingAndAppliesDefaults() throws Exception {
        when(transactionService.getTransactions(any(), any(), any())).thenReturn(page());

        mockMvc.perform(get("/api/transactions?page=2&size=5&sort=amount,asc")
                        .header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/transactions").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk());

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(transactionService, org.mockito.Mockito.times(2)).getTransactions(eq(USER_ID), any(), captor.capture());

        Pageable explicit = captor.getAllValues().get(0);
        assertThat(explicit.getPageNumber()).isEqualTo(2);
        assertThat(explicit.getPageSize()).isEqualTo(5);
        assertThat(explicit.getSort().getOrderFor("amount").isAscending()).isTrue();

        Pageable defaults = captor.getAllValues().get(1);
        assertThat(defaults.getPageNumber()).isZero();
        assertThat(defaults.getPageSize()).isEqualTo(20);
        assertThat(defaults.getSort().getOrderFor("createdAt").isDescending()).isTrue();
    }

    @Test
    void listRejectsInvalidFilterValuesWith422AndNeverCallsTheService() throws Exception {
        mockMvc.perform(get("/api/transactions?from=abc").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errors[*].field", hasItem("from")));
        mockMvc.perform(get("/api/transactions?from=2026-12-01&to=2026-11-01").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isUnprocessableEntity());
        mockMvc.perform(get("/api/transactions?minAmount=500&maxAmount=100").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isUnprocessableEntity());
        mockMvc.perform(get("/api/transactions?minAmount=-1").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isUnprocessableEntity());

        verifyNoInteractions(transactionService);
    }


    @Test
    void createReturns201WithoutALocationForANewTransaction() throws Exception {
        when(transactionService.create(eq(USER_ID), eq(KEY), any(CreateTransactionReq.class)))
                .thenReturn(new TransactionCreationResult(response(), true));

        mockMvc.perform(createRequest(VALID_BODY))
                .andExpect(status().isCreated())
                .andExpect(header().doesNotExist("Location"))
                .andExpect(jsonPath("$.id").value(TRANSACTION_ID.toString()));

        ArgumentCaptor<CreateTransactionReq> captor = ArgumentCaptor.forClass(CreateTransactionReq.class);
        verify(transactionService).create(eq(USER_ID), eq(KEY), captor.capture());
        assertThat(captor.getValue().amount()).isEqualByComparingTo("250.00");
        assertThat(captor.getValue().currency()).isEqualTo("EUR");
        assertThat(captor.getValue().description()).isEqualTo("Invoice 114");
        assertThat(captor.getValue().counterpartyIban()).isEqualTo(IBAN);
    }

    @Test
    void createReturns200AndAReplayHeaderWhenTheRequestWasAlreadyProcessed() throws Exception {
        when(transactionService.create(eq(USER_ID), eq(KEY), any(CreateTransactionReq.class)))
                .thenReturn(new TransactionCreationResult(response(), false));

        mockMvc.perform(createRequest(VALID_BODY))
                .andExpect(status().isOk())
                .andExpect(header().string("Idempotent-Replayed", "true"))
                .andExpect(header().doesNotExist("Location"))
                .andExpect(jsonPath("$.id").value(TRANSACTION_ID.toString()));
    }

    @Test
    void createIgnoresAnOwnerSuppliedInTheBody() throws Exception {
        when(transactionService.create(any(), any(), any()))
                .thenReturn(new TransactionCreationResult(response(), true));
        String body = """
                {"amount": 10.00, "currency": "EUR", "description": "x", "counterpartyIban": "GB82WEST12345698765432",
                 "userId": "99999999-9999-9999-9999-999999999999"}
                """;

        mockMvc.perform(createRequest(body)).andExpect(status().isCreated());

        verify(transactionService).create(eq(USER_ID), eq(KEY), any(CreateTransactionReq.class));
    }

    @Test
    void createWithoutAnIdempotencyKeyIsA400() throws Exception {
        mockMvc.perform(post("/api/transactions")
                        .header(HttpHeaders.AUTHORIZATION, bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(transactionService);
    }

    @Test
    void createWithAMalformedIdempotencyKeyIsA400() throws Exception {
        mockMvc.perform(post("/api/transactions")
                        .header(HttpHeaders.AUTHORIZATION, bearer)
                        .header("Idempotency-Key", "not-a-uuid")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(transactionService);
    }

    @Test
    void createWithInvalidFieldsIsA422ListingEachFieldAndNeverCallsTheService() throws Exception {
        String body = """
                {"amount": -5, "currency": "XYZ", "description": "", "counterpartyIban": "GB00BAD"}
                """;

        mockMvc.perform(createRequest(body))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.errors[*].field",
                        hasItems("amount", "currency", "description", "counterpartyIban")));

        verifyNoInteractions(transactionService);
    }

    @Test
    void createWithMalformedJsonOrAnEmptyBodyIsA400() throws Exception {
        mockMvc.perform(createRequest("{bad json")).andExpect(status().isBadRequest());
        mockMvc.perform(createRequest("")).andExpect(status().isBadRequest());

        verifyNoInteractions(transactionService);
    }

    @Test
    void createMapsAnIdempotencyConflictTo409() throws Exception {
        when(transactionService.create(any(), any(), any())).thenThrow(IdempotencyConflictException.class);

        mockMvc.perform(createRequest(VALID_BODY))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void anUnexpectedFailureBecomesAGeneric500WithoutLeakingDetails() throws Exception {
        when(transactionService.create(any(), any(), any())).thenThrow(new IllegalStateException("secret internal detail"));

        mockMvc.perform(createRequest(VALID_BODY))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("An unexpected error occurred"));
    }


    private MockHttpServletRequestBuilder createRequest(String body) {
        return post("/api/transactions")
                .header(HttpHeaders.AUTHORIZATION, bearer)
                .header("Idempotency-Key", KEY.toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }

    private static TransactionResponse response() {
        return new TransactionResponse(TRANSACTION_ID, new BigDecimal("250.00"), "EUR", "Invoice 114",
                IBAN, Instant.parse("2026-11-29T10:00:00Z"));
    }

    private static PageResponse<TransactionResponse> page() {
        return new PageResponse<>(List.of(response()), 0, 20, 1, 1);
    }
}
