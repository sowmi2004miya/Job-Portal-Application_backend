package com.jobportal.backend.repository;

import com.jobportal.backend.entity.SavedJob;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Repository
public interface SavedJobRepository extends JpaRepository<SavedJob, Long> {
    
    Page<SavedJob> findByCandidateId(Long candidateId, Pageable pageable);
    
    Boolean existsByCandidateIdAndJobId(Long candidateId, Long jobId);
    
    Optional<SavedJob> findByCandidateIdAndJobId(Long candidateId, Long jobId);
    
    @Transactional
    void deleteByCandidateIdAndJobId(Long candidateId, Long jobId);

    @Transactional
    @Modifying
    @Query("DELETE FROM SavedJob sj WHERE sj.job.id = :jobId")
    void deleteByJobId(@Param("jobId") Long jobId);
}
