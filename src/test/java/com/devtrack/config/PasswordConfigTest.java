package com.devtrack.config;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import static org.junit.jupiter.api.Assertions.*;

class PasswordConfigTest {
 @Test void providesBCryptEncoder(){assertInstanceOf(BCryptPasswordEncoder.class,new PasswordConfig().passwordEncoder());}
 @Test void encodesAndVerifiesPassword(){
  PasswordEncoder encoder=new PasswordConfig().passwordEncoder();
  String hash=encoder.encode("password123");
  assertNotEquals("password123",hash);
  assertTrue(encoder.matches("password123",hash));
  assertFalse(encoder.matches("wrong-password",hash));
 }
}
