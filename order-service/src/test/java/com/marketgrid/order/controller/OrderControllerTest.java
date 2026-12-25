package com.marketgrid.order.controller;

import com.marketgrid.order.client.ProductClient;
import com.marketgrid.order.entity.Order;
import com.marketgrid.order.repository.OrderRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.util.Optional;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.mockito.ArgumentCaptor;

class OrderControllerTest {
    private final OrderRepository repository = mock(OrderRepository.class);
    private final ProductClient productClient = mock(ProductClient.class);
    private final OrderController controller = new OrderController(repository, productClient);

    @Test
    void customerCanReadTheirOwnOrder() {
        Order order = new Order();
        order.setUserId(7L);
        when(repository.findById(1L)).thenReturn(Optional.of(order));

        var response = controller.one(1L, request(7L, "CUSTOMER"));

        assertEquals(HttpStatus.OK, response.getStatusCode());
    }

    @Test
    void customerCannotReadAnotherCustomersOrder() {
        Order order = new Order();
        order.setUserId(7L);
        when(repository.findById(1L)).thenReturn(Optional.of(order));

        var response = controller.one(1L, request(8L, "CUSTOMER"));

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
    }

    @Test
    void onlyAdministratorsCanChangeOrderStatus() {
        var response = controller.status(1L, "SHIPPED", request(7L, "CUSTOMER"));

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        verify(repository, never()).findById(1L);
    }

    @Test
    void vendorsCannotPlaceCustomerOrders() {
        var response = controller.place(new OrderController.PlaceOrderRequest(java.util.List.of()),
                request(7L, "VENDOR"));

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        verify(productClient, never()).reserve(
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyMap());
    }

    @Test
    void acceptedOfferIdIsForwardedAndAgreedPriceIsUsedOnTheOrder() {
        when(productClient.reserve(org.mockito.ArgumentMatchers.eq("Bearer customer-token"), any()))
                .thenReturn(Map.of(
                        "total", new BigDecimal("100.00"),
                        "items", List.of(Map.of(
                                "productId", 10L,
                                "vendorId", 20L,
                                "name", "Wireless headphones",
                                "quantity", 1,
                                "unitPrice", new BigDecimal("100.00"),
                                "lineTotal", new BigDecimal("100.00")))));

        HttpServletRequest request = request(7L, "CUSTOMER");
        when(request.getHeader("Authorization")).thenReturn("Bearer customer-token");
        var response = controller.place(
                new OrderController.PlaceOrderRequest(List.of(
                        new OrderController.OrderItemRequest(10L, 1, 3L))),
                request);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        ArgumentCaptor<Map<String, Object>> body = ArgumentCaptor.forClass(Map.class);
        verify(productClient).reserve(org.mockito.ArgumentMatchers.eq("Bearer customer-token"), body.capture());
        assertEquals(7L, body.getValue().get("userId"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) body.getValue().get("items");
        assertEquals(3L, items.get(0).get("offerId"));

        ArgumentCaptor<Order> order = ArgumentCaptor.forClass(Order.class);
        verify(repository).save(order.capture());
        assertEquals(new BigDecimal("100.00"), order.getValue().getTotalAmount());
    }

    private static HttpServletRequest request(Long userId, String role) {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getAttribute("userId")).thenReturn(userId);
        when(request.getAttribute("role")).thenReturn(role);
        return request;
    }
}
