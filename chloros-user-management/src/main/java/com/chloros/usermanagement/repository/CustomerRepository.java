package com.chloros.usermanagement.repository;

import com.chloros.usermanagement.model.Customer;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomerRepository extends JpaRepository<Customer, Long> {
    Optional<Customer> findByEmail(String email);

    boolean existsByEmail(String email);

    List<Customer> findAllByOrderByNameAsc();

    Optional<Customer> findByEmailIgnoreCase(String email);
}
