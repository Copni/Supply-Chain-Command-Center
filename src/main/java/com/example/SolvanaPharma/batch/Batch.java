package com.example.SolvanaPharma.batch;

import com.example.SolvanaPharma.product.Product;
import com.example.SolvanaPharma.stock.Stock;
import jakarta.persistence.*;

import java.time.LocalDate;

@Entity
@Table(name = "batch")
public class Batch {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_batch")
    private Integer idBatch;

    @Column(nullable = false, length = 50)
    private String name;

    @Column(name = "off_code", length = 30)
    private String offCode;

    @Column(name = "expiry_date")
    private LocalDate expiryDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BatchStatus status;

    // Product 1 -- owns -- * Batch
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_product", nullable = false)
    private Product product;

    // Stock 1 -- contains -- * Batch
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_stock", nullable = false)
    private Stock stock;

    public Batch() {
    }

    public Batch(String name, String offCode, LocalDate expiryDate, BatchStatus status,
                 Product product, Stock stock) {
        this.name = name;
        this.offCode = offCode;
        this.expiryDate = expiryDate;
        this.status = status;
        this.product = product;
        this.stock = stock;
    }

    @PrePersist
    protected void onCreate() {
        if (status == null) {
            status = BatchStatus.AVAILABLE;
        }
    }

    public Integer getIdBatch() {
        return idBatch;
    }

    public void setIdBatch(Integer idBatch) {
        this.idBatch = idBatch;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getOffCode() {
        return offCode;
    }

    public void setOffCode(String offCode) {
        this.offCode = offCode;
    }

    public LocalDate getExpiryDate() {
        return expiryDate;
    }

    public void setExpiryDate(LocalDate expiryDate) {
        this.expiryDate = expiryDate;
    }

    public BatchStatus getStatus() {
        return status;
    }

    public void setStatus(BatchStatus status) {
        this.status = status;
    }

    public Product getProduct() {
        return product;
    }

    public void setProduct(Product product) {
        this.product = product;
    }

    public Stock getStock() {
        return stock;
    }

    public void setStock(Stock stock) {
        this.stock = stock;
    }

    @Override
    public String toString() {
        return "Batch{" +
                "idBatch=" + idBatch +
                ", name='" + name + '\'' +
                ", offCode='" + offCode + '\'' +
                ", expiryDate=" + expiryDate +
                ", status=" + status +
                '}';
    }
}
