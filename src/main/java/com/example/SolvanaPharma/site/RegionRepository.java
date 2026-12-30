package com.example.SolvanaPharma.site;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface RegionRepository extends JpaRepository<Region, Integer> {
    @Query("""
            select e from Region e
            where (lower(e.name) like lower(concat('%', :q, '%')))
            order by e.id
            """)
    Slice<Region> search(String q, Pageable pageable);
}
