package com.chloros.usermanagement.repository;

import com.chloros.usermanagement.model.Invoice;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {
    List<Invoice> findByCustomerIdOrderByCreatedAtDesc(Long customerId);

    List<Invoice> findByCustomerEmailIgnoreCaseOrderByCreatedAtDesc(String email);

    @Query("select i from Invoice i where lower(trim(i.status)) = lower(:status) order by i.createdAt desc")
    List<Invoice> findByNormalizedStatus(@Param("status") String status);

    @Query("select count(i) from Invoice i where lower(trim(i.status)) = lower(:status)")
    long countByNormalizedStatus(@Param("status") String status);

    long countByCustomerId(Long customerId);

    long countByCustomerEmailIgnoreCase(String email);

    long countByCreatedAtBetween(Instant start, Instant end);
}
