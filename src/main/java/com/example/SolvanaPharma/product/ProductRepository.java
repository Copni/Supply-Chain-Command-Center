package com.example.SolvanaPharma.product;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ProductRepository extends JpaRepository<Product, Integer> {
    @Query("""
            select e from Product e
            where (lower(e.name) like lower(concat('%', :q, '%'))
                    or lower(e.offCode) like lower(concat('%', :q, '%')))
            order by e.idProduct
            """)
    Slice<Product> search(String q, Pageable pageable);
}
