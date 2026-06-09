package com.jobportal.backend.config;

import com.jobportal.backend.entity.Job;
import com.jobportal.backend.entity.Role;
import com.jobportal.backend.entity.User;
import com.jobportal.backend.repository.JobRepository;
import com.jobportal.backend.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
public class DatabaseSeeder implements CommandLineRunner {

    private static final Logger logger = LoggerFactory.getLogger(DatabaseSeeder.class);

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JobRepository jobRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) throws Exception {
        // Seed Users if database is empty
        if (userRepository.count() == 0) {
            logger.info("Database is empty. Seeding initial data...");

            // Create Admin
            User admin = new User(
                    "admin",
                    "admin@jobportal.com",
                    passwordEncoder.encode("admin123"),
                    Role.ADMIN,
                    "System",
                    "Admin",
                    null,
                    true
            );
            userRepository.save(admin);

            // Create Recruiters (one approved, one pending)
            User recruiter1 = new User(
                    "recruiter1",
                    "recruiter1@techcorp.com",
                    passwordEncoder.encode("recruiter123"),
                    Role.RECRUITER,
                    "Alice",
                    "Smith",
                    "TechCorp",
                    true
            );
            userRepository.save(recruiter1);

            User recruiter2 = new User(
                    "recruiter2",
                    "recruiter2@startup.com",
                    passwordEncoder.encode("recruiter123"),
                    Role.RECRUITER,
                    "Bob",
                    "Jones",
                    "StartupInc",
                    false // Admin approval required
            );
            userRepository.save(recruiter2);

            // Create Candidates
            User candidate1 = new User(
                    "candidate1",
                    "candidate1@gmail.com",
                    passwordEncoder.encode("candidate123"),
                    Role.CANDIDATE,
                    "John",
                    "Doe",
                    null,
                    true
            );
            userRepository.save(candidate1);

            User candidate2 = new User(
                    "candidate2",
                    "candidate2@gmail.com",
                    passwordEncoder.encode("candidate123"),
                    Role.CANDIDATE,
                    "Jane",
                    "Miller",
                    null,
                    true
            );
            userRepository.save(candidate2);

            logger.info("Users seeded successfully.");

            // Seed approved jobs
            Job job1 = new Job(
                    "Senior Java Developer",
                    "We are looking for a Senior Java Developer with experience in Spring Boot and Oracle database. You will design, build, and maintain efficient, reusable, and reliable Java code.",
                    "5+ years of Java experience. Deep knowledge of Spring Boot and REST APIs. Familiarity with Oracle database and JPA. Strong understanding of design patterns.",
                    "Remote",
                    "$120,000 - $140,000",
                    "REMOTE",
                    "Engineering",
                    "APPROVED",
                    recruiter1
            );
            jobRepository.save(job1);

            Job job2 = new Job(
                    "Frontend Angular Developer",
                    "TechCorp is hiring a Frontend Angular Developer to join our UI/UX team. You will lead development of next-generation customer portals using Angular 18+ and CSS custom styling.",
                    "3+ years of experience with Angular. Strong knowledge of CSS/HTML and responsive web design. Experience writing clean standalone components.",
                    "New York, NY",
                    "$100,000 - $115,000",
                    "FULL_TIME",
                    "Engineering",
                    "APPROVED",
                    recruiter1
            );
            jobRepository.save(job2);

            Job job3 = new Job(
                    "Product Manager",
                    "Help us shape the future of our job portal platform! We need a Product Manager who can collaborate with developers and stakeholders to deliver a world-class experience.",
                    "Experience managing SaaS products. Excellent communication and analytical skills. Ability to prioritize development backlogs.",
                    "San Francisco, CA",
                    "$130,000",
                    "FULL_TIME",
                    "Management",
                    "PENDING", // Recruiter posted, needs admin approval
                    recruiter1
            );
            jobRepository.save(job3);

            logger.info("Initial jobs seeded successfully.");
        } else {
            logger.info("Database already contains data. Seeding skipped.");
        }
    }
}
