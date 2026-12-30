package com.example.SolvanaPharma.stock;

/** Status shown for a stock line, from the highest priority to the lowest (BR3). */
public enum StockLineStatus {
    QUARANTINED,
    EXPIRED,
    EXPIRING_SOON,
    LOW_STOCK,
    IN_STOCK
}
