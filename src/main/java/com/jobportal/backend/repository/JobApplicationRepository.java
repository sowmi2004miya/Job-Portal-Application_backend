package com.jobportal.backend.repository;

import com.jobportal.backend.entity.JobApplication;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public interface JobApplicationRepository extends JpaRepository<JobApplication, Long> {
    
    Page<JobApplication> findByCandidateId(Long candidateId, Pageable pageable);
    
    Page<JobApplication> findByJobPostedById(Long recruiterId, Pageable pageable);
    
    Page<JobApplication> findByJobId(Long jobId, Pageable pageable);
    
    Boolean existsByJobIdAndCandidateId(Long jobId, Long candidateId);

    @Transactional
    @Modifying
    @Query("DELETE FROM JobApplication ja WHERE ja.job.id = :jobId")
    void deleteByJobId(@Param("jobId") Long jobId);
}
