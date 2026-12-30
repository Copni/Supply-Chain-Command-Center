package com.example.SolvanaPharma.supplier;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface SupplierRepository extends JpaRepository<Supplier, Integer> {
    @Query("""
            select e from Supplier e
            where (lower(e.name) like lower(concat('%', :q, '%'))
                    or lower(e.codeOff) like lower(concat('%', :q, '%')))
            order by e.idSupplier
            """)
    Slice<Supplier> search(String q, Pageable pageable);
}
