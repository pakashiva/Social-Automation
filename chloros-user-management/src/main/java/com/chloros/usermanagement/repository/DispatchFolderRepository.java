package com.chloros.usermanagement.repository;

import com.chloros.usermanagement.model.DispatchFolder;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DispatchFolderRepository extends JpaRepository<DispatchFolder, Long> {
    List<DispatchFolder> findAllByOrderByCreatedAtDesc();
}
