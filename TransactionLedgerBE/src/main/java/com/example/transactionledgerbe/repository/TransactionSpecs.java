package com.example.transactionledgerbe.repository;

import com.example.transactionledgerbe.dto.req.TransactionFilter;
import com.example.transactionledgerbe.model.Transaction;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Locale;
import java.util.UUID;

public final class TransactionSpecs {

    private TransactionSpecs() {}

    private static final Specification<Transaction> ANY = (root, query, cb) -> cb.conjunction();

    public static Specification<Transaction> forUser(UUID userId, TransactionFilter f) {
        return Specification.allOf(
                ownedBy(userId),
                createdFrom(f.from()),
                createdBefore(f.to()),
                hasCurrency(f.currency()),
                amountAtLeast(f.minAmount()),
                amountAtMost(f.maxAmount()));
    }

    private static Specification<Transaction> ownedBy(UUID userId) {
        return (root, query, cb) -> cb.equal(root.get("user").get("id"), userId);
    }

    private static Specification<Transaction> createdFrom(LocalDate from) {
        return from == null ? ANY : (root, q, cb) -> cb.greaterThanOrEqualTo(
                root.<Instant>get("createdAt"), from.atStartOfDay(ZoneOffset.UTC).toInstant());
    }

    private static Specification<Transaction> createdBefore(LocalDate to) {
        return to == null ? ANY : (root, q, cb) -> cb.lessThan(
                root.<Instant>get("createdAt"), to.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant());
    }

    private static Specification<Transaction> hasCurrency(String currency) {
        return (currency == null || currency.isBlank()) ? ANY
                : (root, query, cb) -> cb.equal(root.get("currency"), currency.trim().toUpperCase(Locale.ROOT));
    }

    private static Specification<Transaction> amountAtLeast(BigDecimal min) {
        return min == null ? ANY
                : (root, query, cb) -> cb.greaterThanOrEqualTo(root.<BigDecimal>get("amount"), min);
    }

    private static Specification<Transaction> amountAtMost(BigDecimal max) {
        return max == null ? ANY
                : (root, query, cb) -> cb.lessThanOrEqualTo(root.<BigDecimal>get("amount"), max);
    }
}