package com.example.SolvanaPharma.site;

import jakarta.persistence.*;

@Entity
@Table(name = "client")
@PrimaryKeyJoinColumn(name = "id_site")
public class Client extends Site {

    @Enumerated(EnumType.STRING)
    @Column(name = "client_type", nullable = false, length = 20)
    private ClientType clientType;

    public Client() {
    }

    public Client(String name, String address, String postCode, String country,
                  Boolean active, ClientType clientType) {
        super(name, address, postCode, country, active);
        this.clientType = clientType;
    }

    public ClientType getClientType() {
        return clientType;
    }

    public void setClientType(ClientType clientType) {
        this.clientType = clientType;
    }
}
