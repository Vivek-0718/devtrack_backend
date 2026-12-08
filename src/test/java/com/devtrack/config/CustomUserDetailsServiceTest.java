package com.devtrack.config;

import com.devtrack.entity.User;
import com.devtrack.enums.UserRole;
import com.devtrack.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CustomUserDetailsServiceTest {
    @Mock UserRepository userRepository;
    @InjectMocks CustomUserDetailsService userDetailsService;

    @Test
    void loadsUserByEmailAndMapsCredentialsAndRole() {
        User entity = new User();
        entity.setEmail("jane@example.com");
        entity.setPassword("$2a$encoded");
        entity.setRole(UserRole.DEVELOPER);
        when(userRepository.findByEmail("jane@example.com")).thenReturn(entity);

        UserDetails details = userDetailsService.loadUserByUsername("jane@example.com");

        assertEquals("jane@example.com", details.getUsername());
        assertEquals("$2a$encoded", details.getPassword());
        assertTrue(details.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_DEVELOPER")));
        verify(userRepository).findByEmail("jane@example.com");
    }

    @Test
    void throwsWhenEmailDoesNotExist() {
        when(userRepository.findByEmail("missing@example.com")).thenReturn(null);
        UsernameNotFoundException ex = assertThrows(UsernameNotFoundException.class,
                () -> userDetailsService.loadUserByUsername("missing@example.com"));
        assertEquals("No account found", ex.getMessage());
    }
}
