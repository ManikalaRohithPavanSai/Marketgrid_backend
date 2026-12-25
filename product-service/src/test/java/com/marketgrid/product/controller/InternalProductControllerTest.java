package com.marketgrid.product.controller;

import com.marketgrid.product.entity.BargainOffer;
import com.marketgrid.product.entity.Product;
import com.marketgrid.product.repository.BargainOfferRepository;
import com.marketgrid.product.repository.ProductRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class InternalProductControllerTest {
    private final ProductRepository products = mock(ProductRepository.class);
    private final BargainOfferRepository offers = mock(BargainOfferRepository.class);
    private final InternalProductController controller = new InternalProductController(products, offers);

    @Test
    void acceptedOfferUsesAgreedPriceAndCanOnlyBeRedeemedOnce() {
        Product product = new Product();
        product.setProductId(10L);
        product.setVendorId(20L);
        product.setName("Wireless headphones");
        product.setPrice(new BigDecimal("125.00"));
        product.setStockQuantity(4);
        BargainOffer offer = new BargainOffer();
        offer.setProductId(10L);
        offer.setBuyerId(7L);
        offer.setOfferPrice(new BigDecimal("100.00"));
        offer.setStatus("ACCEPTED");
        when(products.findById(10L)).thenReturn(Optional.of(product));
        when(offers.findByIdForUpdate(3L)).thenReturn(Optional.of(offer));

        var response = controller.reserve(new InternalProductController.ReservationRequest(
                7L, List.of(new InternalProductController.ReservationItem(10L, 1, 3L))), authenticatedRequest(7L));

        assertEquals(HttpStatus.OK, response.getStatusCode());
        @SuppressWarnings("unchecked")
        var body = (java.util.Map<String, Object>) response.getBody();
        @SuppressWarnings("unchecked")
        var items = (List<java.util.Map<String, Object>>) body.get("items");
        assertEquals(new BigDecimal("100.00"), items.get(0).get("unitPrice"));
        assertEquals(new BigDecimal("100.00"), body.get("total"));
        assertEquals(3, product.getStockQuantity());
        assertEquals("REDEEMED", offer.getStatus());

        var secondAttempt = controller.reserve(new InternalProductController.ReservationRequest(
                7L, List.of(new InternalProductController.ReservationItem(10L, 1, 3L))), authenticatedRequest(7L));

        assertEquals(HttpStatus.BAD_REQUEST, secondAttempt.getStatusCode());
        verify(products).save(product);
        verify(offers).save(offer);
    }

    @Test
    void acceptedOfferCannotBeUsedByAnotherCustomer() {
        Product product = new Product();
        product.setProductId(10L);
        product.setStockQuantity(4);
        BargainOffer offer = new BargainOffer();
        offer.setProductId(10L);
        offer.setBuyerId(7L);
        offer.setStatus("ACCEPTED");
        when(products.findById(10L)).thenReturn(Optional.of(product));
        when(offers.findByIdForUpdate(3L)).thenReturn(Optional.of(offer));

        var response = controller.reserve(new InternalProductController.ReservationRequest(
                8L, List.of(new InternalProductController.ReservationItem(10L, 1, 3L))), authenticatedRequest(8L));

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        verify(products, never()).save(any());
        verify(offers, never()).save(any());
    }

    @Test
    void invalidOrderDoesNotRedeemAnEarlierAcceptedOffer() {
        Product offeredProduct = new Product();
        offeredProduct.setProductId(10L);
        offeredProduct.setStockQuantity(4);
        Product unavailableProduct = new Product();
        unavailableProduct.setProductId(11L);
        unavailableProduct.setStockQuantity(0);
        BargainOffer offer = new BargainOffer();
        offer.setProductId(10L);
        offer.setBuyerId(7L);
        offer.setOfferPrice(new BigDecimal("100.00"));
        offer.setStatus("ACCEPTED");
        when(products.findById(10L)).thenReturn(Optional.of(offeredProduct));
        when(products.findById(11L)).thenReturn(Optional.of(unavailableProduct));
        when(offers.findByIdForUpdate(3L)).thenReturn(Optional.of(offer));

        var response = controller.reserve(new InternalProductController.ReservationRequest(
                7L, List.of(
                        new InternalProductController.ReservationItem(10L, 1, 3L),
                        new InternalProductController.ReservationItem(11L, 1, null))),
                authenticatedRequest(7L));

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals("ACCEPTED", offer.getStatus());
        verify(products, never()).save(any());
        verify(offers, never()).save(any());
    }

    private static HttpServletRequest authenticatedRequest(Long userId) {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getAttribute("userId")).thenReturn(userId);
        when(request.getAttribute("role")).thenReturn("CUSTOMER");
        return request;
    }
}
