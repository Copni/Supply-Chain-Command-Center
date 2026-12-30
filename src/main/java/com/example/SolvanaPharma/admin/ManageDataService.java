package com.example.SolvanaPharma.admin;

import com.example.SolvanaPharma.audit.AuditLog;
import com.example.SolvanaPharma.batch.*;
import com.example.SolvanaPharma.product.*;
import com.example.SolvanaPharma.shipment.*;
import com.example.SolvanaPharma.site.*;
import com.example.SolvanaPharma.stock.*;
import com.example.SolvanaPharma.supplier.*;
import com.example.SolvanaPharma.security.AccountAccess;
import jakarta.persistence.EntityManager;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import com.example.SolvanaPharma.common.*;
import com.example.SolvanaPharma.common.ApiError.FieldError;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.StringJoiner;

@Service
@Transactional(readOnly = true)
class ManageDataService {
    private final SiteRepository sites;
    private final RegionRepository regions;
    private final ProductRepository products;
    private final BatchRepository batches;
    private final SupplierRepository suppliers;
    private final TransportModeRepository transportModes;
    private final StockRepository stocks;
    private final ShipmentRepository shipments;
    private final AccountAccess access;
    private final EntityManager entityManager;
    private final ObjectMapper mapper;

    ManageDataService(SiteRepository sites,
                      RegionRepository regions,
                      ProductRepository products,
                      BatchRepository batches,
                      SupplierRepository suppliers,
                      TransportModeRepository transportModes,
                      StockRepository stocks,
                      ShipmentRepository shipments,
                      AccountAccess access, EntityManager entityManager, ObjectMapper mapper) {
        this.sites = sites;
        this.regions = regions;
        this.products = products;
        this.batches = batches;
        this.suppliers = suppliers;
        this.transportModes = transportModes;
        this.stocks = stocks;
        this.shipments = shipments;
        this.access = access;
        this.entityManager = entityManager;
        this.mapper = mapper;
    }

    private static PageRequest pageRequest(int page) {
        require(page >= 0 && page <= Integer.MAX_VALUE / 20, "page", "Invalid page.");
        return PageRequest.of(page, 20);
    }

    private static <T> T find(JpaRepository<T, Integer> repository, int id) {
        return repository.findById(id).orElseThrow(() ->
                new NotFoundException("Record not found."));
    }

    private static void require(boolean valid, String field, String message) {
        if (!valid) {
            throw new ValidationException(List.of(new FieldError(field, message)));
        }
    }

    private static String name(String value, int limit) {
        require(value != null && !value.isBlank(), "name", "Name is required.");
        return text(value.strip(), limit);
    }

    private static String text(String value, int limit) {
        require(value == null || value.length() <= limit, "value", "Use at most " + limit + " characters.");
        return value;
    }

    private <T> T audit(String category, T before, T after) {
        JsonNode previous = mapper.valueToTree(before);
        JsonNode current = mapper.valueToTree(after);
        StringJoiner changes = new StringJoiner(", ");
        for (String field : current.propertyNames()) {
            JsonNode oldValue = previous.path(field);
            JsonNode newValue = current.get(field);
            if (!field.equals("id") && !oldValue.equals(newValue) && !(before == null && newValue.isNull())) {
                changes.add(field + "=" + (before == null ? "" : oldValue + " -> ") + newValue);
            }
        }
        if (changes.length() > 0) {
            String action = (before == null ? "CREATE_" : "UPDATE_") + category;
            String prefix = "id=" + current.get("id") + " ";
            String details = changes.toString();
            var author = access.currentAccount();
            for (int start = 0; start < details.length();) {
                int end = Math.min(start + 500 - prefix.length(), details.length());
                if (Character.isHighSurrogate(details.charAt(end - 1))) {
                    end--;
                }
                entityManager.persist(AuditLog.record(author, action, null, prefix + details.substring(start, end)));
                start = end;
            }
        }
        return after;
    }

    List<SiteData> visibleSites(String kind, Boolean active) {
        var account = access.currentAccount();
        List<Site> visible = switch (account.getRole()) {
            case ADMIN, QUALITY -> sites.findAll(Sort.by("idSite"));
            case PHARMACIST -> List.of(account.getSite());
            case REGIONAL_PLANNER -> sites.findByRegion_IdOrderByIdSite(account.getRegion().getId());
            case SUPPLIER, PARTNER -> List.of();
        };
        return visible.stream().map(SiteData::new)
                .filter(site -> kind == null || kind.equals(site.kind()))
                .filter(site -> active == null || active.equals(site.active())).toList();
    }

