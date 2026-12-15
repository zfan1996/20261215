package app.web;

import app.dto.*;
import app.service.*;
import java.io.IOException;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/uploads")
public class UploadController {
    private final UploadService uploads;
    private final UploadHistoryService history;

    public UploadController(UploadService uploads, UploadHistoryService history) {
        this.uploads = uploads;
        this.history = history;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<BatchResponse.Detail> upload(@ModelAttribute UploadRequest request) throws IOException {
        MultipartFile file = request.getFile();
        if (file == null || file.isEmpty()) throw new IllegalArgumentException("文件为空，请选择 CSV 文件");
        String name = file.getOriginalFilename();
        if (name == null || !name.toLowerCase(Locale.ROOT).endsWith(".csv")) {
            throw new IllegalArgumentException("请选择 .csv 文件");
        }
        return ApiResponse.ok(new BatchResponse.Detail(uploads.upload(name, file.getBytes())));
    }

    @GetMapping
    public ApiResponse<List<BatchResponse>> list() {
        return ApiResponse.ok(history.list().stream().map(BatchResponse::new).collect(Collectors.toList()));
    }

    @GetMapping("/{id}")
    public ApiResponse<BatchResponse.Detail> detail(@PathVariable long id) {
        return ApiResponse.ok(new BatchResponse.Detail(history.detail(id)));
    }

    @GetMapping("/{id}/{type:valid|invalid}.csv")
    public ResponseEntity<byte[]> download(@PathVariable long id, @PathVariable String type) {
        return ResponseEntity.ok().contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + type + ".csv")
                .body(history.download(id, "valid".equals(type)));
    }
}
