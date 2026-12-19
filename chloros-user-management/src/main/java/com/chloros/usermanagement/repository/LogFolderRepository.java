package com.chloros.usermanagement.repository;

import com.chloros.usermanagement.model.LogFolder;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LogFolderRepository extends JpaRepository<LogFolder, Long> {
    List<LogFolder> findAllByOrderByCreatedAtDesc();
}
