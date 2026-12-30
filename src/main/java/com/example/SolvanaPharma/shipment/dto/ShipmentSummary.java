package com.example.SolvanaPharma.shipment.dto;

import com.example.SolvanaPharma.shipment.ShipmentStatus;
import com.example.SolvanaPharma.shipment.TransportType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** A shipment as shown in a list. The origin is null when it is unknown. */
public record ShipmentSummary(
        Integer id,
        String number,
        LocalDate date,
        LocalDateTime estimatedArrival,
        ShipmentStatus status,
        BigDecimal cost,
        Integer orderId,
        String orderNumber,
        Integer originSiteId,
        String originSiteName,
        Integer destinationSiteId,
        String destinationSiteName,
        Integer transportModeId,
        TransportType transportType,
        Boolean coldChain,
        int lineCount
) {
}
