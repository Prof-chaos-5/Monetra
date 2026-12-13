package com.finsight.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.finsight.config.FinSightProperties;
import com.finsight.dto.AnomalyItem;
import com.finsight.entity.Category;
import com.finsight.entity.Transaction;
import com.finsight.entity.TransactionType;
import com.finsight.repository.TransactionRepository;
import com.finsight.security.CurrentUser;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class AnomalyServiceTest {

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private CurrentUser currentUser;

    private AnomalyService anomalyService;

    @BeforeEach
    void setUp() {
        FinSightProperties properties = new FinSightProperties();
        properties.getAnalytics().setAnomalyMultiplier(new BigDecimal("2.00"));
        anomalyService = new AnomalyService(transactionRepository, properties, currentUser);
        when(currentUser.getUserId()).thenReturn(1L);
    }

    @Test
    void flagsUnusualSpendingExceedingMedianAndMadThreshold() {
        Category dining = new Category("Dining", TransactionType.EXPENSE);
        ReflectionTestUtils.setField(dining, "id", 1L);

        // Sorted: 100, 120, 130, 650 -> median = 125.00, MAD = 15.00, 2x median = 250.00 -> 650 flagged
        Transaction t1 = tx(10L, dining, "100.00", LocalDate.of(2026, 1, 10));
        Transaction t2 = tx(11L, dining, "120.00", LocalDate.of(2026, 2, 10));
        Transaction t3 = tx(12L, dining, "130.00", LocalDate.of(2026, 2, 20));
        Transaction t4 = tx(13L, dining, "650.00", LocalDate.of(2026, 3, 10));

        when(transactionRepository.findAll(any(Specification.class), any(Sort.class)))
                .thenReturn(List.of(t4, t3, t2, t1));

        List<AnomalyItem> anomalies = anomalyService.detectAnomalies(null, null);

        assertThat(anomalies).hasSize(1);
        assertThat(anomalies.get(0).transactionId()).isEqualTo(13L);
        assertThat(anomalies.get(0).expectedMax()).isEqualByComparingTo("250.00");
        assertThat(anomalies.get(0).reason()).isNotBlank();
    }

    @Test
    void returnsEmptyWhenHistoryIsSparseBelowMinimumSampleSize() {
        Category dining = new Category("Dining", TransactionType.EXPENSE);
        ReflectionTestUtils.setField(dining, "id", 1L);

        Transaction t1 = tx(10L, dining, "100.00", LocalDate.of(2026, 1, 10));
        Transaction t2 = tx(11L, dining, "900.00", LocalDate.of(2026, 2, 10));

        when(transactionRepository.findAll(any(Specification.class), any(Sort.class)))
                .thenReturn(List.of(t2, t1));

        List<AnomalyItem> anomalies = anomalyService.detectAnomalies(null, null);

        assertThat(anomalies).isEmpty();
    }

    @Test
    void handlesZeroDispersionWithoutFalsePositives() {
        Category rent = new Category("Rent", TransactionType.EXPENSE);
        ReflectionTestUtils.setField(rent, "id", 2L);

        Transaction t1 = tx(20L, rent, "1500.00", LocalDate.of(2026, 1, 1));
        Transaction t2 = tx(21L, rent, "1500.00", LocalDate.of(2026, 2, 1));
        Transaction t3 = tx(22L, rent, "1500.00", LocalDate.of(2026, 3, 1));

        when(transactionRepository.findAll(any(Specification.class), any(Sort.class)))
                .thenReturn(List.of(t3, t2, t1));

        List<AnomalyItem> anomalies = anomalyService.detectAnomalies(null, null);

        assertThat(anomalies).isEmpty();
    }

    private Transaction tx(Long id, Category category, String amount, LocalDate date) {
        Transaction t = new Transaction(
                TransactionType.EXPENSE,
                new BigDecimal(amount),
                date,
                category,
                "Card",
                "Test",
                false);
        ReflectionTestUtils.setField(t, "id", id);
        return t;
    }
}
