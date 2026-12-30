package com.example.SolvanaPharma.stock.dto;

/** Totals of a site, computed on all its stock lines. */
public record SiteStockSummary(
        int batchCount,
        int availableUnits,
        int expiringSoon,
        int expired,
        int lowStock
) {
}
