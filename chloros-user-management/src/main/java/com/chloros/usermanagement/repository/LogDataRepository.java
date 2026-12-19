package com.chloros.usermanagement.repository;

import com.chloros.usermanagement.model.LogData;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LogDataRepository extends JpaRepository<LogData, Long> {
    Page<LogData> findByFolderIdOrderByDateDesc(Long folderId, Pageable pageable);

    List<LogData> findByFolderIdOrderByDateDesc(Long folderId);

    List<LogData> findByFolderIdAndDate(Long folderId, String date);

    List<LogData> findByFolderId(Long folderId);

    @Modifying
    @Query("delete from LogData l where l.folderId = :folderId")
    int deleteByFolderId(@Param("folderId") Long folderId);

    @Modifying
    @Query("delete from LogData l where l.folderId = :folderId and l.date like concat(:day, '%')")
    int deleteByFolderIdAndDateStartingWith(@Param("folderId") Long folderId, @Param("day") String day);

    @Modifying
    @Query("delete from LogData l where l.importBatch = :batch")
    int deleteByImportBatch(@Param("batch") String batch);
}
