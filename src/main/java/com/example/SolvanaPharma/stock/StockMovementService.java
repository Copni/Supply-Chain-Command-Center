package com.example.SolvanaPharma.stock;

import com.example.SolvanaPharma.batch.Batch;
import com.example.SolvanaPharma.batch.BatchRepository;
import com.example.SolvanaPharma.common.ApiError.FieldError;
import com.example.SolvanaPharma.common.BusinessRuleException;
import com.example.SolvanaPharma.common.ConflictException;
import com.example.SolvanaPharma.common.NotFoundException;
import com.example.SolvanaPharma.common.ValidationException;
import com.example.SolvanaPharma.security.AccountAccess;
import com.example.SolvanaPharma.site.Site;
import com.example.SolvanaPharma.site.SiteRepository;
import com.example.SolvanaPharma.stock.dto.MovementInput;
import com.example.SolvanaPharma.stock.dto.NewStockLineInput;
import com.example.SolvanaPharma.stock.dto.StockLineView;
import com.example.SolvanaPharma.stock.dto.StockMovementView;
import com.example.SolvanaPharma.user.User;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * UC03: every change of a stock quantity is saved with its movement, in the same transaction.
 * The sum of the movements of a line is therefore equal to its quantity.
 */
@Service
public class StockMovementService {
    private static final int MAX_REASON_LENGTH = 500;

    private final StockRepository stocks;
    private final StockMovementRepository movements;
    private final SiteRepository sites;
    private final BatchRepository batches;
    private final SiteStockService siteStock;
    private final AccountAccess access;
    private final StockRules rules;

    public StockMovementService(StockRepository stocks, StockMovementRepository movements, SiteRepository sites,
                                BatchRepository batches, SiteStockService siteStock, AccountAccess access,
                                StockRules rules) {
        this.stocks = stocks;
        this.movements = movements;
        this.sites = sites;
        this.batches = batches;
        this.siteStock = siteStock;
        this.access = access;
        this.rules = rules;
    }

    /** Movements of a stock line, most recent first. */
    @Transactional(readOnly = true)
    public List<StockMovementView> history(Integer stockId) {
        Stock stock = stocks.findById(stockId).orElseThrow(this::stockNotFound);
        access.requireSiteAccess(stock.getSite());

        return movements.findByStock_IdStockOrderByDateDescIdDesc(stockId).stream()
                .map(this::toView)
                .toList();
    }

