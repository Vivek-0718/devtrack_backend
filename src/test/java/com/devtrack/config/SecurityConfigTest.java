package com.devtrack.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Import;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.http.MediaType;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "JWT_SECRET=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "JWT_EXPIRATION_MS=3600000"
})
@org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
@Import({SecurityConfigTest.TestUsers.class, SecurityConfigTest.ProtectedTestController.class})
class SecurityConfigTest {
    @Autowired
    MockMvc mvc;
    @Autowired
    JwtService jwtService;

    @TestConfiguration
    static class TestUsers {
        @Bean
        @Primary
        UserDetailsService testUserDetailsService() {
            return new InMemoryUserDetailsManager(
                    User.withUsername("developer@example.com").password("{noop}password")
                            .authorities("ROLE_DEVELOPER").build(),
                    User.withUsername("manager@example.com")
                            .password("{noop}password")
                            .authorities("ROLE_MANAGER")
                            .build(),
                    User.withUsername("admin@example.com").password("{noop}password")
                            .authorities("ROLE_ADMIN").build());
        }
    }

    @RestController
    static class ProtectedTestController {
        @GetMapping("/test/protected")
        String protectedResource() {
            return "protected";
        }

        @PreAuthorize("hasRole('ADMIN')")
        @GetMapping("/test/admin")
        String adminOnlyResource() {
            return "admin";
        }

        @PreAuthorize("hasRole('DEVELOPER')")
        @GetMapping("/test/developer")
        String developerResource() {
            return "developer";
        }
    }

    private String tokenFor(String email, String role) {
        UserDetails user = User.withUsername(email).password("{noop}password")
                .authorities("ROLE_" + role).build();
        return jwtService.generateToken(user);
    }

    @Test
    void healthEndpointIsPublicWithoutBearerToken() throws Exception {
        mvc.perform(get("/api/health")).andExpect(status().isOk());
    }

    @Test
    void protectedEndpointWithoutTokenReturns401() throws Exception {
        mvc.perform(get("/test/protected")).andExpect(status().isUnauthorized());
    }

    @Test
    void validBearerTokenAllowsAccessToProtectedEndpoint() throws Exception {
        mvc.perform(get("/test/protected")
                        .header("Authorization", "Bearer " + tokenFor("developer@example.com", "DEVELOPER")))
                .andExpect(status().isOk());
    }

    @Test
    void invalidBearerTokenIsRejectedWith401() throws Exception {
        mvc.perform(get("/test/protected").header("Authorization", "Bearer invalid-token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void permitAllAuthRouteDoesNotRequireToken() throws Exception {
        mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void loginRouteIsPublicWithoutBearerToken() throws Exception {
        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"invalid-email","password":""}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void logoutEndpointCanBeCalledToClearASession() throws Exception {
        mvc.perform(post("/api/auth/logout")).andExpect(status().isNoContent());
    }

    @Test
    void developerCannotSearchProjectMemberDirectory() throws Exception {
        mvc.perform(get("/api/users")
                        .header("Authorization", "Bearer " + tokenFor("developer@example.com", "DEVELOPER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void authRoutesAreNotPublicForOtherHttpMethods() throws Exception {
        mvc.perform(get("/api/auth/register")).andExpect(status().isUnauthorized());
    }

    @Test
    void developerCannotCreateProject() throws Exception {
        mvc.perform(post("/api/projects")
                        .header("Authorization", "Bearer " + tokenFor("developer@example.com", "DEVELOPER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Restricted project","description":"Developer cannot create projects"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void developerCannotCreateTask() throws Exception {
        mvc.perform(post("/api/projects/project-1/tasks")
                        .header("Authorization", "Bearer " + tokenFor("developer@example.com", "DEVELOPER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Restricted task","description":"Developer cannot create tasks"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void developerCannotAccessAdminOnlyEndpoint() throws Exception {
        mvc.perform(get("/test/admin")
                        .header("Authorization", "Bearer " + tokenFor("developer@example.com", "DEVELOPER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void managerCannotAccessAdminOnlyEndpoint() throws Exception {
        mvc.perform(get("/test/admin")
                        .header("Authorization", "Bearer " + tokenFor("manager@example.com", "MANAGER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanAccessAdminOnlyEndpoint() throws Exception {
        mvc.perform(get("/test/admin")
                        .header("Authorization", "Bearer " + tokenFor("admin@example.com", "ADMIN")))
                .andExpect(status().isOk());
    }

    @Test
    void adminCannotAccessDeveloperOnlyEndpoint() throws Exception {
        mvc.perform(get("/test/developer")
                        .header("Authorization", "Bearer " + tokenFor("admin@example.com", "ADMIN")))
                .andExpect(status().isForbidden());
    }

    @Test
    void unauthenticatedUserCannotAccessProtectedEndpoint() throws Exception {
        mvc.perform(get("/test/developer")).andExpect(status().isUnauthorized());
    }

    @Test
    void developerCanAccessDeveloperEndpoint() throws Exception {
        mvc.perform(get("/test/developer")
                        .header("Authorization", "Bearer " + tokenFor("developer@example.com", "DEVELOPER")))
                .andExpect(status().isOk());
    }

    @Test
    void developerCannotAddProjectMembers() throws Exception {
        mvc.perform(post("/api/projects/project-1/members/developer-2")
                        .header("Authorization", "Bearer " + tokenFor("developer@example.com", "DEVELOPER")))
                .andExpect(status().isForbidden());
    }
}
