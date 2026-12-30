package com.example.SolvanaPharma.stock.dto;

/** A batch received on a site that does not hold it yet. Threshold and reason are optional. */
public record NewStockLineInput(
        Integer batchId,
        Integer quantity,
        Integer threshold,
        String reason
) {
}
