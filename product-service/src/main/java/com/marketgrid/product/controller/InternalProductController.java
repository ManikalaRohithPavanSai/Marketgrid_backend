package com.marketgrid.product.controller;

import com.marketgrid.product.entity.BargainOffer;
import com.marketgrid.product.entity.Product;
import com.marketgrid.product.repository.BargainOfferRepository;
import com.marketgrid.product.repository.ProductRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.transaction.Transactional;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.*;

@RestController
@RequestMapping("/internal/products")
public class InternalProductController {
    private final ProductRepository products;
    private final BargainOfferRepository offers;

    public InternalProductController(ProductRepository products, BargainOfferRepository offers) {
        this.products = products;
        this.offers = offers;
    }

    @PostMapping("/validate-and-reserve")
    @Transactional
    public ResponseEntity<?> reserve(@RequestBody ReservationRequest request, HttpServletRequest authRequest) {
        Object authenticatedUserId = authRequest.getAttribute("userId");
        Object role = authRequest.getAttribute("role");
        if (authenticatedUserId == null
                || !authenticatedUserId.toString().equals(String.valueOf(request.userId()))
                || !List.of("CUSTOMER", "ADMIN").contains(role)) {
            return ResponseEntity.status(403).body(Map.of("message", "Order access is not allowed."));
        }
        if (request.userId() == null || request.items() == null || request.items().isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Order details are invalid."));
        }

        List<ReservedItem> validated = new ArrayList<>();
        Set<Long> redeemedOfferIds = new HashSet<>();
        Map<Long, Long> requestedStock = new HashMap<>();
        for (ReservationItem item : request.items()) {
            if (item.productId() == null || item.quantity() == null || item.quantity() <= 0) {
                return ResponseEntity.badRequest().body(Map.of("message", "Order details are invalid."));
            }
            Product product = products.findById(item.productId()).orElse(null);
            long totalRequested = requestedStock.merge(item.productId(), (long) item.quantity(), Long::sum);
            if (product == null || product.getStockQuantity() < totalRequested) {
                return ResponseEntity.badRequest().body(Map.of("message", "One or more products are unavailable."));
            }

            BigDecimal unitPrice = product.getPrice();
            BargainOffer offerToRedeem = null;
            if (item.offerId() != null) {
                if (item.quantity() != 1 || !redeemedOfferIds.add(item.offerId())) {
                    return ResponseEntity.badRequest().body(Map.of("message", "An accepted offer can only be used once."));
                }
                BargainOffer offer = offers.findByIdForUpdate(item.offerId()).orElse(null);
                if (offer == null
                        || !"ACCEPTED".equals(offer.getStatus())
                        || !request.userId().equals(offer.getBuyerId())
                        || !product.getProductId().equals(offer.getProductId())) {
                    return ResponseEntity.badRequest().body(Map.of("message", "This accepted offer is no longer available."));
                }
                unitPrice = offer.getOfferPrice();
                offerToRedeem = offer;
            }
            validated.add(new ReservedItem(product, item.quantity(), unitPrice, offerToRedeem));
        }

        List<Map<String, Object>> reservedItems = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        for (ReservedItem item : validated) {
            Product product = item.product();
            product.setStockQuantity(product.getStockQuantity() - item.quantity());
            products.save(product);
            if (item.offer() != null) {
                item.offer().setStatus("REDEEMED");
                offers.save(item.offer());
            }
            BigDecimal lineTotal = item.unitPrice().multiply(BigDecimal.valueOf(item.quantity()));
            total = total.add(lineTotal);
            reservedItems.add(Map.of(
                    "productId", product.getProductId(),
                    "vendorId", product.getVendorId(),
                    "name", product.getName(),
                    "unitPrice", item.unitPrice(),
                    "quantity", item.quantity(),
                    "lineTotal", lineTotal));
        }
        return ResponseEntity.ok(Map.of("items", reservedItems, "total", total));
    }

    public record ReservationRequest(Long userId, List<ReservationItem> items) {}
    public record ReservationItem(Long productId, Integer quantity, Long offerId) {}
    private record ReservedItem(Product product, int quantity, BigDecimal unitPrice, BargainOffer offer) {}
}
