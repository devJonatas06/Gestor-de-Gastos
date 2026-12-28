package com.gastos.category;

import com.gastos.shared.EntryType;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/categories")
public class CategoryController {

    private final CategoryService service;

    public CategoryController(CategoryService service) {
        this.service = service;
    }

    @GetMapping
    public List<CategoryResponse> list(@RequestParam(required = false) EntryType type,
            @RequestParam(defaultValue = "false") boolean includeArchived) {
        return service.list(type, includeArchived);
    }
}
