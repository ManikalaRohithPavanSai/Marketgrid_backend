package com.marketgrid.product.controller;

import com.marketgrid.product.entity.Product;
import com.marketgrid.product.repository.ProductRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ProductControllerTest {
    private final ProductRepository repository = mock(ProductRepository.class);
    private final ProductController controller = new ProductController(repository);

    @Test
    void vendorCanCreateProductsForTheirAssignedStore() {
        Product product = new Product();
        product.setVendorId(12L);
        when(repository.save(product)).thenReturn(product);

        var response = controller.create(product, request(4L, "VENDOR", 12L));

        assertEquals(HttpStatus.OK, response.getStatusCode());
        verify(repository).save(product);
    }

    @Test
    void vendorCannotCreateProductsForAnotherStore() {
        Product product = new Product();
        product.setVendorId(13L);

        var response = controller.create(product, request(4L, "VENDOR", 12L));

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        verify(repository, never()).save(product);
    }

    @Test
    void vendorCannotUpdateAnotherStoresProduct() {
        Product existing = new Product();
        existing.setProductId(1L);
        existing.setVendorId(13L);
        when(repository.findById(1L)).thenReturn(Optional.of(existing));

        var response = controller.update(1L, new Product(), request(4L, "VENDOR", 12L));

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        verify(repository, never()).save(existing);
    }

    private static HttpServletRequest request(Long userId, String role, Long vendorId) {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getAttribute("userId")).thenReturn(userId);
        when(request.getAttribute("role")).thenReturn(role);
        when(request.getAttribute("vendorId")).thenReturn(vendorId);
        return request;
    }
}
