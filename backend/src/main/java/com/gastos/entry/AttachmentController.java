package com.gastos.entry;

import com.gastos.entry.EntryDtos.EntryResponse;
import com.gastos.entry.EntryService.AttachmentFile;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Anexo de um lançamento (contracts/openapi.yaml {@code /api/entries/{id}/attachment}). Acima de
 * 10 MB, o próprio multipart recusa com 413 antes de chegar aqui (application.yml).
 */
@RestController
@RequestMapping("/api/entries/{id}/attachment")
public class AttachmentController {

    private final EntryService service;

    public AttachmentController(EntryService service) {
        this.service = service;
    }

    @PutMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public EntryResponse upload(@PathVariable long id, @RequestPart("file") MultipartFile file) throws IOException {
        return service.attach(id, file.getBytes(), file.getOriginalFilename());
    }

    @GetMapping
    public ResponseEntity<Resource> download(@PathVariable long id) {
        AttachmentFile file = service.attachment(id);
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(file.name(), StandardCharsets.UTF_8).build();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.mediaType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(new FileSystemResource(file.path()));
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@PathVariable long id) {
        service.removeAttachment(id);
    }
}
