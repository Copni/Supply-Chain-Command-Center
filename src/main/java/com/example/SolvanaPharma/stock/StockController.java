package com.example.SolvanaPharma.stock;

import com.example.SolvanaPharma.stock.dto.MovementInput;
import com.example.SolvanaPharma.stock.dto.NewStockLineInput;
import com.example.SolvanaPharma.stock.dto.SiteStockView;
import com.example.SolvanaPharma.stock.dto.StockLineView;
import com.example.SolvanaPharma.stock.dto.StockMovementView;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
class StockController {
    private final SiteStockService siteStock;
    private final StockMovementService stockMovements;

    StockController(SiteStockService siteStock, StockMovementService stockMovements) {
        this.siteStock = siteStock;
        this.stockMovements = stockMovements;
    }

    @GetMapping("/sites/{siteId}/stock")
    SiteStockView siteStock(@PathVariable Integer siteId,
                            @RequestParam(required = false) Integer productId,
                            @RequestParam(required = false) StockLineStatus status,
                            @RequestParam(required = false) Boolean coldChain) {
        return siteStock.getSiteStock(siteId, productId, status, coldChain);
    }

    @GetMapping("/stocks/{stockId}")
    StockLineView line(@PathVariable Integer stockId) {
        return siteStock.getLine(stockId);
    }

    @GetMapping("/stocks/{stockId}/movements")
    List<StockMovementView> movements(@PathVariable Integer stockId) {
        return stockMovements.history(stockId);
    }

    @PostMapping("/stocks/{stockId}/movements")
    @ResponseStatus(HttpStatus.CREATED)
    StockMovementView addMovement(@PathVariable Integer stockId, @RequestBody MovementInput input) {
        return stockMovements.record(stockId, input);
    }

    @PostMapping("/sites/{siteId}/stock")
    @ResponseStatus(HttpStatus.CREATED)
    StockLineView addLine(@PathVariable Integer siteId, @RequestBody NewStockLineInput input) {
        return stockMovements.receive(siteId, input);
    }
}
