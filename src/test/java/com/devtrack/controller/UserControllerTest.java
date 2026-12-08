package com.devtrack.controller;
import com.devtrack.dto.*;
import com.devtrack.enums.UserRole;
import com.devtrack.exception.*;
import com.devtrack.service.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class UserControllerTest {
 private UserService service; private MockMvc mvc; private ObjectMapper json;
 @BeforeEach void setUp(){
  service=mock(UserService.class);json=new ObjectMapper();
  LocalValidatorFactoryBean validator=new LocalValidatorFactoryBean();validator.afterPropertiesSet();
  mvc=MockMvcBuilders.standaloneSetup(new UserController(service))
   .setControllerAdvice(new GlobalExceptionHandler()).setValidator(validator).build();
 }
 @Test void returns201ForSuccessfulRegistration() throws Exception {
  UserRequestDto request=new UserRequestDto("John","john@gmail.com","password123");
  UserResponseDto response=new UserResponseDto("u-1","John","john@gmail.com",UserRole.DEVELOPER,null);
  when(service.registerNewUser(any(UserRequestDto.class))).thenReturn(response);
  mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(request)))
   .andExpect(status().isCreated()).andExpect(jsonPath("$.id").value("u-1"))
   .andExpect(jsonPath("$.name").value("John")).andExpect(jsonPath("$.email").value("john@gmail.com"))
   .andExpect(jsonPath("$.role").value("DEVELOPER"));
  verify(service).registerNewUser(any(UserRequestDto.class));
 }
 @Test void returns409ForDuplicateEmail() throws Exception {
  UserRequestDto request=new UserRequestDto("John","john@gmail.com","password123");
  when(service.registerNewUser(any(UserRequestDto.class))).thenThrow(new EmailAlreadyExistsException("Email is already registered: john@gmail.com"));
  mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(request)))
   .andExpect(status().isConflict()).andExpect(jsonPath("$.email").value("Email is already registered: john@gmail.com"));
 }
 @Test void returns400ForInvalidRequestAndDoesNotCallService() throws Exception {
  UserRequestDto request=new UserRequestDto("","bad-email","short");
  mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(request)))
   .andExpect(status().isBadRequest()).andExpect(jsonPath("$.name").exists())
   .andExpect(jsonPath("$.email").exists()).andExpect(jsonPath("$.password").exists());
  verifyNoInteractions(service);
 }
 @Test void returns400ForMalformedJson() throws Exception {
  mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("{broken"))
   .andExpect(status().isBadRequest());
  verifyNoInteractions(service);
 }
}
