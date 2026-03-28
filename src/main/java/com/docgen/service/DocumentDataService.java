package com.docgen.service;

import com.docgen.dto.DocumentDataResponseDto;
import java.util.List;
import java.util.UUID;

/**
 * Service interface for document data operations.
 */
public interface DocumentDataService {

    /** Get all active data records */
    List<DocumentDataResponseDto> getAllData();

    /** Get data records by category */
    List<DocumentDataResponseDto> getDataByCategory(String category);

    /** Get a single data record by ID */
    DocumentDataResponseDto getDataById(UUID id);
}
