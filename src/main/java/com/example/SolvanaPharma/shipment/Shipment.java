package com.example.SolvanaPharma.shipment;

import com.example.SolvanaPharma.batch.Batch;
import com.example.SolvanaPharma.order.Order;
import com.example.SolvanaPharma.recommendation.Recommendation;
import com.example.SolvanaPharma.site.DistributionCenter;
import com.example.SolvanaPharma.site.Site;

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
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

@Entity
@Table(name = "shipments")
public class Shipment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(length = 20)
    private String numberShip;

    private LocalDate date;

    private LocalDateTime estimatedArrival;

    @Enumerated(EnumType.STRING)
    private ShipmentStatus status;

    @Column(precision = 19, scale = 2)
    private BigDecimal cost;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private Order order;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "destination_site_id", nullable = false)
    private Site destination;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "origin_site_id")
    private DistributionCenter origin;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "transport_mode_id", nullable = false)
    private TransportMode transportMode;

    @OneToMany(mappedBy = "shipment", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Recommendation> recommendations = new ArrayList<>();

    @OneToMany(mappedBy = "shipment", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ShipmentLine> lines = new ArrayList<>();

    public Shipment() {
    }

    public Integer getId() {
        return id;
    }

    public String getNumberShip() {
        return numberShip;
    }

    public void setNumberShip(String numberShip) {
        this.numberShip = numberShip;
    }

    public LocalDate getDate() {
        return date;
    }

    public void setDate(LocalDate date) {
        this.date = date;
    }

    public LocalDateTime getEstimatedArrival() {
        return estimatedArrival;
    }

    public void setEstimatedArrival(LocalDateTime estimatedArrival) {
        this.estimatedArrival = estimatedArrival;
    }

    public ShipmentStatus getStatus() {
        return status;
    }

    public void setStatus(ShipmentStatus status) {
        this.status = status;
    }

    public BigDecimal getCost() {
        return cost;
    }

    public void setCost(BigDecimal cost) {
        this.cost = cost;
    }

    public Order getOrder() {
        return order;
    }

    public void setOrder(Order order) {
        this.order = order;
    }

    public Site getDestination() {
        return destination;
    }

    public void setDestination(Site destination) {
        this.destination = destination;
    }

    public DistributionCenter getOrigin() {
        return origin;
    }

    public void setOrigin(DistributionCenter origin) {
        this.origin = origin;
    }

    public TransportMode getTransportMode() {
        return transportMode;
    }

    public void setTransportMode(TransportMode transportMode) {
        this.transportMode = transportMode;
    }

    public List<Recommendation> getRecommendations() {
        return Collections.unmodifiableList(recommendations);
    }

    public List<ShipmentLine> getLines() {
        return Collections.unmodifiableList(lines);
    }

    public ShipmentLine addLine(Batch batch, int quantity) {
        ShipmentLine line = new ShipmentLine(this, batch, quantity);
        lines.add(line);
        return line;
    }

    public void removeLine(ShipmentLine line) {
        if (lines.remove(line)) {
            line.detachFromShipment();
        }
    }

    public void addRecommendation(Recommendation recommendation) {
        Objects.requireNonNull(recommendation, "recommendation");
        if (recommendation.getShipment() != null && recommendation.getShipment() != this) {
            throw new IllegalArgumentException("Recommendation already belongs to another shipment");
        }
        if (!recommendations.contains(recommendation)) {
            recommendations.add(recommendation);
            recommendation.setShipment(this);
        }
    }

    public void removeRecommendation(Recommendation recommendation) {
        if (recommendations.remove(recommendation)) {
            recommendation.setShipment(null);
        }
    }
}
