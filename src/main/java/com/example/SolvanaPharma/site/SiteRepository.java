package com.example.SolvanaPharma.site;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface SiteRepository extends JpaRepository<Site, Integer> {
    List<Site> findByRegion_IdOrderByIdSite(Integer regionId);

    @Query("""
            select e from Site e
            where (lower(e.name) like lower(concat('%', :q, '%')))
                and (:regionId is null or e.region.id = :regionId)
            order by e.idSite
            """)
    Slice<Site> search(String q, Integer regionId, Pageable pageable);
}
