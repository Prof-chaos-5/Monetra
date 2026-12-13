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
    void flagsTransactionExceedingTwoTimesCategoryMonthlyAverage() {
        Category dining = new Category("Dining", TransactionType.EXPENSE);
        ReflectionTestUtils.setField(dining, "id", 1L);

        // 3 months: 100 + 100 + 700 = 900 total -> 300.00 monthly avg -> 2x threshold = 600.00
        Transaction t1 = tx(10L, dining, "100.00", LocalDate.of(2026, 1, 10));
        Transaction t2 = tx(11L, dining, "100.00", LocalDate.of(2026, 2, 10));
        Transaction t3 = tx(12L, dining, "700.00", LocalDate.of(2026, 3, 10));

        when(transactionRepository.findAll(any(Specification.class), any(Sort.class)))
                .thenReturn(List.of(t3, t2, t1));

        List<AnomalyItem> anomalies = anomalyService.detectAnomalies(null, null);

        assertThat(anomalies).hasSize(1);
        assertThat(anomalies.get(0).transactionId()).isEqualTo(12L);
        assertThat(anomalies.get(0).categoryMonthlyAverage()).isEqualByComparingTo("300.00");
        assertThat(anomalies.get(0).ratioToAverage()).isEqualByComparingTo("2.33");
    }

    @Test
    void doesNotFlagTransactionAtExactThreshold() {
        Category dining = new Category("Dining", TransactionType.EXPENSE);
        ReflectionTestUtils.setField(dining, "id", 1L);

        // 2 months: 100 + 300 = 400 -> avg 200 -> 2x = 400 (300 <= 400, not flagged)
        Transaction t1 = tx(10L, dining, "100.00", LocalDate.of(2026, 1, 10));
        Transaction t2 = tx(11L, dining, "300.00", LocalDate.of(2026, 2, 10));

        when(transactionRepository.findAll(any(Specification.class), any(Sort.class)))
                .thenReturn(List.of(t2, t1));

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