    List<RegionData> visibleRegions() {
        var account = access.currentAccount();
        return switch (account.getRole()) {
            case ADMIN, QUALITY -> regions.findAll(Sort.by("id")).stream().map(RegionData::new).toList();
            case REGIONAL_PLANNER -> List.of(new RegionData(account.getRegion()));
            case PHARMACIST -> account.getSite().getRegion() == null ? List.of()
                    : List.of(new RegionData(account.getSite().getRegion()));
            case SUPPLIER, PARTNER -> List.of();
        };
    }

    List<SupplierData> visibleSuppliers() {
        var account = access.currentAccount();
        return switch (account.getRole()) {
            case SUPPLIER, PARTNER -> List.of(new SupplierData(account.getSupplier()));
            default -> suppliers.findAll(Sort.by("idSupplier")).stream().map(SupplierData::new).toList();
        };
    }

    List<ProductData> allProducts() {
        return products.findAll(Sort.by("idProduct")).stream().map(ProductData::new).toList();
    }

    List<TransportModeData> allTransportModes() {
        return transportModes.findAll(Sort.by("id")).stream().map(TransportModeData::new).toList();
    }

    List<BatchData> matchingBatches(Integer productId, BatchStatus status, String number) {
        return batches.matching(productId, status, number).stream().map(BatchData::new).toList();
    }

    Results sites(String q, Integer regionId, int page) {
        return new Results(sites.search(q, regionId, pageRequest(page)).map(SiteData::new));
    }

    SiteData getSite(int id) {
        Site site = find(sites, id);
        access.requireSiteAccess(site);
        return new SiteData(site);
    }

    Results regions(String q, int page) {
        return new Results(regions.search(q, pageRequest(page)).map(RegionData::new));
    }

    RegionData getRegion(int id) {
        return new RegionData(find(regions, id));
    }

    Results products(String q, int page) {
        return new Results(products.search(q, pageRequest(page)).map(ProductData::new));
    }

    ProductData getProduct(int id) {
        return new ProductData(find(products, id));
    }

    Results batches(String q, Integer productId, BatchStatus status, int page) {
        return new Results(batches.search(q, productId, status, pageRequest(page)).map(BatchData::new));
    }

    BatchData getBatch(int id) {
        return new BatchData(find(batches, id));
    }

    Results suppliers(String q, int page) {
        return new Results(suppliers.search(q, pageRequest(page)).map(SupplierData::new));
    }

    SupplierData getSupplier(int id) {
        return new SupplierData(find(suppliers, id));
    }

    Results transportModes(TransportType type, int page) {
        return new Results(transportModes.search(type, pageRequest(page)).map(TransportModeData::new));
    }

    TransportModeData getTransportMode(int id) {
        return new TransportModeData(find(transportModes, id));
    }

    Results stocks(Integer siteId, Integer batchId, int page) {
        return new Results(stocks.search(siteId, batchId, pageRequest(page)).map(StockData::new));
    }

    StockData getStock(int id) {
        return new StockData(find(stocks, id));
    }

    Results shipments(String q, ShipmentStatus status, int page) {
        return new Results(shipments.search(q, status, pageRequest(page)).map(ShipmentData::new));
    }

    ShipmentData getShipment(int id) {
        return new ShipmentData(find(shipments, id));
    }

    @Transactional
    RegionData saveRegion(Integer id, RegionData input) {
        String label = name(input.name(), 100);
        Region region = id == null ? new Region(label) : find(regions, id);
        RegionData before = id == null ? null : new RegionData(region);
        region.setName(label);
        try {
            return audit("REGION", before, new RegionData(regions.saveAndFlush(region)));
        } catch (DataIntegrityViolationException duplicate) {
            throw new ConflictException("DUPLICATE_REGION", "This region already exists.");
        }
    }

    @Transactional
    ProductData saveProduct(Integer id, ProductData input) {
        Product product = id == null ? new Product() : find(products, id);
        ProductData before = id == null ? null : new ProductData(product);
        product.setName(name(input.name(), 120));
        product.setOffCode(text(input.offCode(), 20));
        product.setTemperatureSensitive(Objects.requireNonNullElse(input.temperatureSensitive(), product.getTemperatureSensitive()));
        return audit("PRODUCT", before, new ProductData(products.save(product)));
    }

