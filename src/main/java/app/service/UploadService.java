package app.service;

import app.model.Report;
import org.springframework.stereotype.Service;

@Service
public class UploadService {
    private final CsvValidationService validation;
    private final UploadHistoryService history;

    public UploadService(CsvValidationService validation, UploadHistoryService history) {
        this.validation = validation;
        this.history = history;
    }

    public Report upload(String filename, byte[] content) {
        return history.save(filename, validation.validate(content));
    }
}
