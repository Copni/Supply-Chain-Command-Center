package com.example.SolvanaPharma.site;

import jakarta.persistence.*;

@Entity
@Table(name = "distribution_center")
@PrimaryKeyJoinColumn(name = "id_site")
public class DistributionCenter extends Site {

    private Integer capacity;

    @Column(name = "cold_storage", nullable = false)
    private Boolean coldStorage = false;

    public DistributionCenter() {
    }

    public DistributionCenter(String name, String address, String postCode, String country,
                              Boolean active, Integer capacity, Boolean coldStorage) {
        super(name, address, postCode, country, active);
        this.capacity = capacity;
        this.coldStorage = coldStorage;
    }

    public Integer getCapacity() {
        return capacity;
    }

    public void setCapacity(Integer capacity) {
        this.capacity = capacity;
    }

    public Boolean getColdStorage() {
        return coldStorage;
    }

    public void setColdStorage(Boolean coldStorage) {
        this.coldStorage = coldStorage;
    }
}
