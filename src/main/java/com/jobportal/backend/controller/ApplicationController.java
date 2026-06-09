package com.jobportal.backend.controller;

import com.jobportal.backend.dto.JobApplicationResponse;
import com.jobportal.backend.dto.MessageResponse;
import com.jobportal.backend.entity.Job;
import com.jobportal.backend.entity.JobApplication;
import com.jobportal.backend.entity.User;
import com.jobportal.backend.exception.BadRequestException;
import com.jobportal.backend.exception.ResourceNotFoundException;
import com.jobportal.backend.repository.JobApplicationRepository;
import com.jobportal.backend.repository.JobRepository;
import com.jobportal.backend.repository.UserRepository;
import com.jobportal.backend.security.services.UserDetailsImpl;
import com.jobportal.backend.service.EmailService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.UUID;

@CrossOrigin(origins = "*", maxAge = 3600)
@RestController
@RequestMapping("/api")
public class ApplicationController {

    @Autowired
    private JobApplicationRepository applicationRepository;

    @Autowired
    private JobRepository jobRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EmailService emailService;

    @Value("${app.upload.dir}")
    private String uploadDir;

    private JobApplicationResponse mapToApplicationResponse(JobApplication app) {
        String recruiterName = app.getJob().getPostedBy().getFirstName() + " " + app.getJob().getPostedBy().getLastName();
        String candidateName = app.getCandidate().getFirstName() + " " + app.getCandidate().getLastName();
        
        return new JobApplicationResponse(
                app.getId(),
                app.getJob().getId(),
                app.getJob().getTitle(),
                app.getJob().getLocation(),
                recruiterName,
                app.getJob().getPostedBy().getCompanyName(),
                app.getCandidate().getId(),
                candidateName,
                app.getCandidate().getEmail(),
                app.getResumePath(),
                app.getCoverLetter(),
                app.getStatus(),
                app.getAppliedDate()
        );
    }

