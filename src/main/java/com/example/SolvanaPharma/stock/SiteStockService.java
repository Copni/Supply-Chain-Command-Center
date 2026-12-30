package com.example.SolvanaPharma.stock;

import com.example.SolvanaPharma.batch.Batch;
import com.example.SolvanaPharma.common.NotFoundException;
import com.example.SolvanaPharma.product.Product;
import com.example.SolvanaPharma.security.AccountAccess;
import com.example.SolvanaPharma.shipment.Shipment;
import com.example.SolvanaPharma.shipment.ShipmentRepository;
import com.example.SolvanaPharma.shipment.ShipmentStatus;
import com.example.SolvanaPharma.shipment.TransportMode;
import com.example.SolvanaPharma.shipment.dto.ShipmentSummary;
import com.example.SolvanaPharma.site.Site;
import com.example.SolvanaPharma.site.SiteRepository;
import com.example.SolvanaPharma.stock.dto.SiteStockSummary;
import com.example.SolvanaPharma.stock.dto.SiteStockView;
import com.example.SolvanaPharma.stock.dto.StockLineView;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class SiteStockService {
    private static final List<ShipmentStatus> INCOMING_STATUSES =
            List.of(ShipmentStatus.PLANNED, ShipmentStatus.IN_TRANSIT, ShipmentStatus.DELAYED);

    // BR2, FEFO: first expired, first out. Batches without an expiry date come last.
    private static final Comparator<StockLineView> BY_EXPIRY_DATE =
            Comparator.comparing(StockLineView::expiryDate, Comparator.nullsLast(Comparator.naturalOrder()));

    private final SiteRepository sites;
    private final StockRepository stocks;
    private final ShipmentRepository shipments;
    private final AccountAccess access;
    private final StockRules rules;

    public SiteStockService(SiteRepository sites, StockRepository stocks, ShipmentRepository shipments,
                            AccountAccess access, StockRules rules) {
        this.sites = sites;
        this.stocks = stocks;
        this.shipments = shipments;
        this.access = access;
        this.rules = rules;
    }

    /** The filters are optional: a null filter keeps every line. */
    public SiteStockView getSiteStock(Integer siteId, Integer productId, StockLineStatus status, Boolean coldChain) {
        Site site = sites.findById(siteId)
                .orElseThrow(() -> new NotFoundException("This site does not exist."));
        access.requireSiteAccess(site);

        LocalDateTime now = LocalDateTime.now();
        LocalDate today = now.toLocalDate();

        List<StockLineView> allLines = stocks.findBySiteWithBatchAndProduct(siteId).stream()
                .map(stock -> toView(stock, today))
                .toList();

        List<StockLineView> filteredLines = allLines.stream()
                .filter(line -> productId == null || productId.equals(line.productId()))
                .filter(line -> status == null || status == line.status())
                .filter(line -> coldChain == null || coldChain.equals(line.coldChain()))
                .sorted(BY_EXPIRY_DATE)
                .toList();

        List<ShipmentSummary> incomingDeliveries = shipments
                .findByDestination_IdSiteAndStatusInOrderByEstimatedArrivalAsc(siteId, INCOMING_STATUSES).stream()
                .map(this::toSummary)
                .toList();

        return new SiteStockView(
                site.getIdSite(),
                site.getName(),
                site.getLastSyncAt(),
                rules.isStale(site.getLastSyncAt(), now),
                summarize(allLines), // all lines: the totals must not change with the filters
                filteredLines,
                incomingDeliveries);
    }

    public StockLineView getLine(Integer stockId) {
        Stock stock = stocks.findWithBatchAndProductById(stockId)
                .orElseThrow(() -> new NotFoundException("This stock line does not exist."));
        access.requireSiteAccess(stock.getSite());
        return toView(stock, LocalDate.now());
    }

    private StockLineView toView(Stock stock, LocalDate today) {
        Site site = stock.getSite();
        Batch batch = stock.getBatch();
        Product product = batch.getProduct();
        return new StockLineView(
                stock.getIdStock(),
                site.getIdSite(),
                site.getName(),
                batch.getIdBatch(),
                batch.getName(),
                product.getIdProduct(),
                product.getName(),
                product.getTemperatureSensitive(),
                batch.getExpiryDate(),
                batch.getStatus(),
                stock.getQuantity(),
                stock.getReservedQuantity(),
                rules.available(stock, today),
                stock.getThreshold(),
                rules.status(stock, today),
                stock.getLastUpdate());
    }

    private SiteStockSummary summarize(List<StockLineView> lines) {
        return new SiteStockSummary(
                lines.size(),
                lines.stream().mapToInt(StockLineView::available).sum(),
                countByStatus(lines, StockLineStatus.EXPIRING_SOON),
                countByStatus(lines, StockLineStatus.EXPIRED),
                countByStatus(lines, StockLineStatus.LOW_STOCK));
    }

    private int countByStatus(List<StockLineView> lines, StockLineStatus status) {
        return (int) lines.stream().filter(line -> line.status() == status).count();
    }

    private ShipmentSummary toSummary(Shipment shipment) {
        Site origin = shipment.getOrigin(); // may be null
        Site destination = shipment.getDestination();
        TransportMode transportMode = shipment.getTransportMode();
        return new ShipmentSummary(
                shipment.getId(),
                shipment.getNumberShip(),
                shipment.getDate(),
                shipment.getEstimatedArrival(),
                shipment.getStatus(),
                shipment.getCost(),
                shipment.getOrder().getId(),
                shipment.getOrder().getNumberOrder(),
                origin == null ? null : origin.getIdSite(),
                origin == null ? null : origin.getName(),
                destination.getIdSite(),
                destination.getName(),
                transportMode.getId(),
                transportMode.getType(),
                transportMode.getColdChain(),
                shipment.getLines().size());
    }
}
