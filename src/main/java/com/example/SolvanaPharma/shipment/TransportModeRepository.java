package com.example.SolvanaPharma.shipment;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface TransportModeRepository extends JpaRepository<TransportMode, Integer> {
    @Query("""
            select e from TransportMode e
            where (:type is null or e.type = :type)
            order by e.id
            """)
    Slice<TransportMode> search(TransportType type, Pageable pageable);
}
