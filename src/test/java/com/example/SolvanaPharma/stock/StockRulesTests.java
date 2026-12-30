package com.example.SolvanaPharma.stock;

import com.example.SolvanaPharma.batch.Batch;
import com.example.SolvanaPharma.batch.BatchStatus;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class StockRulesTests {
    private static final LocalDate TODAY = LocalDate.of(2027, 1, 20);
    private static final LocalDate FAR_AWAY = TODAY.plusYears(1);
    private static final LocalDateTime NOW = TODAY.atTime(12, 0);

    private final StockRules rules = new StockRules(30, 24);

    @Test
    void subtractsReservedUnits() {
        Stock stock = stock(100, 30, null, BatchStatus.AVAILABLE, FAR_AWAY);

        assertThat(rules.available(stock, TODAY)).isEqualTo(70);
        assertThat(rules.status(stock, TODAY)).isEqualTo(StockLineStatus.IN_STOCK);
    }

    @Test
    void neverReturnsNegativeAvailability() {
        Stock stock = stock(10, 30, null, BatchStatus.AVAILABLE, FAR_AWAY);

        assertThat(rules.available(stock, TODAY)).isZero();
    }

    @Test
    void blocksQuarantinedAndRecalledBatches() {
        Stock quarantined = stock(100, 0, null, BatchStatus.QUARANTINE, FAR_AWAY);
        Stock recalled = stock(100, 0, null, BatchStatus.RECALLED, FAR_AWAY);

        assertThat(rules.available(quarantined, TODAY)).isZero();
        assertThat(rules.status(quarantined, TODAY)).isEqualTo(StockLineStatus.QUARANTINED);
        assertThat(rules.available(recalled, TODAY)).isZero();
        assertThat(rules.status(recalled, TODAY)).isEqualTo(StockLineStatus.QUARANTINED);
    }

    @Test
    void blocksExpiredBatches() {
        Stock datePassed = stock(100, 0, null, BatchStatus.AVAILABLE, TODAY.minusDays(1));
        Stock markedExpired = stock(100, 0, null, BatchStatus.EXPIRED, FAR_AWAY);

        assertThat(rules.available(datePassed, TODAY)).isZero();
        assertThat(rules.status(datePassed, TODAY)).isEqualTo(StockLineStatus.EXPIRED);
        assertThat(rules.available(markedExpired, TODAY)).isZero();
        assertThat(rules.status(markedExpired, TODAY)).isEqualTo(StockLineStatus.EXPIRED);
    }

    @Test
    void keepsABatchUsableOnItsExpiryDate() {
        Stock stock = stock(100, 0, null, BatchStatus.AVAILABLE, TODAY);

        assertThat(rules.available(stock, TODAY)).isEqualTo(100);
        assertThat(rules.status(stock, TODAY)).isEqualTo(StockLineStatus.EXPIRING_SOON);
    }

    @Test
    void expiresSoonUpToThirtyDays() {
        Stock in30Days = stock(100, 0, null, BatchStatus.AVAILABLE, TODAY.plusDays(30));
        Stock in31Days = stock(100, 0, null, BatchStatus.AVAILABLE, TODAY.plusDays(31));

        assertThat(rules.status(in30Days, TODAY)).isEqualTo(StockLineStatus.EXPIRING_SOON);
        assertThat(rules.status(in31Days, TODAY)).isEqualTo(StockLineStatus.IN_STOCK);
    }

    @Test
    void isLowOnlyBelowTheThreshold() {
        Stock below = stock(40, 0, 50, BatchStatus.AVAILABLE, FAR_AWAY);
        Stock equal = stock(50, 0, 50, BatchStatus.AVAILABLE, FAR_AWAY);
        Stock withoutThreshold = stock(0, 0, null, BatchStatus.AVAILABLE, FAR_AWAY);

        assertThat(rules.status(below, TODAY)).isEqualTo(StockLineStatus.LOW_STOCK);
        assertThat(rules.status(equal, TODAY)).isEqualTo(StockLineStatus.IN_STOCK);
        assertThat(rules.status(withoutThreshold, TODAY)).isEqualTo(StockLineStatus.IN_STOCK);
    }

    @Test
    void showsExpiringSoonBeforeLowStock() {
        Stock stock = stock(40, 0, 50, BatchStatus.AVAILABLE, TODAY.plusDays(10));

        assertThat(rules.status(stock, TODAY)).isEqualTo(StockLineStatus.EXPIRING_SOON);
    }

    @Test
    void acceptsABatchWithoutExpiryDate() {
        Stock stock = stock(100, 0, null, BatchStatus.AVAILABLE, null);

        assertThat(rules.available(stock, TODAY)).isEqualTo(100);
        assertThat(rules.status(stock, TODAY)).isEqualTo(StockLineStatus.IN_STOCK);
    }

    @Test
    void isStaleAfterTwentyFourHoursOrWithoutSynchronisation() {
        assertThat(rules.isStale(null, NOW)).isTrue();
        assertThat(rules.isStale(NOW.minusHours(25), NOW)).isTrue();
        assertThat(rules.isStale(NOW.minusHours(1), NOW)).isFalse();
    }

    private Stock stock(int quantity, int reserved, Integer threshold, BatchStatus batchStatus, LocalDate expiryDate) {
        Batch batch = new Batch("LOT-1", null, expiryDate, batchStatus, null);
        Stock stock = new Stock(quantity, threshold, null, batch);
        stock.setReservedQuantity(reserved);
        return stock;
    }
}
