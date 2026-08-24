package com.example.demo.security;

import com.example.demo.model.User;
import com.example.demo.model.enums.Role;
import com.example.demo.repository.DepartmentRepository;
import com.example.demo.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.Instant;

// Active only under the "dev" profile (--spring.profiles.active=dev) so these accounts never
// appear in a real deployment. Passwords are BCrypt-encoded before being persisted; the
// plaintext value never reaches MongoDB or the logs. Ordered after DevReferenceDataSeeder so
// departments already exist when supervisors/technicians here are assigned to one.
@Component
@Profile("dev")
@Order(2)
public class DevTestUserSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DevTestUserSeeder.class);
    private static final String DEV_PASSWORD = "Dev@12345";

    private final UserRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final PasswordEncoder passwordEncoder;

    public DevTestUserSeeder(UserRepository userRepository, DepartmentRepository departmentRepository,
                              PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.departmentRepository = departmentRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(ApplicationArguments args) {
        seedIfMissing("dev.user", "Dev User", Role.USER, null);
        seedIfMissing("dev.supervisor", "Dev Supervisor (IT)", Role.SUPERVISOR, "IT");
        // A second supervisor in a different department, specifically for cross-department
        // authorization testing (an IT supervisor must not be able to see/manage HR tickets).
        seedIfMissing("dev.supervisor.hr", "Dev Supervisor (HR)", Role.SUPERVISOR, "HR");
        seedIfMissing("dev.technician", "Dev Technician (IT)", Role.TECHNICIAN, "IT");
        seedIfMissing("dev.admin", "Dev Admin", Role.ADMIN, null);
        // Test-only Department Coordinator scoped to every department at once (see
        // User.allDepartmentsAccess) - for QA exercising the full college's complaint workflow
        // without logging in/out per department. Every other supervisor account above keeps its
        // normal single-department scope untouched.
        seedIfMissing("dev.coordinator.all", "Dev Coordinator (All Departments)", Role.SUPERVISOR, null, true);
    }

    private void seedIfMissing(String username, String displayName, Role role, String departmentCode) {
        seedIfMissing(username, displayName, role, departmentCode, false);
    }

    private void seedIfMissing(String username, String displayName, Role role, String departmentCode,
                                boolean allDepartmentsAccess) {
        if (userRepository.findByUsername(username).isPresent()) {
            return;
        }

        User user = new User();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(DEV_PASSWORD));
        user.setName(displayName);
        user.setEmail(username + "@helpdesk.local");
        user.setRole(role);
        user.setActive(true);
        user.setAllDepartmentsAccess(allDepartmentsAccess);

        if (departmentCode != null) {
            departmentRepository.findByDepartmentCode(departmentCode).ifPresent(department -> {
                user.setDepartmentId(department.getId());
                user.setDepartmentName(department.getDepartmentName());
            });
        }

        Instant now = Instant.now();
        user.setCreatedAt(now);
        user.setUpdatedAt(now);

        userRepository.save(user);
        log.info("Seeded development test user '{}' with role {}", username, role);
    }
}
