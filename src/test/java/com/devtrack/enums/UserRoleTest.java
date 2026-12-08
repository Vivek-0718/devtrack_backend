package com.devtrack.enums;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
class UserRoleTest {
 @Test void exposesRoleDisplayNames(){
  assertEquals("Administrator",UserRole.ADMIN.getDisplayName());
  assertEquals("Project Manager",UserRole.MANAGER.getDisplayName());
  assertEquals("Software Developer",UserRole.DEVELOPER.getDisplayName());
 }
}
