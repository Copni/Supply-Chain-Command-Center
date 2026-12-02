package com.example.SolvanaPharma.shipment;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "transport_modes")
public class TransportMode {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Enumerated(EnumType.STRING)
    private TransportType type;

    private Boolean coldChain;

    public TransportMode() {
    }

    public Integer getId() {
        return id;
    }

    public TransportType getType() {
        return type;
    }

    public void setType(TransportType type) {
        this.type = type;
    }

    public Boolean getColdChain() {
        return coldChain;
    }

    public void setColdChain(Boolean coldChain) {
        this.coldChain = coldChain;
    }
}
