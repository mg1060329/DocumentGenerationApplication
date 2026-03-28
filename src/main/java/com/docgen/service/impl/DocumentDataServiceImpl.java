package com.docgen.service.impl;

import com.docgen.dto.DocumentDataResponseDto;
import com.docgen.entity.DocumentData;
import com.docgen.repository.DocumentDataRepository;
import com.docgen.service.DocumentDataService;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Implementation of DocumentDataService.
 * Fetches document data (test data) from DB.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentDataServiceImpl implements DocumentDataService {

    private final DocumentDataRepository documentDataRepository;

    /**
     * Returns all active data records.
     * Used by the frontend to let user pick which data to generate document for.
     */
    @Override
    public List<DocumentDataResponseDto> getAllData() {
        log.info("Fetching all active document data records");
        List<DocumentData> dataList = documentDataRepository.findByIsActiveTrue();
        log.info("Found {} data records", dataList.size());
        return dataList.stream().map(this::mapToDto).collect(Collectors.toList());
    }

    /**
     * Returns data records filtered by category.
     *
     * @param category e.g., FEE_RECEIPT, ATTENDANCE, CERTIFICATE, INVOICE
     */
    @Override
    public List<DocumentDataResponseDto> getDataByCategory(String category) {
        log.info("Fetching document data for category: {}", category);
        List<DocumentData> dataList = documentDataRepository.findByCategoryAndIsActiveTrue(category);
        log.info("Found {} records for category: {}", dataList.size(), category);
        return dataList.stream().map(this::mapToDto).collect(Collectors.toList());
    }

    /**
     * Returns a single data record by ID.
     *
     * @throws EntityNotFoundException if data record not found
     */
    @Override
    public DocumentDataResponseDto getDataById(UUID id) {
        log.info("Fetching document data with id: {}", id);
        DocumentData data = documentDataRepository.findById(id)
                .orElseThrow(() -> {
                    log.error("Document data not found with id: {}", id);
                    return new EntityNotFoundException("Document data not found with id: " + id);
                });
        return mapToDto(data);
    }

    /** Maps DocumentData entity to DocumentDataResponseDto */
    private DocumentDataResponseDto mapToDto(DocumentData data) {
        return DocumentDataResponseDto.builder()
                .id(data.getId())
                .title(data.getTitle())
                .category(data.getCategory())
                .dataJson(data.getDataJson())
                .createdAt(data.getCreatedAt())
                .build();
    }
}
