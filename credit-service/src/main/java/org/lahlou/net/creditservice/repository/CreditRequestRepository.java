package org.lahlou.net.creditservice.repository;

import org.lahlou.net.creditservice.entities.CreditRequest;
import org.lahlou.net.creditservice.entities.CreditStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface CreditRequestRepository extends JpaRepository<CreditRequest, Long> {
    List<CreditRequest> findByCustomerIdOrderByCreatedAtDesc(Long customerId);
    List<CreditRequest> findAllByOrderByCreatedAtDesc();
    List<CreditRequest> findByStatusOrderByCreatedAtDesc(CreditStatus status);
    List<CreditRequest> findByCreatedAtBetween(Instant from, Instant to);
}
