package com.example.SolvanaPharma.stock;

import com.example.SolvanaPharma.batch.Batch;
import com.example.SolvanaPharma.product.Product;
import com.example.SolvanaPharma.site.Site;
import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "stock", uniqueConstraints = @UniqueConstraint(
        name = "uk_stock_site_batch", columnNames = {"id_site", "batch_id"}))
public class Stock {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_stock")
    private Integer idStock;

    @Column(nullable = false)
    private Integer quantity = 0;

    @Column(name = "reserved_quantity", nullable = false)
    private Integer reservedQuantity = 0;

    private Integer threshold;

    @Column(name = "last_update")
    private LocalDateTime lastUpdate;

    // Site 1 -- holds -- * Stock
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_site", nullable = false)
    private Site site;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "batch_id", nullable = false)
    private Batch batch;

    public Stock() {
    }

    public Stock(Integer quantity, Integer threshold, Site site, Batch batch) {
        this.quantity = quantity;
        this.threshold = threshold;
        this.site = site;
        this.batch = batch;
    }

    @PrePersist
    @PreUpdate
    protected void onSave() {
        lastUpdate = LocalDateTime.now();
    }

    public Integer getIdStock() {
        return idStock;
    }

    public void setIdStock(Integer idStock) {
        this.idStock = idStock;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public void setQuantity(Integer quantity) {
        this.quantity = quantity;
    }

    public Integer getReservedQuantity() {
        return reservedQuantity;
    }

    public void setReservedQuantity(Integer reservedQuantity) {
        this.reservedQuantity = reservedQuantity;
    }

    public Integer getThreshold() {
        return threshold;
    }

    public void setThreshold(Integer threshold) {
        this.threshold = threshold;
    }

    public LocalDateTime getLastUpdate() {
        return lastUpdate;
    }

    public void setLastUpdate(LocalDateTime lastUpdate) {
        this.lastUpdate = lastUpdate;
    }

    public Site getSite() {
        return site;
    }

    public void setSite(Site site) {
        this.site = site;
    }

    public Product getProduct() {
        return batch == null ? null : batch.getProduct();
    }

    public Batch getBatch() {
        return batch;
    }

    public void setBatch(Batch batch) {
        this.batch = batch;
    }

    @Override
    public String toString() {
        return "Stock{" +
                "idStock=" + idStock +
                ", quantity=" + quantity +
                ", threshold=" + threshold +
                ", lastUpdate=" + lastUpdate +
                '}';
    }
}
