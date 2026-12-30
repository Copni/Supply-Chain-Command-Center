package com.example.SolvanaPharma.stock.dto;

import com.example.SolvanaPharma.batch.BatchStatus;
import com.example.SolvanaPharma.stock.StockLineStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** One batch held on a site. */
public record StockLineView(
        Integer stockId,
        Integer siteId,
        String siteName,
        Integer batchId,
        String batchNumber,
        Integer productId,
        String productName,
        Boolean coldChain,
        LocalDate expiryDate,
        BatchStatus batchStatus,
        Integer quantity,
        Integer reservedQuantity,
        int available,
        Integer threshold,
        StockLineStatus status,
        LocalDateTime lastUpdate
) {
}
