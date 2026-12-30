package com.example.SolvanaPharma.stock;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface StockRepository extends JpaRepository<Stock, Integer> {
    @Query("""
            select e from Stock e
            where (:siteId is null or e.site.idSite = :siteId)
                and (:batchId is null or e.batch.idBatch = :batchId)
            order by e.idStock
            """)
    Slice<Stock> search(Integer siteId, Integer batchId, Pageable pageable);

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

    // Locks the row until the end of the transaction (SELECT ... FOR UPDATE):
    // two simultaneous movements on the same line are processed one after the other.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Stock s where s.idStock = :stockId")
    Optional<Stock> findForUpdate(@Param("stockId") Integer stockId);

    boolean existsBySite_IdSiteAndBatch_IdBatch(Integer siteId, Integer batchId);
}
