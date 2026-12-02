package com.example.SolvanaPharma.site;

import jakarta.persistence.*;

@Entity
@Table(name = "site")
@Inheritance(strategy = InheritanceType.JOINED)
public abstract class Site {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_site")
    private Integer idSite;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(length = 255)
    private String address;

    @Column(name = "post_code", length = 10)
    private String postCode;

    @Column(length = 50)
    private String country;

    @Column(nullable = false)
    private Boolean active = true;

    protected Site() {
    }

    protected Site(String name, String address, String postCode, String country, Boolean active) {
        this.name = name;
        this.address = address;
        this.postCode = postCode;
        this.country = country;
        this.active = active;
    }

    public Integer getIdSite() {
        return idSite;
    }

    public void setIdSite(Integer idSite) {
        this.idSite = idSite;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getPostCode() {
        return postCode;
    }

    public void setPostCode(String postCode) {
        this.postCode = postCode;
    }

    public String getCountry() {
        return country;
    }

    public void setCountry(String country) {
        this.country = country;
    }

    public Boolean getActive() {
        return active;
    }

    public void setActive(Boolean active) {
        this.active = active;
    }

    @Override
    public String toString() {
        return getClass().getSimpleName() + "{" +
                "idSite=" + idSite +
                ", name='" + name + '\'' +
                ", address='" + address + '\'' +
                ", postCode='" + postCode + '\'' +
                ", country='" + country + '\'' +
                ", active=" + active +
                '}';
    }
}
