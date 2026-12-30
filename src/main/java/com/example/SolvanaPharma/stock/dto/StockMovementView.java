package com.example.SolvanaPharma.stock.dto;

import com.example.SolvanaPharma.stock.MovementType;

import java.time.LocalDateTime;

/** One line of the movement history. */
public record StockMovementView(
        Integer id,
        Integer stockId,
        MovementType type,
        int quantity,
        String reason,
        LocalDateTime date,
        String userName
) {
}
