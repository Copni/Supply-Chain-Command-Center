package com.example.SolvanaPharma.stock.dto;

import com.example.SolvanaPharma.stock.MovementType;

/** A movement to record. The quantity is negative only for an ADJUSTMENT that removes units. */
public record MovementInput(
        MovementType type,
        Integer quantity,
        String reason
) {
}
