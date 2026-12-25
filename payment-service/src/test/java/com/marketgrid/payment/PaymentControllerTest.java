package com.marketgrid.payment;

import com.marketgrid.payment.entity.Payment;
import com.marketgrid.payment.client.OrderClient;
import com.marketgrid.payment.repository.PaymentRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class PaymentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private PaymentRepository paymentRepository;

    @MockBean
    private OrderClient orderClient;

    @Test
    void shouldReturnPaymentById() throws Exception {
        Payment payment = new Payment();
        payment.setId(1L);
        payment.setOrderId(42L);
        payment.setUserId(7L);
        payment.setAmount(new BigDecimal("150.00"));
        payment.setStatus("SUCCESS");

        when(paymentRepository.findById(1L)).thenReturn(Optional.of(payment));

        mockMvc.perform(get("/api/payments/1")
                        .requestAttr("userId", 7L)
                        .requestAttr("role", "CUSTOMER")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());
    }

    @Test
    void shouldNotExposePaymentToAnotherCustomer() throws Exception {
        Payment payment = new Payment();
        payment.setId(1L);
        payment.setUserId(7L);
        when(paymentRepository.findById(1L)).thenReturn(Optional.of(payment));

        mockMvc.perform(get("/api/payments/1")
                        .requestAttr("userId", 8L)
                        .requestAttr("role", "CUSTOMER"))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldRequireSignInToReadPayment() throws Exception {
        mockMvc.perform(get("/api/payments/1"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void paymentRecordMustMatchTheOwnedOrderTotal() throws Exception {
        when(orderClient.getById(eq(42L), eq("Bearer test-token")))
                .thenReturn(java.util.Map.of("userId", 7, "totalAmount", 150.00));
        when(paymentRepository.save(org.mockito.ArgumentMatchers.any(Payment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer test-token")
                        .requestAttr("userId", 7L)
                        .requestAttr("role", "CUSTOMER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"orderId":42,"amount":150.00,"method":"CARD","currency":"INR"}
                                """))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.status").value("PENDING"));
    }

    @Test
    void paymentAmountCannotExceedOrDifferFromTheOrderTotal() throws Exception {
        when(orderClient.getById(eq(42L), eq("Bearer test-token")))
                .thenReturn(java.util.Map.of("userId", 7, "totalAmount", 150.00));

        mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer test-token")
                        .requestAttr("userId", 7L)
                        .requestAttr("role", "CUSTOMER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"orderId":42,"amount":151.00,"method":"CARD","currency":"INR"}
                                """))
                .andExpect(status().isBadRequest());
        verify(paymentRepository, never()).save(org.mockito.ArgumentMatchers.any(Payment.class));
    }
}
