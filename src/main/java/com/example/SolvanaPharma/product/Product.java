package com.example.SolvanaPharma.product;

import jakarta.persistence.*;

@Entity
@Table(name = "product")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_product")
    private Integer idProduct;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(name = "off_code", length = 20)
    private String offCode;

    @Column(name = "temperature_sensitive", nullable = false)
    private Boolean temperatureSensitive = false;

    public Product() {
    }

    public Product(String name, String offCode, Boolean temperatureSensitive) {
        this.name = name;
        this.offCode = offCode;
        this.temperatureSensitive = temperatureSensitive;
    }

    public Integer getIdProduct() {
        return idProduct;
    }

    public void setIdProduct(Integer idProduct) {
        this.idProduct = idProduct;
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

    public Boolean getTemperatureSensitive() {
        return temperatureSensitive;
    }

    public void setTemperatureSensitive(Boolean temperatureSensitive) {
        this.temperatureSensitive = temperatureSensitive;
    }

    @Override
    public String toString() {
        return "Product{" +
                "idProduct=" + idProduct +
                ", name='" + name + '\'' +
                ", offCode='" + offCode + '\'' +
                ", temperatureSensitive=" + temperatureSensitive +
                '}';
    }
}
