package com.docgen.repository;

import com.docgen.entity.DocumentData;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.UUID;

@Repository
public interface DocumentDataRepository extends JpaRepository<DocumentData, UUID> {
    List<DocumentData> findByIsActiveTrue();
    List<DocumentData> findByCategoryAndIsActiveTrue(String category);
}
