package com.devtrack.dto;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

class UserRequestDtoTest {
 private static ValidatorFactory factory; private static Validator validator;
 @BeforeAll static void init(){factory=Validation.buildDefaultValidatorFactory();validator=factory.getValidator();}
 @AfterAll static void close(){factory.close();}
 @Test void acceptsValidRequest(){assertTrue(validator.validate(new UserRequestDto("John","john@gmail.com","password123")).isEmpty());}
 @Test void rejectsBlankName(){assertTrue(hasFieldError(new UserRequestDto(" ","john@gmail.com","password123"),"name"));}
 @Test void rejectsBlankEmail(){assertTrue(hasFieldError(new UserRequestDto("John"," ","password123"),"email"));}
 @Test void rejectsMalformedEmail(){assertTrue(hasFieldError(new UserRequestDto("John","bad-email","password123"),"email"));}
 @Test void rejectsBlankPassword(){assertTrue(hasFieldError(new UserRequestDto("John","john@gmail.com"," "),"password"));}
 @Test void rejectsShortPassword(){assertTrue(hasFieldError(new UserRequestDto("John","john@gmail.com","short"),"password"));}
 private boolean hasFieldError(UserRequestDto dto,String field){return validator.validate(dto).stream().anyMatch(v->v.getPropertyPath().toString().equals(field));}
}
