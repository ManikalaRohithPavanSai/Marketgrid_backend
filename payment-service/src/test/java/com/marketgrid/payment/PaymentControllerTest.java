package com.marketgrid.payment;

import com.marketgrid.payment.entity.Payment;
import com.marketgrid.payment.repository.PaymentRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class PaymentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private PaymentRepository paymentRepository;

    @Test
    @WithMockUser(username = "demo")
    void shouldReturnPaymentById() throws Exception {
        Payment payment = new Payment();
        payment.setId(1L);
        payment.setOrderId(42L);
        payment.setUserId(7L);
        payment.setAmount(new BigDecimal("150.00"));
        payment.setStatus("SUCCESS");

        when(paymentRepository.findById(1L)).thenReturn(Optional.of(payment));

        mockMvc.perform(get("/api/payments/1").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());
    }
}
