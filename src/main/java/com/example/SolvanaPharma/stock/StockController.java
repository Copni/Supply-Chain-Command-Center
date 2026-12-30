package com.example.SolvanaPharma.stock;

import com.example.SolvanaPharma.stock.dto.SiteStockView;
import com.example.SolvanaPharma.stock.dto.StockLineView;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
class StockController {
    private final SiteStockService service;

    StockController(SiteStockService service) {
        this.service = service;
    }

    @GetMapping("/sites/{siteId}/stock")
    SiteStockView siteStock(@PathVariable Integer siteId,
                            @RequestParam(required = false) Integer productId,
                            @RequestParam(required = false) StockLineStatus status,
                            @RequestParam(required = false) Boolean coldChain) {
        return service.getSiteStock(siteId, productId, status, coldChain);
    }

    @GetMapping("/stocks/{stockId}")
    StockLineView line(@PathVariable Integer stockId) {
        return service.getLine(stockId);
    }
}
