package com.devtrack.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "JWT_SECRET=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "JWT_EXPIRATION_MS=3600000",
        "spring.autoconfigure.exclude=org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration,org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration"
})
@AutoConfigureMockMvc
@Import({SecurityConfigTest.TestUsers.class, SecurityConfigTest.ProtectedTestController.class})
class SecurityConfigTest {
    @Autowired MockMvc mvc;
    @Autowired JwtService jwtService;

    @TestConfiguration
    static class TestUsers {
        @Bean
        UserDetailsService testUserDetailsService() {
            return new InMemoryUserDetailsManager(
                    User.withUsername("security-user@example.com").password("{noop}password")
                            .authorities("ROLE_DEVELOPER").build());
        }
    }

    @RestController
    static class ProtectedTestController {
        @GetMapping("/test/protected")
        String protectedResource() { return "protected"; }
    }

    @Test
    void protectedEndpointWithoutTokenReturns401() throws Exception {
        mvc.perform(get("/test/protected"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void validBearerTokenAllowsAccessToProtectedEndpoint() throws Exception {
        User user = (User) User.withUsername("security-user@example.com").password("{noop}password")
                .authorities("ROLE_DEVELOPER").build();
        String token = jwtService.generateToken(user);
        mvc.perform(get("/test/protected").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void invalidBearerTokenIsRejectedWith401() throws Exception {
        mvc.perform(get("/test/protected").header("Authorization", "Bearer invalid-token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void permitAllAuthRouteDoesNotRequireToken() throws Exception {
        mvc.perform(get("/api/auth/not-a-real-route"))
                .andExpect(status().isNotFound());
    }
}
