package com.chloros.usermanagement.repository;

import com.chloros.usermanagement.model.DispatchStatus;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DispatchStatusRepository extends JpaRepository<DispatchStatus, Long> {
    long countByStatus(String status);

    Page<DispatchStatus> findByFolderIdOrderByDispatchDateDesc(Long folderId, Pageable pageable);

    Page<DispatchStatus> findByFolderIdAndStatusOrderByDispatchDateDesc(Long folderId, String status, Pageable pageable);

    Page<DispatchStatus> findAllByOrderByDispatchDateDesc(Pageable pageable);

    Page<DispatchStatus> findByStatusOrderByDispatchDateDesc(String status, Pageable pageable);

    List<DispatchStatus> findByFolderId(Long folderId);

    @Modifying
    @Query("delete from DispatchStatus d where d.folder.id = :folderId")
    int deleteByFolderId(@Param("folderId") Long folderId);

    @Modifying
    @Query("delete from DispatchStatus d where d.folder.id = :folderId and d.dispatchDate >= :start and d.dispatchDate < :end")
    int deleteByFolderIdAndDispatchDateBetween(
            @Param("folderId") Long folderId, @Param("start") Instant start, @Param("end") Instant end);
}
