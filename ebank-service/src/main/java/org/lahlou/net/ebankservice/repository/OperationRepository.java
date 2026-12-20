package org.lahlou.net.ebankservice.repository;

import org.lahlou.net.ebankservice.entities.Operation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OperationRepository extends JpaRepository<Operation, Long> {
    List<Operation> findByAccountIdOrderByCreatedAtDesc(String accountId);
}
