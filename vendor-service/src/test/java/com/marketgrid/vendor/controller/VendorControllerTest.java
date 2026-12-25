package com.marketgrid.vendor.controller;

import com.marketgrid.vendor.entity.Vendor;
import com.marketgrid.vendor.repository.VendorRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VendorControllerTest {
    private final VendorRepository repository = mock(VendorRepository.class);
    private final VendorController controller = new VendorController(repository);

    @Test
    void onlyAdministratorsCanCreateStores() {
        Vendor vendor = new Vendor();
        vendor.setEmail("store@example.com");
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getAttribute("userId")).thenReturn(4L);
        when(request.getAttribute("role")).thenReturn("CUSTOMER");

        var response = controller.create(vendor, request);

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        verify(repository, never()).save(vendor);
    }

    @Test
    void administratorCanCreateStore() {
        Vendor vendor = new Vendor();
        vendor.setEmail("store@example.com");
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getAttribute("role")).thenReturn("ADMIN");
        when(repository.findByEmail(vendor.getEmail())).thenReturn(Optional.empty());
        when(repository.save(vendor)).thenReturn(vendor);

        var response = controller.create(vendor, request);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        verify(repository).save(vendor);
    }
}
