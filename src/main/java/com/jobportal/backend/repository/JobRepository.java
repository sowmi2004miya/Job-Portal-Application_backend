package com.jobportal.backend.repository;

import com.jobportal.backend.entity.Job;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Repository
public interface JobRepository extends JpaRepository<Job, Long> {
    
    Page<Job> findByStatus(String status, Pageable pageable);
    
    Page<Job> findByPostedById(Long recruiterId, Pageable pageable);
    
    List<Job> findByPostedById(Long recruiterId);

    @Query("SELECT j FROM Job j WHERE j.status = :status AND " +
           "(:title IS NULL OR LOWER(j.title) LIKE LOWER(CONCAT('%', :title, '%'))) AND " +
           "(:location IS NULL OR LOWER(j.location) LIKE LOWER(CONCAT('%', :location, '%'))) AND " +
           "(:category IS NULL OR LOWER(j.category) LIKE LOWER(CONCAT('%', :category, '%'))) AND " +
           "(:jobType IS NULL OR LOWER(j.jobType) = LOWER(:jobType))")
    Page<Job> searchJobs(@Param("status") String status,
                         @Param("title") String title,
                         @Param("location") String location,
                         @Param("category") String category,
                         @Param("jobType") String jobType,
                         Pageable pageable);

    @Transactional
    @Modifying
    @Query("DELETE FROM Job j WHERE j.postedBy.id = :recruiterId")
    void deleteByPostedById(@Param("recruiterId") Long recruiterId);
}
