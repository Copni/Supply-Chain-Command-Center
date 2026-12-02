package com.example.SolvanaPharma.stock;

import com.example.SolvanaPharma.product.Product;
import com.example.SolvanaPharma.site.Site;
import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "stock")
public class Stock {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_stock")
    private Integer idStock;

    @Column(nullable = false)
    private Integer quantity = 0;

    private Integer threshold;

    @Column(name = "last_update")
    private LocalDateTime lastUpdate;

    // Site 1 -- holds -- * Stock
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_site", nullable = false)
    private Site site;

    // Stock * -- concerns -- 1 Product
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_product", nullable = false)
    private Product product;

    public Stock() {
    }

    public Stock(Integer quantity, Integer threshold, Site site, Product product) {
        this.quantity = quantity;
        this.threshold = threshold;
        this.site = site;
        this.product = product;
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
        return product;
    }

    public void setProduct(Product product) {
        this.product = product;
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
