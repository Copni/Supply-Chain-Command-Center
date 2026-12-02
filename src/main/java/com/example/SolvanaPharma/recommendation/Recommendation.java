package com.example.SolvanaPharma.recommendation;

import com.example.SolvanaPharma.shipment.Shipment;
import com.example.SolvanaPharma.shipment.TransportMode;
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

import java.math.BigDecimal;

@Entity
@Table(name = "recommendations")
public class Recommendation {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(precision = 19, scale = 2)
    private BigDecimal estimatedCost;

    private Integer estimatedDelay;

    private Boolean coldChainOK;

    @Enumerated(EnumType.STRING)
    private RecoStatus status;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "shipment_id", nullable = false)
    private Shipment shipment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "suggested_transport_mode_id", nullable = false)
    private TransportMode suggestedTransportMode;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewer_id")
    private User reviewer;

    public Recommendation() {
    }

    public Integer getId() {
        return id;
    }

    public BigDecimal getEstimatedCost() {
        return estimatedCost;
    }

    public void setEstimatedCost(BigDecimal estimatedCost) {
        this.estimatedCost = estimatedCost;
    }

    public Integer getEstimatedDelay() {
        return estimatedDelay;
    }

    public void setEstimatedDelay(Integer estimatedDelay) {
        this.estimatedDelay = estimatedDelay;
    }

    public Boolean getColdChainOK() {
        return coldChainOK;
    }

    public void setColdChainOK(Boolean coldChainOK) {
        this.coldChainOK = coldChainOK;
    }

    public RecoStatus getStatus() {
        return status;
    }

    public void setStatus(RecoStatus status) {
        this.status = status;
    }

    public Shipment getShipment() {
        return shipment;
    }

    public void setShipment(Shipment shipment) {
        this.shipment = shipment;
    }

    public TransportMode getSuggestedTransportMode() {
        return suggestedTransportMode;
    }

    public void setSuggestedTransportMode(TransportMode suggestedTransportMode) {
        this.suggestedTransportMode = suggestedTransportMode;
    }

    public User getReviewer() {
        return reviewer;
    }

    public void setReviewer(User reviewer) {
        this.reviewer = reviewer;
    }
}
