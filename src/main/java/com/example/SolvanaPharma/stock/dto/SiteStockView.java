package com.example.SolvanaPharma.stock.dto;

import com.example.SolvanaPharma.shipment.dto.ShipmentSummary;

import java.time.LocalDateTime;
import java.util.List;

/** Everything the "Site stock" screen needs. */
public record SiteStockView(
        Integer siteId,
        String siteName,
        LocalDateTime lastSyncAt,
        boolean stale,
        SiteStockSummary summary,
        List<StockLineView> lines,
        List<ShipmentSummary> incomingDeliveries
) {
}
