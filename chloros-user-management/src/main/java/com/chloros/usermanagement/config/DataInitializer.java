package com.chloros.usermanagement.config;

import com.chloros.usermanagement.model.AppUser;
import com.chloros.usermanagement.model.Customer;
import com.chloros.usermanagement.model.Employee;
import com.chloros.usermanagement.model.TrainingSession;
import com.chloros.usermanagement.repository.AppUserRepository;
import com.chloros.usermanagement.repository.CustomerRepository;
import com.chloros.usermanagement.repository.EmployeeRepository;
import com.chloros.usermanagement.repository.TrainingSessionRepository;
import java.time.Instant;
import java.time.LocalDate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final AppUserRepository users;
    private final CustomerRepository customers;
    private final EmployeeRepository employees;
    private final TrainingSessionRepository trainings;
    private final PasswordEncoder passwordEncoder;
    private final boolean seedDemoUsers;

    public DataInitializer(
            AppUserRepository users,
            CustomerRepository customers,
            EmployeeRepository employees,
            TrainingSessionRepository trainings,
            PasswordEncoder passwordEncoder,
            @Value("${chloros.seed-demo-users:true}") boolean seedDemoUsers) {
        this.users = users;
        this.customers = customers;
        this.employees = employees;
        this.trainings = trainings;
        this.passwordEncoder = passwordEncoder;
        this.seedDemoUsers = seedDemoUsers;
    }

    @Override
    public void run(String... args) {
        seedUser("admin_recovery", "admin@chloros.com", "recovery2025", "Admin");
        if (seedDemoUsers) {
            seedUser("lab_employee", "employee@chloros.com", "Employee1!", "Employee");
            seedUser("demo_client", "client@chloros.com", "Client1!", "Client");
            if (customers.count() == 0) {
                Customer customer = new Customer();
                customer.setName("Demo Customer");
                customer.setEmail("customer@example.com");
                customer.setPhone("9876543210");
                customer.setAddress("Bengaluru");
                customers.save(customer);
            }
            if (employees.count() == 0) {
                Employee employee = new Employee();
                employee.setName("lab_employee");
                employee.setEmail("employee@chloros.com");
                employee.setRole("Analyst");
                employees.save(employee);
            }
            if (trainings.count() == 0) {
                TrainingSession session = new TrainingSession();
                session.setTitle("Lab Safety");
                session.setDescription("Annual laboratory safety briefing");
                session.setTrainer("lab_employee");
                session.setDate(LocalDate.now().plusDays(7));
                session.setDuration("2 hours");
                trainings.save(session);
            }
        }
        log.info("Seeded admin account admin@chloros.com / recovery2025");
    }

    private void seedUser(String username, String email, String password, String role) {
        if (users.existsByEmail(email) || users.existsByUsername(username)) {
            return;
        }
        AppUser user = new AppUser();
        user.setUsername(username);
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(password));
        user.setRole(role);
        user.setCreatedAt(Instant.now());
        users.save(user);
    }
}
