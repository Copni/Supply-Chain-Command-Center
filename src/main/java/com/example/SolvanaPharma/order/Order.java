package com.example.SolvanaPharma.order;

import com.example.SolvanaPharma.product.Product;
import com.example.SolvanaPharma.shipment.Shipment;
import com.example.SolvanaPharma.site.Site;
import com.example.SolvanaPharma.stock.Stock;
import com.example.SolvanaPharma.supplier.Supplier;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

@Entity
@Table(name = "orders")
public class Order {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(length = 20)
    private String numberOrder;

    private LocalDate date;

    private LocalDate wantedDate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "destination_site_id")
    private Site destination;

    @Enumerated(EnumType.STRING)
    private OrderType type;

    @Enumerated(EnumType.STRING)
    private OrderStatus status;

    @ManyToMany
    @JoinTable(name = "order_suppliers",
            joinColumns = @JoinColumn(name = "order_id"),
            inverseJoinColumns = @JoinColumn(name = "supplier_id"))
    private Set<Supplier> suppliers = new LinkedHashSet<>();

    @ManyToMany
    @JoinTable(name = "order_stocks",
            joinColumns = @JoinColumn(name = "order_id"),
            inverseJoinColumns = @JoinColumn(name = "stock_id"))
    private Set<Stock> stocks = new LinkedHashSet<>();

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Shipment> shipments = new ArrayList<>();

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderLine> lines = new ArrayList<>();

    public Order() {
    }

    public Integer getId() {
        return id;
    }

    public String getNumberOrder() {
        return numberOrder;
    }

    public void setNumberOrder(String numberOrder) {
        this.numberOrder = numberOrder;
    }

    public LocalDate getDate() {
        return date;
    }

    public void setDate(LocalDate date) {
        this.date = date;
    }

    public LocalDate getWantedDate() {
        return wantedDate;
    }

    public void setWantedDate(LocalDate wantedDate) {
        this.wantedDate = wantedDate;
    }

    public Site getDestination() {
        return destination;
    }

    public void setDestination(Site destination) {
        this.destination = destination;
    }

    public OrderType getType() {
        return type;
    }

    public void setType(OrderType type) {
        this.type = type;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public void setStatus(OrderStatus status) {
        this.status = status;
    }

    public Set<Supplier> getSuppliers() {
        return suppliers;
    }

    public Set<Stock> getStocks() {
        return stocks;
    }

    public List<Shipment> getShipments() {
        return Collections.unmodifiableList(shipments);
    }

    public List<OrderLine> getLines() {
        return Collections.unmodifiableList(lines);
    }

    public OrderLine addLine(Product product, int quantity, BigDecimal unitPrice) {
        OrderLine line = new OrderLine(this, product, quantity, unitPrice);
        lines.add(line);
        return line;
    }

    public void removeLine(OrderLine line) {
        if (lines.remove(line)) {
            line.detachFromOrder();
        }
    }

    public void addShipment(Shipment shipment) {
        Objects.requireNonNull(shipment, "shipment");
        if (shipment.getOrder() != null && shipment.getOrder() != this) {
            throw new IllegalArgumentException("Shipment already belongs to another order");
        }
        if (!shipments.contains(shipment)) {
            shipments.add(shipment);
            shipment.setOrder(this);
        }
    }

    public void removeShipment(Shipment shipment) {
        if (shipments.remove(shipment)) {
            shipment.setOrder(null);
        }
    }
}
