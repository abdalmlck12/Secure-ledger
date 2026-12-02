package com.example.transactionledgerbe.unit;


import com.example.transactionledgerbe.TestcontainersConfiguration;
import com.example.transactionledgerbe.dto.req.TransactionFilter;
import com.example.transactionledgerbe.model.Transaction;
import com.example.transactionledgerbe.model.User;
import com.example.transactionledgerbe.repository.TransactionRepository;
import com.example.transactionledgerbe.repository.TransactionSpecs;
import com.example.transactionledgerbe.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
@Transactional
class TransactionRepositoryTest {

    private static final String IBAN = "GB82WEST12345698765432";
    private static final Instant NOW = Instant.parse("2026-03-10T12:00:00Z");
    private static final TransactionFilter NO_FILTER = new TransactionFilter(null, null, null, null, null);

    @Autowired
    private TransactionRepository transactionRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private User abd;
    private User bob;

    @BeforeEach
    void loadSeededUsers() {
        abd = userRepository.findByEmail("abd@example.com").orElseThrow();
        bob = userRepository.findByEmail("bob@example.com").orElseThrow();
    }


    @Test
    void findsASeededUserByEmailAndNothingForAnUnknownOne() {
        assertThat(userRepository.findByEmail("abd@example.com")).isPresent();
        assertThat(userRepository.findByEmail("nobody@example.com")).isEmpty();
    }


    @Test
    void idempotencyLookupIsScopedToTheUserAndTheKey() {
        UUID key = UUID.randomUUID();
        Transaction saved = save(abd, key, "10.00", "EUR", NOW);

        assertThat(transactionRepository.findByUser_IdAndIdempotencyKey(abd.getId(), key))
                .get().extracting(Transaction::getId).isEqualTo(saved.getId());
        assertThat(transactionRepository.findByUser_IdAndIdempotencyKey(bob.getId(), key)).isEmpty();
        assertThat(transactionRepository.findByUser_IdAndIdempotencyKey(abd.getId(), UUID.randomUUID())).isEmpty();
    }


