package com.devtrack.mapper;
import com.devtrack.dto.*;
import com.devtrack.entity.User;
import com.devtrack.enums.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import java.time.LocalDateTime;
import static org.junit.jupiter.api.Assertions.*;

class UserMapperTest {
 private UserMapper mapper;
 private BCryptPasswordEncoder encoder;
 @BeforeEach void setUp(){ encoder=new BCryptPasswordEncoder(4); mapper=new UserMapper(encoder); }
 @Test void shouldMapRequestToEntityAndEncodePassword(){
  UserRequestDto request=new UserRequestDto("John","john@gmail.com","password123");
  User user=mapper.toEntity(request);
  assertEquals("John",user.getName()); assertEquals("john@gmail.com",user.getEmail());
  assertNotNull(user.getPassword()); assertNotEquals("password123",user.getPassword());
  assertTrue(encoder.matches("password123",user.getPassword()));
  assertEquals(UserRole.DEVELOPER,user.getRole()); assertNotNull(user.getCreatedAt());
 }
 @Test void shouldMapEntityToResponseWithoutPassword(){
  LocalDateTime created=LocalDateTime.of(2026,12,1,10,30);
  User user=new User("u-1","John","john@gmail.com","secret-hash",UserRole.DEVELOPER,created);
  UserResponseDto response=mapper.toResponse(user);
  assertEquals("u-1",response.getId()); assertEquals("John",response.getName());
  assertEquals("john@gmail.com",response.getEmail()); assertEquals(UserRole.DEVELOPER,response.getRole());
  assertEquals(created,response.getCreatedAt());
 }
}
