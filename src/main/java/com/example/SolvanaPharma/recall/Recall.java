package com.example.SolvanaPharma.recall;

import com.example.SolvanaPharma.alert.Alert;
import com.example.SolvanaPharma.inventory.Batch;
import com.example.SolvanaPharma.user.User;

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

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

@Entity
@Table(name = "recalls")
public class Recall {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    private LocalDateTime date;

    @Column(length = 500)
    private String reason;

    @Enumerated(EnumType.STRING)
    private RecallStatus status;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "batch_id", nullable = false)
    private Batch batch;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "triggered_by_id", nullable = false)
    private User triggeredBy;

    @OneToMany(mappedBy = "recall", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Alert> alerts = new ArrayList<>();

    public Recall() {
    }

    public Integer getId() {
        return id;
    }

    public LocalDateTime getDate() {
        return date;
    }

    public void setDate(LocalDateTime date) {
        this.date = date;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public RecallStatus getStatus() {
        return status;
    }

    public void setStatus(RecallStatus status) {
        this.status = status;
    }

    public Batch getBatch() {
        return batch;
    }

    public void setBatch(Batch batch) {
        this.batch = batch;
    }

    public User getTriggeredBy() {
        return triggeredBy;
    }

    public void setTriggeredBy(User triggeredBy) {
        this.triggeredBy = triggeredBy;
    }

    public List<Alert> getAlerts() {
        return Collections.unmodifiableList(alerts);
    }

    public void addAlert(Alert alert) {
        Objects.requireNonNull(alert, "alert");
        if (alert.getRecall() != null && alert.getRecall() != this) {
            throw new IllegalArgumentException("Alert already belongs to another recall");
        }
        if (!alerts.contains(alert)) {
            alerts.add(alert);
            alert.setRecall(this);
        }
    }

    public void removeAlert(Alert alert) {
        if (alerts.remove(alert)) {
            alert.setRecall(null);
        }
    }
}
