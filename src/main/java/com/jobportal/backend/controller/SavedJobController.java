package com.jobportal.backend.controller;

import com.jobportal.backend.dto.JobResponse;
import com.jobportal.backend.dto.MessageResponse;
import com.jobportal.backend.entity.Job;
import com.jobportal.backend.entity.SavedJob;
import com.jobportal.backend.entity.User;
import com.jobportal.backend.exception.ResourceNotFoundException;
import com.jobportal.backend.repository.JobRepository;
import com.jobportal.backend.repository.SavedJobRepository;
import com.jobportal.backend.repository.UserRepository;
import com.jobportal.backend.security.services.UserDetailsImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

@CrossOrigin(origins = "*", maxAge = 3600)
@RestController
@RequestMapping("/api/candidate/saved-jobs")
public class SavedJobController {

    @Autowired
    private SavedJobRepository savedJobRepository;

    @Autowired
    private JobRepository jobRepository;

    @Autowired
    private UserRepository userRepository;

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

    // Save a job
    @PostMapping("/save")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ResponseEntity<?> saveJob(@RequestParam("jobId") Long jobId) {
        UserDetailsImpl userDetails = (UserDetailsImpl) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        User candidate = userRepository.findById(userDetails.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Candidate user not found"));

        Job job = jobRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found with id: " + jobId));

        if (savedJobRepository.existsByCandidateIdAndJobId(candidate.getId(), jobId)) {
            return ResponseEntity.badRequest().body(new MessageResponse("Error: Job is already saved!"));
        }

        SavedJob savedJob = new SavedJob(candidate, job);
        savedJobRepository.save(savedJob);

        return ResponseEntity.ok(new MessageResponse("Job saved successfully!"));
    }

    // Unsave a job
    @DeleteMapping("/unsave")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ResponseEntity<?> unsaveJob(@RequestParam("jobId") Long jobId) {
        UserDetailsImpl userDetails = (UserDetailsImpl) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        
        if (!savedJobRepository.existsByCandidateIdAndJobId(userDetails.getId(), jobId)) {
            return ResponseEntity.badRequest().body(new MessageResponse("Error: Job is not saved!"));
        }

        savedJobRepository.deleteByCandidateIdAndJobId(userDetails.getId(), jobId);
        return ResponseEntity.ok(new MessageResponse("Job unsaved successfully!"));
    }

    // Get list of saved jobs
    @GetMapping
    @PreAuthorize("hasRole('CANDIDATE')")
    public ResponseEntity<Page<JobResponse>> getSavedJobs(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        UserDetailsImpl userDetails = (UserDetailsImpl) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        Pageable pageable = PageRequest.of(page, size, Sort.by("savedDate").descending());

        Page<SavedJob> savedJobs = savedJobRepository.findByCandidateId(userDetails.getId(), pageable);
        
        // Map the page of SavedJob to JobResponse directly
        Page<JobResponse> responses = savedJobs.map(sj -> this.mapToJobResponse(sj.getJob()));

        return ResponseEntity.ok(responses);
    }
}