    // Candidate API: Apply for a job (with file upload)
    @PostMapping(value = "/candidate/apply", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('CANDIDATE')")
    public ResponseEntity<?> applyForJob(
            @RequestParam("jobId") Long jobId,
            @RequestParam(value = "coverLetter", required = false) String coverLetter,
            @RequestParam("resume") MultipartFile resume) {

        UserDetailsImpl userDetails = (UserDetailsImpl) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        User candidate = userRepository.findById(userDetails.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Candidate user not found"));

        Job job = jobRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found with id: " + jobId));

        if (!job.getStatus().equals("APPROVED")) {
            return ResponseEntity.badRequest().body(new MessageResponse("Error: You cannot apply for a job that is not approved."));
        }

        if (applicationRepository.existsByJobIdAndCandidateId(jobId, candidate.getId())) {
            return ResponseEntity.badRequest().body(new MessageResponse("Error: You have already applied for this job!"));
        }

        // File validation
        if (resume.isEmpty()) {
            return ResponseEntity.badRequest().body(new MessageResponse("Error: Resume file is empty"));
        }

        String originalFilename = resume.getOriginalFilename();
        String extension = "";
        if (originalFilename != null && originalFilename.contains(".")) {
            extension = originalFilename.substring(originalFilename.lastIndexOf("."));
        }

        // Keep it safe and unique: candidateId_jobId_UUID.ext
        String uniqueFilename = candidate.getId() + "_" + job.getId() + "_" + UUID.randomUUID() + extension;

        try {
            Path uploadPath = Paths.get(uploadDir);
            if (!Files.exists(uploadPath)) {
                Files.createDirectories(uploadPath);
            }

            Path filePath = uploadPath.resolve(uniqueFilename);
            Files.copy(resume.getInputStream(), filePath, StandardCopyOption.REPLACE_EXISTING);

        } catch (IOException e) {
            return ResponseEntity.internalServerError().body(new MessageResponse("Error: Could not save resume. " + e.getMessage()));
        }

        // Save Job Application
        JobApplication jobApplication = new JobApplication(
                job,
                candidate,
                uniqueFilename,
                coverLetter,
                "APPLIED"
        );

        applicationRepository.save(jobApplication);

        // Notify Candidate
        String candidateSubject = "Application Submitted: " + job.getTitle();
        String candidateBody = "Hello " + candidate.getFirstName() + ",\n\n" +
                "Your application for the position of '" + job.getTitle() + "' at " + job.getPostedBy().getCompanyName() + " has been successfully submitted.\n\n" +
                "You can track your application status directly inside the Job Portal Dashboard.\n\n" +
                "Best regards,\nJob Portal Team";
        emailService.sendEmail(candidate.getEmail(), candidateSubject, candidateBody);

        // Notify Recruiter
        User recruiter = job.getPostedBy();
        String recruiterSubject = "New Application Received: " + job.getTitle();
        String recruiterBody = "Hello " + recruiter.getFirstName() + ",\n\n" +
                "You have received a new job application for '" + job.getTitle() + "' from candidate " + candidate.getFirstName() + " " + candidate.getLastName() + ".\n\n" +
                "Log in to the Recruiter Dashboard to review the application and download their resume.\n\n" +
                "Best regards,\nJob Portal Team";
        emailService.sendEmail(recruiter.getEmail(), recruiterSubject, recruiterBody);

        return ResponseEntity.ok(new MessageResponse("Applied successfully!"));
    }

    // Candidate API: View candidate's applications
    @GetMapping("/candidate/applications")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ResponseEntity<Page<JobApplicationResponse>> getMyApplications(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        
        UserDetailsImpl userDetails = (UserDetailsImpl) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        Pageable pageable = PageRequest.of(page, size, Sort.by("appliedDate").descending());

        Page<JobApplication> apps = applicationRepository.findByCandidateId(userDetails.getId(), pageable);
        Page<JobApplicationResponse> responses = apps.map(this::mapToApplicationResponse);

        return ResponseEntity.ok(responses);
    }

    // Recruiter API: View applications for recruiter's postings
    @GetMapping("/recruiter/applications")
    @PreAuthorize("hasRole('RECRUITER')")
    public ResponseEntity<Page<JobApplicationResponse>> getRecruiterApplications(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        
        UserDetailsImpl userDetails = (UserDetailsImpl) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        Pageable pageable = PageRequest.of(page, size, Sort.by("appliedDate").descending());

        Page<JobApplication> apps = applicationRepository.findByJobPostedById(userDetails.getId(), pageable);
        Page<JobApplicationResponse> responses = apps.map(this::mapToApplicationResponse);

        return ResponseEntity.ok(responses);
    }

    // Recruiter API: Update application status and notify candidate
    @PutMapping("/recruiter/applications/{id}/status")
    @PreAuthorize("hasRole('RECRUITER')")
    public ResponseEntity<?> updateApplicationStatus(
            @PathVariable Long id,
            @RequestParam("status") String status) {

        JobApplication app = applicationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Job Application not found with id: " + id));

        UserDetailsImpl userDetails = (UserDetailsImpl) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        if (!app.getJob().getPostedBy().getId().equals(userDetails.getId())) {
            return ResponseEntity.badRequest().body(new MessageResponse("Error: Unauthorized to modify this application."));
        }

        String oldStatus = app.getStatus();
        String newStatus = status.toUpperCase();
        
        // Validation of status
        if (!newStatus.equals("APPLIED") && !newStatus.equals("SHORTLISTED") && 
            !newStatus.equals("REJECTED") && !newStatus.equals("INTERVIEW_SCHEDULED") && 
            !newStatus.equals("SELECTED")) {
            return ResponseEntity.badRequest().body(new MessageResponse("Error: Invalid application status"));
        }

        app.setStatus(newStatus);
        applicationRepository.save(app);

        // Notify Candidate of status change via email
        User candidate = app.getCandidate();
        Job job = app.getJob();
        String subject = "Update on your application for " + job.getTitle();
        String body = "Hello " + candidate.getFirstName() + ",\n\n" +
                "The status of your application for '" + job.getTitle() + "' at " + job.getPostedBy().getCompanyName() + 
                " has been updated to: **" + newStatus + "**.\n\n" +
                "Log in to the candidate portal to view details.\n\n" +
                "Best regards,\nJob Portal Team";
        emailService.sendEmail(candidate.getEmail(), subject, body);

        return ResponseEntity.ok(new MessageResponse("Application status updated to " + newStatus));
    }

    // Download/Stream Resume Endpoint (Accessible to download files)
    @GetMapping("/applications/resume/{filename:.+}")
    public ResponseEntity<Resource> downloadResumeFile(@PathVariable String filename) {
        try {
            Path filePath = Paths.get(uploadDir).resolve(filename).normalize();
            Resource resource = new UrlResource(filePath.toUri());

            if (resource.exists()) {
                String contentType = Files.probeContentType(filePath);
                if (contentType == null) {
                    contentType = "application/octet-stream";
                }

                return ResponseEntity.ok()
                        .contentType(MediaType.parseMediaType(contentType))
                        .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + resource.getFilename() + "\"")
                        .body(resource);
            } else {
                return ResponseEntity.notFound().build();
            }
        } catch (MalformedURLException e) {
            return ResponseEntity.badRequest().build();
        } catch (IOException e) {
            return ResponseEntity.internalServerError().build();
        }
    }
}
