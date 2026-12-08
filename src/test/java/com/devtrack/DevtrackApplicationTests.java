package com.devtrack;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import static org.junit.jupiter.api.Assertions.*;
class DevtrackApplicationTests {
 @Test void applicationIsMarkedAsSpringBootApplication(){
  assertTrue(DevtrackApplication.class.isAnnotationPresent(SpringBootApplication.class));
 }
}
