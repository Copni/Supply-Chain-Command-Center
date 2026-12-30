package com.example.SolvanaPharma.admin;

import com.example.SolvanaPharma.batch.BatchStatus;
import com.example.SolvanaPharma.shipment.ShipmentStatus;
import com.example.SolvanaPharma.shipment.TransportType;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

import static com.example.SolvanaPharma.admin.ManageDataService.*;

@RestController
@RequestMapping("/api/admin/data")
@PreAuthorize("hasRole('ADMIN')")
class ManageDataController {
    private final ManageDataService data;

    ManageDataController(ManageDataService data) {
        this.data = data;
    }

    @GetMapping("/csrf")
    CsrfToken csrf(CsrfToken token) {
        return token;
    }

    @GetMapping("/sites")
    Results sites(@RequestParam(defaultValue = "") String q,
                  @RequestParam(required = false) Integer regionId,
                  @RequestParam(defaultValue = "0") int page) {
        return data.sites(q, regionId, page);
    }

    @GetMapping("/sites/{id}")
    SiteData getSite(@PathVariable int id) {
        return data.getSite(id);
    }

    @PostMapping("/sites")
    @ResponseStatus(HttpStatus.CREATED)
    SiteData createSite(@RequestBody SiteData input) {
        return data.saveSite(null, input);
    }

    @PutMapping("/sites/{id}")
    SiteData updateSite(@PathVariable int id, @RequestBody SiteData input) {
        return data.saveSite(id, input);
    }

    @GetMapping("/regions")
    Results regions(@RequestParam(defaultValue = "") String q,
                    @RequestParam(defaultValue = "0") int page) {
        return data.regions(q, page);
    }

    @GetMapping("/regions/{id}")
    RegionData getRegion(@PathVariable int id) {
        return data.getRegion(id);
    }

    @PostMapping("/regions")
    @ResponseStatus(HttpStatus.CREATED)
    RegionData createRegion(@RequestBody RegionData input) {
        return data.saveRegion(null, input);
    }

    @PutMapping("/regions/{id}")
    RegionData updateRegion(@PathVariable int id, @RequestBody RegionData input) {
        return data.saveRegion(id, input);
    }

    @GetMapping("/products")
    Results products(@RequestParam(defaultValue = "") String q,
                     @RequestParam(defaultValue = "0") int page) {
        return data.products(q, page);
    }

    @GetMapping("/products/{id}")
    ProductData getProduct(@PathVariable int id) {
        return data.getProduct(id);
    }

    @PostMapping("/products")
    @ResponseStatus(HttpStatus.CREATED)
    ProductData createProduct(@RequestBody ProductData input) {
        return data.saveProduct(null, input);
    }

    @PutMapping("/products/{id}")
    ProductData updateProduct(@PathVariable int id, @RequestBody ProductData input) {
        return data.saveProduct(id, input);
    }

    @GetMapping("/batches")
    Results batches(@RequestParam(defaultValue = "") String q,
                    @RequestParam(required = false) Integer productId,
                    @RequestParam(required = false) BatchStatus status,
                    @RequestParam(defaultValue = "0") int page) {
        return data.batches(q, productId, status, page);
    }

    @GetMapping("/batches/{id}")
    BatchData getBatch(@PathVariable int id) {
        return data.getBatch(id);
    }

    @PostMapping("/batches")
    @ResponseStatus(HttpStatus.CREATED)
    BatchData createBatch(@RequestBody BatchData input) {
        return data.saveBatch(null, input);
    }

    @PutMapping("/batches/{id}")
    BatchData updateBatch(@PathVariable int id, @RequestBody BatchData input) {
        return data.saveBatch(id, input);
    }

    @GetMapping("/suppliers")
    Results suppliers(@RequestParam(defaultValue = "") String q,
                      @RequestParam(defaultValue = "0") int page) {
        return data.suppliers(q, page);
    }

    @GetMapping("/suppliers/{id}")
    SupplierData getSupplier(@PathVariable int id) {
        return data.getSupplier(id);
    }

    @PostMapping("/suppliers")
    @ResponseStatus(HttpStatus.CREATED)
    SupplierData createSupplier(@RequestBody SupplierData input) {
        return data.saveSupplier(null, input);
    }

    @PutMapping("/suppliers/{id}")
    SupplierData updateSupplier(@PathVariable int id, @RequestBody SupplierData input) {
        return data.saveSupplier(id, input);
    }

    @GetMapping("/transport-modes")
    Results transportModes(@RequestParam(required = false) TransportType type,
                           @RequestParam(defaultValue = "0") int page) {
        return data.transportModes(type, page);
    }

    @GetMapping("/transport-modes/{id}")
    TransportModeData getTransportMode(@PathVariable int id) {
        return data.getTransportMode(id);
    }

    @PostMapping("/transport-modes")
    @ResponseStatus(HttpStatus.CREATED)
    TransportModeData createTransportMode(@RequestBody TransportModeData input) {
        return data.saveTransportMode(null, input);
    }

    @PutMapping("/transport-modes/{id}")
    TransportModeData updateTransportMode(@PathVariable int id, @RequestBody TransportModeData input) {
        return data.saveTransportMode(id, input);
    }

    @GetMapping("/stocks")
    Results stocks(@RequestParam(required = false) Integer siteId,
                   @RequestParam(required = false) Integer batchId,
                   @RequestParam(defaultValue = "0") int page) {
        return data.stocks(siteId, batchId, page);
    }

    @GetMapping("/stocks/{id}")
    StockData getStock(@PathVariable int id) {
        return data.getStock(id);
    }

    @PutMapping("/stocks/{id}")
    StockData updateStock(@PathVariable int id, @RequestBody StockData input) {
        return data.saveStock(id, input);
    }

    @GetMapping("/shipments")
    Results shipments(@RequestParam(defaultValue = "") String q,
                      @RequestParam(required = false) ShipmentStatus status,
                      @RequestParam(defaultValue = "0") int page) {
        return data.shipments(q, status, page);
    }

    @GetMapping("/shipments/{id}")
    ShipmentData getShipment(@PathVariable int id) {
        return data.getShipment(id);
    }

    @PutMapping("/shipments/{id}")
    ShipmentData updateShipment(@PathVariable int id, @RequestBody ShipmentData input) {
        return data.saveShipment(id, input);
    }
}
