package com.example.transactionledgerbe.unit;

import com.example.transactionledgerbe.dto.req.CreateTransactionReq;
import com.example.transactionledgerbe.dto.req.TransactionFilter;
import com.example.transactionledgerbe.exceptionHandling.IdempotencyConflictException;
import com.example.transactionledgerbe.exceptionHandling.InvalidSortException;
import com.example.transactionledgerbe.model.Transaction;
import com.example.transactionledgerbe.model.User;
import com.example.transactionledgerbe.repository.TransactionRepository;
import com.example.transactionledgerbe.repository.UserRepository;
import com.example.transactionledgerbe.service.TransactionCreationResult;
import com.example.transactionledgerbe.service.TransactionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.BeanUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TransactionServiceTest {

        private static final UUID USER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
        private static final UUID KEY = UUID.fromString("22222222-2222-2222-2222-222222222222");
        private static final Instant NOW = Instant.parse("2026-11-29T10:00:00Z");
        private static final String IBAN = "GB82WEST12345698765432";
        private static final TransactionFilter NO_FILTER = new TransactionFilter(null, null, null, null, null);

        @Mock
        private TransactionRepository transactionRepository;
        @Mock
        private UserRepository userRepository;

        private TransactionService service;
        private User user;

        @BeforeEach
        void setUp() {
                service = new TransactionService(
                                transactionRepository,
                                Clock.fixed(NOW, ZoneOffset.UTC),
                                userRepository);
                user = BeanUtils.instantiateClass(User.class);
                ReflectionTestUtils.setField(user, "id", USER_ID);
        }

        @Test
        void createsANewTransactionWithNormalizedValues() {
                when(transactionRepository.findByUser_IdAndIdempotencyKey(USER_ID, KEY)).thenReturn(Optional.empty());
                when(userRepository.getReferenceById(USER_ID)).thenReturn(user);
                when(transactionRepository.saveAndFlush(any(Transaction.class)))
                                .thenAnswer(invocation -> withId(invocation.getArgument(0)));

                TransactionCreationResult result = service.create(USER_ID, KEY,
                                request("250.00", "EUR", "  Invoice 114  ", "gb82 west 1234 5698 7654 32"));

                assertThat(result.created()).isTrue();
                assertThat(result.transaction().counterpartyIban()).isEqualTo(IBAN);

                ArgumentCaptor<Transaction> captor = ArgumentCaptor.forClass(Transaction.class);
                verify(transactionRepository).saveAndFlush(captor.capture());
                Transaction saved = captor.getValue();
                assertThat(saved.getUser()).isSameAs(user);
                assertThat(saved.getIdempotencyKey()).isEqualTo(KEY);
                assertThat(saved.getCounterpartyIban()).isEqualTo(IBAN);

                assertThat(saved.getDescription()).isEqualTo("Invoice 114");
                assertThat(saved.getCreatedAt()).isEqualTo(NOW);
        }

        @Test
        void replaysTheStoredTransactionWhenTheSameRequestIsRepeated() {
                when(transactionRepository.findByUser_IdAndIdempotencyKey(USER_ID, KEY))
                                .thenReturn(Optional.of(stored("250.00", "EUR", "Invoice 114", IBAN)));

                TransactionCreationResult result = service.create(USER_ID, KEY,
                                request("250.00", "EUR", "Invoice 114", "gb82 west 1234 5698 7654 32"));

                assertThat(result.created()).isFalse();
                verify(transactionRepository, never()).saveAndFlush(any());
                verifyNoInteractions(userRepository);
        }

        @Test
        void refusesToReuseAKeyWithADifferentBody() {
                when(transactionRepository.findByUser_IdAndIdempotencyKey(USER_ID, KEY))
                                .thenReturn(Optional.of(stored("250.00", "EUR", "Invoice 114", IBAN)));

                assertThatThrownBy(() -> service.create(USER_ID, KEY, request("300.00", "EUR", "Invoice 114", IBAN)))
                                .isInstanceOf(IdempotencyConflictException.class);
                verify(transactionRepository, never()).saveAndFlush(any());
        }

        @Test
        void returnsTheWinnerWhenTwoIdenticalRequestsRace() {
                Transaction winner = stored("250.00", "EUR", "Invoice 114", IBAN);
                when(transactionRepository.findByUser_IdAndIdempotencyKey(USER_ID, KEY))
                                .thenReturn(Optional.empty(), Optional.of(winner));

                when(userRepository.getReferenceById(USER_ID)).thenReturn(user);
                when(transactionRepository.saveAndFlush(any(Transaction.class)))
                                .thenThrow(new DataIntegrityViolationException("duplicate key"));

                TransactionCreationResult result = service.create(USER_ID, KEY,
                                request("250.00", "EUR", "Invoice 114", IBAN));

                assertThat(result.created()).isFalse();
                assertThat(result.transaction().id()).isEqualTo(winner.getId());
        }

        @Test
        void rethrowsAnIntegrityViolationThatIsNotADuplicateKey() {
                when(transactionRepository.findByUser_IdAndIdempotencyKey(USER_ID, KEY)).thenReturn(Optional.empty());
                when(userRepository.getReferenceById(USER_ID)).thenReturn(user);
                when(transactionRepository.saveAndFlush(any(Transaction.class)))
                                .thenThrow(new DataIntegrityViolationException("check constraint violated"));

                assertThatThrownBy(() -> service.create(USER_ID, KEY, request("250.00", "EUR", "Invoice 114", IBAN)))
                                .isInstanceOf(DataIntegrityViolationException.class);
        }

        @Test
        void historyRejectsSortFieldsOutsideTheWhitelist() {
                Pageable pageable = PageRequest.of(0, 20, Sort.by("user.password"));

                assertThatThrownBy(() -> service.getTransactions(USER_ID, NO_FILTER, pageable))
                                .isInstanceOf(InvalidSortException.class);
                verifyNoInteractions(transactionRepository);
        }

        @Test
        @SuppressWarnings("unchecked")
        void historyKeepsTheRequestedSortAndAddsATieBreaker() {
                when(transactionRepository.findAll(any(Specification.class), any(Pageable.class)))
                                .thenReturn(new PageImpl<Transaction>(List.of()));

                service.getTransactions(USER_ID, NO_FILTER,
                                PageRequest.of(0, 20, Sort.by(Sort.Direction.ASC, "amount")));

                ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
                verify(transactionRepository).findAll(any(Specification.class), captor.capture());
                Sort sort = captor.getValue().getSort();
                assertThat(sort.getOrderFor("amount")).isNotNull();
                assertThat(sort.getOrderFor("amount").isAscending()).isTrue();
                assertThat(sort.getOrderFor("id")).isNotNull();
        }

        private static CreateTransactionReq request(String amount, String currency, String description, String iban) {
                return new CreateTransactionReq(new BigDecimal(amount), currency, description, iban);
        }

        private Transaction stored(String amount, String currency, String description, String iban) {
                return withId(new Transaction(user, KEY, new BigDecimal(amount), currency, description, iban, NOW));
        }

        private static Transaction withId(Transaction transaction) {
                ReflectionTestUtils.setField(transaction, "id", UUID.randomUUID());

                return transaction;
        }
}
