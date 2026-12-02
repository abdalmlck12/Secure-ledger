package com.example.transactionledgerbe.service;

import com.example.transactionledgerbe.dto.req.CreateTransactionReq;
import com.example.transactionledgerbe.dto.res.PageResponse;
import com.example.transactionledgerbe.dto.req.TransactionFilter;
import com.example.transactionledgerbe.exceptionHandling.IdempotencyConflictException;
import com.example.transactionledgerbe.repository.TransactionRepository;
import com.example.transactionledgerbe.repository.TransactionSpecs;
import com.example.transactionledgerbe.dto.res.TransactionResponse;
import com.example.transactionledgerbe.exceptionHandling.InvalidSortException;
import com.example.transactionledgerbe.model.Transaction;
import com.example.transactionledgerbe.repository.UserRepository;
import com.example.transactionledgerbe.validation.IbanValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
@RequiredArgsConstructor
public class TransactionService {

    private static final Set<String> SORTABLE = Set.of("createdAt", "amount");

    private final TransactionRepository transactionRepository;
    private final Clock clock;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public PageResponse<TransactionResponse> getTransactions(
            UUID userId, TransactionFilter filter, Pageable pageable) {

        Page<Transaction> page = transactionRepository.findAll(
                TransactionSpecs.forUser(userId, filter),
                safe(pageable)); 

        return PageResponse.from(page.map(TransactionResponse::from));
    }

    @Transactional

    public TransactionCreationResult create(UUID userId, UUID idempotencyKey, CreateTransactionReq request) {
        BigDecimal amount = request.amount();
        String currency = request.currency().trim().toUpperCase(Locale.ROOT);
        String description = request.description().trim();
        String iban = IbanValidator.normalize(request.counterpartyIban()); 


        var existing = transactionRepository.findByUser_IdAndIdempotencyKey(userId, idempotencyKey);
        if (existing.isPresent()) {
            return replay(existing.get(), amount, currency, description, iban);
        }

        
        Instant now = Instant.now(clock).truncatedTo(ChronoUnit.MICROS); 
        Transaction transaction = new Transaction(
                userRepository.getReferenceById(userId), idempotencyKey, amount, currency, description, iban, now);
        try {
            return new TransactionCreationResult(
                    TransactionResponse.from(transactionRepository.saveAndFlush(transaction)), true);
        } catch (DataIntegrityViolationException e) {
                  return transactionRepository.findByUser_IdAndIdempotencyKey(userId, idempotencyKey)
                    .map(winner -> replay(winner, amount, currency, description, iban))
                    .orElseThrow(() -> e);
        }

    }

    
    private Pageable safe(Pageable pageable) {
        pageable.getSort().forEach(order -> {
            if (!SORTABLE.contains(order.getProperty())) {
                throw new InvalidSortException(order.getProperty());
            }
        });
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
                pageable.getSort().and(Sort.by(Sort.Direction.DESC, "id")));
    }

    private TransactionCreationResult replay(Transaction stored, BigDecimal amount, String currency,
            String description, String iban) {
        boolean sameRequest = stored.getAmount().compareTo(amount) == 0
                && stored.getCurrency().equals(currency)
                && stored.getCounterpartyIban().equals(iban)
                && Objects.equals(stored.getDescription(), description);
        if (!sameRequest) {
            throw new IdempotencyConflictException(); 
        }
        return new TransactionCreationResult(TransactionResponse.from(stored), false);
    }
}