    @Transactional
    BatchData saveBatch(Integer id, BatchData input) {
        Batch batch = id == null ? new Batch() : find(batches, id);
        BatchData before = id == null ? null : new BatchData(batch);
        require(input.productId() != null, "productId", "Choose a product.");
        require(input.status() != null, "status", "Choose a status.");
        require(input.name() != null && !input.name().isBlank() && input.name().strip().length() <= 50,
                "batchNumber", "Enter a batch number of up to 50 characters.");
        String number = input.name().strip();
        if (batches.existsByNameAndIdBatchNot(number, id == null ? -1 : id)) {
            throw new ConflictException("DUPLICATE_BATCH", "This batch number is already in use.");
        }
        if (before != null && !before.productId().equals(input.productId())) {
            throw new BusinessRuleException("BATCH_PRODUCT", "An existing batch cannot change products.");
        }
        boolean wasRecalled = before != null && before.status() == BatchStatus.RECALLED;
        if (wasRecalled != (input.status() == BatchStatus.RECALLED)) {
            throw new BusinessRuleException("BATCH_RECALLED", "Only the quality team can manage recalls.");
        }
        batch.setProduct(find(products, input.productId()));
        batch.setName(number);
        batch.setOffCode(text(input.offCode(), 30));
        batch.setExpiryDate(input.expiryDate());
        batch.setStatus(input.status());
        return audit("BATCH", before, new BatchData(batches.save(batch)));
    }

    @Transactional
    SupplierData saveSupplier(Integer id, SupplierData input) {
        Supplier supplier = id == null ? new Supplier() : find(suppliers, id);
        SupplierData before = id == null ? null : new SupplierData(supplier);
        supplier.setName(name(input.name(), 120));
        supplier.setCodeOff(text(input.codeOff(), 30));
        supplier.setCountry(text(input.country(), 50));
        return audit("SUPPLIER", before, new SupplierData(suppliers.save(supplier)));
    }

    @Transactional
    TransportModeData saveTransportMode(Integer id, TransportModeData input) {
        TransportMode mode = id == null ? new TransportMode() : find(transportModes, id);
        TransportModeData before = id == null ? null : new TransportModeData(mode);
        require(input.type() != null, "type", "Choose a transport type.");
        mode.setType(input.type());
        mode.setColdChain(input.coldChain());
        return audit("TRANSPORT_MODE", before, new TransportModeData(transportModes.save(mode)));
    }

    @Transactional
    SiteData saveSite(Integer id, SiteData input) {
        Site site;
        if (id == null) {
            require(input.regionId() != null, "regionId", "Choose a region for this site.");
            require("CLIENT".equals(input.kind()) || "DISTRIBUTION_CENTER".equals(input.kind()), "kind", "Invalid site type.");
            site = "CLIENT".equals(input.kind()) ? new Client() : new DistributionCenter();
        } else {
            site = find(sites, id);
        }
        SiteData before = id == null ? null : new SiteData(site);
        if (before != null) {
            require(before.kind().equals(input.kind()), "kind", "The site type cannot be changed.");
            require(before.regionId() == null || input.regionId() != null, "regionId", "Choose a region.");
        }
        if (input.regionId() != null) {
            site.setRegion(find(regions, input.regionId()));
        }
        site.setName(name(input.name(), 100));
        site.setAddress(text(input.address(), 255));
        site.setPostCode(text(input.postCode(), 10));
        site.setCountry(text(input.country(), 50));
        site.setActive(Objects.requireNonNullElse(input.active(), site.getActive()));
        if (site instanceof Client client) {
            require(input.clientType() != null, "clientType", "Choose a client type.");
            client.setClientType(input.clientType());
        } else if (site instanceof DistributionCenter center) {
            require(input.capacity() == null || input.capacity() >= 0, "capacity", "Capacity cannot be negative.");
            center.setCapacity(input.capacity());
            center.setColdStorage(Objects.requireNonNullElse(input.coldStorage(), center.getColdStorage()));
        }
        return audit("SITE", before, new SiteData(sites.save(site)));
    }

