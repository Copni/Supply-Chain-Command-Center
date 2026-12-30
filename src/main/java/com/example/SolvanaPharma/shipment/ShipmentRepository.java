package com.example.SolvanaPharma.shipment;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;

public interface ShipmentRepository extends JpaRepository<Shipment, Integer> {
    @Query("""
            select e from Shipment e
            where (lower(e.numberShip) like lower(concat('%', :q, '%')))
                and (:status is null or e.status = :status)
            order by e.id
            """)
    Slice<Shipment> search(String q, ShipmentStatus status, Pageable pageable);

    // The "_" goes through the relation: destination.idSite
    @EntityGraph(attributePaths = {"order", "origin", "destination", "transportMode", "lines"})
    List<Shipment> findByDestination_IdSiteAndStatusInOrderByEstimatedArrivalAsc(
            Integer siteId, Collection<ShipmentStatus> statuses);
}
