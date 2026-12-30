package com.gastos.entry;

import com.gastos.entry.EntryDtos.EntryInput;
import com.gastos.entry.EntryDtos.EntryResponse;
import jakarta.validation.Valid;
import java.time.YearMonth;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Lançamentos (contracts/openapi.yaml {@code /api/entries}). O {@code scope} de série entra na US7. */
@RestController
@RequestMapping("/api/entries")
public class EntryController {

    private final EntryService service;

    public EntryController(EntryService service) {
        this.service = service;
    }

    /** Resposta do DELETE: quantos lançamentos foram excluídos. */
    public record DeleteResult(int deleted) {
    }

    @GetMapping
    public List<EntryResponse> list(@RequestParam YearMonth month,
            @RequestParam(required = false) Long categoryId) {
        return service.list(month, categoryId);
    }

    @GetMapping("/{id}")
    public EntryResponse get(@PathVariable long id) {
        return service.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EntryResponse create(@Valid @RequestBody EntryInput input) {
        return service.create(input);
    }

    @PutMapping("/{id}")
    public List<EntryResponse> update(@PathVariable long id, @Valid @RequestBody EntryInput input) {
        return service.update(id, input);
    }

    @DeleteMapping("/{id}")
    public DeleteResult delete(@PathVariable long id) {
        return new DeleteResult(service.delete(id));
    }
}
