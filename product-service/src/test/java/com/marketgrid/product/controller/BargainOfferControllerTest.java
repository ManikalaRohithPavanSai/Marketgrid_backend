package com.marketgrid.product.controller;

import com.marketgrid.product.entity.BargainOffer;
import com.marketgrid.product.entity.Product;
import com.marketgrid.product.repository.BargainOfferRepository;
import com.marketgrid.product.repository.ProductRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class BargainOfferControllerTest {
    private final BargainOfferRepository offers = mock(BargainOfferRepository.class);
    private final ProductRepository products = mock(ProductRepository.class);
    private final BargainOfferController controller = new BargainOfferController(offers, products);

    @Test
    void customerCanCreateOfferBelowListedPrice() {
        Product product = product(10L, 20L, "125.00");
        when(products.findById(10L)).thenReturn(Optional.of(product));
        when(offers.save(any(BargainOffer.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var response = controller.create(
                new BargainOfferController.CreateOfferRequest(10L, new BigDecimal("100.00")),
                request(7L, "CUSTOMER", null));

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        BargainOffer saved = (BargainOffer) response.getBody();
        assertEquals(7L, saved.getBuyerId());
        assertEquals(20L, saved.getVendorId());
        assertEquals(new BigDecimal("100.00"), saved.getOfferPrice());
    }

    @Test
    void offerAtOrAboveListedPriceIsRejected() {
        when(products.findById(10L)).thenReturn(Optional.of(product(10L, 20L, "125.00")));

        var response = controller.create(
                new BargainOfferController.CreateOfferRequest(10L, new BigDecimal("125.00")),
                request(7L, "CUSTOMER", null));

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        verify(offers, never()).save(any());
    }

    @Test
    void vendorCannotRespondToOfferForAnotherStore() {
        BargainOffer offer = new BargainOffer();
        offer.setVendorId(20L);
        offer.setStatus("PENDING");
        when(offers.findByIdForUpdate(3L)).thenReturn(Optional.of(offer));

        var response = controller.decide(
                3L, new BargainOfferController.DecisionRequest("ACCEPTED"),
                request(8L, "VENDOR", 21L));

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        verify(offers, never()).save(offer);
    }

    private static Product product(Long id, Long vendorId, String price) {
        Product product = new Product();
        product.setProductId(id);
        product.setVendorId(vendorId);
        product.setName("Wireless headphones");
        product.setPrice(new BigDecimal(price));
        product.setStockQuantity(4);
        return product;
    }

    private static HttpServletRequest request(Long userId, String role, Long vendorId) {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getAttribute("userId")).thenReturn(userId);
        when(request.getAttribute("role")).thenReturn(role);
        when(request.getAttribute("vendorId")).thenReturn(vendorId);
        return request;
    }
}
