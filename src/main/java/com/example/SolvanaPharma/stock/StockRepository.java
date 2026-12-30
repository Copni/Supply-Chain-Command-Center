package com.example.SolvanaPharma.stock;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface StockRepository extends JpaRepository<Stock, Integer> {
    // JOIN FETCH loads the batch and its product in the same query as the stock.
    @Query("""
            select s from Stock s
            join fetch s.site
            join fetch s.batch b
            join fetch b.product
            where s.site.idSite = :siteId
            """)
    List<Stock> findBySiteWithBatchAndProduct(@Param("siteId") Integer siteId);

    @Query("""
            select s from Stock s
            join fetch s.site
            join fetch s.batch b
            join fetch b.product
            where s.idStock = :stockId
            """)
    Optional<Stock> findWithBatchAndProductById(@Param("stockId") Integer stockId);
}
