package com.jobportal.backend.controller;

import com.jobportal.backend.dto.JobRequest;
import com.jobportal.backend.dto.JobResponse;
import com.jobportal.backend.dto.MessageResponse;
import com.jobportal.backend.entity.Job;
import com.jobportal.backend.entity.User;
import com.jobportal.backend.exception.ResourceNotFoundException;
import com.jobportal.backend.repository.JobRepository;
import com.jobportal.backend.repository.UserRepository;
import com.jobportal.backend.security.services.UserDetailsImpl;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

@CrossOrigin(origins = "*", maxAge = 3600)
@RestController
@RequestMapping("/api")
public class JobController {

    @Autowired
    private JobRepository jobRepository;

    @Autowired
    private UserRepository userRepository;

    // Helper mapper to avoid JPA circular reference issue
    private JobResponse mapToJobResponse(Job job) {
        return new JobResponse(
                job.getId(),
                job.getTitle(),
                job.getDescription(),
                job.getRequirements(),
                job.getLocation(),
                job.getSalary(),
                job.getJobType(),
                job.getCategory(),
                job.getStatus(),
                job.getPostedBy().getUsername(),
                job.getPostedBy().getCompanyName(),
                job.getPostedDate()
        );
    }

    // Public API: Search and list approved jobs with pagination
    @GetMapping("/jobs/search")
    public ResponseEntity<Page<JobResponse>> searchJobs(
            @RequestParam(required = false) String title,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String jobType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "postedDate") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir) {

        Sort sort = sortDir.equalsIgnoreCase("asc") ? Sort.by(sortBy).ascending() : Sort.by(sortBy).descending();
        Pageable pageable = PageRequest.of(page, size, sort);

        // Normalize blank query fields to null for repository query mapping
        String titleParam = (title != null && !title.trim().isEmpty()) ? title.trim() : null;
        String locationParam = (location != null && !location.trim().isEmpty()) ? location.trim() : null;
        String categoryParam = (category != null && !category.trim().isEmpty()) ? category.trim() : null;
        String jobTypeParam = (jobType != null && !jobType.trim().isEmpty()) ? jobType.trim() : null;

        Page<Job> jobs = jobRepository.searchJobs("APPROVED", titleParam, locationParam, categoryParam, jobTypeParam, pageable);
        Page<JobResponse> jobResponses = jobs.map(this::mapToJobResponse);

        return ResponseEntity.ok(jobResponses);
    }

    // Public API: Get single job details
    @GetMapping("/jobs/details/{id}")
    public ResponseEntity<JobResponse> getJobDetails(@PathVariable Long id) {
        Job job = jobRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found with id: " + id));
        return ResponseEntity.ok(mapToJobResponse(job));
    }

    // Recruiter API: Post a job
    @PostMapping("/recruiter/jobs/post")
    @PreAuthorize("hasRole('RECRUITER')")
    public ResponseEntity<?> postJob(@Valid @RequestBody JobRequest jobRequest) {
        UserDetailsImpl userDetails = (UserDetailsImpl) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        User recruiter = userRepository.findById(userDetails.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Recruiter user not found"));

        if (!recruiter.getIsApproved()) {
            return ResponseEntity.badRequest().body(new MessageResponse("Error: Your recruiter account is not approved by admin yet!"));
        }

        Job job = new Job(
                jobRequest.getTitle(),
                jobRequest.getDescription(),
                jobRequest.getRequirements(),
                jobRequest.getLocation(),
                jobRequest.getSalary(),
                jobRequest.getJobType().toUpperCase(),
                jobRequest.getCategory(),
                "PENDING", // Job requires admin approval to appear in search
                recruiter
        );

        jobRepository.save(job);
        return ResponseEntity.ok(new MessageResponse("Job posted successfully! Pending admin approval."));
    }

    // Recruiter API: Get recruiter's own jobs
    @GetMapping("/recruiter/jobs/my")
    @PreAuthorize("hasRole('RECRUITER')")
    public ResponseEntity<Page<JobResponse>> getMyJobs(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        
        UserDetailsImpl userDetails = (UserDetailsImpl) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        Pageable pageable = PageRequest.of(page, size, Sort.by("postedDate").descending());

        Page<Job> jobs = jobRepository.findByPostedById(userDetails.getId(), pageable);
        Page<JobResponse> responses = jobs.map(this::mapToJobResponse);

        return ResponseEntity.ok(responses);
    }
}
