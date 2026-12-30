package com.example.SolvanaPharma.admin;

import com.example.SolvanaPharma.batch.BatchStatus;
import com.example.SolvanaPharma.common.ApiError.FieldError;
import com.example.SolvanaPharma.common.ValidationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

import static com.example.SolvanaPharma.admin.ManageDataService.*;

@RestController
@RequestMapping("/api/v1")
@PreAuthorize("hasRole('ADMIN')")
class ReferenceController {
    private final ManageDataService data;

    ReferenceController(ManageDataService data) {
        this.data = data;
    }

    @GetMapping("/regions")
    @PreAuthorize("isAuthenticated()")
    List<RegionData> regions() {
        return data.visibleRegions();
    }

    @GetMapping("/sites/{id}")
    @PreAuthorize("isAuthenticated()")
    SiteData site(@PathVariable int id) {
        return data.getSite(id);
    }

    @GetMapping("/sites")
    @PreAuthorize("isAuthenticated()")
    List<SiteData> sites(@RequestParam(required = false) String kind,
                         @RequestParam(required = false) Boolean active) {
        return data.visibleSites(kind, active);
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

    @GetMapping("/products")
    @PreAuthorize("isAuthenticated()")
    List<ProductData> products() {
        return data.allProducts();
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

    @GetMapping("/suppliers")
    @PreAuthorize("isAuthenticated()")
    List<SupplierData> suppliers() {
        return data.visibleSuppliers();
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
    @PreAuthorize("isAuthenticated()")
    List<TransportModeData> transportModes() {
        return data.allTransportModes();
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

    record BatchView(Integer id, String batchNumber, String offCode, LocalDate expiryDate,
                     BatchStatus status, Integer productId, String productName) {
        BatchView(BatchData batch) {
            this(batch.id(), batch.name(), batch.offCode(), batch.expiryDate(),
                    batch.status(), batch.productId(), batch.productName());
        }

        BatchData input() {
            if (expiryDate == null) {
                throw new ValidationException(List.of(new FieldError("expiryDate", "Choose an expiry date.")));
            }
            return new BatchData(null, batchNumber, offCode, expiryDate,
                    status == null ? BatchStatus.AVAILABLE : status, productId, null);
        }
    }

    @GetMapping("/batches")
    @PreAuthorize("isAuthenticated()")
    List<BatchView> batches(@RequestParam(required = false) Integer productId,
                            @RequestParam(required = false) BatchStatus status,
                            @RequestParam(defaultValue = "") String number) {
        return data.matchingBatches(productId, status, number).stream().map(BatchView::new).toList();
    }

    @PostMapping("/batches")
    @ResponseStatus(HttpStatus.CREATED)
    BatchView createBatch(@RequestBody BatchView input) {
        return new BatchView(data.saveBatch(null, input.input()));
    }

    @PutMapping("/batches/{id}")
    BatchView updateBatch(@PathVariable int id, @RequestBody BatchView input) {
        return new BatchView(data.saveBatch(id, input.input()));
    }
}
