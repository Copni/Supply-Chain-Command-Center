package com.example.SolvanaPharma.stock;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StockMovementRepository extends JpaRepository<StockMovement, Integer> {
    // Most recent first. The user is loaded in the same query to display their name.
    @EntityGraph(attributePaths = "user")
    List<StockMovement> findByStock_IdStockOrderByDateDescIdDesc(Integer stockId);
}
