package com.chloros.usermanagement.repository;

import com.chloros.usermanagement.model.Requirement;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RequirementRepository extends JpaRepository<Requirement, Long> {
    List<Requirement> findAllByOrderByCreatedAtDesc();
}
