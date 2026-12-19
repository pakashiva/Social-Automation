package com.chloros.usermanagement.repository;

import com.chloros.usermanagement.model.TrainingSession;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TrainingSessionRepository extends JpaRepository<TrainingSession, Long> {
    List<TrainingSession> findAllByOrderByDateDesc();
}
