package com.example.SolvanaPharma.Supplier;

import jakarta.persistence.*;

@Entity
@Table(name = "supplier")
public class Supplier {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_supplier")
    private Integer idSupplier;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(name = "code_off", length = 30)
    private String codeOff;

    @Column(length = 50)
    private String country;

    public Supplier() {
    }

    public Supplier(String name, String codeOff, String country) {
        this.name = name;
        this.codeOff = codeOff;
        this.country = country;
    }

    public Integer getIdSupplier() {
        return idSupplier;
    }

    public void setIdSupplier(Integer idSupplier) {
        this.idSupplier = idSupplier;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getCodeOff() {
        return codeOff;
    }

    public void setCodeOff(String codeOff) {
        this.codeOff = codeOff;
    }

    public String getCountry() {
        return country;
    }

    public void setCountry(String country) {
        this.country = country;
    }

    @Override
    public String toString() {
        return "Supplier{" +
                "idSupplier=" + idSupplier +
                ", name='" + name + '\'' +
                ", codeOff='" + codeOff + '\'' +
                ", country='" + country + '\'' +
                '}';
    }
}
