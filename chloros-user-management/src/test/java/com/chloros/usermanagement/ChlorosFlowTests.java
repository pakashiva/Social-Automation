package com.chloros.usermanagement;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.chloros.usermanagement.model.AppUser;
import com.chloros.usermanagement.repository.AppUserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class ChlorosFlowTests {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    AppUserRepository users;

    @Test
    void loginPageIsPublic() throws Exception {
        mockMvc.perform(get("/login")).andExpect(status().isOk()).andExpect(content().string(containsString("Login")));
    }

    @Test
    void registerCreatesClientAndLoginWorks() throws Exception {
        mockMvc.perform(post("/register")
                        .with(csrf())
                        .param("username", "new_client")
                        .param("email", "new_client@example.com")
                        .param("password", "Client1!")
                        .param("confirm_password", "Client1!"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        mockMvc.perform(post("/login").with(csrf()).param("email", "new_client@example.com").param("password", "Client1!"))
                .andExpect(authenticated())
                .andExpect(redirectedUrl("/dashboard"));
    }

    @Test
    void weakPasswordIsRejected() throws Exception {
        mockMvc.perform(post("/register")
                        .with(csrf())
                        .param("username", "weak_user")
                        .param("email", "weak@example.com")
                        .param("password", "password")
                        .param("confirm_password", "password"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("uppercase")));
    }

    @Test
    void adminCanOpenUserManagement() throws Exception {
        MockHttpSession session = login("admin@chloros.com", "recovery2025");
        mockMvc.perform(get("/users").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("User Management")));
        mockMvc.perform(get("/customers").session(session)).andExpect(status().isOk());
        mockMvc.perform(get("/dashboard").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Analysis Requests")));
        mockMvc.perform(get("/employees").session(session)).andExpect(status().isOk());
        mockMvc.perform(get("/training").session(session)).andExpect(status().isOk());
        mockMvc.perform(get("/dispatch").session(session)).andExpect(status().isOk());
        mockMvc.perform(get("/logs").session(session)).andExpect(status().isOk());
        mockMvc.perform(get("/invoices").session(session)).andExpect(status().isOk());
        mockMvc.perform(get("/requirements").session(session)).andExpect(status().isOk());
    }

    @Test
    void clientCannotOpenAdminPages() throws Exception {
        MockHttpSession session = login("client@chloros.com", "Client1!");
        mockMvc.perform(get("/users").session(session)).andExpect(redirectedUrl("/dashboard"));
        mockMvc.perform(get("/customers").session(session)).andExpect(redirectedUrl("/dashboard"));
        mockMvc.perform(get("/requirements").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Submit Requirement")));
    }

    @Test
    void clientCanSubmitRequirement() throws Exception {
        MockHttpSession session = login("client@chloros.com", "Client1!");
        mockMvc.perform(post("/requirements")
                        .session(session)
                        .with(csrf())
                        .param("title", "Water test")
                        .param("description", "Need heavy metal analysis"))
                .andExpect(status().is3xxRedirection());

        MockHttpSession admin = login("admin@chloros.com", "recovery2025");
        mockMvc.perform(get("/requirements").session(admin))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Water test")));
    }

    @Test
    void adminCanAddCustomerAndDispatch() throws Exception {
        MockHttpSession session = login("admin@chloros.com", "recovery2025");
        mockMvc.perform(post("/customers/add")
                        .session(session)
                        .with(csrf())
                        .param("name", "Acme Labs")
                        .param("email", "acme@example.com")
                        .param("phone", "9999999999")
                        .param("address", "Pune"))
                .andExpect(redirectedUrl("/customers"));

        mockMvc.perform(post("/create_dispatch_folder").session(session).with(csrf()).param("folder_name", "March"))
                .andExpect(redirectedUrl("/dispatch"));
        mockMvc.perform(get("/dispatch").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("March")));
    }

    @Test
    void forgotPasswordOtpResetsPassword() throws Exception {
        mockMvc.perform(post("/forgot-password").with(csrf()).param("email", "employee@chloros.com"))
                .andExpect(redirectedUrl("/verify_otp/employee@chloros.com"));
        AppUser employee = users.findByEmail("employee@chloros.com").orElseThrow();
        mockMvc.perform(post("/verify_otp/employee@chloros.com")
                        .with(csrf())
                        .param("otp", employee.getOtp())
                        .param("new_password", "Employee2!")
                        .param("confirm_password", "Employee2!"))
                .andExpect(redirectedUrl("/login"));
        mockMvc.perform(post("/login").with(csrf()).param("email", "employee@chloros.com").param("password", "Employee2!"))
                .andExpect(authenticated());
    }

    @Test
    void unauthenticatedDashboardRedirectsToLogin() throws Exception {
        mockMvc.perform(get("/dashboard")).andExpect(status().is3xxRedirection()).andExpect(unauthenticated());
    }

    private MockHttpSession login(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/login").with(csrf()).param("email", email).param("password", password))
                .andExpect(authenticated())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession();
    }
}
