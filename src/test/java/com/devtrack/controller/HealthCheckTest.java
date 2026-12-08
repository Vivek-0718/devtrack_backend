package com.devtrack.controller;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import static org.junit.jupiter.api.Assertions.*;

class HealthCheckTest {
 @Test void returnsHealthyStatus(){
  ResponseEntity<UserResponse> response=new healthCheck().healthCheckUp();
  assertEquals(HttpStatus.OK,response.getStatusCode());
  assertNotNull(response.getBody());
  assertEquals("Up",response.getBody().status());
  assertEquals("DevTrack",response.getBody().application());
 }
}
