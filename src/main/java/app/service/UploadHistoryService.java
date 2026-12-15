package app.service;

import app.model.*;
import app.repository.UploadRepository;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UploadHistoryService {
    private final UploadRepository repository;
    private final CsvExportService exporter;

    public UploadHistoryService(UploadRepository repository, CsvExportService exporter) {
        this.repository = repository;
        this.exporter = exporter;
    }

    @Transactional
    public Report save(String filename, List<CheckedRow> rows) {
        int valid = (int) rows.stream().filter(CheckedRow::valid).count();
        Batch batch = repository.insertBatch(filename, System.currentTimeMillis(), rows.size(), valid);
        repository.insertRows(batch.id, rows);
        return new Report(batch, rows);
    }

    public List<Batch> list() {
        return repository.list();
    }

    public Report detail(long id) {
        Batch batch = repository.find(id).orElseThrow(() -> new NoSuchElementException("未找到上传批次"));
        return new Report(batch, repository.rows(id));
    }

    public byte[] download(long id, boolean valid) {
        return exporter.export(detail(id).rows, valid);
    }
}
