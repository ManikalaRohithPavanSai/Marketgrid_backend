package com.marketgrid.product.repository;

import com.marketgrid.product.entity.BargainOffer;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BargainOfferRepository extends JpaRepository<BargainOffer, Long> {
    List<BargainOffer> findByBuyerIdOrderByCreatedAtDesc(Long buyerId);
    List<BargainOffer> findByVendorIdOrderByCreatedAtDesc(Long vendorId);
    boolean existsByBuyerIdAndProductIdAndStatus(Long buyerId, Long productId, String status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select offer from BargainOffer offer where offer.offerId = :offerId")
    Optional<BargainOffer> findByIdForUpdate(@Param("offerId") Long offerId);
}
