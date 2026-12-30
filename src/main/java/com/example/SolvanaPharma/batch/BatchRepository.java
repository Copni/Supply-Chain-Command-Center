package com.example.SolvanaPharma.batch;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface BatchRepository extends JpaRepository<Batch, Integer> {
    boolean existsByNameAndIdBatchNot(String name, Integer id);

    @Query("""
            select b from Batch b join fetch b.product
            where (:productId is null or b.product.idProduct = :productId)
              and (:status is null or b.status = :status)
              and lower(b.name) like lower(concat('%', :number, '%'))
            order by b.idBatch
            """)
    List<Batch> matching(Integer productId, BatchStatus status, String number);

    @Query("""
            select e from Batch e
            where (lower(e.name) like lower(concat('%', :q, '%'))
                    or lower(e.offCode) like lower(concat('%', :q, '%')))
                and (:productId is null or e.product.idProduct = :productId)
                and (:status is null or e.status = :status)
            order by e.idBatch
            """)
    Slice<Batch> search(String q, Integer productId, BatchStatus status, Pageable pageable);
}