    /** Records an entry, an exit or an adjustment on an existing stock line. */
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'PHARMACIST')")
    public StockMovementView record(Integer stockId, MovementInput input) {
        validate(input);

        Stock stock = stocks.findForUpdate(stockId).orElseThrow(this::stockNotFound);
        access.requireSiteAccess(stock.getSite());

        // Only OUT is refused on a blocked batch: expired units are destroyed with an ADJUSTMENT.
        if (input.type() == MovementType.OUT) {
            requireUsable(stock.getBatch());
        }

        int newQuantity = stock.getQuantity() + delta(input.type(), input.quantity());
        if (newQuantity < stock.getReservedQuantity()) {
            int removable = stock.getQuantity() - stock.getReservedQuantity();
            throw new BusinessRuleException("INSUFFICIENT_STOCK",
                    "Only " + removable + " unit(s) can be removed from this line.");
        }

        stock.setQuantity(newQuantity); // saved by Hibernate at the end of the transaction
        return toView(saveMovement(stock, input.type(), input.quantity(), clean(input.reason())));
    }

    /** Receives a batch on a site that does not hold it yet. */
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'PHARMACIST')")
    public StockLineView receive(Integer siteId, NewStockLineInput input) {
        validate(input);

        Site site = sites.findById(siteId)
                .orElseThrow(() -> new NotFoundException("This site does not exist."));
        access.requireSiteAccess(site);
        Batch batch = batches.findById(input.batchId())
                .orElseThrow(() -> new NotFoundException("This batch does not exist."));

        requireUsable(batch);
        if (stocks.existsBySite_IdSiteAndBatch_IdBatch(siteId, input.batchId())) {
            throw lineAlreadyExists(site, batch);
        }

        Stock stock = saveNewLine(new Stock(input.quantity(), input.threshold(), site, batch));
        String reason = clean(input.reason());
        saveMovement(stock, MovementType.IN, input.quantity(), reason == null ? "Reception" : reason);
        return siteStock.getLine(stock.getIdStock());
    }

    private void validate(MovementInput input) {
        List<FieldError> errors = new ArrayList<>();

        if (input.type() == null || input.type() == MovementType.TRANSFER) {
            errors.add(new FieldError("type", "Choose IN, OUT or ADJUSTMENT."));
        }
        if (input.type() == MovementType.ADJUSTMENT) {
            if (input.quantity() == null || input.quantity() == 0) {
                errors.add(new FieldError("quantity",
                        "Enter a non-zero whole number (negative to remove units)."));
            }
            if (clean(input.reason()) == null) {
                errors.add(new FieldError("reason", "Explain the adjustment."));
            }
        } else {
            checkPositiveQuantity(input.quantity(), errors);
        }
        checkReasonLength(input.reason(), errors);

        throwIfAny(errors);
    }

    private void validate(NewStockLineInput input) {
        List<FieldError> errors = new ArrayList<>();

        if (input.batchId() == null) {
            errors.add(new FieldError("batchId", "Choose a batch."));
        }
        checkPositiveQuantity(input.quantity(), errors);
        if (input.threshold() != null && input.threshold() < 0) {
            errors.add(new FieldError("threshold", "The threshold cannot be negative."));
        }
        checkReasonLength(input.reason(), errors);

        throwIfAny(errors);
    }

    private void checkPositiveQuantity(Integer quantity, List<FieldError> errors) {
        if (quantity == null || quantity <= 0) {
            errors.add(new FieldError("quantity", "Enter a whole number greater than 0."));
        }
    }

    private void checkReasonLength(String reason, List<FieldError> errors) {
        String cleaned = clean(reason);
        if (cleaned != null && cleaned.length() > MAX_REASON_LENGTH) {
            errors.add(new FieldError("reason", "Use at most " + MAX_REASON_LENGTH + " characters."));
        }
    }

    private void throwIfAny(List<FieldError> errors) {
        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }
    }

    private void requireUsable(Batch batch) {
        if (rules.isBlocked(batch, LocalDate.now())) {
            throw new BusinessRuleException("BATCH_BLOCKED",
                    "Batch " + batch.getName() + " is expired or blocked: it cannot be received or leave the stock.");
        }
    }

    /** Change applied to the stock quantity. An adjustment already carries its sign. */
    private int delta(MovementType type, int quantity) {
        return type == MovementType.OUT ? -quantity : quantity;
    }

    private Stock saveNewLine(Stock stock) {
        try {
            return stocks.saveAndFlush(stock);
        } catch (DataIntegrityViolationException exception) {
            // Someone else received the same batch at the same time: the database refused the duplicate.
            throw lineAlreadyExists(stock.getSite(), stock.getBatch());
        }
    }

    private StockMovement saveMovement(Stock stock, MovementType type, int quantity, String reason) {
        User user = access.currentAccount();
        return movements.save(new StockMovement(stock, user, type, quantity, reason, LocalDateTime.now()));
    }

    /** Removes the surrounding spaces. An empty text becomes null. */
    private String clean(String text) {
        return text == null || text.isBlank() ? null : text.trim();
    }

    private StockMovementView toView(StockMovement movement) {
        User user = movement.getUser();
        return new StockMovementView(
                movement.getId(),
                movement.getStock().getIdStock(),
                movement.getType(),
                movement.getQuantity(),
                movement.getReason(),
                movement.getDate(),
                user.getFirstName() + " " + user.getLastName());
    }

    private NotFoundException stockNotFound() {
        return new NotFoundException("This stock line does not exist.");
    }

    private ConflictException lineAlreadyExists(Site site, Batch batch) {
        return new ConflictException("STOCK_LINE_EXISTS", site.getName() + " already has a stock line for "
                + batch.getName() + ": add a movement to it instead.");
    }
}