    @Transactional
    StockData saveStock(int id, StockData input) {
        Stock stock = stocks.findForUpdate(id).orElseThrow(() -> new NotFoundException("Stock not found."));
        StockData before = new StockData(stock);
        require(input.threshold() == null || input.threshold() >= 0, "threshold", "Threshold cannot be negative.");
        stock.setThreshold(input.threshold());
        return audit("STOCK", before, new StockData(stock));
    }

    @Transactional
    ShipmentData saveShipment(int id, ShipmentData input) {
        Shipment shipment = find(shipments, id);
        ShipmentData before = new ShipmentData(shipment);
        BigDecimal cost = input.cost();
        if (cost != null) {
            require(cost.signum() >= 0 && cost.scale() <= 2 && cost.precision() - cost.scale() <= 17,
                    "cost", "Invalid cost.");
            cost = cost.setScale(2);
        }
        shipment.setNumberShip(text(input.numberShip(), 20));
        shipment.setEstimatedArrival(input.estimatedArrival());
        shipment.setCost(cost);
        return audit("SHIPMENT", before, new ShipmentData(shipment));
    }

    record Results(List<?> items, boolean hasNext) {
        Results(Slice<?> slice) {
            this(slice.getContent(), slice.hasNext());
        }
    }

    record SiteData(Integer id, String kind, String name, String address, String postCode, String country,
                    Boolean active, Integer regionId, ClientType clientType, Integer capacity, Boolean coldStorage,
                    String regionName, LocalDateTime lastSyncAt) {
        SiteData(Site site) {
            this(site.getIdSite(), site instanceof Client ? "CLIENT" : "DISTRIBUTION_CENTER",
                    site.getName(), site.getAddress(), site.getPostCode(), site.getCountry(), site.getActive(),
                    site.getRegion() == null ? null : site.getRegion().getId(),
                    site instanceof Client client ? client.getClientType() : null,
                    site instanceof DistributionCenter center ? center.getCapacity() : null,
                    site instanceof DistributionCenter center ? center.getColdStorage() : null,
                    site.getRegion() == null ? null : site.getRegion().getName(), site.getLastSyncAt());
        }
    }

    record RegionData(Integer id, String name) {
        RegionData(Region region) {
            this(region.getId(), region.getName());
        }
    }

    record ProductData(Integer id, String name, String offCode, Boolean temperatureSensitive) {
        ProductData(Product product) {
            this(product.getIdProduct(), product.getName(), product.getOffCode(), product.getTemperatureSensitive());
        }
    }

    record BatchData(Integer id, String name, String offCode, LocalDate expiryDate, BatchStatus status,
                     Integer productId, String productName) {
        BatchData(Batch batch) {
            this(batch.getIdBatch(), batch.getName(), batch.getOffCode(), batch.getExpiryDate(),
                    batch.getStatus(), batch.getProduct().getIdProduct(), batch.getProduct().getName());
        }
    }

    record SupplierData(Integer id, String name, String codeOff, String country) {
        SupplierData(Supplier supplier) {
            this(supplier.getIdSupplier(), supplier.getName(), supplier.getCodeOff(), supplier.getCountry());
        }
    }

    record TransportModeData(Integer id, TransportType type, Boolean coldChain) {
        TransportModeData(TransportMode mode) {
            this(mode.getId(), mode.getType(), mode.getColdChain());
        }
    }

    record StockData(Integer id, Integer siteId, Integer batchId, Integer quantity, Integer reservedQuantity,
                     Integer threshold) {
        StockData(Stock stock) {
            this(stock.getIdStock(), stock.getSite().getIdSite(), stock.getBatch().getIdBatch(),
                    stock.getQuantity(), stock.getReservedQuantity(), stock.getThreshold());
        }
    }

    record ShipmentData(Integer id, String numberShip, LocalDate date, LocalDateTime estimatedArrival,
                        ShipmentStatus status, BigDecimal cost, Integer orderId, Integer originId,
                        Integer destinationId, Integer transportModeId) {
        ShipmentData(Shipment shipment) {
            this(shipment.getId(), shipment.getNumberShip(), shipment.getDate(), shipment.getEstimatedArrival(),
                    shipment.getStatus(), shipment.getCost(), shipment.getOrder().getId(),
                    shipment.getOrigin() == null ? null : shipment.getOrigin().getIdSite(),
                    shipment.getDestination().getIdSite(), shipment.getTransportMode().getId());
        }
    }
}
