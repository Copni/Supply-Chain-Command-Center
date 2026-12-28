package com.example.SolvanaPharma.shipment;

import com.example.SolvanaPharma.batch.Batch;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.util.Objects;

@Entity
@Table(name = "shipment_lines")
public class ShipmentLine {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "shipment_id", nullable = false)
    private Shipment shipment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "batch_id", nullable = false)
    private Batch batch;

    @Column(nullable = false)
    private int quantity;

    protected ShipmentLine() {
    }

    ShipmentLine(Shipment shipment, Batch batch, int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Shipment line quantity must be positive");
        }
        this.shipment = Objects.requireNonNull(shipment, "shipment");
        this.batch = Objects.requireNonNull(batch, "batch");
        this.quantity = quantity;
    }

    public Integer getId() {
        return id;
    }

    public Shipment getShipment() {
        return shipment;
    }

    void detachFromShipment() {
        shipment = null;
    }

    public Batch getBatch() {
        return batch;
    }

    public int getQuantity() {
        return quantity;
    }
}
