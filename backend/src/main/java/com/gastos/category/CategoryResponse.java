package com.gastos.category;

import com.gastos.shared.EntryType;

/** {@code inUse}: tem lançamentos ou séries, então excluir vai arquivar (contracts/openapi.yaml Category). */
public record CategoryResponse(long id, String name, EntryType type, boolean archived, boolean inUse) {

    static CategoryResponse of(Category category, boolean inUse) {
        return new CategoryResponse(category.getId(), category.getName(), category.getType(),
                category.isArchived(), inUse);
    }
}
