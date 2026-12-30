package com.example.SolvanaPharma.stock;

import com.example.SolvanaPharma.batch.Batch;
import com.example.SolvanaPharma.batch.BatchStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Business rules of UC14. The current date is a parameter so that tests can choose it. */
@Component
public class StockRules {
    private final int expiringSoonDays;
    private final int staleAfterHours;

    public StockRules(@Value("${scc.stock.expiring-soon-days}") int expiringSoonDays,
                      @Value("${scc.stock.stale-after-hours}") int staleAfterHours) {
        this.expiringSoonDays = expiringSoonDays;
        this.staleAfterHours = staleAfterHours;
    }

    /** A blocked batch cannot be used. */
    public boolean isBlocked(Batch batch, LocalDate today) {
        return batch.getStatus() != BatchStatus.AVAILABLE || isPastExpiry(batch, today);
    }

    /** BR1: units that can still be used. */
    public int available(Stock stock, LocalDate today) {
        if (isBlocked(stock.getBatch(), today)) {
            return 0;
        }
        return Math.max(0, stock.getQuantity() - stock.getReservedQuantity());
    }

    /** BR3: the first matching status wins. */
    public StockLineStatus status(Stock stock, LocalDate today) {
        Batch batch = stock.getBatch();

        if (batch.getStatus() == BatchStatus.QUARANTINE || batch.getStatus() == BatchStatus.RECALLED) {
            return StockLineStatus.QUARANTINED;
        }
        if (batch.getStatus() == BatchStatus.EXPIRED || isPastExpiry(batch, today)) {
            return StockLineStatus.EXPIRED;
        }
        if (expiresSoon(batch, today)) {
            return StockLineStatus.EXPIRING_SOON;
        }
        if (stock.getThreshold() != null && available(stock, today) < stock.getThreshold()) {
            return StockLineStatus.LOW_STOCK;
        }
        return StockLineStatus.IN_STOCK;
    }

    /** A4: the site has never been synchronised, or not recently enough. */
    public boolean isStale(LocalDateTime lastSyncAt, LocalDateTime now) {
        return lastSyncAt == null || lastSyncAt.isBefore(now.minusHours(staleAfterHours));
    }

    // The expiry date is optional in the database, hence the null checks.
    private boolean isPastExpiry(Batch batch, LocalDate today) {
        return batch.getExpiryDate() != null && batch.getExpiryDate().isBefore(today);
    }

    private boolean expiresSoon(Batch batch, LocalDate today) {
        return batch.getExpiryDate() != null
                && !batch.getExpiryDate().isAfter(today.plusDays(expiringSoonDays));
    }
}
