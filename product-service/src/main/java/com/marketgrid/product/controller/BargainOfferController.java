package com.marketgrid.product.controller;

import com.marketgrid.product.entity.BargainOffer;
import com.marketgrid.product.repository.BargainOfferRepository;
import com.marketgrid.product.repository.ProductRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/offers")
public class BargainOfferController {
    private final BargainOfferRepository offers;
    private final ProductRepository products;

    public BargainOfferController(BargainOfferRepository offers, ProductRepository products) {
        this.offers = offers;
        this.products = products;
    }

    @PostMapping
    public ResponseEntity<?> create(@Valid @RequestBody CreateOfferRequest body, HttpServletRequest request) {
        Long buyerId = userId(request);
        if (buyerId == null || !"CUSTOMER".equals(request.getAttribute("role"))) {
            return forbidden(request);
        }
        var product = products.findById(body.productId()).orElse(null);
        if (product == null) return ResponseEntity.notFound().build();
        if (product.getStockQuantity() == null || product.getStockQuantity() <= 0) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "This item is currently unavailable."));
        }
        if (body.offerPrice().compareTo(BigDecimal.ZERO) <= 0
                || body.offerPrice().compareTo(product.getPrice()) >= 0) {
            return ResponseEntity.badRequest().body(Map.of("message", "Your offer must be below the listed price."));
        }
        if (offers.existsByBuyerIdAndProductIdAndStatus(buyerId, product.getProductId(), "PENDING")) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "You already have an offer awaiting a response for this item."));
        }

        BargainOffer offer = new BargainOffer();
        offer.setProductId(product.getProductId());
        offer.setVendorId(product.getVendorId());
        offer.setBuyerId(buyerId);
        offer.setProductName(product.getName());
        offer.setListedPrice(product.getPrice());
        offer.setOfferPrice(body.offerPrice());
        return ResponseEntity.status(HttpStatus.CREATED).body(offers.save(offer));
    }

    @GetMapping("/my")
    public ResponseEntity<?> mine(HttpServletRequest request) {
        Long buyerId = userId(request);
        if (buyerId == null || !"CUSTOMER".equals(request.getAttribute("role"))) {
            return forbidden(request);
        }
        return ResponseEntity.ok(offers.findByBuyerIdOrderByCreatedAtDesc(buyerId));
    }

    @GetMapping("/vendor")
    public ResponseEntity<?> forVendor(HttpServletRequest request) {
        Long vendorId = vendorId(request);
        if (vendorId == null || !"VENDOR".equals(request.getAttribute("role"))) {
            return forbidden(request);
        }
        return ResponseEntity.ok(offers.findByVendorIdOrderByCreatedAtDesc(vendorId));
    }

    @PutMapping("/{offerId}/decision")
    @Transactional
    public ResponseEntity<?> decide(
            @PathVariable @Positive Long offerId,
            @Valid @RequestBody DecisionRequest body,
            HttpServletRequest request) {
        Long vendorId = vendorId(request);
        if (vendorId == null || !"VENDOR".equals(request.getAttribute("role"))) {
            return forbidden(request);
        }
        String decision = body.decision() == null ? "" : body.decision().trim().toUpperCase();
        if (!List.of("ACCEPTED", "DECLINED").contains(decision)) {
            return ResponseEntity.badRequest().body(Map.of("message", "Choose accept or decline."));
        }
        BargainOffer offer = offers.findByIdForUpdate(offerId).orElse(null);
        if (offer == null) return ResponseEntity.notFound().build();
        if (!vendorId.equals(offer.getVendorId())) return forbidden(request);
        if (!"PENDING".equals(offer.getStatus())) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "This offer has already been answered."));
        }
        offer.setStatus(decision);
        offer.setUpdatedAt(LocalDateTime.now());
        return ResponseEntity.ok(offers.save(offer));
    }

    private static Long userId(HttpServletRequest request) {
        return numericAttribute(request, "userId");
    }

    private static Long vendorId(HttpServletRequest request) {
        return numericAttribute(request, "vendorId");
    }

    private static Long numericAttribute(HttpServletRequest request, String name) {
        Object value = request.getAttribute(name);
        if (value == null) return null;
        try {
            return Long.valueOf(value.toString());
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private static ResponseEntity<Map<String, String>> forbidden(HttpServletRequest request) {
        boolean authenticated = userId(request) != null;
        return ResponseEntity.status(authenticated ? 403 : 401)
                .body(Map.of("message", authenticated ? "Your account cannot access these offers." : "Sign in to continue."));
    }

    public record CreateOfferRequest(
            @NotNull @Positive Long productId,
            @NotNull @DecimalMin(value = "0.01") BigDecimal offerPrice) {}

    public record DecisionRequest(@NotNull String decision) {}
}
