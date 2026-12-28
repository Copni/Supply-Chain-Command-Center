package com.example.SolvanaPharma.stock;

import com.example.SolvanaPharma.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.Objects;

@Entity
@Table(name = "stock_movements")
public class StockMovement {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "stock_id", nullable = false)
    private Stock stock;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MovementType type;

    @Column(nullable = false)
    private int quantity;

    @Column(length = 500)
    private String reason;

    @Column(nullable = false)
    private LocalDateTime date;

    protected StockMovement() {
    }

    public StockMovement(Stock stock, User user, MovementType type, int quantity, String reason, LocalDateTime date) {
        this.stock = Objects.requireNonNull(stock, "stock");
        this.user = Objects.requireNonNull(user, "user");
        this.type = Objects.requireNonNull(type, "type");
        if (quantity == 0 || (quantity < 0 && type != MovementType.ADJUSTMENT)) {
            throw new IllegalArgumentException("Only a stock adjustment may have a negative quantity");
        }
        this.quantity = quantity;
        this.reason = reason;
        this.date = Objects.requireNonNull(date, "date");
    }

    public Integer getId() {
        return id;
    }

    public Stock getStock() {
        return stock;
    }

    public User getUser() {
        return user;
    }

    public MovementType getType() {
        return type;
    }

    public int getQuantity() {
        return quantity;
    }

    public String getReason() {
        return reason;
    }

    public LocalDateTime getDate() {
        return date;
    }
}