    @Test
    void theSameIdempotencyKeyCannotBeUsedTwiceByTheSameUser() {
        UUID key = UUID.randomUUID();
        save(abd, key, "10.00", "EUR", NOW);

        assertThatThrownBy(() -> save(abd, key, "20.00", "EUR", NOW))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void theSameIdempotencyKeyIsAllowedForDifferentUsers() {
        UUID key = UUID.randomUUID();
        save(abd, key, "10.00", "EUR", NOW);

        assertThat(save(bob, key, "10.00", "EUR", NOW).getId()).isNotNull();
    }

    @ParameterizedTest
    @CsvSource({
            "-1.00, EUR,  GB82WEST12345698765432",     
            "0,     EUR,  GB82WEST12345698765432",     
            "10.00, eur,  GB82WEST12345698765432",     
            "10.00, EURO, GB82WEST12345698765432",     
            "10.00, EUR,  gb82west12345698765432",     
            "10.00, EUR,  GB82 WEST 1234 5698 7654 32" 
    })
    void theDatabaseRejectsRowsThatBreakTheRules(String amount, String currency, String iban) {
        Transaction invalid = new Transaction(abd, UUID.randomUUID(), new BigDecimal(amount), currency, "x", iban, NOW);

        assertThatThrownBy(() -> transactionRepository.saveAndFlush(invalid))
                .isInstanceOf(DataIntegrityViolationException.class);
    }


    @Test
    void historyContainsOnlyTheOwnersRows() {
        Transaction mine = save(abd, "10.00", "EUR", NOW);
        Transaction his = save(bob, "10.00", "EUR", NOW);

        Page<Transaction> result = find(abd, NO_FILTER);

        assertThat(ids(result)).contains(mine.getId()).doesNotContain(his.getId());
        assertThat(result.getContent()).allSatisfy(t -> assertThat(t.getUser().getId()).isEqualTo(abd.getId()));
    }

    @Test
    void filtersByCurrencyIgnoringCase() {
        Transaction usd = save(abd, "10.00", "USD", NOW);
        Transaction eur = save(abd, "10.00", "EUR", NOW);

        Page<Transaction> result = find(abd, new TransactionFilter(null, null, "usd", null, null));

        assertThat(ids(result)).contains(usd.getId()).doesNotContain(eur.getId());
    }

    @Test
    void amountBoundsAreInclusiveAndEitherCanBeUsedAlone() {
        Transaction below = save(abd, "9.99", "EUR", NOW);
        Transaction atMin = save(abd, "10.00", "EUR", NOW);
        Transaction atMax = save(abd, "20.00", "EUR", NOW);
        Transaction above = save(abd, "20.01", "EUR", NOW);

        Set<UUID> both = ids(find(abd, new TransactionFilter(null, null, null, new BigDecimal("10"), new BigDecimal("20"))));
        assertThat(both).contains(atMin.getId(), atMax.getId()).doesNotContain(below.getId(), above.getId());

        Set<UUID> minOnly = ids(find(abd, new TransactionFilter(null, null, null, new BigDecimal("10"), null)));
        assertThat(minOnly).contains(atMin.getId(), atMax.getId(), above.getId()).doesNotContain(below.getId());

        Set<UUID> maxOnly = ids(find(abd, new TransactionFilter(null, null, null, null, new BigDecimal("20"))));
        assertThat(maxOnly).contains(below.getId(), atMin.getId(), atMax.getId()).doesNotContain(above.getId());
    }

    @Test
    void dateRangeUsesUtcDaysWithAnInclusiveEndDate() {
        Transaction before = save(abd, "5.00", "EUR", Instant.parse("2026-03-09T23:59:59Z"));
        Transaction startOfDay = save(abd, "5.00", "EUR", Instant.parse("2026-03-10T00:00:00Z"));
        Transaction endOfDay = save(abd, "5.00", "EUR", Instant.parse("2026-03-10T23:59:59Z"));
        Transaction nextDay = save(abd, "5.00", "EUR", Instant.parse("2026-03-11T00:00:00Z"));
        LocalDate day = LocalDate.of(2026, 3, 10);

        Set<UUID> sameDay = ids(find(abd, new TransactionFilter(day, day, null, null, null)));
        assertThat(sameDay).contains(startOfDay.getId(), endOfDay.getId())
                .doesNotContain(before.getId(), nextDay.getId());

        Set<UUID> fromOnly = ids(find(abd, new TransactionFilter(day, null, null, null, null)));
        assertThat(fromOnly).contains(startOfDay.getId(), endOfDay.getId(), nextDay.getId())
                .doesNotContain(before.getId());

        Set<UUID> toOnly = ids(find(abd, new TransactionFilter(null, day, null, null, null)));
        assertThat(toOnly).contains(before.getId(), startOfDay.getId(), endOfDay.getId())
                .doesNotContain(nextDay.getId());
    }

    @Test
    void filtersCombineWithAnd() {
        Transaction match = save(abd, "15.00", "EUR", Instant.parse("2026-03-10T10:00:00Z"));
        Transaction wrongCurrency = save(abd, "15.00", "USD", Instant.parse("2026-03-10T10:00:00Z"));
        Transaction wrongAmount = save(abd, "99.00", "EUR", Instant.parse("2026-03-10T10:00:00Z"));
        Transaction wrongDate = save(abd, "15.00", "EUR", Instant.parse("2026-04-10T10:00:00Z"));
        LocalDate day = LocalDate.of(2026, 3, 10);

        Set<UUID> result = ids(find(abd, new TransactionFilter(day, day, "EUR",
                new BigDecimal("10"), new BigDecimal("20"))));

        assertThat(result).contains(match.getId())
                .doesNotContain(wrongCurrency.getId(), wrongAmount.getId(), wrongDate.getId());
    }

    @Test
    void sortsByAmountInBothDirections() {
        save(abd, "30.00", "EUR", NOW);
        save(abd, "10.00", "EUR", NOW);
        save(abd, "20.00", "EUR", NOW);

        List<BigDecimal> ascending = amounts(transactionRepository.findAll(
                TransactionSpecs.forUser(abd.getId(), NO_FILTER), PageRequest.of(0, 100, Sort.by("amount"))));
        List<BigDecimal> descending = amounts(transactionRepository.findAll(
                TransactionSpecs.forUser(abd.getId(), NO_FILTER), PageRequest.of(0, 100, Sort.by(Sort.Direction.DESC, "amount"))));

        assertThat(ascending).isSortedAccordingTo(Comparator.<BigDecimal>naturalOrder());
        assertThat(descending).isSortedAccordingTo(Comparator.<BigDecimal>naturalOrder().reversed());
    }

    @Test
    void pagingSplitsTheResultWithoutOverlap() {
        for (int i = 1; i <= 5; i++) {
            save(abd, i + ".00", "EUR", NOW.plusSeconds(i));
        }
        Sort sort = Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id"));

        Page<Transaction> first = transactionRepository.findAll(
                TransactionSpecs.forUser(abd.getId(), NO_FILTER), PageRequest.of(0, 2, sort));
        Page<Transaction> second = transactionRepository.findAll(
                TransactionSpecs.forUser(abd.getId(), NO_FILTER), PageRequest.of(1, 2, sort));

        assertThat(first.getContent()).hasSize(2);
        assertThat(second.getContent()).hasSize(2);
        assertThat(ids(first)).doesNotContainAnyElementsOf(ids(second));
        assertThat(first.getTotalElements()).isGreaterThanOrEqualTo(5);
        assertThat(first.getTotalPages()).isEqualTo((int) Math.ceil(first.getTotalElements() / 2.0));
    }


    @Test
    void theDateRangeQueryCanUseTheUserCreatedAtIndex() {
        forceIndexUsage();

        String plan = explain(("select * from transactions where user_id = '%s' "
                + "and created_at >= '2026-01-01T00:00:00Z' and created_at < '2026-12-31T00:00:00Z' "
                + "order by created_at desc").formatted(abd.getId()));

        assertThat(plan).contains("idx_transactions_user_created_at");
    }

    @Test
    void theAmountSortCanUseTheUserAmountIndex() {
        forceIndexUsage();

        String plan = explain("select * from transactions where user_id = '%s' order by amount".formatted(abd.getId()));

        assertThat(plan).contains("idx_transactions_user_amount");
    }


    private Transaction save(User owner, String amount, String currency, Instant createdAt) {
        return save(owner, UUID.randomUUID(), amount, currency, createdAt);
    }

    private Transaction save(User owner, UUID key, String amount, String currency, Instant createdAt) {
        return transactionRepository.saveAndFlush(new Transaction(
                owner, key, new BigDecimal(amount), currency, "repo-" + UUID.randomUUID(), IBAN, createdAt));
    }

    private Page<Transaction> find(User owner, TransactionFilter filter) {
        return transactionRepository.findAll(TransactionSpecs.forUser(owner.getId(), filter), PageRequest.of(0, 100));
    }

    private static Set<UUID> ids(Page<Transaction> page) {
        return page.getContent().stream().map(Transaction::getId).collect(Collectors.toSet());
    }

    private static List<BigDecimal> amounts(Page<Transaction> page) {
        return page.getContent().stream().map(Transaction::getAmount).toList();
    }

    private void forceIndexUsage() {
        jdbcTemplate.execute("set local enable_seqscan = off");
        jdbcTemplate.execute("set local enable_sort = off");
    }

    private String explain(String sql) {
        return String.join("\n", jdbcTemplate.queryForList("explain " + sql, String.class));
    }
}

