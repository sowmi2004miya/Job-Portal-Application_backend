package com.jobportal.backend.controller;

import com.jobportal.backend.dto.JobResponse;
import com.jobportal.backend.dto.MessageResponse;
import com.jobportal.backend.entity.Job;
import com.jobportal.backend.entity.Role;
import com.jobportal.backend.entity.User;
import com.jobportal.backend.exception.ResourceNotFoundException;
import com.jobportal.backend.repository.JobApplicationRepository;
import com.jobportal.backend.repository.JobRepository;
import com.jobportal.backend.repository.SavedJobRepository;
import com.jobportal.backend.repository.UserRepository;
import com.jobportal.backend.service.EmailService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@CrossOrigin(origins = "*", maxAge = 3600)
@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JobRepository jobRepository;

    @Autowired
    private JobApplicationRepository applicationRepository;

    @Autowired
    private SavedJobRepository savedJobRepository;

    @Autowired
    private EmailService emailService;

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

    // View recruiters pending approval
    @GetMapping("/recruiters/pending")
    public ResponseEntity<List<User>> getPendingRecruiters() {
        List<User> pendingRecruiters = userRepository.findByRoleAndIsApproved(Role.RECRUITER, false);
        return ResponseEntity.ok(pendingRecruiters);
    }

    // View recruiters already approved (Active)
    @GetMapping("/recruiters/approved")
    public ResponseEntity<List<User>> getApprovedRecruiters() {
        List<User> approvedRecruiters = userRepository.findByRoleAndIsApproved(Role.RECRUITER, true);
        return ResponseEntity.ok(approvedRecruiters);
    }

    // Approve a recruiter
    @PutMapping("/recruiters/{id}/approve")
    public ResponseEntity<?> approveRecruiter(@PathVariable Long id) {
        User recruiter = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Recruiter not found with id: " + id));

        if (recruiter.getRole() != Role.RECRUITER) {
            return ResponseEntity.badRequest().body(new MessageResponse("Error: User is not a Recruiter"));
        }

        if (recruiter.getIsApproved()) {
            return ResponseEntity.badRequest().body(new MessageResponse("Error: Recruiter is already approved"));
        }

        recruiter.setIsApproved(true);
        userRepository.save(recruiter);

        // Notify recruiter via email
        String subject = "Account Approved: Welcome to Job Portal";
        String body = "Hello " + recruiter.getFirstName() + " " + recruiter.getLastName() + ",\n\n" +
                "Your Recruiter account for '" + recruiter.getCompanyName() + "' has been approved by the Admin.\n\n" +
                "You can now log in, post jobs, and start tracking candidate applications.\n\n" +
                "Best regards,\nJob Portal Admin";
        emailService.sendEmail(recruiter.getEmail(), subject, body);

        return ResponseEntity.ok(new MessageResponse("Recruiter account approved successfully!"));
    }

    // Remove a recruiter (and cascade delete jobs, applications, saved jobs)
    @DeleteMapping("/recruiters/{id}")
    @Transactional
    public ResponseEntity<?> deleteRecruiter(@PathVariable Long id) {
        User recruiter = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Recruiter not found with id: " + id));

        if (recruiter.getRole() != Role.RECRUITER) {
            return ResponseEntity.badRequest().body(new MessageResponse("Error: User is not a Recruiter"));
        }

        // 1. Fetch all jobs posted by this recruiter
        List<Job> jobs = jobRepository.findByPostedById(recruiter.getId());

        // 2. Cascade delete dependent entries for each job to satisfy FK constraints in Oracle
        for (Job job : jobs) {
            applicationRepository.deleteByJobId(job.getId());
            savedJobRepository.deleteByJobId(job.getId());
        }

        // 3. Delete jobs posted by this recruiter
        jobRepository.deleteByPostedById(recruiter.getId());

        // 4. Delete the recruiter user account
        userRepository.delete(recruiter);

        // Notify recruiter account deletion via email simulation
        String subject = "Account Deleted: Job Portal";
        String body = "Hello " + recruiter.getFirstName() + ",\n\n" +
                "We inform you that your recruiter account has been removed from the platform by the Admin.\n\n" +
                "All associated job postings and applications have been cleaned up.\n\n" +
                "Best regards,\nJob Portal Admin";
        emailService.sendEmail(recruiter.getEmail(), subject, body);

        return ResponseEntity.ok(new MessageResponse("Recruiter and all associated postings removed successfully!"));
    }

    // View jobs pending approval
    @GetMapping("/jobs/pending")
    public ResponseEntity<Page<JobResponse>> getPendingJobs(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        
        Pageable pageable = PageRequest.of(page, size, Sort.by("postedDate").descending());
        Page<Job> pendingJobs = jobRepository.searchJobs("PENDING", null, null, null, null, pageable);
        Page<JobResponse> responses = pendingJobs.map(this::mapToJobResponse);

        return ResponseEntity.ok(responses);
    }

    // Approve a job posting
    @PutMapping("/jobs/{id}/approve")
    public ResponseEntity<?> approveJob(@PathVariable Long id) {
        Job job = jobRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Job posting not found with id: " + id));

        if (!job.getStatus().equals("PENDING")) {
            return ResponseEntity.badRequest().body(new MessageResponse("Error: Job is not in PENDING state"));
        }

        job.setStatus("APPROVED");
        jobRepository.save(job);

        // Notify Recruiter via email
        User recruiter = job.getPostedBy();
        String subject = "Job Posting Approved: " + job.getTitle();
        String body = "Hello " + recruiter.getFirstName() + ",\n\n" +
                "Your job posting for '" + job.getTitle() + "' has been approved by the Admin and is now live on the platform.\n\n" +
                "Candidates can now view and apply for this job.\n\n" +
                "Best regards,\nJob Portal Admin";
        emailService.sendEmail(recruiter.getEmail(), subject, body);

        return ResponseEntity.ok(new MessageResponse("Job posting approved successfully!"));
    }

    // Reject a job posting
    @PutMapping("/jobs/{id}/reject")
    public ResponseEntity<?> rejectJob(@PathVariable Long id) {
        Job job = jobRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Job posting not found with id: " + id));

        if (!job.getStatus().equals("PENDING")) {
            return ResponseEntity.badRequest().body(new MessageResponse("Error: Job is not in PENDING state"));
        }

        job.setStatus("REJECTED");
        jobRepository.save(job);

        // Notify Recruiter via email
        User recruiter = job.getPostedBy();
        String subject = "Job Posting Rejected: " + job.getTitle();
        String body = "Hello " + recruiter.getFirstName() + ",\n\n" +
                "We regret to inform you that your job posting for '" + job.getTitle() + "' has been rejected by the Admin.\n\n" +
                "Please review the posting guidelines or contact support for clarification.\n\n" +
                "Best regards,\nJob Portal Admin";
        emailService.sendEmail(recruiter.getEmail(), subject, body);

        return ResponseEntity.ok(new MessageResponse("Job posting rejected. Recruiter has been notified."));
    }
}
