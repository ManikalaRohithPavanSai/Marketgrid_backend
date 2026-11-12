package com.marketgrid.order.client;import org.springframework.cloud.openfeign.FeignClient;import org.springframework.web.bind.annotation.*;import java.util.*;
@FeignClient(name="product-service")public interface ProductClient{@PostMapping("/internal/products/validate-and-reserve")Map<String,Object> reserve(@RequestBody List<Map<String,Object>> items);}
