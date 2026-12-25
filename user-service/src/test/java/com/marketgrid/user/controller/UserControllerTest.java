package com.marketgrid.user.controller;

import com.marketgrid.user.entity.User;
import com.marketgrid.user.repository.UserRepository;
import com.marketgrid.user.security.JwtService;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserControllerTest {
    private final UserRepository repository = mock(UserRepository.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final JwtService jwtService = mock(JwtService.class);
    private final UserController controller = new UserController(repository, passwordEncoder, jwtService);

    @Test
    void onlyAdministratorsCanListUsers() {
        HttpServletRequest request = request(4L, "CUSTOMER");

        assertEquals(HttpStatus.FORBIDDEN, controller.listUsers(request).getStatusCode());
        verify(repository, never()).findAll();
    }

    @Test
    void accountDetailsNeverExposePassword() {
        User user = new User();
        user.setId(8L);
        user.setName("A customer");
        user.setEmail("customer@example.com");
        user.setPassword("encoded-secret");
        user.setRole("CUSTOMER");
        when(repository.findById(8L)).thenReturn(Optional.of(user));

        var response = controller.getUser(8L, request(8L, "CUSTOMER"));

        assertEquals(HttpStatus.OK, response.getStatusCode());
        var body = assertInstanceOf(UserController.UserResponse.class, response.getBody());
        assertEquals("customer@example.com", body.email());
        assertEquals("CUSTOMER", body.role());
    }

    @Test
    void administratorCanAssignVendorRoleAndStore() {
        User user = new User();
        user.setId(8L);
        user.setName("Store manager");
        user.setEmail("vendor@example.com");
        when(repository.findById(8L)).thenReturn(Optional.of(user));
        when(repository.save(user)).thenReturn(user);

        var response = controller.updateRole(
                8L,
                new UserController.RoleUpdateRequest("vendor", 12L),
                request(4L, "ADMIN"));

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("VENDOR", user.getRole());
        assertEquals(12L, user.getVendorId());
    }

    @Test
    void customersCannotChangeRoles() {
        var response = controller.updateRole(
                8L,
                new UserController.RoleUpdateRequest("ADMIN", null),
                request(4L, "CUSTOMER"));

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        verify(repository, never()).save(org.mockito.ArgumentMatchers.any());
    }

    private static HttpServletRequest request(Long userId, String role) {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getAttribute("userId")).thenReturn(userId);
        when(request.getAttribute("role")).thenReturn(role);
        return request;
    }
}
