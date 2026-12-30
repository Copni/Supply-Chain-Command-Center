package com.example.SolvanaPharma.shipment;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface ShipmentRepository extends JpaRepository<Shipment, Integer> {
    // The "_" goes through the relation: destination.idSite
    @EntityGraph(attributePaths = {"order", "origin", "destination", "transportMode", "lines"})
    List<Shipment> findByDestination_IdSiteAndStatusInOrderByEstimatedArrivalAsc(
            Integer siteId, Collection<ShipmentStatus> statuses);
}
