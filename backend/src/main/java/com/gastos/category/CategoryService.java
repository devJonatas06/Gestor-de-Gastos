package com.gastos.category;

import com.gastos.shared.EntryType;
import java.text.Collator;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CategoryService {

    private static final Locale PT_BR = Locale.of("pt", "BR");

    private final CategoryRepository categories;

    public CategoryService(CategoryRepository categories) {
        this.categories = categories;
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> list(EntryType type, boolean includeArchived) {
        // Ordem alfabética do português; a do SQLite poria "Água" e "pensão" no fim da lista.
        Comparator<Category> byName = Comparator.comparing(Category::getName, Collator.getInstance(PT_BR));
        Set<Long> inUse = categories.findIdsInUse();
        return categories.search(type, includeArchived).stream()
                .sorted(Comparator.comparing(Category::getType).thenComparing(byName))
                .map(category -> CategoryResponse.of(category, inUse.contains(category.getId())))
                .toList();
    }
}
