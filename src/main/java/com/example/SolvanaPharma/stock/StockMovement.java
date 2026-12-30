package com.example.SolvanaPharma.stock;

import com.example.SolvanaPharma.shipment.Shipment;
import com.example.SolvanaPharma.user.User;
import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * Append-only stock movement log: no setters, a mistake is fixed by a new
 * inverse ADJUSTMENT. Quantity is signed (> 0 for IN, < 0 for OUT).
 */
@Entity
@Table(name = "stock_movement")
public class StockMovement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_movement")
    private Integer idMovement;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MovementType type;

    @Column(nullable = false)
    private Integer quantity;

    @Column(length = 255)
    private String reason;

    @Column(nullable = false, updatable = false)
    private LocalDateTime date;

    // Stock 1 -- history -- * StockMovement
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_stock", nullable = false)
    private Stock stock;

    // User 1 -- performs -- * StockMovement
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_user", nullable = false)
    private User performedBy;

    // Shipment 0..1 -- causes -- * StockMovement
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "shipment_id")
    private Shipment shipment;

    protected StockMovement() {
    }

    public StockMovement(Stock stock, MovementType type, Integer quantity, String reason,
                         User performedBy, Shipment shipment) {
        this.stock = stock;
        this.type = type;
        this.quantity = quantity;
        this.reason = reason;
        this.performedBy = performedBy;
        this.shipment = shipment;
    }

    // Manual movement (UC03), not caused by a shipment
    public StockMovement(Stock stock, MovementType type, Integer quantity, String reason,
                         User performedBy) {
        this(stock, type, quantity, reason, performedBy, null);
    }

    @PrePersist
    protected void onCreate() {
        if (date == null) {
            date = LocalDateTime.now();
        }
    }

    public Integer getIdMovement() {
        return idMovement;
    }

    public MovementType getType() {
        return type;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public String getReason() {
        return reason;
    }

    public LocalDateTime getDate() {
        return date;
    }

    public Stock getStock() {
        return stock;
    }

    public User getPerformedBy() {
        return performedBy;
    }

    public Shipment getShipment() {
        return shipment;
    }

    @Override
    public String toString() {
        return "StockMovement{" +
                "idMovement=" + idMovement +
                ", type=" + type +
                ", quantity=" + quantity +
                ", reason='" + reason + '\'' +
                ", date=" + date +
                '}';
    }
}
